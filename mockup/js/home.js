/* Home page: the time, favourite and recent apps, quick actions. The floating launcher is a separate layer. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic;
  const tile = (id, px) => '<button class="hom-app" data-act="hm:app:' + id + '" data-hold="tip" aria-label="' + MC.h(MC.appName(id)) + '">' + MC.appIcon(id, px) + '<span>' + MC.h(MC.appName(id)) + '</span></button>';
  /* One of the car's other screens: the app on it, a way to send another app there, and a way back to Main.
     An empty screen offers only "Send an app here". Mirroring is not here: it lives in the launcher and Move screens. */
  const cab = (sc) => {
    const id = S.screens[sc.id];
    return '<div class="cab" aria-label="' + t(sc.n) + '"><div class="cab-top">' + (id ? MC.appIcon(id, 72) : '<span class="cab-idle">' + ic('tv', 36) + '</span>') +
      '<span><small>' + t(sc.n) + '</small><b>' + (id ? MC.h(MC.appName(id)) : t('Idle')) + '</b></span></div>' +
      '<div class="row"><button class="btn sm" data-act="cabpick:' + sc.id + '">' + ic('send') + t('Send an app here') + '</button>' +
      (id ? '<button class="btn sm" data-act="cabback:' + sc.id + '">' + ic('home') + t('Bring back to Main') + '</button><button class="btn sm" data-act="cabclose:' + sc.id + '">' + ic('close') + t('Close') + '</button>' : '') + '</div></div>';
  };
  MC.acts.cabpick = (sid) => { S.pickFor = sid; S.sheet = true; MC.sheetBuild(); };
  MC.acts.cabsend = (id) => { const sid = S.pickFor; S.pickFor = null; S.sheet = false; MC.moveApp(id, sid); MC.sheetBuild(); };
  MC.acts.cabback = (sid) => { const id = S.screens[sid]; if (id) MC.moveApp(id, 'main'); };
  MC.pages.home = () => {
    const today = MC.todayTrips(), km = today.reduce((s, x) => s + x.km, 0), min = today.reduce((s, x) => s + (x.min || 0), 0);
    const row = MC.launcherRow(4);
    /* A card shows only when it has something to say: no trip today, no card. */
    const trip = today.length ? '<button class="hom-trip" data-act="go:dash">' + ic('route', 48) + '<span><small>' + t("Today's driving") + '</small><b>' + MC.u.dist(km, 1) + (min ? ' - ' + min + ' ' + t('min') : '') + '</b></span></button>' : '';
    /* Hidden means the launcher is gone from every screen, so the way back is the first thing on Home. */
    const banner = S.btn.hidden ? '<div class="hom-ban">' + ic('hide', 44) + '<b>' + t('The Saqr button is hidden.') + '</b><span class="sp"></span><button class="btn pri" data-act="bshow">' + ic('check') + t('Show the Saqr button') + '</button></div>' : '';
    return MC.tabs('home') + banner + '<div class="hom"><div class="hom-l"><div class="hom-hi muted">' + t('Good evening') + ', ' + MC.h(MC.L(S.nick)) + '</div>' +
      '<div class="hom-clock"><bdi>5:58</bdi><small>' + t('PM') + '</small></div><div class="hom-date muted">' + t('Friday 27 November') + '</div>' + trip + '</div>' +
      '<div class="hom-r"><h4>' + t('Favourites') + '</h4><div class="hom-row">' + row.pins.map((id) => tile(id, 136)).join('') +
      '<button class="hom-app hom-add" data-act="go:settings"><i>' + ic('plus', 52) + '</i><span>' + t('Add') + '</span></button></div>' +
      (row.recents.length ? '<h4>' + t('Recent') + '</h4><div class="hom-row sm">' + row.recents.map((id) => tile(id, 100)).join('') + '</div>' : '') +
      '<h4>' + t('Quick actions') + '</h4><div class="hom-q"><button class="btn" data-act="mi:send">' + ic('send') + t('Send to screen') + '</button>' +
      S.scenes.map((s) => '<button class="btn" data-act="scene:' + s.id + '">' + ic(s.ico) + (S.lang === 'ar' ? 'مشهد ' + MC.h(MC.L(s.n)) : MC.h(MC.L(s.n)) + ' scene') + '</button>').join('') +
      '<button class="btn" data-act="go:grid">' + ic('grid') + t('All apps') + '</button><button class="btn" data-act="running">' + ic('grid') + t('Running apps') + '</button></div>' +
      '<h4>' + t('Cabin') + '</h4><div class="hom-cab">' + MC.SCREENS.filter((x) => x.id !== 'main').map(cab).join('') + '</div></div></div>';
  };
})();
