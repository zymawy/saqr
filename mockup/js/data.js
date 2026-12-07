/* Fake data. Realistic for a Jetour G700 in Saudi Arabia: SAR, km, 91/95 fuel, 38 C outside. */
(function () {
  const MC = window.MC, S = MC.state;
  MC.APPS = [
    { id: 'maps', n: 'Organic Maps', ar: 'أورجانيك مابس', ico: 'map', c: '#2f9e6a', ver: '2025.10.14', mb: 96, upd: null, src: 'F-Droid', inst: true },
    { id: 'newpipe', n: 'NewPipe', ar: 'نيو بايب', ico: 'play', c: '#d9483b', ver: '0.27.6', mb: 34, upd: '0.28.0', src: 'GitHub', inst: true },
    { id: 'anghami', n: 'Anghami', ar: 'أنغامي', ico: 'music', c: '#8a4fff', ver: '7.0.69', mb: 88, upd: null, src: 'USB', inst: true },
    { id: 'vlc', n: 'VLC', ar: 'في إل سي', ico: 'tv', c: '#f08a1c', ver: '3.6.5', mb: 42, upd: null, src: 'USB', inst: true },
    { id: 'quran', n: 'Quran Android', ar: 'القرآن الكريم', ico: 'book', c: '#1f8a70', ver: '3.2.1', mb: 57, upd: '3.3.0', src: 'F-Droid', inst: true },
    { id: 'kids', n: 'Kids TV', ar: 'تلفزيون الأطفال', ico: 'smile', c: '#f2b01e', ver: '2.4.0', mb: 71, upd: '2.5.1', src: 'Phone', inst: true },
    { id: 'files', n: 'Files', ar: 'الملفات', ico: 'folder', c: '#4c7bd9', ver: '1.7.4', mb: 12, upd: null, src: 'GitHub', inst: true },
    { id: 'browser', n: 'Browser', ar: 'المتصفح', ico: 'globe', c: '#3a8fd6', ver: '124.0', mb: 118, upd: null, src: 'URL', inst: true },
    { id: 'prayer', n: 'Prayer Times', ar: 'مواقيت الصلاة', ico: 'moon', c: '#5a4fcf', ver: '5.1.2', mb: 29, upd: null, src: 'Phone', inst: true },
    { id: 'weather', n: 'Weather', ar: 'الطقس', ico: 'cloud', c: '#2c9fd1', ver: '1.9.0', mb: 24, upd: null, src: 'USB', inst: false },
    { id: 'pods', n: 'Podcasts', ar: 'البودكاست', ico: 'headphones', c: '#b04fb8', ver: '2.0.3', mb: 31, upd: null, src: 'USB', inst: false },
    { id: 'cal', n: 'Calendar', ar: 'التقويم', ico: 'cal', c: '#e0574f', ver: '1.4.1', mb: 18, upd: null, src: 'USB', inst: false },
    { id: 'dvr', n: 'Dashcam', ar: 'كاميرا الطريق', ico: 'camera', c: '#5b6575', sys: true, inst: true },
    { id: 'cam360', n: 'Surround View', ar: 'الكاميرا المحيطية', ico: 'orbit', c: '#5b6575', sys: true, inst: true }
  ];
  MC.app = (id) => MC.APPS.find((a) => a.id === id);
  MC.appIcon = (id, size) => {
    const a = MC.app(id);
    return '<span class="aico" style="--c:' + a.c + ';--s:' + (size || 88) + 'px">' + MC.ic(a.ico) + '</span>';
  };
  MC.appName = (id) => (id ? MC.L({ en: MC.app(id).n, ar: MC.app(id).ar }) : MC.t('Idle'));

  MC.SCREENS = [
    { id: 'main', n: 'Main', d: '2560x1440', ico: 'tv' },
    { id: 'rear', n: 'Rear', d: '1920x480', ico: 'tv' },
    { id: 'roof', n: 'Roof', d: '2880x1620', ico: 'tv' },
    /* Display 2: only its left ~1300 px is usable, and it has no touch. Display 3 has no screen fitted. */
    { id: 'stripL', n: 'Driver strip', d: '1300x284', ico: 'tv', view: true }
  ];

  Object.assign(S, {
    nick: { en: 'Saqr', ar: 'صقر' }, appName: { en: 'Saqr', ar: 'صقر' },
    accent: '#e8a33d', wall: 'gradient', wallUrl: null,
    menuSide: 'left', dim: false, recents: ['vlc', 'maps', 'files'], pins: ['maps', 'newpipe', 'anghami', 'quran', 'kids'],
    units: { dist: 'km', temp: 'C', press: 'bar' },
    price: { 91: 2.18, 95: 2.33 }, grade: '91',
    screens: { main: null, rear: null, roof: null, stripL: 'maps' },
    mirror: { rear: false, roof: false, stripL: false },
    audio: { main: 'front', rear: 'rear', roof: 'front', stripL: 'front' },
    vol: { main: 14, rear: 10, roof: 12, stripL: 8 },
    mvApp: 'newpipe', activeScene: null,
    scenes: [
      { id: 'kids', n: { en: 'Kids', ar: 'الأطفال' }, ico: 'smile', screens: { roof: 'kids' }, audio: {}, builtin: true },
      { id: 'trip', n: { en: 'Trip', ar: 'رحلة' }, ico: 'route', screens: { stripL: 'maps', main: 'anghami' }, audio: { main: 'front' }, builtin: true }
    ],
    toggles: { brightness: false, clock: false, adas: false, ped: false },
    btn: { face: 'saqr', hidden: false, show: { corner: true, edge: true, wheel: false, notif: true }, corner: 'tl', fade: 3, opacity: 35, video: false, speed: null },
    busy: {}, qrWait: false,
    dash: { tab: 'today', trip: 't4', pendingFill: true, tilt: 0 },
    fills: [
      { d: '24 Nov', st: 'Station A', g: 91, l: 61.4, p: 2.18, odo: 37938, from: 14, to: 100 },
      { d: '17 Nov', st: 'Petromin - Downtown', g: 91, l: 58.9, p: 2.18, odo: 37506, from: 19, to: 100 },
      { d: '9 Nov', st: 'Aldrees - King Fahd Rd', g: 95, l: 49.7, p: 2.33, odo: 37091, from: 31, to: 100 },
      { d: '1 Nov', st: 'Aramco - Hittin', g: 91, l: 63.2, p: 2.18, odo: 36741, from: 12, to: 100 },
      { d: '23 Oct', st: 'Station B', g: 91, l: 60.1, p: 2.18, odo: 36296, from: 16, to: 100 }
    ],
    reminders: [
      { n: 'Engine oil and filter', ar: 'زيت المحرك والفلتر', every: 10000, last: 30000, unit: 'km' },
      { n: 'Tire rotation', ar: 'تبديل مواضع الإطارات', every: 10000, last: 33000, unit: 'km' },
      { n: 'Air filter', ar: 'فلتر الهواء', every: 20000, last: 24000, unit: 'km' },
      { n: 'Brake fluid', ar: 'زيت الفرامل', due: '14 Mar 2027', left: 107, unit: 'd' },
      { n: 'Periodic inspection (Fahs)', ar: 'الفحص الدوري', due: '2 Feb 2027', left: 67, unit: 'd' }
    ]
  });
  MC.ODO = 38420;

  /* Trips. cons = L/100 km. Fuel and cost are derived so they follow the SAR/L setting. */
  MC.TRIPS = [
    { id: 't4', day: 'Today', time: '17:02', a: 'Home', b: 'Boulevard', ar: 'المنزل - البوليفارد', km: 31.5, min: 44, avg: 43, max: 112, cons: 12.8, idle: 3, ha: 1, hb: 1, el: 38 },
    { id: 't3', day: 'Today', time: '15:40', a: 'Mall', b: 'Home', ar: 'المول - المنزل', km: 18.4, min: 29, avg: 38, max: 96, cons: 14.6, idle: 5, ha: 0, hb: 2, el: 12 },
    { id: 't2', day: 'Today', time: '12:10', a: 'Office', b: 'Mall', ar: 'المكتب - المول', km: 11.8, min: 21, avg: 34, max: 92, cons: 14.9, idle: 3, ha: 0, hb: 1, el: 6 },
    { id: 't1', day: 'Today', time: '07:35', a: 'Home', b: 'Office', ar: 'المنزل - المكتب', km: 24.6, min: 38, avg: 39, max: 118, cons: 13.1, idle: 4, ha: 1, hb: 2, el: 14 },
    { id: 't0', day: 'Yesterday', time: '16:20', a: 'Home', b: 'Desert camp (off-road)', ar: 'المنزل - مخيم البر (برّي)', km: 78.2, min: 96, avg: 49, max: 124, cons: 18.4, idle: 7, ha: 4, hb: 3, el: 126 },
    { id: 's5', day: 'Yesterday', time: '07:40', a: 'Home', b: 'Office', ar: 'المنزل - المكتب', km: 25.1, min: 41, avg: 37, max: 110, cons: 13.4, idle: 6, ha: 0, hb: 1, el: 15 },
    { id: 's6', day: 'Wed 25 Nov', time: '18:05', a: 'Downtown', b: 'Home', ar: 'وسط المدينة - المنزل', km: 17.3, min: 33, avg: 31, max: 88, cons: 15.2, idle: 8, ha: 1, hb: 3, el: 9 },
    { id: 's7', day: 'Wed 25 Nov', time: '07:38', a: 'Home', b: 'Office', ar: 'المنزل - المكتب', km: 24.9, min: 36, avg: 41, max: 121, cons: 12.9, idle: 3, ha: 0, hb: 1, el: 13 }
  ];
  MC.tripFuel = (t) => Math.round(t.km * t.cons / 10) / 10; /* rounded to the 0.1 L shown, so cost = shown L x SAR/L */
  MC.idleL = (min) => Math.round(min * 0.28) / 10; /* 1.7 L/h idling with A/C */
  MC.FUEL = { pct: 80, range: 406 }; /* 96% after today's fill - 11.7 L of 72; 57.6 L at 14.2 L/100 km */
  MC.tripCost = (t) => MC.tripFuel(t) * S.price[S.grade];
  MC.tripName = (t) => (S.lang === 'ar' ? t.ar : t.a + ' - ' + t.b);
  MC.dayName = (d) => MC.t(d);
  MC.todayTrips = () => MC.TRIPS.filter((t) => t.day === 'Today');
})();
