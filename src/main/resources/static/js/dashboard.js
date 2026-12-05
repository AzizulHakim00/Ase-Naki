(() => {
    document.querySelectorAll('[data-filter-panel]').forEach(panel => {
        const search = panel.querySelector('[data-filter-search]');
        const status = panel.querySelector('[data-filter-status]');
        const rows = [...panel.querySelectorAll('[data-filter-row]')];
        const empty = panel.querySelector('[data-filter-empty]');
        if (!search || !status || !rows.length) return;
        const pageSize = 4;
        let page = 0;
        const pager = document.createElement('div');
        pager.className = 'dashboard-pager';
        const summary = document.createElement('span');
        summary.setAttribute('role', 'status');
        summary.setAttribute('aria-live', 'polite');
        const controls = document.createElement('div');
        const previous = document.createElement('button');
        const next = document.createElement('button');
        previous.type = next.type = 'button';
        previous.className = next.className = 'pager-button';
        previous.textContent = 'Previous';
        next.textContent = 'Next';
        controls.append(previous, next);
        pager.append(summary, controls);
        const footnote = panel.querySelector('.panel-footnote');
        if (footnote) panel.insertBefore(pager, footnote);
        else panel.append(pager);
        const filter = () => {
            const query = search.value.trim().toLocaleLowerCase();
            const matches = rows.filter(row => row.textContent.toLocaleLowerCase().includes(query)
                && (!status.value || row.dataset.status === status.value));
            page = Math.min(page, Math.max(0, Math.ceil(matches.length / pageSize) - 1));
            rows.forEach(row => { row.hidden = true; });
            matches.slice(page * pageSize, (page + 1) * pageSize).forEach(row => { row.hidden = false; });
            if (empty) empty.hidden = matches.length > 0;
            pager.hidden = matches.length === 0;
            summary.textContent = `${page * pageSize + 1}–${Math.min((page + 1) * pageSize, matches.length)} of ${matches.length}`;
            previous.disabled = page === 0;
            next.disabled = (page + 1) * pageSize >= matches.length;
            controls.hidden = matches.length <= pageSize;
        };
        const reset = () => { page = 0; filter(); };
        search.addEventListener('input', reset);
        status.addEventListener('change', reset);
        previous.addEventListener('click', () => { page--; filter(); });
        next.addEventListener('click', () => { page++; filter(); });
        filter();
    });
    const links = [...document.querySelectorAll('.dashboard-nav nav a[href^="#"]')];
    links.forEach(link => link.addEventListener('click', () => {
        links.forEach(item => item.classList.toggle('is-current', item === link));
    }));
})();
