(() => {
  const preference = window.matchMedia('(prefers-reduced-motion: reduce)');
  if (preference.matches || !('IntersectionObserver' in window)) return;
  const seen = new WeakSet();
  const observer = new IntersectionObserver(entries => {
    const entering = entries.filter(entry => entry.isIntersecting && !entry.target.hidden);
    entering.forEach((entry, index) => {
      entry.target.style.setProperty('--entrance-delay', Math.min(index, 3) * 65 + 'ms');
      entry.target.classList.add('motion-enter');
      entry.target.addEventListener('animationend', () => entry.target.classList.remove('motion-enter'), {once: true});
      observer.unobserve(entry.target);
    });
  }, {threshold: .08, rootMargin: '0px 0px -20px 0px'});
  const observe = () => {
    if (preference.matches) return;
    document.querySelectorAll('.product-heading, .dashboard-heading, .section-heading, .service-card, .demo-report-card, .browse-report-card, .community-overview, .dashboard-panel, .dashboard-metrics, .local-incident, .probe-panel, .evidence-empty, .product-primary > .panel, .guidance-drawer').forEach(node => {
      if (!seen.has(node)) { seen.add(node); observer.observe(node); }
    });
  };
  document.addEventListener('ase:content-revealed', observe);
  preference.addEventListener('change', () => {
    if (preference.matches) {
      observer.disconnect();
      document.querySelectorAll('.motion-enter').forEach(node => node.classList.remove('motion-enter'));
    }
  });
  observe();
})();
