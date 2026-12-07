/* Floating launcher cluster (over every app and the car home), bottom "send to screen" sheet. */
(function () {
  const MC = window.MC, S = MC.state, $ = MC.$, t = MC.t, ic = MC.ic;
  /* Offsets from the centre for a launcher on the left edge, and sizes, in dp. Same numbers as ClusterLayout.kt.
     DP turns them into this 2560-wide canvas: the car's screen is 240 dpi, so 64 dp (the smallest target) is 96 px. */
  const DP = 1.5;
  const RING = { back: [-115, 0, 96], home: [0, 115, 96], bright: [-90.5, -90.5, 64], send: [61.6, -78.8, 64], close: [-90.5, 90.5, 64], tray: [90.5, 90.5, 64], saqr: [6, -152, 88], mirror: [-80, -175, 64], hide: [-80, 175, 64] };
  const INSET = (115 + 48) * DP + 16, BUBBLE = 100, ROW_START = 120, ROW_PITCH = 114, MAX_RECENTS = 3;

  /* Row: pins first, then recent apps that are not pinned. */
  MC.launcherRow = (maxRecents) => {
    const pins = S.pins.filter((id) => MC.app(id) && MC.app(id).inst);
    const rec = S.recents.filter((id, i, all) => all.indexOf(id) === i && !pins.includes(id) && MC.app(id) && MC.app(id).inst && !MC.app(id).sys);
    return { pins, recents: rec.slice(0, maxRecents == null ? MAX_RECENTS : maxRecents) };
  };

  MC.menuItems = () => {
    const ring = [
      { k: 'back', l: 'Back', i: ic('back'), cls: 'glass flip' }, { k: 'home', l: 'Home', i: ic('home'), cls: 'glass' },
      { k: 'close', l: 'Close app', i: ic('close'), cls: 'glass' }, { k: 'send', l: 'Send to screen', i: ic('send'), cls: 'glass send' },
      { k: 'tray', l: 'All apps', i: ic('download'), cls: 'glass' }, { k: 'bright', l: 'Brightness', i: ic('sun'), cls: 'glass dim' },
      { k: 'mirror', l: 'Mirror', i: ic('mirror'), cls: 'glass' }, { k: 'hide', l: 'Hide button', i: ic('hide'), cls: 'glass' }, { k: 'saqr', l: 'Open Saqr', i: ic('falcon'), cls: 'owner' }
    ];
    const r = MC.launcherRow();
    const row = r.pins.concat(r.recents).map((id) => ({ k: 'app:' + id, l: MC.appName(id), i: MC.appIcon(id, 99), cls: 'bub' }));
    return { ring, row };
  };

  MC.menuBuild = () => {
    const el = $('#menu'); if (!el) return;
    if (S.btn.hidden) { el.className = ''; el.innerHTML = MC.hotspotHtml(); return; }
    const left = S.menuSide === 'left', sgn = left ? 1 : -1;
    const cx = left ? INSET : 2560 - INSET, cy = 700, set = MC.menuItems();
    const place = (it, x, y, size, i) => '<button class="mi ' + it.cls + '" style="--mi:' + size * DP + 'px;--tx:' + (sgn * x * DP).toFixed(1) + 'px;--ty:' + (y * DP).toFixed(1) + 'px;--d:' + i * 12 + 'ms" data-act="mi:' + it.k + '" data-hold="tip" aria-label="' + MC.h(t(it.l)) + '" tabindex="' + (S.menuOpen ? 0 : -1) + '">' +
      '<span class="mg">' + it.i + '</span><span class="lbl">' + MC.h(t(it.l)) + '</span></button>';
    const face = S.btn.face === 'photo' && S.btn.photoUrl ? '<img class="mo" src="' + S.btn.photoUrl + '" alt="">' : '<span class="mo saqr">' + ic('falcon', 102) + '</span>';
    el.className = (S.menuOpen ? 'open ' : '') + (S.dim ? 'dim ' : '') + (left ? 'ml' : 'mr') + (S.btn.faded && !S.menuOpen ? ' faded' : '');
    el.innerHTML = '<div class="m-scrim" data-act="menu-close"></div><div class="m-anchor" style="left:' + cx + 'px;top:' + cy + 'px;--idle:' + S.btn.opacity / 100 + '">' +
      set.ring.map((it, i) => place(it, RING[it.k][0], RING[it.k][1], RING[it.k][2], i)).join('') +
      set.row.map((it, i) => place(it, ROW_START + i * ROW_PITCH, 0, BUBBLE, i)).join('') +
      '<button class="mc" data-act="menu" aria-label="' + t('Saqr menu') + '" aria-expanded="' + S.menuOpen + '">' + face + '</button></div>';
  };

  /* Long press: the send sheet for an app bubble, a name tip on a ring button. Nothing on the centre button. */
  let hold = null, held = false;
  document.addEventListener('pointerdown', (e) => {
    const el = e.target.closest('[data-hold]'); if (!el) return;
    held = false;
    hold = setTimeout(() => {
      held = true;
      const act = el.dataset.act || '';
      /* Holding Close app or All apps lists everything that is running. */
      if (act === 'mi:close' || act === 'mi:tray') return MC.acts.running();
      if (act.startsWith('mi:app:') || act.startsWith('hm:app:')) { S.sendApp = act.slice(7); S.sheet = true; S.menuOpen = false; return MC.refresh(); }
      el.classList.add('tip'); setTimeout(() => el.classList.remove('tip'), 1600);
    }, 500);
  });
  document.addEventListener('pointerup', () => clearTimeout(hold));
  document.addEventListener('click', (e) => { if (held && e.target.closest('[data-hold]')) { e.stopPropagation(); held = false; } }, true);

  MC.acts.menu = () => {
    S.btn.faded = false; /* a touch makes the faint button solid, then the tap is handled as usual */
    S.menuOpen = !S.menuOpen;
    const m = $('#menu');
    if (m) m.classList.toggle('open', S.menuOpen); /* keep DOM so the spring transition plays */
    m.querySelectorAll('.mi').forEach((b) => { b.tabIndex = S.menuOpen ? 0 : -1; });
  };
  MC.acts['menu-close'] = () => { if (S.menuOpen) MC.acts.menu(); };

  MC.acts.mi = (k) => {
    if (k.startsWith('app:')) { MC.acts['menu-close'](); return MC.openApp(k.slice(4)); }
    if (k === 'send') { S.sendApp = null; S.sheet = true; MC.acts['menu-close'](); return MC.sheetBuild(); }
    /* Mirroring is a deliberate choice: its own button, its own sheet with a switch per screen. */
    if (k === 'mirror') { S.mirrorSheet = true; S.sheet = true; MC.acts['menu-close'](); return MC.sheetBuild(); }
    /* Hiding always asks first; a held finger on the centre never hides the button. */
    if (k === 'hide') { MC.acts['menu-close'](); return MC.acts.hideask(); }
    if (k === 'tray') { MC.acts['menu-close'](); return MC.go('grid'); }
    if (k === 'saqr') { MC.acts['menu-close'](); S.openApp = null; return MC.go('home'); }
    if (k === 'bright') { MC.acts['menu-close'](); return MC.toast(t('Brightness needs the on-car test first')); }
    /* Over other apps Home goes to the car's home; in this mockup both land on Saqr's Home page. */
    if (k === 'home') { MC.acts['menu-close'](); S.openApp = null; return MC.go('home'); }
    if (k === 'close') {
      MC.acts['menu-close']();
      const a = S.openApp; S.openApp = null;
      MC.toast(a ? t('Closed') + ' ' + MC.appName(a) : t('No app is open'));
      return a ? MC.go('home', true) : undefined;
    }
    if (k === 'back') {
      MC.acts['menu-close']();
      const prev = S.hist.pop();
      if (S.route === 'app') S.openApp = null;
      if (prev) return MC.go(prev, true);
      if (S.route !== 'home') return MC.go('home', true);
      return MC.toast(t('Already on Home'));
    }
  };

  MC.openApp = (id) => {
    S.openApp = id; S.screens.main = id;
    if (S.route !== 'app') S.hist.push(S.route);
    S.route = 'app'; S.grid = false;
    MC.refresh();
    MC.toast(t('Opening') + ' ' + MC.appName(id) + ' - ' + t('Main'));
  };

  MC.pages.app = () => {
    const id = S.openApp, a = MC.app(id || 'maps');
    return '<div class="appwin">' + MC.appIcon(a.id, 220) + '<h1>' + MC.h(MC.appName(a.id)) + '</h1><p class="muted">' + t('Running on Main. This is a stand-in for the real app window.') + '</p>' +
      '<div class="row"><button class="btn" data-act="mi:back">' + '<span class="flip">' + ic('back') + '</span>' + t('Back') + '</button><button class="btn" data-act="mi:home">' + ic('home') + t('Home') + '</button></div></div>';
  };

  /* Send the app in front on Main to a screen. */
  MC.sheetBuild = () => {
    const el = $('#sheet'); if (!el) return;
    if (!S.sheet) { el.className = ''; el.innerHTML = ''; return; }
    el.className = 'open';
    const head = (title, sub) => '<div class="sh-back" data-act="sheet-close"></div><div class="sh-panel glass"><div class="row sh-head"><div><h2>' + title + '</h2>' + (sub ? '<div class="muted">' + sub + '</div>' : '') +
      '</div><span class="sp"></span><button class="btn" data-act="sheet-close">' + ic('close') + t('Close') + '</button></div>';
    if (S.runningSheet) { el.innerHTML = MC.runningHtml(); return; }
    if (S.mirrorSheet) {
      el.innerHTML = head(t('Mirror Main to'), t('A copy only: the same picture on both screens. To keep using Main for something else, move the app instead.')) +
        MC.SCREENS.filter((s) => s.id !== 'main').map((s) => '<div class="row sh-line"><b>' + t(s.n) + '</b><span class="sp"></span>' + MC.sw(S.mirror[s.id], t('Copy Main to') + ' ' + t(s.n), 'mirror:' + s.id) + '</div>').join('') + '</div>';
      return;
    }
    if (S.pickFor) {
      const row = MC.launcherRow(6), sc = MC.SCREENS.find((s) => s.id === S.pickFor);
      const running = Object.keys(S.screens).filter((k) => k !== S.pickFor && S.screens[k]).map((k) => S.screens[k]);
      const ids = running.concat(row.pins, row.recents).filter((id, i, all) => all.indexOf(id) === i && S.screens[S.pickFor] !== id);
      el.innerHTML = head(t('Send an app to') + ' ' + t(sc.n)) + '<div class="hom-row" style="flex-wrap:wrap">' +
        ids.map((id) => '<button class="hom-app" data-act="cabsend:' + id + '" aria-label="' + MC.h(MC.appName(id)) + '">' + MC.appIcon(id, 120) + '<span>' + MC.h(MC.appName(id)) + '</span></button>').join('') + '</div></div>';
      return;
    }
    const id = S.sendApp || S.openApp || S.pins[0];
    el.innerHTML = '<div class="sh-back" data-act="sheet-close"></div><div class="sh-panel glass"><div class="row sh-head">' + MC.appIcon(id, 88) +
      '<div><h2>' + t(S.sendApp ? 'Move to' : 'Send to screen') + '</h2><div class="muted">' + MC.h(MC.appName(id)) + '</div></div><span class="sp"></span>' +
      '<button class="btn" data-act="sheet-close">' + ic('close') + t('Cancel') + '</button></div><div class="sh-tiles">' +
      MC.SCREENS.map((s) => '<button class="sh-tile' + (S.screens[s.id] === id ? ' here' : '') + '" data-act="sendto:' + s.id + '">' + ic(s.ico, 56) +
        '<b>' + t(s.n) + '</b><small>' + s.d + '</small></button>').join('') +
      '</div><button class="btn ghost" data-act="go:mover">' + ic('mirror') + t('Open screen mover') + '</button></div>';
  };
  MC.acts['sheet-close'] = () => { S.sheet = false; S.sendApp = null; S.pickFor = null; S.mirrorSheet = false; S.runningSheet = false; MC.sheetBuild(); };
  MC.acts.hm = (k) => MC.acts.mi(k);
  MC.acts.sendto = (sid) => {
    const id = S.sendApp || S.openApp || S.pins[0];
    S.sheet = false; S.sendApp = null;
    MC.moveApp(id, sid);
    MC.sheetBuild();
  };
})();
