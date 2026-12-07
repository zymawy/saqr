/* Edge swipe + searchable app grid. */
(function () {
  const MC = window.MC, S = MC.state, $ = MC.$, t = MC.t, ic = MC.ic;
  S.gq = '';
  const TOOLS = [['mover', 'mirror', 'Move screens'], ['sound', 'speaker', 'Sound'], ['apps', 'download', 'App manager'], ['dash', 'car', 'My car'], ['settings', 'sliders', 'Settings']];

  MC.gridTiles = () => {
    const q = S.gq.trim().toLowerCase();
    const match = (a) => !q || a.n.toLowerCase().includes(q) || a.ar.includes(q);
    const apps = MC.APPS.filter((a) => a.inst && match(a));
    const tools = TOOLS.filter((x) => !q || t(x[2]).toLowerCase().includes(q) || x[2].toLowerCase().includes(q));
    let h = '';
    if (tools.length) h += '<h3>' + MC.h(MC.L(S.appName)) + '</h3><div class="g-grid">' + tools.map((x) =>
      '<button class="g-tile" data-act="go:' + x[0] + '"><span class="aico tool" style="--s:132px">' + ic(x[1]) + '</span><b>' + t(x[2]) + '</b></button>').join('') + '</div>';
    if (apps.length) h += '<h3>' + t('Apps') + '</h3><div class="g-grid">' + apps.map((a) =>
      '<button class="g-tile" data-act="openapp:' + a.id + '">' + MC.appIcon(a.id, 132) + '<b>' + MC.h(MC.appName(a.id)) + '</b>' + (a.sys ? '<small>' + t('System') + '</small>' : '') + '</button>').join('') + '</div>';
    if (!tools.length && !apps.length) h = '<div class="g-empty">' + ic('search', 80) + '<b>' + t('No apps match') + '</b><span class="muted">' + t('Try another name') + '</span></div>';
    return h;
  };

  MC.gridBuild = () => {
    const g = $('#grid'); if (!g) return;
    g.className = S.grid ? 'open' : '';
    g.innerHTML = '<div class="g-head"><label class="g-search">' + ic('search') + '<input id="gs" data-in="gsearch" type="text" value="' + MC.h(S.gq) + '" placeholder="' + t('Search apps') + '" autocomplete="off"></label>' +
      '<button class="btn" data-act="grid-close">' + ic('close') + t('Close') + '</button></div><div class="g-body scroll" id="g-tiles" data-scroll="grid">' + MC.gridTiles() + '</div>';
  };
  MC.acts['grid-close'] = () => { S.grid = false; S.gq = ''; MC.gridBuild(); };
  MC.acts.openapp = (id) => { S.grid = false; MC.openApp(id); };
  MC.ins.gsearch = (v) => { S.gq = v; $('#g-tiles').innerHTML = MC.gridTiles(); };
})();
