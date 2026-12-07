/* SVG chart helpers. All colours are CSS variables. */
(function () {
  const MC = window.MC;
  MC.chart = {};
  MC.chart.bars = (vals, labels, o = {}) => {
    const w = o.w || 1000, h = o.h || 380, top = 46, bot = 56, bw = w / vals.length;
    const max = o.max || Math.max(...vals) * 1.12;
    let g = '';
    for (let k = 0; k <= 3; k++) {
      const y = top + ((h - top - bot) * k) / 3;
      g += '<line x1="0" x2="' + w + '" y1="' + y + '" y2="' + y + '" stroke="var(--line)" stroke-width="2"/>';
    }
    const bars = vals.map((v, i) => {
      const bh = (v / max) * (h - top - bot), x = i * bw + bw * 0.18, y = h - bot - bh;
      const hi = o.hi === i;
      return '<rect x="' + x + '" y="' + y + '" width="' + bw * 0.64 + '" height="' + bh + '" rx="12" fill="' + (hi ? 'var(--accent)' : 'var(--surface2)') +
        '" stroke="' + (hi ? 'none' : 'var(--muted)') + '" stroke-width="2"/>' +
        '<text x="' + (x + bw * 0.32) + '" y="' + (y - 12) + '" text-anchor="middle" class="ct b">' + (o.fmt ? o.fmt(v) : v) + '</text>' +
        '<text x="' + (x + bw * 0.32) + '" y="' + (h - 16) + '" text-anchor="middle" class="ct">' + labels[i] + '</text>';
    }).join('');
    return '<svg viewBox="0 0 ' + w + ' ' + h + '" width="100%" role="img">' + g + bars + '</svg>';
  };
  /* Area/line chart of ys over equal steps. */
  MC.chart.area = (ys, o = {}) => {
    const w = o.w || 1000, h = o.h || 380, L = 70, T = 24, B = 54, R = 10;
    const max = o.max || Math.ceil(Math.max(...ys) / 20) * 20;
    const X = (i) => L + (i / (ys.length - 1)) * (w - L - R);
    const Y = (v) => T + (1 - v / max) * (h - T - B);
    let g = '';
    for (let k = 0; k <= 3; k++) {
      const v = (max * k) / 3, y = Y(v);
      g += '<line x1="' + L + '" x2="' + w + '" y1="' + y + '" y2="' + y + '" stroke="var(--line)" stroke-width="2"/>' +
        '<text x="0" y="' + (y + 9) + '" class="ct">' + Math.round(v) + '</text>';
    }
    const pts = ys.map((v, i) => X(i).toFixed(1) + ',' + Y(v).toFixed(1));
    const line = 'M' + pts.join(' L');
    const area = line + ' L' + X(ys.length - 1) + ',' + Y(0) + ' L' + L + ',' + Y(0) + 'Z';
    return '<svg viewBox="0 0 ' + w + ' ' + h + '" width="100%" role="img">' + g +
      '<path d="' + area + '" fill="var(--accent)" opacity=".22"/><path d="' + line + '" fill="none" stroke="var(--accent)" stroke-width="5" stroke-linejoin="round"/>' +
      '<text x="' + w + '" y="' + (h - 12) + '" text-anchor="end" class="ct">' + (o.xl || '') + '</text></svg>';
  };
  /* Deterministic pseudo random from a string seed. */
  MC.rng = (seed) => {
    let s = 0;
    for (const c of seed) s = (s * 31 + c.charCodeAt(0)) >>> 0;
    return () => { s = (s * 1664525 + 1013904223) >>> 0; return s / 4294967296; };
  };
})();
