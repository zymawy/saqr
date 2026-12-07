/* App manager: sideloaded apps, install from USB / URL / phone QR, updates, uninstall. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h;
  const pending = () => MC.APPS.filter((a) => !a.inst && !a.sys);
  const installed = () => MC.APPS.filter((a) => a.inst && !a.sys);

  MC.pages.apps = () => {
    const ups = installed().filter((a) => a.upd);
    const rows = installed().map((a) => {
      const busy = S.busy[a.id];
      return '<div class="am-row">' + MC.appIcon(a.id, 84) + '<div class="grow"><b>' + h(MC.appName(a.id)) + '</b>' +
        '<small class="muted">' + t('Version') + ' ' + a.ver + ' - ' + a.mb + ' MB - ' + t('From') + ' ' + t(a.src) + '</small>' +
        (busy ? '<div class="prog"><i></i></div>' : '') + '</div>' +
        (a.upd ? '<span class="pill acc">' + ic('refresh', 26) + t('Update') + ' ' + a.upd + '</span><button class="btn sm pri" data-act="upd:' + a.id + '">' + ic('download', 30) + t('Update') + '</button>' : '<span class="pill good">' + ic('check', 26) + t('Up to date') + '</span>') +
        '<button class="btn sm pri" data-act="mi:app:' + a.id + '" aria-label="' + t('Open') + ' ' + h(MC.appName(a.id)) + '">' + ic('play', 30) + t('Open') + '</button>' +
        '<button class="btn sm" data-act="amove:' + a.id + '">' + ic('send', 30) + t('Move to...') + '</button>' +
        (S.amore === a.id ? '<button class="btn sm" data-act="uninst:' + a.id + '" aria-label="' + t('Uninstall') + ' ' + h(MC.appName(a.id)) + '">' + ic('trash', 30) + t('Uninstall') + '</button>' : '') +
        '<button class="btn sm" data-act="amore:' + a.id + '" aria-label="' + t('More for') + ' ' + h(MC.appName(a.id)) + '">...</button></div>';
    }).join('');
    const card = (k, i, ti, su) => '<button class="am-card" data-act="' + k + '"><span class="am-i">' + ic(i, 64) + '</span><span><b>' + t(ti) + '</b><small>' + t(su) + '</small></span></button>';
    return MC.tabs('apps') + '<div class="am-top">' + card('inst-usb', 'usb', 'Install from USB', 'APK files on a USB stick') +
      card('inst-url', 'link', 'Install from URL', 'Paste a direct download link') + card('inst-qr', 'qr', 'Send from phone', 'Scan a QR code, upload over Wi-Fi') + '</div>' +
      '<div class="card am-list col"><div class="row"><div><h2>' + t('Installed apps') + ' (' + installed().length + ')</h2><div class="sub">' + t('Only apps you sideloaded. System apps are never listed or touched.') + '</div></div><span class="sp"></span>' +
      (ups.length ? '<span class="pill acc">' + ups.length + ' ' + t('updates available') + '</span><button class="btn pri" data-act="upd-all">' + ic('refresh') + t('Update all') + '</button>' : '<span class="pill good">' + t('Everything is up to date') + '</span>') +
      '</div><div class="scroll am-rows" data-scroll="am">' + rows + '</div></div>';
  };

  const done = (id, kind) => {
    const a = MC.app(id); delete S.busy[id];
    if (kind === 'upd') { a.ver = a.upd; a.upd = null; MC.toast(MC.appName(id) + ' ' + t('updated')); }
    else { a.inst = true; a.src = kind; MC.toast(MC.appName(id) + ' ' + t('installed')); }
    MC.refresh();
  };
  const run = (id, kind) => { if (S.busy[id]) return; S.busy[id] = kind; MC.refresh(); setTimeout(() => done(id, kind), 1400); };
  MC.acts.upd = (id) => run(id, 'upd');
  MC.acts['upd-all'] = () => installed().filter((a) => a.upd).forEach((a) => run(a.id, 'upd'));

  /* Uninstall sits behind "more", so the destructive action is never the nearest button. */
  MC.acts.amore = (id) => { S.amore = S.amore === id ? null : id; MC.refresh(); };
  MC.acts.amove = (id) => { S.sendApp = id; S.sheet = true; MC.sheetBuild(); };
  MC.acts.uninst = (id) => MC.dialog({
    title: t('Uninstall') + ' ' + MC.appName(id) + '?',
    body: '<div class="warnline">' + ic('warn') + '<span>' + t('The app and its data are removed from the car.') + '</span></div><div class="undo">' + ic('info') + '<span>' + t('To undo: install it again from USB, URL or your phone. A backup on USB restores its settings.') + '</span></div>',
    actions: [{ label: t('Cancel') }, { label: t('Uninstall'), kind: 'dng', icon: 'trash', fn: () => {
      MC.app(id).inst = false; S.pins = S.pins.filter((p) => p !== id);
      Object.keys(S.screens).forEach((k) => { if (S.screens[k] === id) S.screens[k] = null; });
      if (S.mvApp === id) S.mvApp = S.pins[0];
      MC.refresh(); MC.toast(MC.appName(id) + ' ' + t('uninstalled'));
    } }]
  });

  /* Install dialogs */
  MC.acts['inst-usb'] = () => MC.dialog({
    title: t('Install from USB'), style: 'width:1300px',
    body: () => {
      const list = pending();
      return '<div class="row"><span class="pill good">' + ic('usb', 26) + 'SanDisk Ultra 64 GB</span><span class="muted">' + list.length + ' ' + t('new APK files found') + '</span></div>' +
        (list.length ? list.map((a) => '<div class="am-row">' + MC.appIcon(a.id, 72) + '<div class="grow"><b>' + h(MC.appName(a.id)) + '</b><small class="muted">' + a.id + '-' + a.ver + '.apk - ' + a.mb + ' MB</small></div>' +
          (S.busy[a.id] ? '<div class="prog w"><i></i></div>' : '<button class="btn sm pri" data-act="usbi:' + a.id + '">' + ic('download', 30) + t('Install') + '</button>') + '</div>').join('') : '<div class="muted">' + t('Nothing new on this stick.') + '</div>');
    },
    actions: [{ label: t('Close') }]
  });
  MC.acts.usbi = (id) => { S.busy[id] = 'USB'; MC.ovl(); setTimeout(() => { done(id, 'USB'); MC.ovl(); }, 1400); };

  const next = (kind) => {
    const a = pending()[0];
    if (!a) { MC.toast(t('Nothing new to install')); return; }
    run(a.id, kind);
  };
  MC.acts['inst-url'] = () => MC.dialog({
    title: t('Install from URL'),
    body: '<input class="field" dir="ltr" value="https://github.com/example/app/releases/latest/download/app.apk" aria-label="URL"><div class="undo">' + ic('info') + '<span>' + t('The file is checked and you confirm before anything installs.') + '</span></div>',
    actions: [{ label: t('Cancel') }, { label: t('Download and install'), kind: 'pri', icon: 'download', fn: () => next('URL') }]
  });

  const qr = () => {
    const r = MC.rng('mycar-qr'), N = 29, c = 12; let s = '';
    const corners = [[0, 0], [N - 7, 0], [0, N - 7]];
    const inFinder = (x, y) => corners.some((o) => x >= o[0] - 1 && x <= o[0] + 7 && y >= o[1] - 1 && y <= o[1] + 7);
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
      let on = false;
      if (inFinder(x, y)) {
        corners.forEach((o) => {
          const dx = x - o[0], dy = y - o[1];
          if (dx >= 0 && dx < 7 && dy >= 0 && dy < 7) on = dx === 0 || dx === 6 || dy === 0 || dy === 6 || (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4);
        });
      } else on = r() > 0.52;
      if (on) s += '<rect x="' + (x * c + 12) + '" y="' + (y * c + 12) + '" width="' + c + '" height="' + c + '"/>';
    }
    return '<svg viewBox="0 0 ' + (N * c + 24) + ' ' + (N * c + 24) + '" width="420" height="420" role="img" aria-label="QR"><rect width="100%" height="100%" rx="20" fill="#fff"/><g fill="#111">' + s + '</g></svg>';
  };
  MC.acts['inst-qr'] = () => MC.dialog({
    title: t('Send an app from your phone'), style: 'width:1300px',
    body: '<div class="row" style="align-items:flex-start;gap:44px">' + qr() + '<div class="qr-steps"><div><b>1</b>' + t('Scan the code with your phone camera.') + '</div><div><b>2</b>' + t('Pick an APK file on the phone.') + '</div><div><b>3</b>' + t('It uploads over Wi-Fi. You confirm on the car.') + '</div>' +
      '<div class="pill">' + ic('wifi', 26) + 'http://192.168.43.1:8484</div></div></div>',
    actions: [{ label: t('Cancel') }, { label: t('Simulate phone upload'), kind: 'pri', icon: 'phone', fn: () => next('Phone') }]
  });
})();
