#!/usr/bin/env python3
"""Opt-in connection checks. Never interprets an unreachable device as a power outage."""
import argparse
import datetime as dt
import getpass
import json
import os
import pathlib
import signal
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

TARGETS = ("https://www.google.com/generate_204", "https://www.cloudflare.com/cdn-cgi/trace")

def check(url):
    try:
        request = urllib.request.Request(url, headers={"User-Agent": "AseNaki-OptInProbe/1.0"})
        with urllib.request.urlopen(request, timeout=5) as response:
            same_origin = urllib.parse.urlparse(response.geturl()).netloc == urllib.parse.urlparse(url).netloc
            expected = 204 if url.endswith("generate_204") else 200
            return same_origin and response.status == expected
    except (OSError, urllib.error.URLError):
        return False

def load_queue(path):
    try:
        data = json.loads(path.read_text())
        return data if isinstance(data, list) else []
    except (OSError, ValueError):
        return []

def store_queue(path, data):
    temporary = path.with_suffix(".tmp")
    temporary.write_text(json.dumps(data), encoding="utf-8")
    try:
        temporary.chmod(0o600)
    except OSError:
        pass
    temporary.replace(path)

def recent(data, now):
    result = []
    for item in data:
        try:
            observed = dt.datetime.fromisoformat(item["observedAt"].replace("Z", "+00:00"))
            if now - dt.timedelta(hours=23) < observed <= now:
                result.append(item)
        except (KeyError, ValueError, TypeError):
            continue
    return result[-1440:]

class NoUploadRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, message, headers, new_url):
        raise urllib.error.HTTPError(request.full_url, code, "Upload redirects refused", headers, fp)

def run(args):
    if not args.consent:
        raise SystemExit("Read docs/LOCAL_MONITORING.md, then pass --consent to opt in. No monitoring started.")
    parsed = urllib.parse.urlparse(args.server)
    if parsed.scheme != "https" or not parsed.netloc or parsed.username or parsed.password or parsed.query or parsed.fragment:
        raise SystemExit("Use an HTTPS server origin without credentials, query or fragment.")
    if args.interval < 30:
        raise SystemExit("Minimum interval is 30 seconds.")
    token = os.environ.get("ASE_PROBE_TOKEN") or getpass.getpass("Device token (hidden): ")
    if not token.strip():
        raise SystemExit("A device token is required.")
    endpoint = args.server.rstrip("/") + "/api/probes/heartbeat"
    queue_path = pathlib.Path(args.queue)
    pending = load_queue(queue_path)
    uploader = urllib.request.build_opener(NoUploadRedirect())
    print("Checking these HTTPS destinations:", ", ".join(TARGETS), flush=True)
    print("Uploading only timestamps and success counts to", parsed.netloc, flush=True)
    print("Ctrl+C stops monitoring. No background service is installed.", flush=True)
    while True:
        started = time.monotonic()
        now = dt.datetime.now(dt.timezone.utc)
        successes = sum(check(target) for target in TARGETS)
        pending = recent(pending, now)
        pending.append(dict(eventId=str(uuid.uuid4()), observedAt=now.isoformat(), successfulChecks=successes, totalChecks=len(TARGETS)))
        # Send recent state promptly as well as up to 29 historical buffered observations.
        batch = pending[:29] + ([pending[-1]] if len(pending) > 29 else pending[29:])
        if len(pending) <= 29:
            batch = pending[:]
        store_queue(queue_path, pending)
        request = urllib.request.Request(endpoint, data=json.dumps({"samples": batch}).encode(), method="POST",
            headers={"Content-Type": "application/json", "Authorization": "Bearer " + token.strip()})
        try:
            with uploader.open(request, timeout=30) as response:
                if response.status != 204:
                    raise OSError("Unexpected server response")
            sent = {item["eventId"] for item in batch}
            pending = [item for item in pending if item["eventId"] not in sent]
            store_queue(queue_path, pending)
            print(now.isoformat(), f"Checks passed: {successes}/{len(TARGETS)}; uploaded {len(batch)} samples; queued {len(pending)}", flush=True)
        except urllib.error.HTTPError as error:
            if error.code in (401, 403):
                raise SystemExit("Device token expired/revoked or account disabled. Enroll again; queued observations remain local.")
            print("Upload deferred; server HTTP", error.code, "queued", len(pending), flush=True)
        except (OSError, urllib.error.URLError):
            print("Upload unavailable; observations buffered locally. Cause is unverified.", flush=True)
        if args.once:
            return
        time.sleep(max(1, args.interval - (time.monotonic() - started)))

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--server", required=True)
    parser.add_argument("--consent", action="store_true")
    parser.add_argument("--interval", type=int, default=60)
    parser.add_argument("--queue", default="ase-probe-queue.json")
    parser.add_argument("--once", action="store_true")
    try:
        run(parser.parse_args())
    except KeyboardInterrupt:
        print("\nMonitoring stopped. Buffered observations remain local.")
