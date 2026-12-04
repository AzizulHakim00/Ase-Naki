(() => {
    const cards = [...document.querySelectorAll('[data-demo-index]')];
    const button = document.querySelector('[data-demo-more]');
    const count = document.querySelector('[data-demo-count]');
    if (!cards.length || !button) return;
    let visible = Math.min(9, cards.length);
    const render = () => {
        cards.forEach((card, index) => { card.hidden = index >= visible; });
        button.hidden = visible >= cards.length;
        if (count) count.textContent = `Showing ${visible} of ${cards.length} demo scenarios`;
    };
    button.addEventListener('click', () => {
        const firstNew = cards[visible];
        visible = Math.min(visible + 9, cards.length);
        render();
        const link = firstNew?.querySelector('a');
        if (link) link.focus({preventScroll: true});
    });
    render();
})();
