/* Other screens at real size: Rear 1920x480, Roof 2880x1620, Strips 4032x284. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h;
  S.rear = { temp: 22, fan: 3, play: true }; S.roofPlay = true; S.stripPlay = true;
  const wrap = (html) => html + '<div id="toast"></div>';
  const mirrored = (id) => {
    const d = MC.DEV[id];
    return wrap('<div class="mir"><div class="mir-bg">' + MC.wallSvg(S.wall) + '</div><div class="mir-badge">' + ic('mirror', 44) + t('Mirroring Main') + ' - ' + d.w + 'x' + d.h + '</div></div>');
  };
  const outName = (id) => t({ front: 'Front speakers', rear: 'Rear speakers', all: 'All speakers', headphones: 'Headphones' }[S.audio[id]]);

  MC.acts.rtemp = (d) => { S.rear.temp += +d; MC.render(); };
  MC.acts.rfan = (d) => { S.rear.fan = Math.max(1, Math.min(5, S.rear.fan + +d)); MC.render(); };
  MC.acts.rplay = (k) => { S[k] = !S[k]; MC.render(); };

  MC.devs.rear = () => {
    if (S.mirror.rear) return mirrored('rear');
    const a = S.screens.rear, r = S.rear;
    const center = a ? '<div class="np">' + MC.appIcon(a, 180) + '<div class="grow"><small>' + t('Now playing on Rear') + '</small><b>' + h(MC.appName(a)) + '</b><span class="muted">' + (a === 'kids' ? t('Captain Sabah - episode 12') : t('Ready')) + '</span>' +
      '<div class="pbar"><i style="width:38%"></i></div><div class="row"><button class="rb" aria-label="' + t('Previous') + '"><span class="flip">' + ic('prev', 52) + '</span></button><button class="rb big" data-act="rplay:rear" aria-label="' + t(S.rear.play ? 'Pause' : 'Play') + '">' + ic(S.rear.play ? 'pause' : 'play', 64) + '</button><button class="rb" aria-label="' + t('Next') + '"><span class="flip">' + ic('next', 52) + '</span></button></div></div></div>'
      : '<div class="np idle">' + ic('tv', 120) + '<b>' + t('Rear screen is idle') + '</b><span class="muted">' + t('Send an app here from the Screen mover') + '</span></div>';
    return wrap('<div class="rear"><div class="rc card"><div class="row">' + ic('snow', 56) + '<b>' + t('Rear A/C') + '</b></div><div class="rt"><button class="rb" data-act="rtemp:-1" aria-label="-">' + '<span class="mn">-</span></button><b>' + MC.u.temp(r.temp) + '</b><button class="rb" data-act="rtemp:1" aria-label="+"><span class="mn">+</span></button></div>' +
      '<div class="row">' + ic('fan', 44) + '<span class="muted">' + t('Fan') + '</span><div class="seg"><button data-act="rfan:-1"><span class="mn s">-</span></button><button class="on">' + r.fan + '</button><button data-act="rfan:1"><span class="mn s">+</span></button></div></div></div>' +
      '<div class="card rm">' + center + '</div>' +
      '<div class="rc card"><div class="row">' + ic('speaker', 56) + '<div><b>' + t('Sound') + '</b><div class="muted">' + outName('rear') + '</div></div></div><div class="pbar"><i style="width:' + (S.vol.rear / 30) * 100 + '%"></i></div>' +
      '<div class="row"><button class="btn pri" data-act="scene:kids">' + ic('smile') + t('Kids scene') + '</button><button class="btn" data-act="scene:trip">' + ic('route') + t('Trip scene') + '</button></div></div></div>');
  };

  const cartoon = () =>
    '<svg class="toon" viewBox="0 0 2880 1620" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><defs><linearGradient id="ks" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#53b9ff"/><stop offset="1" stop-color="#bff0ff"/></linearGradient></defs>' +
    '<rect width="2880" height="1620" fill="url(#ks)"/><circle cx="2300" cy="300" r="170" fill="#ffd84a"/><circle cx="2250" cy="270" r="18" fill="#6b4b00"/><circle cx="2350" cy="270" r="18" fill="#6b4b00"/><path d="M2240 340q60 60 120 0" fill="none" stroke="#6b4b00" stroke-width="14" stroke-linecap="round"/>' +
    '<ellipse cx="700" cy="330" rx="230" ry="80" fill="#fff"/><ellipse cx="900" cy="290" rx="170" ry="70" fill="#fff"/><ellipse cx="1700" cy="450" rx="260" ry="80" fill="#fff"/>' +
    '<path d="M0 1150Q700 880 1400 1090T2880 1000V1620H0Z" fill="#6fd46b"/><path d="M0 1350Q900 1160 1800 1320T2880 1260V1620H0Z" fill="#45b85a"/>' +
    '<g class="hop"><ellipse cx="1440" cy="1190" rx="300" ry="40" fill="#000" opacity=".15"/><circle cx="1440" cy="960" r="250" fill="#ff8a3d"/><circle cx="1340" cy="920" r="52" fill="#fff"/><circle cx="1540" cy="920" r="52" fill="#fff"/><circle cx="1352" cy="926" r="24" fill="#222"/><circle cx="1552" cy="926" r="24" fill="#222"/>' +
    '<path d="M1330 1040q110 100 220 0" fill="none" stroke="#222" stroke-width="18" stroke-linecap="round"/><path d="M1260 770l-60-120 140 70zM1620 770l60-120-140 70z" fill="#ff8a3d"/></g></svg>';

  MC.devs.roof = () => {
    if (S.mirror.roof) return mirrored('roof');
    const a = S.screens.roof;
    if (!a) return wrap('<div class="roof idle"><div class="stars"></div>' + ic('tv', 180) + '<b>' + t('Roof screen is idle') + '</b><span>' + t('Send an app here from the Screen mover') + '</span></div>');
    const ctl = '<div class="rctl glass"><button class="rb" aria-label="' + t('Previous') + '"><span class="flip">' + ic('prev', 64) + '</span></button><button class="rb big" data-act="rplay:roofPlay" aria-label="' + t(S.roofPlay ? 'Pause' : 'Play') + '">' + ic(S.roofPlay ? 'pause' : 'play', 80) + '</button><button class="rb" aria-label="' + t('Next') + '"><span class="flip">' + ic('next', 64) + '</span></button>' +
      '<span class="tm">07:42</span><div class="pbar grow"><i style="width:35%"></i></div><span class="tm">22:10</span><span class="pill">' + ic('speaker', 28) + outName('roof') + '</span></div>';
    const body = a === 'kids' ? cartoon() : '<div class="appfill">' + MC.appIcon(a, 320) + '<b>' + h(MC.appName(a)) + '</b></div>';
    return wrap('<div class="roof">' + body + '<div class="rtitle glass">' + MC.appIcon(a, 72) + '<div><b>' + h(MC.appName(a)) + '</b><div class="muted">' + (a === 'kids' ? t('Captain Sabah - episode 12') : t('Playing on Roof')) + '</div></div></div>' + ctl + '</div>');
  };

  const strip = (id, inner) => (S.mirror[id] ? mirrored(id) : wrap('<div class="strip">' + inner + '</div>'));
  MC.devs.stripL = () => {
    const a = S.screens.stripL;
    if (a !== 'maps') return strip('stripL', a ? '<div class="sc fill">' + MC.appIcon(a, 190) + '<b>' + h(MC.appName(a)) + '</b></div>' : '<div class="sc fill idle">' + ic('tv', 100) + '<b>' + t('Strip L is idle') + '</b></div>');
    return strip('stripL', '<div class="sc turn"><span class="tarr">' + ic('turn', 160) + '</span><div><b class="dist">400 ' + t('m') + '</b><div class="st2">' + t('Turn right onto King Fahd Rd') + '</div><small>' + t('then Exit 12 toward Boulevard') + '</small></div></div>' +
      '<div class="sc prog2"><div class="rline"><i style="width:46%"></i><span class="cdot"></span></div><div class="row"><b>18:24</b><span class="muted">' + t('arrival') + '</span><span class="sp"></span><b>' + MC.u.dist(14.2, 1) + '</b><span class="muted">' + MC.u.dur(26) + '</span></div></div>' +
      '<div class="sc spd"><b>' + MC.n(S.units.dist === 'km' ? 92 : 57) + '</b><span>' + (S.units.dist === 'km' ? t('km/h') : t('mph')) + '</span><span class="lim">' + MC.n(S.units.dist === 'km' ? 120 : 75) + '</span></div>');
  };
  MC.devs.stripR = () => {
    const a = S.screens.stripR;
    if (a !== 'prayer') return strip('stripR', a ? '<div class="sc fill">' + MC.appIcon(a, 190) + '<b>' + h(MC.appName(a)) + '</b></div>' : '<div class="sc fill idle">' + ic('tv', 100) + '<b>' + t('Strip R is idle') + '</b></div>');
    return strip('stripR', '<div class="sc med">' + MC.appIcon('anghami', 170) + '<div class="grow"><b>' + t('Tamally Maak') + '</b><span class="muted">' + t('Amr Diab') + ' - Anghami</span></div><button class="rb" aria-label="' + t('Previous') + '"><span class="flip">' + ic('prev', 52) + '</span></button><button class="rb big" data-act="rplay:stripPlay" aria-label="' + t('Pause') + '">' + ic(S.stripPlay ? 'pause' : 'play', 60) + '</button><button class="rb" aria-label="' + t('Next') + '"><span class="flip">' + ic('next', 52) + '</span></button></div>' +
      '<div class="sc pray"><span class="tarr">' + ic('moon', 110) + '</span><div><small>' + t('Next prayer') + '</small><b class="dist">' + t('Isha') + ' 6:47 ' + t('PM') + '</b><span class="muted">' + t('in 49 min') + '</span></div></div>' +
      '<div class="sc clk"><b>5:58 ' + t('PM') + '</b><span class="muted">' + t('Fri 27 Nov') + '</span><span class="row"><span>' + ic('thermo', 40) + '</span><b class="tp">' + MC.u.temp(38) + '</b></span></div>');
  };
})();
