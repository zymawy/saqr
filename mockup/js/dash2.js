/* Dashboard tabs: fuel log, cost and idle, health, service reminders, off-road. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h, T = MC.dashTabs;

  T.fuel = () => {
    const f = S.dash.pendingFill;
    const pend = f ? '<div class="card pend"><div class="row"><span class="am-i">' + ic('fuel', 56) + '</span><div class="grow"><h2>' + t('Fill-up detected') + '</h2><div class="sub">' + t('Today 06:50') + ' - ' + t('level') + ' 22% ' + t('to') + ' 96% - ' + MC.u.liters(53.3) + '</div></div>' +
      '<div class="seg">' + [91, 95].map((g) => '<button class="' + (String(S.grade) === String(g) ? 'on' : '') + '" data-act="grade:' + g + '">' + g + ' - ' + MC.n(S.price[g], 2) + '</button>').join('') + '</div>' +
      '<button class="btn pri" data-act="fillok">' + ic('check') + t('Save fill-up') + ' - ' + MC.u.sar(53.3 * S.price[S.grade]) + '</button></div></div>' : '';
    const head = '<div class="frow fh"><span>' + t('Date') + '</span><span>' + t('Station') + '</span><span>' + t('Grade') + '</span><span>' + t('Liters') + '</span><span>' + t('SAR/L') + '</span><span>' + t('Total') + '</span><span>' + t('Odometer') + '</span></div>';
    const rows = S.fills.map((x) => '<div class="frow"><span>' + t(x.d) + '</span><span>' + t(x.st) + '</span><span><i class="pill ' + (x.g === 95 ? 'acc' : '') + '">' + x.g + '</i></span><span>' + MC.n(x.l, 1) + '</span><span>' + MC.n(x.p, 2) + '</span><b>' + MC.n(x.l * x.p, 2) + '</b><span>' + MC.u.dist(x.odo) + '</span></div>').join('');
    return '<div class="fcol">' + pend + '<div class="d-fuel"><div class="card col grow"><h2>' + t('Fill-ups') + '</h2><div class="sub">' + t('Detected from the fuel level jump') + '</div><div class="flist scroll">' + head + rows + '</div></div>' +
      '<div class="card col fside"><h2>' + t('Fuel price') + '</h2><div class="sub">' + t('Default prices, change them in Settings') + '</div>' +
      '<div class="prw"><span class="pill">91</span><b>' + MC.u.sar(S.price[91]) + '/' + t('L') + '</b></div><div class="prw"><span class="pill acc">95</span><b>' + MC.u.sar(S.price[95]) + '/' + t('L') + '</b></div>' +
      '<hr><div class="ln"><span>' + t('Average use') + '</span><b>14.2 ' + t('L/100 km') + '</b></div><div class="ln"><span>' + t('Tank') + '</span><b>72 ' + t('L') + '</b></div><div class="ln"><span>' + t('Full tank range') + '</span><b>' + MC.u.dist(507) + '</b></div>' +
      '<button class="btn" data-act="go:settings">' + ic('sliders') + t('Edit prices') + '</button></div></div></div>';
  };
  MC.acts.grade = (g) => { S.grade = g; MC.refresh(); };
  MC.acts.fillok = () => {
    S.fills.unshift({ d: '27 Nov', st: 'Station A', g: +S.grade, l: 53.3, p: S.price[S.grade], odo: 38334, from: 22, to: 96 });
    S.dash.pendingFill = false; MC.refresh(); MC.toast(t('Fill-up saved'));
  };

  T.cost = () => {
    const months = [t('Jun'), t('Jul'), t('Aug'), t('Sep'), t('Oct'), t('Nov')];
    const nov = S.fills.filter((x) => / Nov$/.test(x.d)), novL = nov.reduce((s, x) => s + x.l, 0), novSar = nov.reduce((s, x) => s + x.l * x.p, 0);
    const cost = [612, 584, 655, 701, 566, Math.round(novSar)];
    const wk = [88, 102, 94, 88];
    return '<div class="d-cost"><div class="card"><h2>' + t('Monthly fuel cost') + '</h2><div class="sub">' + t('SAR per month, November so far') + '</div>' +
      MC.chart.bars(cost, months, { hi: 5, h: 360, w: 1200, fmt: (v) => v }) + '</div>' +
      '<div class="card col"><h2>' + t('Cost summary') + '</h2><div class="ln"><span>' + t('This month') + '</span><b>' + MC.u.sar(novSar, 0) + '</b></div><div class="ln"><span>' + t('Cost per 100 km') + '</span><b>' + MC.u.sar(14.2 * S.price[S.grade]) + '</b></div>' +
      '<div class="ln"><span>' + t('Cost per km') + '</span><b>' + MC.u.sar(0.142 * S.price[S.grade]) + '</b></div><div class="ln"><span>' + t('Distance this month') + '</span><b>' + MC.u.dist(MC.ODO - 36741) + '</b></div><div class="ln"><span>' + t('Fuel this month') + '</span><b>' + MC.u.liters(novL) + '</b></div></div>' +
      '<div class="card idle-w"><div class="col"><h2>' + t('Idle time') + '</h2><div class="sub">' + t('Parked with the engine on, A/C running') + '</div><div class="row" style="gap:50px"><div class="big2"><b>6 ' + t('h') + ' 12 ' + t('min') + '</b><span>' + t('This month') + '</span></div><div class="big2"><b>' + MC.u.liters(MC.idleL(372)) + '</b><span>' + MC.u.sar(MC.idleL(372) * S.price[S.grade]) + '</span></div></div></div>' +
      MC.chart.bars(wk, [t('Week') + ' 1', t('Week') + ' 2', t('Week') + ' 3', t('Week') + ' 4'], { h: 250, w: 1300, fmt: (v) => v + ' ' + t('min') }) + '</div></div>';
  };

  const tire = (pos, kpa) => {
    const low = kpa < 230;
    return '<div class="tire ' + pos + (low ? ' low' : '') + '"><small>' + t({ fl: 'Front left', fr: 'Front right', rl: 'Rear left', rr: 'Rear right' }[pos]) + '</small><b>' + MC.u.press(kpa) + '</b>' +
      (low ? '<span class="pill warn">' + ic('warn', 24) + t('Low') + '</span>' : '<span class="pill good">' + ic('check', 24) + 'OK</span>') + '</div>';
  };
  T.health = () => {
    const m = (i, v, l, st, cls) => '<div class="card hm"><span class="hi">' + ic(i, 52) + '</span><b>' + v + '</b><span>' + l + '</span><span class="pill ' + cls + '">' + st + '</span></div>';
    const hist = [['warn', 'Rear right tire pressure low', '2 days ago'], ['info', 'Washer fluid reminder cleared', '9 days ago'], ['info', 'Service reminder: oil in 1,600 km', '12 days ago']];
    return '<div class="d-health"><div class="card tires"><h2>' + t('Tire pressure') + '</h2><div class="sub">' + t('Recommended') + ' ' + MC.u.press(250) + '</div><div class="tcar">' +
      '<svg viewBox="0 0 300 560" aria-hidden="true"><rect x="60" y="20" width="180" height="520" rx="80" fill="var(--surface2)" stroke="var(--line)" stroke-width="4"/><path d="M85 130 Q150 100 215 130" fill="none" stroke="var(--line)" stroke-width="4"/></svg>' +
      tire('fl', 250) + tire('fr', 252) + tire('rl', 246) + tire('rr', 226) + '</div></div>' +
      '<div class="hgrid">' + m('thermo', MC.u.temp(91), t('Coolant'), t('Normal'), 'good') + m('battery', '12.7 V', t('12V battery'), t('Healthy'), 'good') + m('sun', MC.u.temp(38), t('Outside'), t('Very hot'), 'warn') + m('fuel', MC.u.dist(MC.FUEL.range), t('Fuel range'), MC.FUEL.pct + '%', '') + '</div>' +
      '<div class="card col"><h2>' + t('Warning history') + '</h2>' + hist.map((x) => '<div class="wh">' + ic(x[0] === 'warn' ? 'warn' : 'info', 36) + '<span class="grow">' + t(x[1]) + '</span><span class="muted">' + t(x[2]) + '</span></div>').join('') + '</div></div>';
  };

  T.service = () => {
    const rows = S.reminders.map((r) => {
      let left, pct, txt;
      if (r.unit === 'km') { left = r.last + r.every - MC.ODO; pct = ((r.every - left) / r.every) * 100; txt = MC.u.dist(left) + ' ' + t('left'); }
      else { left = r.left; pct = ((365 - left) / 365) * 100; txt = left + ' ' + t('days left') + ' - ' + r.due; }
      const cls = pct >= 80 ? 'warn' : 'good';
      return '<div class="srow"><span class="hi">' + ic('wrench', 40) + '</span><div class="grow"><b>' + h(MC.L({ en: r.n, ar: r.ar })) + '</b><div class="sbarr"><i class="' + cls + '" style="width:' + Math.min(100, pct).toFixed(0) + '%"></i></div></div>' +
        '<span class="pill ' + cls + '">' + (cls === 'warn' ? t('Due soon') : t('On track')) + '</span><b class="sl">' + txt + '</b></div>';
    }).join('');
    return '<div class="card col svc"><div class="row"><div><h2>' + t('Service reminders') + '</h2><div class="sub">' + t('Odometer') + ' ' + MC.u.dist(MC.ODO) + ' - ' + t('your own intervals') + '</div></div><span class="sp"></span><button class="btn pri" data-act="addrem">' + ic('plus') + t('Add reminder') + '</button></div><div class="scroll srows" data-scroll="svc">' + rows + '</div></div>';
  };
  MC.acts.addrem = () => MC.dialog({
    title: t('New service reminder'),
    body: '<input class="field" id="rn" placeholder="' + t('Name, for example Cabin filter') + '"><div class="row"><span class="muted">' + t('Every') + '</span><input class="field w" id="rk" type="number" value="10000" min="500" step="500"><span class="muted">' + t('km') + '</span></div>',
    actions: [{ label: t('Cancel') }, { label: t('Save'), kind: 'pri', icon: 'check', fn: () => {
      const n = (document.getElementById('rn').value || '').trim() || t('Cabin filter');
      S.reminders.push({ n, ar: n, every: +document.getElementById('rk').value || 10000, last: MC.ODO, unit: 'km' });
      MC.refresh(); MC.toast(t('Reminder added'));
    } }]
  });

  const PRE = [[8, -5], [22, 14], [-12, -18]];
  T.off = () => {
    const [p, r] = PRE[S.dash.tilt % 3];
    const bad = Math.abs(r) > 15 || Math.abs(p) > 20;
    const dial = (v, l) => '<div class="dial"><b>' + (v > 0 ? '+' : '') + v + '\u00b0</b><span>' + l + '</span></div>';
    return '<div class="d-off"><div class="card off-v"><div class="row"><h2>' + t('Tilt') + '</h2><span class="sp"></span><span class="pill ' + (bad ? 'warn' : 'good') + '">' + (bad ? t('Steep, drive slowly') : t('Within safe range')) + '</span></div>' +
      '<div class="vis"><div><svg viewBox="0 0 400 300" aria-hidden="true"><line x1="0" x2="400" y1="250" y2="250" stroke="var(--line)" stroke-width="4"/><g class="tilt" style="transform:rotate(' + r + 'deg);transform-origin:200px 250px">' +
      '<rect x="100" y="110" width="200" height="110" rx="26" fill="var(--surface2)" stroke="var(--muted)" stroke-width="4"/><rect x="125" y="80" width="150" height="50" rx="14" fill="var(--surface2)" stroke="var(--muted)" stroke-width="4"/><rect x="92" y="212" width="40" height="40" rx="10" fill="var(--muted)"/><rect x="268" y="212" width="40" height="40" rx="10" fill="var(--muted)"/></g></svg>' + dial(r, t('Roll')) + '</div>' +
      '<div><svg viewBox="0 0 400 300" aria-hidden="true"><line x1="0" x2="400" y1="250" y2="250" stroke="var(--line)" stroke-width="4"/><g class="tilt" style="transform:rotate(' + -p + 'deg);transform-origin:200px 250px">' +
      '<rect x="40" y="130" width="320" height="90" rx="30" fill="var(--surface2)" stroke="var(--muted)" stroke-width="4"/><path d="M110 130 L130 80 H280 L310 130Z" fill="var(--surface2)" stroke="var(--muted)" stroke-width="4"/><circle cx="105" cy="226" r="28" fill="var(--muted)"/><circle cx="295" cy="226" r="28" fill="var(--muted)"/></g></svg>' + dial(p, t('Pitch')) + '</div></div>' +
      '<button class="btn" data-act="tilt">' + ic('refresh') + t('Simulate another slope') + '</button></div>' +
      '<div class="offc"><div class="card hm"><span class="hi">' + ic('mountain', 52) + '</span><b>' + MC.n(612 + S.dash.tilt * 18) + ' ' + t('m') + '</b><span>' + t('Altitude') + '</span></div>' +
      '<div class="card hm"><span class="hi">' + ic('gauge', 52) + '</span><b>4H</b><span>' + t('4WD mode') + '</span><div class="seg"><button>2H</button><button class="on">4H</button><button>4L</button></div></div>' +
      '<div class="card hm"><span class="hi">' + ic('lock', 52) + '</span><b>' + t('Off') + '</b><span>' + t('Rear differential lock') + '</span></div>' +
      '<div class="card hm"><span class="hi">' + ic('route', 52) + '</span><b>47\u00b0 ' + t('NE') + '</b><span>' + t('Heading') + '</span></div></div></div>';
  };
  MC.acts.tilt = () => { S.dash.tilt++; MC.refresh(); };
})();
