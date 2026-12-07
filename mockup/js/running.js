/* Running apps: every app on a screen with a Close button. MicroG is listed greyed and stays open. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h;
  const rows = () => MC.SCREENS.filter((s) => S.screens[s.id]).map((s) => ({ id: S.screens[s.id], sc: s }));
  MC.runningHtml = () => {
    const list = rows();
    return '<div class="sh-back" data-act="sheet-close"></div><div class="sh-panel glass"><div class="row sh-head"><div><h2>' + t('Running apps') + '</h2></div><span class="sp"></span>' +
      '<button class="btn" data-act="sheet-close">' + ic('check') + t('Done') + '</button></div>' +
      list.map((r) => '<div class="row sh-line run">' + MC.appIcon(r.id, 76) + '<span><b>' + h(MC.appName(r.id)) + '</b><small class="muted">' + t(r.sc.n) + '</small></span><span class="sp"></span>' +
        '<button class="btn sm" data-act="runclose:' + r.id + '" aria-label="' + t('Close') + ' ' + h(MC.appName(r.id)) + '">' + ic('close', 30) + t('Close') + '</button></div>').join('') +
      '<div class="row sh-line run off"><span class="cab-idle">' + ic('grid', 36) + '</span><span><b>microG</b><small class="muted">' + t('Main') + ' - ' + t('Closing it signs Google Maps out') + '</small></span></div>' +
      (list.length > 1 ? (S.runAll ? '<div class="undo">' + ic('info') + '<span>' + t('Close all running apps?') + ' (' + list.length + ')</span></div><div class="row"><button class="btn pri" data-act="runall:no">' + t('Cancel') + '</button><button class="btn" data-act="runall:yes">' + ic('close') + t('Yes, close all') + '</button></div>'
        : '<button class="btn" data-act="runall:ask">' + ic('close') + t('Close all') + '</button>') : '') + '</div>';
  };
  const close = (id) => { Object.keys(S.screens).forEach((k) => { if (S.screens[k] === id) S.screens[k] = null; }); if (S.openApp === id) S.openApp = null; };
  MC.acts.running = () => { S.runningSheet = true; S.runAll = false; S.sheet = true; S.menuOpen = false; MC.refresh(); };
  MC.acts.runclose = (id) => { close(id); MC.refresh(); MC.toast(t('Closed') + ' ' + MC.appName(id)); };
  /* Close all asks first; nothing closes until the answer is yes. */
  MC.acts.runall = (a) => {
    if (a === 'yes') rows().forEach((r) => close(r.id));
    S.runAll = a === 'ask';
    MC.refresh();
  };
  MC.acts.cabclose = (sid) => { const id = S.screens[sid]; if (id) MC.acts.runclose(id); };
})();
