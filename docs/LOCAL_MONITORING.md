# Local monitoring pilot

Choose one area you can actually observe. Ask consenting participants to register their own accounts and select that area at `/local-status`. National grid readings remain a separate source: they cannot establish power availability on a street.

## Resident observations

Create a report with area, utility, provider and the time you observed the condition (Dhaka time). Another resident opens the report and confirms their own current condition, including working/restored status. Each account contributes only its latest observation to each area/utility/provider group. Accounts are not verified independent people. Evidence expires after 15 minutes; description edits do not renew it. Future observations are rejected. Mixed evidence is conflicting, no evidence is Unknown, and three affected accounts produce a corroborated *community report*, not provider verification. Two working accounts following an affected observation produce reported restoration, not a guarantee for every home.

Follow-ups stay tied to the area, utility and normalized provider recorded when they were submitted. Changing that context removes earlier follow-ups from current assessments and followed-area updates, while keeping their history. Legacy follow-ups without recorded context remain history only.

Real and demonstration evidence are separated. Shared demo users can contribute only to demonstration reports. Moderated or deleted reports disappear from local evidence. The system scans up to 1,000 latest reports and 2,000 recent follow-ups; this is a small pilot, not nationwide coverage.

## Opt-in laptop agent (Windows, macOS or Linux)

1. Install Python 3.10+ and pull the latest repository.
2. Sign in and open `/monitoring-devices`. Select your pilot area, name the device and consent to publishing anonymous area-level connectivity results.
3. Copy the token shown once. The server stores only its SHA-256 hash. Do not commit it or paste it into chat. Maximum three active devices per account. Tokens expire after 90 days and can be revoked immediately. Expired devices remain in your private history, are excluded from the public dashboard and do not consume an active device slot. Enroll again to resume monitoring.
4. Run `python tools/network_agent.py --server https://ase-naki-x5ie.onrender.com --consent`. Enter the token in the hidden prompt. Add `--once` for one check. No packages or background installation are required.
5. Keep the laptop awake and terminal open. Ctrl+C stops it. Revoke the token from the device page when finished.

The agent requests Google gstatic's connectivity endpoint and Cloudflare's trace endpoint, then discards response bodies. Only event identifiers, timestamps and success/total counts are uploaded. These destinations see the normal network request; no browsing history, Wi-Fi credentials or precise coordinates are uploaded. Device names remain private. Displayed area and counts are operator-supplied, not independently verified.

Each minute the agent checks connectivity and uploads via HTTPS. If upload fails, it keeps a bounded local JSON queue without the token. Reconnection sends original observation times; old samples do not turn into fresh evidence. Samples older than 23 hours are discarded locally; server accepts at most 24 hours of history and retains samples for seven days. Duplicate event identifiers are ignored. The newest observation wins even when older batches arrive later. A missing sample for 150 seconds becomes **Device unreachable — power and internet undetermined**. Do not conclude electricity loss from a missing heartbeat or browser online/offline flag.

## Live updates and limits

`/api/local/events` sends change-check events every 10 seconds while the page is visible. The local page refreshes its evidence from `/api/local/status`; a 20-second polling fallback handles interrupted streams. The stream has a 100-connection cap and reconnects periodically. This is live dashboard delivery, not faster source publication. A free hosting instance can sleep and break monitoring continuity. A sleeping laptop cannot observe or report an outage. This pilot is not an emergency alert service.

The server refuses revoked/expired tokens, disabled accounts, future/invalid samples, oversized batches and excessively frequent submissions. Revocation affects the next request. Devices are shown as anonymous probes; private history is owner-only. Public demo tokens and readings remain excluded from the real local dashboard.

## Electricity, water and gas sensors

No physical sensors have been installed by this code change. Genuine electricity sensing needs an appropriate isolated measurement device and independent power/connectivity to report loss of supply. Gas and water measurements need appropriate installed sensors and permissions. A network heartbeat is not a substitute. Do not connect a development board directly to mains electricity. Add hardware only with suitable equipment and qualified assistance.

## Demonstration protocol

Use demo accounts to exercise creating a report, confirming restoration and checking the demo evidence selector. For genuine pilot validation, use at least three consenting, distinct registered participants in one area. Record only what each person observes. Demonstrate network uploads with your own laptop, disable its network to buffer observations, restore the connection and verify original timestamps in owner-only history. Confirm expiry by waiting 15 minutes and confirm device-unreachable classification after 150 seconds without fresh observations. Never label simulated outages as real ones.
