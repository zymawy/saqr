/* Stock car chrome (not ours): status bar, bottom bar, wallpaper art. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic;

  MC.stockHtml = () => {
    const nav = [['home', 'home', 'Home'], ['navi', 'map', 'Navigation'], ['media', 'music', 'Media'], ['phone', 'phone', 'Phone'], ['car', 'car', 'Vehicle'], ['apps', 'grid', 'Apps']];
    return '<div class="sbar">' +
      '<span class="clock">5:58 ' + t('PM') + '</span><span class="muted">' + t('Fri 27 Nov') + '</span><span class="sp"></span>' +
      '<span class="stat">' + ic('thermo') + MC.u.temp(38) + '</span>' +
      '<span class="stat">' + ic('wifi') + 'Wi-Fi</span><span class="stat">' + ic('signal') + '5G</span>' +
      '<span class="stat">' + ic('speaker') + '14</span></div>' +
      '<div class="bbar">' +
      '<div class="hv"><span>' + ic('snow', 44) + '</span><div><small>' + t('Driver A/C') + '</small><b>Lo</b></div></div>' +
      '<div class="nav">' + nav.map((n) => '<button ' + (n[0] === 'home' ? 'data-act="go:home" class="on"' : '') + '>' + ic(n[1]) + t(n[2]) + '</button>').join('') + '</div>' +
      '<div class="fm"><button aria-label="' + t('Previous') + '"><span class="flip">' + ic('prev') + '</span></button>' +
      '<div class="fmf"><b>FM 106.0</b><small>' + t('Radio') + '</small></div>' +
      '<button aria-label="' + t('Next') + '"><span class="flip">' + ic('next') + '</span></button></div>' +
      '<div class="hv"><span>' + ic('snow', 44) + '</span><div><small>' + t('Passenger A/C') + '</small><b>Lo</b></div></div></div>';
  };

  /* Side view of a boxy SUV on dunes. Stands in for the user's photo. */
  const PAL = {
    dusk: { s1: '#1d2b4d', s2: '#7a4f6d', s3: '#e08a47', sun: '#ffd08a', d1: '#8a5a3a', d2: '#5d3c2b', d3: '#2e2019', body: '#242a33', roof: '#2b323d' },
    night: { s1: '#070b16', s2: '#101a33', s3: '#1d2f55', sun: '#dfe8ff', d1: '#1f2b45', d2: '#16203a', d3: '#0c1226', body: '#2a303b', roof: '#323a47' }
  };
  MC.wallSvg = (v) => {
    const p = PAL[v] || PAL.dusk;
    const stars = v === 'night' ? [...Array(40)].map((_, i) => '<circle cx="' + ((i * 197) % 2560) + '" cy="' + ((i * 83) % 560) + '" r="3" fill="#fff" opacity=".7"/>').join('') : '';
    return '<svg viewBox="0 0 2560 1440" preserveAspectRatio="xMidYMid slice" aria-hidden="true">' +
      '<defs><linearGradient id="sk" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="' + p.s1 + '"/><stop offset=".55" stop-color="' + p.s2 + '"/><stop offset="1" stop-color="' + p.s3 + '"/></linearGradient>' +
      '<linearGradient id="gl" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#6f93b8"/><stop offset="1" stop-color="#1e2e46"/></linearGradient></defs>' +
      '<rect width="2560" height="1440" fill="url(#sk)"/>' + stars +
      '<circle cx="1280" cy="400" r="110" fill="' + p.sun + '" opacity=".9"/>' +
      '<path d="M0 930 C300 800 620 860 980 900 S1700 820 2100 880 2400 900 2560 860 V1440 H0Z" fill="' + p.d1 + '"/>' +
      '<path d="M0 1020 C400 930 800 1010 1300 990 S2100 940 2560 1000 V1440 H0Z" fill="' + p.d2 + '"/>' +
      '<path d="M0 1170 C500 1100 1100 1180 1600 1150 S2300 1120 2560 1160 V1440 H0Z" fill="' + p.d3 + '"/>' +
      '<ellipse cx="1500" cy="1086" rx="760" ry="34" fill="#000" opacity=".5"/>' +
      '<g transform="translate(0,6)">' +
      '<rect x="1000" y="540" width="900" height="30" rx="10" fill="#14171c"/>' +
      '<path d="M1030 760 L1075 580 Q1080 566 1096 566 H1824 Q1840 566 1850 580 L1925 760Z" fill="' + p.roof + '"/>' +
      '<path d="M1105 604 H1460 V744 H1062Z" fill="url(#gl)"/><path d="M1490 604 H1810 L1872 744 H1490Z" fill="url(#gl)"/>' +
      '<rect x="860" y="740" width="1300" height="260" rx="52" fill="' + p.body + '"/>' +
      '<rect x="860" y="900" width="1300" height="90" rx="30" fill="#161a20"/>' +
      '<rect x="2084" y="790" width="64" height="44" rx="14" fill="#fff3c8"/><rect x="2060" y="860" width="100" height="22" rx="10" fill="#101317"/>' +
      '<rect x="868" y="786" width="34" height="62" rx="10" fill="#e5484d"/>' +
      '<rect x="1470" y="760" width="8" height="150" fill="#14171c"/><rect x="1000" y="790" width="130" height="14" rx="7" fill="#3c4552"/>' +
      '<circle cx="1090" cy="1000" r="124" fill="#0a0b0d"/><circle cx="1090" cy="1000" r="72" fill="#59616d"/><circle cx="1090" cy="1000" r="26" fill="#14171c"/>' +
      '<circle cx="1930" cy="1000" r="124" fill="#0a0b0d"/><circle cx="1930" cy="1000" r="72" fill="#59616d"/><circle cx="1930" cy="1000" r="26" fill="#14171c"/>' +
      '</g></svg>';
  };
})();
