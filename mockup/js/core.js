/* Core: state, helpers, scaling, event delegation, dialog, toast. No framework, no build. */
(function () {
  'use strict';
  const MC = (window.MC = { acts: {}, ins: {}, pages: {}, devs: {}, missing: new Set(), AR: {} });
  const S = (MC.state = {
    lang: 'en', theme: 'dark', route: 'home', dev: 'main', fit: true,
    grid: false, menuOpen: false, sheet: false, openApp: null, hist: [], dlg: null
  });
  const $ = (MC.$ = (s, r) => (r || document).querySelector(s));
  MC.DEV = {
    main: { w: 2560, h: 1440 }, rear: { w: 1920, h: 480 }, roof: { w: 2880, h: 1620 },
    stripL: { w: 4032, h: 284 }, stripR: { w: 4032, h: 284 }
  };
  MC.ROUTES = ['home', 'grid', 'mover', 'sound', 'apps', 'dash', 'settings'];

  /* Translation: English text is the key, Arabic comes from MC.AR. */
  MC.t = (s) => {
    if (S.lang !== 'ar') return s;
    const v = MC.AR[s];
    if (v === undefined) { MC.missing.add(s); return s; }
    return v;
  };
  MC.L = (o) => (typeof o === 'string' ? o : o[S.lang] || o.en);
  MC.h = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  MC.n = (v, d = 0) => Number(v).toLocaleString('en-US', { minimumFractionDigits: d, maximumFractionDigits: d });

  /* Unit formatting driven by the Settings units block. */
  MC.u = {
    dist: (km, d = 0) => (S.units.dist === 'km' ? MC.n(km, d) + ' ' + MC.t('km') : MC.n(km * 0.621371, d) + ' ' + MC.t('mi')),
    distN: (km) => (S.units.dist === 'km' ? km : km * 0.621371),
    temp: (c) => (S.units.temp === 'C' ? MC.n(c) + '\u00b0C' : MC.n(c * 1.8 + 32) + '\u00b0F'),
    press: (kpa) => {
      if (S.units.press === 'bar') return MC.n(kpa / 100, 2) + ' ' + MC.t('bar');
      if (S.units.press === 'psi') return MC.n(kpa * 0.145038) + ' ' + MC.t('psi');
      return MC.n(kpa) + ' ' + MC.t('kPa');
    },
    speed: (k) => (S.units.dist === 'km' ? MC.n(k) + ' ' + MC.t('km/h') : MC.n(k * 0.621371) + ' ' + MC.t('mph')),
    sar: (v, d = 2) => MC.n(v, d) + ' ' + MC.t('SAR'),
    dur: (min) => {
      const h = Math.floor(min / 60), m = Math.round(min % 60);
      return h ? h + ' ' + MC.t('h') + ' ' + m + ' ' + MC.t('min') : m + ' ' + MC.t('min');
    },
    liters: (l, d = 1) => MC.n(l, d) + ' ' + MC.t('L')
  };

  /* Switch with visible state text. */
  MC.sw = (on, label, act) => '<button class="sw' + (on ? ' on' : '') + '" role="switch" aria-checked="' + !!on + '" aria-label="' + MC.h(label) + '" data-act="' + act + '"><i></i><span>' +
    MC.L(on ? { en: 'On', ar: 'تشغيل' } : { en: 'Off', ar: 'إيقاف' }) + '</span></button>';

  /* Scale the canvas to the browser window (or show it at 100%). */
  MC.scale = 1;
  MC.fit = () => {
    const d = MC.DEV[S.dev], vp = $('#viewport');
    const fit = S.fit || document.body.classList.contains('bare');
    const s = fit ? Math.min(vp.clientWidth / d.w, vp.clientHeight / d.h) : 1;
    MC.scale = s;
    $('#sizer').style.width = d.w * s + 'px';
    $('#sizer').style.height = d.h * s + 'px';
    $('#screen').style.transform = 'scale(' + s + ')';
    document.documentElement.style.setProperty('--tb', ($('#toolbar').offsetHeight || 0) + 'px');
  };

  /* Event delegation: data-act="name:arg" on clicks, data-in="name" on inputs. */
  document.addEventListener('click', (e) => {
    const el = e.target.closest('[data-act]');
    if (!el) return;
    const raw = el.dataset.act, i = raw.indexOf(':');
    const name = i < 0 ? raw : raw.slice(0, i), arg = i < 0 ? '' : raw.slice(i + 1);
    if (MC.acts[name]) MC.acts[name](arg, el, e);
  });
  const onIn = (e) => {
    const el = e.target.closest('[data-in]');
    if (!el || !MC.ins[el.dataset.in]) return;
    if (el.type === 'file') { if (e.type === 'change') MC.ins[el.dataset.in](el.files[0], el); return; }
    MC.ins[el.dataset.in](el.value, el, e.type);
  };
  document.addEventListener('input', onIn);
  document.addEventListener('change', onIn);

  /* Dialog and toast, drawn inside the canvas so they scale with it. */
  MC.dialog = (o) => { S.dlg = o; MC.ovl(); };
  MC.closeDlg = () => { S.dlg = null; MC.ovl(); };
  MC.ovl = () => {
    const el = $('#ovl'); if (!el) return;
    const d = S.dlg;
    if (!d) { el.innerHTML = ''; return; }
    const body = typeof d.body === 'function' ? d.body() : d.body;
    el.innerHTML = '<div class="dlg-back"><div class="dlg" role="dialog" aria-modal="true" style="' + (d.style || '') + '"><h2>' + MC.h(d.title) + '</h2><div class="body">' + body + '</div><div class="acts">' +
      d.actions.map((a, i) => '<button class="btn ' + (a.kind || '') + '" data-act="dlg:' + i + '">' + (a.icon ? MC.ic(a.icon) : '') + MC.h(a.label) + '</button>').join('') + '</div></div></div>';
  };
  MC.acts.dlg = (i) => {
    const a = S.dlg.actions[+i];
    const r = a.fn ? a.fn() : undefined;
    if (r !== false) MC.closeDlg();
  };
  let tt;
  MC.toast = (msg) => {
    const el = $('#toast'); if (!el) return;
    el.innerHTML = '<div>' + MC.h(msg) + '</div>';
    clearTimeout(tt); tt = setTimeout(() => { el.innerHTML = ''; }, 2600);
  };

  /* Shared acts */
  MC.acts.theme = () => { S.theme = S.theme === 'dark' ? 'light' : 'dark'; MC.render(); };
  MC.acts.lang = () => {
    S.lang = S.lang === 'en' ? 'ar' : 'en';
    MC.render();
  };
  MC.acts.fit = () => { S.fit = !S.fit; MC.fit(); MC.syncTb(); };
  MC.acts.dev = (d) => { S.dev = d; S.menuOpen = false; MC.render(); };
  MC.acts.go = (r) => {
    MC.go(r);
  };
  MC.go = (r, noHist) => {
    if (S.dev !== 'main') S.dev = 'main';
    if (!noHist && S.route !== r && r !== 'grid') S.hist.push(S.route);
    S.menuOpen = false; S.sheet = false;
    if (r === 'grid') { if (S.route === 'app') S.route = 'home'; S.grid = true; }
    else { S.grid = false; S.route = r; }
    MC.render();
  };
  window.addEventListener('resize', () => MC.fit());
})();
