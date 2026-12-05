(() => {
  const path = window.location.pathname;
  document.querySelectorAll('.workspace-tabs a, .nav-links > a').forEach(link => {
    if (new URL(link.href, window.location.origin).pathname === path) link.setAttribute('aria-current', 'page');
  });
  document.querySelectorAll('.source-health dd').forEach(item => {
    item.textContent = item.textContent.replace(/ · (?=\d{4}-\d{2}-\d{2}T)/g, ' · Checked ')
      .replace(/\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?(?:Z|[+-]\d{2}:\d{2})?/g, value => {
        const normalized = value.replace(/(\.\d{3})\d+/, '$1');
        const date = new Date(/[Z]|[+-]\d{2}:\d{2}$/.test(normalized) ? normalized : normalized + '+06:00');
        return Number.isNaN(date.getTime()) ? value : date.toLocaleString('en-GB', {
          timeZone: 'Asia/Dhaka', day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: true
        }) + ' (Dhaka)';
      });
  });
  const menu = document.querySelector('.nav-explore');
  document.addEventListener('click', event => { if (menu && !menu.contains(event.target)) menu.open = false; });
  document.addEventListener('keydown', event => { if (event.key === 'Escape' && menu?.open) { menu.open = false; menu.querySelector('summary').focus(); } });
  document.querySelectorAll('[data-question]').forEach(button => button.addEventListener('click', () => {
    const input = document.getElementById('question');
    if (input) { input.value = button.dataset.question; input.focus(); }
  }));
  const investigation = document.querySelector('[data-investigation-form]');
  investigation?.addEventListener('submit', () => {
    investigation.querySelector('[type=submit]').disabled = true;
    investigation.querySelector('.investigation-progress').hidden = false;
  });
  // Pages restored from the browser cache must remain usable after submitting.
  window.addEventListener('pageshow', () => {
    if (investigation) { investigation.querySelector('[type=submit]').disabled = false; investigation.querySelector('.investigation-progress').hidden = true; }
  });
  document.querySelector('[data-copy-command]')?.addEventListener('click', async event => {
    const button = event.currentTarget;
    try { await navigator.clipboard.writeText(document.getElementById('agent-command').textContent); button.textContent = 'Copied'; }
    catch (_) { button.textContent = 'Select command to copy'; }
  });
})();
