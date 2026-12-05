(() => {
  const area = document.getElementById('local-area');
  const demo = document.getElementById('local-demo');
  const history = document.getElementById('local-history');
  const results = document.getElementById('local-results');
  const connection = document.getElementById('live-connection');
  const refreshButton = document.getElementById('local-refresh');
  let running = false, last = 0, events, queued = false;
  const el = (tag, text, cls) => {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (cls) node.className = cls;
    return node;
  };
  const icon = cls => { const node = el('i', null, 'bi ' + cls); node.setAttribute('aria-hidden', 'true'); return node; };
  const time = value => value ? new Date(value.endsWith('Z') ? value : value + '+06:00').toLocaleString('en-GB', {
    timeZone: 'Asia/Dhaka', day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: true
  }) + ' (Dhaka)' : 'No fresh observation';
  const link = (text, href, cls = 'text-link') => { const node = el('a', text, cls); node.href = href; return node; };
  function emptyEvidence() {
    const empty = el('section', null, 'panel evidence-empty');
    const symbol = el('span', null, 'empty-symbol'); symbol.append(icon('bi-broadcast'));
    empty.append(symbol, el('h2', 'Unknown — no fresh observations for this selection'),
      el('p', 'No evidence is not proof of normal service. Share a first-hand observation to get started.'),
      link('Share an observation', '/reports/add', 'btn btn-soft'));
    return empty;
  }
  function incidentCard(incident) {
    const state = !incident.accounts ? '' : incident.working && incident.affected ? 'is-conflicting' : incident.affected ? 'is-affected' : 'is-working';
    const card = el('article', null, 'panel local-incident ' + state);
    const parts = incident.name.split(' · ');
    const heading = el('div', null, 'incident-heading');
    const symbol = el('span', null, 'overview-icon'); symbol.append(icon('bi-geo-alt'));
    const copy = el('div'); copy.append(el('div', parts[1] || 'Community observation', 'incident-utility'), el('h3', parts[0]), el('span', parts.slice(2).join(' · '), 'incident-provider'));
    heading.append(symbol, copy);
    const counts = el('div', null, 'incident-counts');
    for (const [number, label] of [[incident.accounts, 'Accounts'], [incident.working, 'Working'], [incident.affected, 'Affected']]) {
      const value = el('div'); value.append(el('strong', number), el('span', label)); counts.append(value);
    }
    const timestamps = el('div', null, 'incident-times');
    for (const [label, value] of [['Newest observation', incident.newest], ['Fresh until', incident.expiresAt]]) {
      const row = el('div'); row.append(el('span', label + ': '), el('strong', time(value))); timestamps.append(row);
    }
    const links = el('div', null, 'incident-links');
    for (const id of incident.reportIds) links.append(link('Report #' + id + ' →', '/reports/' + id));
    card.append(heading, el('span', incident.state, 'evidence-state'), counts, timestamps, links);
    return card;
  }
  function probePanel(probes) {
    const panel = el('section', null, 'panel probe-panel');
    const intro = el('div', null, 'section-intro');
    const symbol = el('span', null, 'section-symbol blue'); symbol.append(icon('bi-router'));
    const title = el('div'); title.append(el('h2', 'Opt-in connectivity probes'), el('p', 'Checks describe enrolled connections, not an entire neighbourhood.'));
    intro.append(symbol, title, el('span', probes.length + ' enrolled', 'subtle-badge')); panel.append(intro);
    if (!probes.length) {
      const empty = el('div', null, 'probe-empty'); const copy = el('div');
      copy.append(el('p', 'No enrolled probe is reporting for this selection. Local network conditions are unknown.'), link('Connect your own device →', '/monitoring-devices'));
      empty.append(icon('bi-router'), copy); panel.append(empty);
    }
    for (const probe of probes) {
      const item = el('article', null, 'probe-reading'); const copy = el('div');
      copy.append(el('strong', probe.name + ' · ' + probe.areaName), el('p', probe.state));
      item.append(copy, el('small', 'Observed: ' + time(probe.observedAt))); panel.append(item);
    }
    return panel;
  }
  async function refresh(force = false) {
    if (document.hidden) return;
    if (running) { if (force) queued = true; return; }
    if (!force && Date.now() - last < 5000) return;
    running = true;
    refreshButton.disabled = true;
    results.setAttribute('aria-busy', 'true');
    const selection = area.value + ':' + demo.value;
    try {
      const response = await fetch('/api/local/status?demo=' + demo.value + (area.value ? '&area=' + encodeURIComponent(area.value) : ''), { cache: 'no-store', signal: AbortSignal.timeout(20000) });
      if (!response.ok) throw Error('Unavailable');
      const data = await response.json();
      if (selection !== area.value + ':' + demo.value) return;
      const content = document.createDocumentFragment();
      if (data.demonstration) content.append(el('p', 'Demonstration evidence — excluded from real service conditions.', 'alert alert-info'));
      const fresh = data.incidents.filter(i => i.accounts > 0);
      document.getElementById('local-group-count').textContent = fresh.length;
      document.getElementById('local-affected-count').textContent = fresh.reduce((sum, i) => sum + i.affected, 0);
      document.getElementById('local-probe-count').textContent = data.probes.length;
      const visible = data.incidents.filter(i => history.checked || i.accounts > 0);
      if (!visible.length) content.append(emptyEvidence());
      else { const grid = el('div', null, 'local-incident-grid'); visible.forEach(i => grid.append(incidentCard(i))); content.append(grid); }
      content.append(probePanel(data.probes));
      results.replaceChildren(content);
      if (force || !last) document.dispatchEvent(new CustomEvent('ase:content-revealed'));
      last = Date.now();
      connection.textContent = 'Updated ' + time(data.checkedAt) + ' · waiting for new evidence';
      connection.dataset.state = 'connected';
    } catch (_) {
      connection.textContent = 'Connection interrupted. Displayed evidence may be older; reconnecting…';
      connection.dataset.state = 'interrupted';
      if (!last) {
        const error = el('section', null, 'panel evidence-empty');
        error.append(el('h2', 'Evidence could not be loaded'), el('p', 'Conditions are unknown. Use Refresh to try again; older readings are never treated as current.'));
        results.replaceChildren(error);
      }
    } finally {
      running = false; refreshButton.disabled = false; results.setAttribute('aria-busy', 'false');
      if (queued) { queued = false; refresh(true); }
    }
  }
  function connect() {
    if (events) events.close();
    if (document.hidden) return;
    events = new EventSource('/api/local/events');
    events.addEventListener('update', () => refresh());
    events.onerror = () => { connection.textContent = 'Live connection reconnecting; periodic checks remain active.'; connection.dataset.state = 'interrupted'; };
    refresh(true);
  }
  refreshButton.addEventListener('click', () => refresh(true));
  history.addEventListener('change', () => refresh(true));
  area.addEventListener('change', () => refresh(true));
  demo.addEventListener('change', () => refresh(true));
  document.addEventListener('visibilitychange', connect);
  window.setInterval(() => refresh(), 20000);
  connect();
})();
