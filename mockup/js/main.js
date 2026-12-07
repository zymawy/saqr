/* Entry: build the main shell, render per screen, sync toolbar, read URL params. */
(function () {
  const MC = window.MC, S = MC.state, $ = MC.$, t = MC.t, ic = MC.ic;

  MC.applyAttrs = () => {
    const scr = $('#screen'), d = MC.DEV[S.dev];
    document.documentElement.dataset.theme = S.theme;
    document.documentElement.style.setProperty('--accent', S.accent);
    document.documentElement.lang = S.lang;
    scr.dir = S.lang === 'ar' ? 'rtl' : 'ltr';
    scr.style.width = d.w + 'px';
    scr.style.height = d.h + 'px';
    scr.className = 'screen dev-' + S.dev + (S.dev === 'main' ? ' dock-' + S.menuSide+ (S.route === 'home' ? ' on-home' : '') : '');
  };

  MC.shell = () => MC.stockHtml() + '<div id="page"></div><div id="menu"></div><div id="grid"></div><div id="sheet"></div><div id="ovl"></div><div id="toast"></div>';

  MC.page = () => {
    const el = $('#page'); if (!el) return;
    const sc = {};
    el.querySelectorAll('[data-scroll]').forEach((n) => { sc[n.dataset.scroll] = n.scrollTop; });
    const r = S.route;
    el.className = 'pg-' + r + (r === 'home' && S.wall === 'photo' && S.wallUrl ? ' photo' : '');
    el.style.backgroundImage = r === 'home' && S.wall === 'photo' && S.wallUrl ? 'linear-gradient(rgba(0,0,0,.5),rgba(0,0,0,.5)),url(' + S.wallUrl + ')' : '';
    el.innerHTML = (MC.pages[r] || (() => ''))();
    el.querySelectorAll('[data-scroll]').forEach((n) => { if (sc[n.dataset.scroll]) n.scrollTop = sc[n.dataset.scroll]; });
    $('#screen').classList.toggle('on-home', r === 'home');
  };

  MC.tabs = (cur) => {
    const tabs = [['home', 'home', 'Home'], ['mover', 'mirror', 'Move screens'], ['sound', 'speaker', 'Sound'], ['apps', 'download', 'Apps'], ['dash', 'car', 'My car'], ['settings', 'sliders', 'Settings']];
    return '<header class="ph"><div class="brand"><span class="bi">' + ic('falcon', 46) + '</span>' + MC.h(MC.L(S.appName)) + '</div><span class="sp"></span><nav class="tabs">' +
      tabs.map((x) => '<button class="' + (x[0] === cur ? 'on' : '') + '" data-act="go:' + x[0] + '">' + ic(x[1]) + t(x[2]) + '</button>').join('') + '</nav></header>';
  };

  MC.syncTb = () => {
    const key = S.dev === 'main' ? (S.grid ? 'grid' : S.route) : S.dev;
    document.querySelectorAll('#toolbar [data-k]').forEach((b) => b.classList.toggle('on', b.dataset.k === key));
    $('#tb-fit').textContent = S.fit ? 'Real size' : 'Fit window';
    $('#tb-theme').textContent = S.theme === 'dark' ? 'Light' : 'Dark';
    $('#tb-lang').textContent = S.lang === 'en' ? 'عربي' : 'English';
  };

  MC.refresh = () => {
    if (S.dev !== 'main') return MC.render();
    MC.applyAttrs(); MC.page(); MC.menuBuild(); MC.gridBuild(); MC.sheetBuild(); MC.ovl(); MC.syncTb();
  };

  MC.render = () => {
    MC.applyAttrs();
    const scr = $('#screen');
    if (S.dev === 'main') {
      scr.innerHTML = MC.shell();
      MC.page(); MC.menuBuild(); MC.gridBuild(); MC.sheetBuild(); MC.ovl();
    } else {
      scr.innerHTML = MC.devs[S.dev]();
    }
    MC.fit(); MC.syncTb();
    const key = S.dev === 'main' ? (S.grid ? 'grid' : S.route) : S.dev;
    try { history.replaceState(null, '', '#' + key); } catch (e) { /* file:// quirks */ }
  };

  MC.readUrl = () => {
    const q = new URLSearchParams(location.search), h = location.hash.slice(1);
    if (q.get('bare')) document.body.classList.add('bare');
    if (q.get('theme')) S.theme = q.get('theme');
    if (q.get('lang') === 'ar') S.lang = 'ar';
    if (q.get('menu') === 'open') S.menuOpen = true;
    if (['rear', 'roof', 'stripL', 'stripR'].includes(h)) S.dev = h;
    else if (h === 'grid') S.grid = true;
    else if (MC.ROUTES.includes(h)) S.route = h;
    if (q.get('tab')) S.dash.tab = q.get('tab');
  };

  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape') return;
    if (S.dlg) MC.closeDlg(); else if (S.sheet || S.grid || S.menuOpen) { S.sheet = S.grid = S.menuOpen = false; MC.refresh(); }
  });

  MC.readUrl();
  MC.render();
})();
