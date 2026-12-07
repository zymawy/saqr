/* Floating button: hide/show, the ways to bring it back, auto-hide. Settings card + hide sheet. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic;
  const WAYS = [
    { k: 'corner', i: 'turn', n: 'Corner double-tap', h: 'Double-tap the chosen screen corner' },
    { k: 'edge', i: 'chev', n: 'Edge swipe', h: 'Swipe in from the left edge' },
    { k: 'wheel', i: 'gauge', n: 'Steering wheel key', h: 'Press the mapped steering wheel key', why: 'Turn on the accessibility service first.' },
    { k: 'notif', i: 'bell', n: 'Notification', h: 'Tap Show in the Saqr notification', fixed: 'Always on, so there is always a way back' }
  ];
  const CORNERS = [['tl', 'Top left'], ['tr', 'Top right'], ['bl', 'Bottom left'], ['br', 'Bottom right']];
  const cname = () => t(CORNERS.find((c) => c[0] === S.btn.corner)[1]);
  const line = (i, n, h, sw, warn) => '<div class="tg"><span class="am-i soft" style="width:64px;height:64px">' + ic(i, 38) + '</span><div class="grow"><b>' + t(n) + '</b>' +
    '<div class="' + (warn ? 'wl2' : 'muted') + '" style="font-size:24px">' + t(h) + '</div></div>' + sw + '</div>';
  const seg = (act, opts, cur) => '<div class="seg">' + opts.map((o) => '<button class="' + (String(cur) === String(o[0]) ? 'on' : '') + '" data-act="' + act + ':' + o[0] + '">' + o[1] + '</button>').join('') + '</div>';

  MC.btnCard = () => {
    const b = S.btn;
    const ways = WAYS.map((w) => line(w.i, w.n, w.fixed || w.why || w.h, MC.sw(b.show[w.k], t(w.n), w.fixed || w.why ? 'noop' : 'bway:' + w.k).replace('class="sw', 'class="sw' + (w.fixed || w.why ? ' off' : '')), !!w.why) +
      (w.k === 'corner' && b.show.corner ? seg('bcorner', CORNERS.map((c) => [c[0], t(c[1])]), b.corner) : '')).join('');
    return '<div class="card st-card"><h2>' + t('Floating button') + '</h2><div class="sub">' + t('Hiding it always asks first. These bring it back.') + '</div>' +
      '<div class="tg"><span class="am-i soft" style="width:64px;height:64px">' + ic('image', 38) + '</span><div class="grow"><b>' + t('Button image') + '</b></div>' + seg('bface', [['saqr', t('Saqr mark')], ['photo', t('My photo')]], b.face) + '</div>' +
      (b.hidden ? '<button class="btn pri" data-act="bshow">' + ic('check') + t('Show the Saqr button') + '</button>' : '<button class="btn" data-act="hideask">' + ic('hide') + t('Hide button') + '</button>') +
      '<h3 class="st-h">' + t('Show with') + '</h3>' + ways + '<h3 class="st-h">' + t('Hide on its own') + '</h3>' +
      '<div class="tg"><span class="am-i soft" style="width:64px;height:64px">' + ic('clock', 38) + '</span><div class="grow"><b>' + t('Fade after') + '</b></div>' + seg('bfades', [2, 3, 5, 10].map((x) => [x, x + ' ' + t('s')]), b.fade) + '</div>' +
      '<div class="tg"><span class="am-i soft" style="width:64px;height:64px">' + ic('sun', 38) + '</span><div class="grow"><b>' + t('Idle opacity') + '</b><div class="muted" style="font-size:24px">' + t('How solid the button is while idle. 100% never fades.') + '</div></div>' +
      '<input type="range" min="20" max="100" step="5" value="' + b.opacity + '" data-in="bopacity" aria-label="' + t('Idle opacity') + '" style="width:420px"><b style="width:110px;text-align:end">' + b.opacity + '%</b></div>' +
      line('tv', 'Full-screen video', 'Hides while a video fills the screen', MC.sw(b.video, t('Full-screen video'), 'bvideo')) +
      line('gauge', 'Above a speed', 'Hides while driving faster than the speed below', MC.sw(b.speed != null, t('Above a speed'), 'bspeed')) +
      (b.speed != null ? '<div class="stepper"><button data-act="bspd:-" aria-label="-10"><span style="font-size:44px;line-height:1">-</span></button><b>' + MC.u.speed(b.speed) + '</b><button data-act="bspd:+" aria-label="+10"><span style="font-size:44px;line-height:1">+</span></button></div>' : '') + '</div>';
  };
  MC.acts.noop = () => {};
  MC.acts.bface = (f) => { S.btn.face = f; MC.refresh(); };
  MC.acts.bway = (k) => { S.btn.show[k] = !S.btn.show[k]; MC.refresh(); };
  MC.acts.bcorner = (c) => { S.btn.corner = c; MC.refresh(); };
  MC.ins.bopacity = (v) => { S.btn.opacity = +v; MC.refresh(); };
  MC.acts.bfades = (s) => { S.btn.fade = +s; MC.refresh(); };
  MC.acts.bvideo = () => { S.btn.video = !S.btn.video; MC.refresh(); };
  MC.acts.bspeed = () => { S.btn.speed = S.btn.speed == null ? 100 : null; MC.refresh(); };
  MC.acts.bspd = (d) => { S.btn.speed = Math.max(20, Math.min(200, S.btn.speed + (d === '+' ? 10 : -10))); MC.refresh(); };
  MC.acts.bshow = () => { S.btn.hidden = false; S.btn.faded = false; MC.refresh(); MC.toast(t('Saqr button is back')); };

  /* Confirm sheet: says how to bring the button back before it goes. */
  MC.acts.hideask = () => MC.dialog({
    title: t('Hide the Saqr button?'), style: 'width:1000px',
    body: '<div class="muted">' + t('Bring it back with:') + '</div>' + WAYS.filter((w) => S.btn.show[w.k]).map((w) =>
      '<div class="row"><span class="am-i soft" style="width:64px;height:64px">' + ic(w.i, 38) + '</span><div><b>' + t(w.n) + '</b><div class="muted" style="font-size:26px">' + t(w.h) + (w.k === 'corner' ? ': ' + cname() : '') + '</div></div></div>').join(''),
    actions: [{ label: t('Cancel') }, { label: t('Hide'), kind: 'pri', icon: 'hide', fn: () => { S.menuOpen = false; S.btn.hidden = true; MC.refresh(); } }]
  });

  /* Invisible corner target shown only while the button is hidden. */
  MC.hotspotHtml = () => (S.btn.show.corner ? '<div class="hot hot-' + S.btn.corner + '" data-dbl="bshow" aria-label="' + t('Double-tap to show the Saqr button') + '"></div>' : '');
  document.addEventListener('dblclick', (e) => { if (e.target.closest('[data-dbl]')) MC.acts.bshow(); });

  /* Idle fade: after the chosen seconds without a touch the collapsed button goes faint and a little smaller.
     Any touch makes it solid again at once. */
  let idle;
  MC.btnIdle = () => {
    clearTimeout(idle);
    if (S.btn.faded) { S.btn.faded = false; MC.menuBuild(); }
    if (S.btn.hidden) return;
    idle = setTimeout(() => { if (!S.menuOpen) { S.btn.faded = true; MC.menuBuild(); } }, S.btn.fade * 1000);
  };
  document.addEventListener('pointerdown', () => MC.btnIdle());
})();
