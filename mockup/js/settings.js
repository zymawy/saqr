/* Settings: identity, theme, menu, units, fuel price, system toggles with confirm dialogs. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h;
  const COLORS = ['#e8a33d', '#2bb3a3', '#4c8dff', '#5cc15f', '#e5484d', '#9b7bff'];
  const TOGGLES = [
    { k: 'brightness', i: 'sun', n: 'Brightness control', warn: 'Overrides the car auto brightness. A screen that is too dark at night is a safety risk.', undo: 'Switch this off here, then set brightness to Auto in the stock display settings.', danger: false },
    { k: 'clock', i: 'clock', n: 'Clock sync', warn: 'Sets the car clock from network time. A wrong source puts the clock hours off.', undo: 'Switch this off here, then set the time in the stock Settings, Date and time.', danger: false },
    { k: 'adas', i: 'bell', n: 'ADAS voice mute', warn: 'Silences lane and collision voice warnings. Warning icons stay on the cluster. Not recommended.', undo: 'Switch this off. Voice warnings return at once.', danger: true },
    { k: 'ped', i: 'speaker', n: 'Pedestrian alert sound', warn: 'Mutes the outside sound that warns people near the car at low speed. Not recommended, it protects people outside.', undo: 'Switch this off. The sound returns at once.', danger: true }
  ];
  const seg = (path, opts, cur) => '<div class="seg">' + opts.map((o) => '<button class="' + (String(cur) === String(o[0]) ? 'on' : '') + '" data-act="set:' + path + '=' + o[0] + '">' + (o[2] ? ic(o[2], 30) : '') + t(o[1]) + '</button>').join('') + '</div>';
  const step = (g) => '<div class="st-row"><b>' + g + '</b><div class="stepper"><button data-act="price:' + g + ':-" aria-label="-0.01">' + '<span style="font-size:44px;line-height:1">-</span></button><b>' + MC.n(S.price[g], 2) + ' ' + t('SAR/L') + '</b><button data-act="price:' + g + ':+" aria-label="+0.01"><span style="font-size:44px;line-height:1">+</span></button></div></div>';

  MC.pages.settings = () => {
    const apps = MC.APPS.filter((a) => a.inst && !a.sys);
    const col1 = '<div class="st-col"><div class="card st-card"><h2>' + t('My car') + '</h2>' +
      '<div class="st-row"><b>' + t('Car nickname') + '</b><input class="field w" data-in="nick" value="' + h(MC.L(S.nick)) + '" aria-label="' + t('Car nickname') + '"></div>' +
      '<div class="st-row"><b>' + t('App name') + '</b><input class="field w" data-in="appname" value="' + h(MC.L(S.appName)) + '" aria-label="' + t('App name') + '"></div>' +
      '<div class="st-row"><b>' + t('Home background') + '</b>' + seg('wall', [['gradient', 'Gradient'], ['photo', 'My photo']], S.wall === 'photo' && S.wallUrl ? 'photo' : 'gradient') +
      '<label class="btn">' + ic('image') + t('Choose photo') + '<input type="file" accept="image/*" hidden data-in="wall"></label></div></div>' +
      '<div class="card st-card"><h2>' + t('Look') + '</h2><div class="st-row"><b>' + t('Theme colour') + '</b><div class="swatches">' + COLORS.map((c) => '<button class="swatch' + (S.accent === c ? ' on' : '') + '" style="background:' + c + '" data-act="set:accent=' + c + '" aria-label="' + c + '">' + (S.accent === c ? ic('check', 36) : '') + '</button>').join('') + '</div></div>' +
      '<div class="st-row"><b>' + t('Mode') + '</b>' + seg('theme', [['dark', 'Dark', 'moon'], ['light', 'Light', 'sun']], S.theme) + '</div>' +
      '<div class="st-row"><b>' + t('Language') + '</b><div class="seg"><button class="' + (S.lang === 'en' ? 'on' : '') + '" data-act="lang1:en">English</button><button class="' + (S.lang === 'ar' ? 'on' : '') + '" data-act="lang1:ar">العربية</button></div></div></div>' +
      '<div class="card st-card"><h2>' + t('Floating menu') + '</h2><div class="st-row"><b>' + t('Menu side') + '</b>' + seg('menuSide', [['left', 'Left'], ['right', 'Right']], S.menuSide) + '</div>' +
      '<div class="st-row"><b>' + t('Dim behind menu') + '</b>' + seg('dim', [[false, 'Off'], [true, 'On']], S.dim) + '</div>' +
      '<div class="st-row"><b>' + t('Pinned apps') + '</b><span class="pill">' + S.pins.length + ' / 6</span><span class="muted">' + t('Choose 4 to 6') + '</span></div><div class="pins">' +
      apps.map((a) => '<button class="pinchip' + (S.pins.includes(a.id) ? ' on' : '') + '" data-act="pin:' + a.id + '" aria-pressed="' + S.pins.includes(a.id) + '">' + MC.appIcon(a.id, 56) + h(MC.appName(a.id)) + '</button>').join('') + '</div></div></div>';
    const tg = TOGGLES.map((x) => '<div class="tg"><span class="am-i" style="width:84px;height:84px">' + ic(x.i, 44) + '</span><div class="grow"><b>' + t(x.n) + '</b><div class="wl2">' + ic('warn') + '<span>' + t(x.warn) + '</span></div></div>' +
      MC.sw(S.toggles[x.k], t(x.n), 'tog:' + x.k) + '</div>').join('');
    const col2 = '<div class="st-col"><div class="card st-card"><h2>' + t('Units') + '</h2>' +
      '<div class="st-row"><b>' + t('Distance') + '</b>' + seg('units.dist', [['km', 'km'], ['mi', 'mi']], S.units.dist) + '</div>' +
      '<div class="st-row"><b>' + t('Temperature') + '</b>' + seg('units.temp', [['C', '\u00b0C'], ['F', '\u00b0F']], S.units.temp) + '</div>' +
      '<div class="st-row"><b>' + t('Tire pressure') + '</b>' + seg('units.press', [['bar', 'bar'], ['psi', 'psi'], ['kPa', 'kPa']], S.units.press) + '</div></div>' +
      '<div class="card st-card"><h2>' + t('Fuel price') + '</h2>' + step(91) + step(95) + '<div class="st-row"><b>' + t('Default grade') + '</b>' + seg('grade', [['91', '91'], ['95', '95']], S.grade) + '</div></div>' +
      MC.btnCard() + '<div class="card st-card"><h2>' + t('Gestures') + '</h2><div class="sub">' + t('Swipe with two fingers on the main screen to move the app in front.') + '</div>' +
      '<div class="st-row"><b>' + t('Status') + '</b><span class="muted">' + t('Gesture not supported by this car.') + '</span></div>' +
      [['Swipe up', 'Driver strip'], ['Swipe down', 'Roof'], ['Swipe left', 'Rear'], ['Swipe right', 'Back to Main']].map((g) => '<div class="st-row"><b>' + t(g[0]) + '</b><span>' + t(g[1]) + '</span></div>').join('') + '</div>' +
      '<div class="card st-card"><h2>' + t('System toggles') + '</h2><div class="sub">' + t('All off by default. Each one asks you to confirm.') + '</div>' + tg + '</div></div>';
    return MC.tabs('settings') + '<div class="st-cols">' + col1 + col2 + '</div>';
  };

  const setPath = (p, v) => { const k = p.split('.'); let o = S; while (k.length > 1) o = o[k.shift()]; o[k[0]] = v; };
  MC.acts.set = (arg) => {
    const i = arg.indexOf('='), p = arg.slice(0, i); let v = arg.slice(i + 1);
    if (p === 'dim') v = v === 'true';
    setPath(p, v);
    if (p === 'grade') v = String(v);
    MC.refresh();
  };
  MC.acts.lang1 = (l) => { if (S.lang !== l) MC.acts.lang(); };
  MC.acts.price = (arg) => {
    const [g, d] = arg.split(':');
    S.price[g] = Math.round((S.price[g] + (d === '+' ? 0.01 : -0.01)) * 100) / 100;
    MC.refresh();
  };
  MC.acts.pin = (id) => {
    const i = S.pins.indexOf(id);
    if (i >= 0) { if (S.pins.length <= 4) return MC.toast(t('Keep at least 4 pinned apps')); S.pins.splice(i, 1); }
    else { if (S.pins.length >= 6) return MC.toast(t('At most 6 pinned apps')); S.pins.push(id); }
    MC.refresh();
  };
  MC.ins.nick = (v) => { S.nick[S.lang] = v; };
  MC.ins.appname = (v) => { S.appName[S.lang] = v; };
  MC.ins.wall = (f) => { if (!f) return; S.wallUrl = URL.createObjectURL(f); S.wall = 'photo'; MC.refresh(); };

  MC.acts.tog = (k) => {
    const x = TOGGLES.find((q) => q.k === k);
    if (S.toggles[k]) { S.toggles[k] = false; MC.refresh(); return MC.toast(t(x.n) + ': ' + t('off')); }
    MC.dialog({
      title: t('Turn on') + ' ' + t(x.n) + '?',
      body: '<div class="warnline">' + ic('warn') + '<span>' + t(x.warn) + '</span></div><div class="undo">' + ic('info') + '<span><b>' + t('How to undo') + ':</b> ' + t(x.undo) + '</span></div>',
      actions: [{ label: t('Cancel'), icon: 'close' }, { label: t('Turn on'), kind: x.danger ? 'dng' : 'pri', icon: 'check', fn: () => { S.toggles[k] = true; MC.refresh(); MC.toast(t(x.n) + ': ' + t('on')); } }]
    });
  };
})();
