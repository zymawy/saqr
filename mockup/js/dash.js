/* My car dashboard: shared bits, Today, Trips, trip detail. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h;
  const TABS = [['today', 'clock', 'Today'], ['trips', 'route', 'Trips'], ['fuel', 'fuel', 'Fuel log'], ['cost', 'coin', 'Cost and idle'], ['health', 'tire', 'Health'], ['service', 'wrench', 'Service'], ['off', 'mountain', 'Off-road']];
  MC.dashSub = () => '<div class="subtabs">' + TABS.map((x) => '<button class="' + (S.dash.tab === x[0] ? 'on' : '') + '" data-act="dtab:' + x[0] + '">' + ic(x[1], 32) + t(x[2]) + '</button>').join('') + '</div>';
  MC.acts.dtab = (k) => { S.dash.tab = k; MC.refresh(); };
  MC.pages.dash = () => MC.tabs('dash') + MC.dashSub() + '<div class="dbody">' + (MC.dashTabs[S.dash.tab] || MC.dashTabs.today)() + '</div>';
  MC.dashTabs = {};
  MC.big = (i, v, l, cls) => '<div class="big ' + (cls || '') + '"><span class="bi2">' + ic(i, 48) + '</span><b>' + v + '</b><span>' + l + '</span></div>';

  const sum = (a, f) => a.reduce((s, x) => s + f(x), 0);

  MC.dashTabs.today = () => {
    const tt = MC.todayTrips();
    const km = sum(tt, (x) => x.km), min = sum(tt, (x) => x.min), fuel = sum(tt, MC.tripFuel), cost = sum(tt, MC.tripCost);
    const idle = sum(tt, (x) => x.idle), ha = sum(tt, (x) => x.ha), hb = sum(tt, (x) => x.hb);
    const days = [t('Sat'), t('Sun'), t('Mon'), t('Tue'), t('Wed'), t('Thu'), t('Fri')];
    const last = tt.slice(0, 3).map((x) => '<div class="lt" data-act="opentrip:' + x.id + '"><b>' + x.time + '</b><span class="grow">' + h(MC.tripName(x)) + '</span><span class="muted">' + MC.u.dist(x.km, 1) + '</span>' + ic('chev', 30) + '</div>').join('');
    return '<div class="d-top"><div class="card today"><div class="row"><h2>' + t('Today') + '</h2><span class="pill">' + tt.length + ' ' + t('trips') + '</span><span class="sp"></span><span class="muted">' + t('Fri 27 Nov') + '</span></div>' +
      '<div class="bigs">' + MC.big('route', MC.u.dist(km, 1), t('Distance')) + MC.big('clock', MC.u.dur(min), t('Driving time')) + MC.big('coin', MC.u.sar(cost), t('Fuel cost')) + MC.big('fuel', MC.u.liters(fuel), t('Fuel used')) + '</div>' +
      '<div class="muted">' + t('Average') + ' ' + MC.n(sum(tt, MC.tripFuel) / km * 100, 1) + ' ' + t('L/100 km') + ' - ' + t('SAR/L') + ' ' + S.grade + ': ' + MC.n(S.price[S.grade], 2) + '</div></div>' +
      '<div class="card"><h2>' + t('This week') + '</h2><div class="sub">' + t('Distance per day') + ' (' + t('km') + ')</div>' + MC.chart.bars([62, 48, 71, 55, 42, 103, km], days, { hi: 6, h: 330, fmt: (v) => Math.round(MC.u.distN(v)) }) + '</div></div>' +
      '<div class="d-bot"><div class="card"><h2>' + t('Idle time') + '</h2><div class="sub">' + t('Parked with the engine on') + '</div><div class="big2"><b>' + MC.u.dur(idle) + '</b></div><div class="muted">' + t('About') + ' ' + MC.u.liters(MC.idleL(idle)) + ' - ' + MC.u.sar(MC.idleL(idle) * S.price[S.grade]) + '</div></div>' +
      '<div class="card"><h2>' + t('Driving style') + '</h2><div class="sub">' + t('Harsh events today') + '</div><div class="row" style="gap:40px;margin-top:10px"><div class="big2"><b>' + ha + '</b><span>' + t('Hard accelerations') + '</span></div><div class="big2"><b>' + hb + '</b><span>' + t('Hard brakes') + '</span></div></div></div>' +
      '<div class="card"><div class="row"><h2>' + t('Latest trips') + '</h2><span class="sp"></span><button class="btn sm" data-act="dtab:trips">' + t('All trips') + '</button></div>' + last + '</div></div>';
  };
  MC.acts.opentrip = (id) => { S.dash.trip = id; S.dash.tab = 'trips'; MC.refresh(); };

  MC.dashTabs.trips = () => {
    let day = '', list = '';
    MC.TRIPS.forEach((x) => {
      if (x.day !== day) { day = x.day; list += '<div class="dayh">' + t(day) + '</div>'; }
      list += '<button class="trip' + (S.dash.trip === x.id ? ' on' : '') + '" data-act="opentrip:' + x.id + '"><b class="tm">' + x.time + '</b><span class="grow tn"><span>' + h(MC.tripName(x)) + '</span><small>' + MC.u.dur(x.min) + ' - ' + t('avg') + ' ' + MC.u.speed(x.avg) + '</small></span>' +
        '<span class="tk"><b>' + MC.u.dist(x.km, 1) + '</b><small>' + MC.u.sar(MC.tripCost(x)) + '</small></span></button>';
    });
    const x = MC.TRIPS.find((q) => q.id === S.dash.trip) || MC.TRIPS[0];
    return '<div class="card tl col"><h2>' + t('Trips') + '</h2><div class="sub">' + t('Recorded automatically from ignition on to off') + '</div><div class="scroll tlist" data-scroll="trips">' + list + '</div>' +
      '<button class="btn" data-act="export">' + ic('download') + t('Export CSV') + '</button></div>' + MC.tripDetail(x);
  };
  MC.acts.export = () => MC.toast(t('trips.csv saved to the USB stick'));

  const route = (x) => {
    const r = MC.rng(x.id + 'r'); let px = 90, py = 160, d = 'M' + px + ' ' + py;
    const pts = [[px, py]];
    for (let i = 0; i < 9; i++) { px += 70 + r() * 50; py += (r() - 0.5) * 100; py = Math.max(40, Math.min(170, py)); pts.push([px, py]); }
    d = 'M' + pts.map((p) => p[0].toFixed(0) + ' ' + p[1].toFixed(0)).join(' L');
    let g = '';
    for (let i = 0; i < 10; i++) g += '<line x1="' + i * 110 + '" x2="' + i * 110 + '" y1="0" y2="220" stroke="var(--line)" stroke-width="2"/>';
    for (let i = 0; i < 3; i++) g += '<line x1="0" x2="1000" y1="' + i * 100 + '" y2="' + i * 100 + '" stroke="var(--line)" stroke-width="2"/>';
    const a = pts[0], b = pts[pts.length - 1];
    return '<svg viewBox="0 0 1000 220" width="100%" role="img" aria-label="' + t('Route map placeholder') + '"><rect width="1000" height="220" fill="var(--surface2)"/>' + g +
      '<path d="' + d + '" fill="none" stroke="var(--accent)" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/>' +
      '<circle cx="' + a[0] + '" cy="' + a[1] + '" r="16" fill="var(--good)"/><circle cx="' + b[0] + '" cy="' + b[1] + '" r="16" fill="var(--bad)"/>' +
      '<text x="500" y="206" text-anchor="middle" class="ct">' + t('Route map placeholder - offline tiles load here') + '</text></svg>';
  };
  const speeds = (x) => {
    const r = MC.rng(x.id + 's'), n = 60; let v = [], p = 0;
    for (let i = 0; i < n; i++) { p = p * 0.7 + (r() - 0.35) * 0.9; v.push(Math.max(0, x.avg * 1.1 + p * x.max * 0.5)); }
    v[0] = 0; v[n - 1] = 0; v[1] = x.avg * 0.4;
    const pk = Math.max(...v); v = v.map((q) => Math.min(x.max, (q / pk) * x.max));
    return v.map((q) => Math.round(MC.u.distN(q)));
  };
  MC.tripDetail = (x) => {
    const st = (i, v, l) => '<div class="st"><span>' + ic(i, 34) + '</span><b>' + v + '</b><small>' + l + '</small></div>';
    return '<div class="card td col scroll" data-scroll="td"><div class="row"><div class="grow"><h2>' + h(MC.tripName(x)) + '</h2><div class="sub">' + t(x.day) + ' ' + x.time + '</div></div><span class="pill acc">' + MC.u.dist(x.km, 1) + '</span><span class="pill">' + MC.u.dur(x.min) + '</span></div>' +
      '<div class="rmap">' + route(x) + '</div><div class="sub">' + t('Speed') + ' (' + (S.units.dist === 'km' ? t('km/h') : t('mph')) + ')</div>' + MC.chart.area(speeds(x), { h: 205, xl: t('minutes') + ' 0-' + x.min, max: Math.ceil(MC.u.distN(x.max) / 40) * 40 }) +
      '<div class="sts">' + st('gauge', MC.u.speed(x.avg), t('Average')) + st('gauge', MC.u.speed(x.max), t('Top speed')) + st('clock', MC.u.dur(x.idle), t('Idle')) + st('fuel', MC.u.liters(MC.tripFuel(x)), t('Fuel')) +
      st('coin', MC.u.sar(MC.tripCost(x)), t('Cost')) + st('mountain', '+' + x.el + ' ' + t('m'), t('Climb')) + st('up', x.ha + ' / ' + x.hb, t('Hard accel / brake')) + st('fuel', MC.n(x.cons, 1), t('L/100 km')) + '</div></div>';
  };
})();
