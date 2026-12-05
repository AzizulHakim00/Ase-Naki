(() => {
    const cards = [...document.querySelectorAll('[data-demo-index]')];
    const button = document.querySelector('[data-demo-more]');
    const count = document.querySelector('[data-demo-count]');
    if (!cards.length || !button) return;
    let visible = Math.min(6, cards.length);
    const render = () => {
        cards.forEach((card, index) => { card.hidden = index >= visible; });
        button.hidden = visible >= cards.length;
        if (count) count.textContent = `Showing ${visible} of ${cards.length} demo scenarios`;
    };
    button.addEventListener('click', () => {
        const firstNew = cards[visible];
        visible = Math.min(visible + 6, cards.length);
        render();
        document.dispatchEvent(new CustomEvent('ase:content-revealed'));
        const link = firstNew?.querySelector('a');
        if (link) link.focus({preventScroll: true});
    });
    render();
})();

(() => {
    const button = document.querySelector('[data-monitoring-refresh]');
    const message = document.querySelector('[data-monitoring-message]');
    if (!button || !message) return;
    let running = false;
    const refresh = async () => {
        if (running || document.hidden) return;
        running = true; button.disabled = true;
        message.textContent = 'Checking monitoring sources…';
        try {
            const response = await fetch('/internal/monitoring/refresh', {
                method: 'POST', signal: AbortSignal.timeout(70000)
            });
            if (!response.ok) throw new Error('Monitoring check failed');
            const page = await fetch('/', {cache: 'no-store', signal: AbortSignal.timeout(20000)});
            if (!page.ok) throw new Error('Could not load refreshed readings');
            const html = new DOMParser().parseFromString(await page.text(), 'text/html');
            const next = html.querySelector('.service-grid');
            if (!next) throw new Error('Readings unavailable');
            document.querySelector('.service-grid').replaceWith(next);
            message.textContent = 'Check completed. Read each source timestamp below; an older reading is not live data.';
        } catch (_) {
            message.textContent = 'Update could not complete. Previous readings remain visible; please try again shortly.';
        } finally { running = false; button.disabled = false; }
    };
    button.addEventListener('click', refresh);
    window.setInterval(refresh, 5 * 60 * 1000);
    document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(); });
    refresh();
})();
