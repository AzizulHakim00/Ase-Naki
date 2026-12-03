(() => {
    document.querySelectorAll('[data-filter-panel]').forEach(panel => {
        const search = panel.querySelector('[data-filter-search]');
        const status = panel.querySelector('[data-filter-status]');
        const rows = [...panel.querySelectorAll('[data-filter-row]')];
        const empty = panel.querySelector('[data-filter-empty]');
        if (!search || !status || !rows.length) return;
        const filter = () => {
            const query = search.value.trim().toLocaleLowerCase();
            let count = 0;
            rows.forEach(row => {
                const matches = row.textContent.toLocaleLowerCase().includes(query)
                    && (!status.value || row.dataset.status === status.value);
                row.hidden = !matches;
                if (matches) count++;
            });
            if (empty) empty.hidden = count > 0;
        };
        search.addEventListener('input', filter);
        status.addEventListener('change', filter);
    });
    const links = [...document.querySelectorAll('.dashboard-nav nav a[href^="#"]')];
    links.forEach(link => link.addEventListener('click', () => {
        links.forEach(item => item.classList.toggle('is-current', item === link));
    }));
})();
