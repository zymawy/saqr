/* Screen mover: pick an app, pick a target screen on the cabin map. Copying Main to a screen is a side option. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h;
  const sname = (id) => t(MC.SCREENS.find((s) => s.id === id).n);

  MC.moveApp = (app, sid) => {
    Object.keys(S.screens).forEach((k) => { if (S.screens[k] === app) S.screens[k] = null; });
    S.screens[sid] = app;
    if (sid !== 'main') S.mirror[sid] = false; else S.openApp = app;
    S.activeScene = null;
    MC.refresh();
    MC.toast(MC.appName(app) + ' - ' + t('moved to') + ' ' + sname(sid));
  };

  const where = (id) => Object.keys(S.screens).find((k) => S.screens[k] === id);

  const cabinSvg = () =>
    '<svg class="cab-svg" viewBox="0 0 1000 830" aria-hidden="true"><rect x="70" y="14" width="860" height="800" rx="190" fill="var(--surface2)" stroke="var(--line)" stroke-width="4"/>' +
    '<path d="M150 232 Q500 170 850 232" fill="none" stroke="var(--line)" stroke-width="4"/>' +
    '<rect x="200" y="262" width="150" height="104" rx="34" fill="none" stroke="var(--muted)" stroke-width="3" opacity=".6"/>' +
    '<rect x="650" y="262" width="150" height="104" rx="34" fill="none" stroke="var(--muted)" stroke-width="3" opacity=".6"/>' +
    '<circle cx="275" cy="230" r="26" fill="none" stroke="var(--muted)" stroke-width="3" opacity=".6"/>' +
    '<rect x="150" y="790" width="700" height="0" /></svg>';

  const node = (s) => {
    const app = S.screens[s.id], mir = s.id !== 'main' && S.mirror[s.id], thin = s.id.startsWith('strip');
    const sel = app === S.mvApp ? ' cur' : '';
    const inner = mir ? ic('mirror', 40) + '<span>' + t('Mirroring Main') + '</span>' : app ? MC.appIcon(app, 44) + '<span>' + h(MC.appName(app)) + '</span>' : '<span class="muted">' + t('Idle') + '</span>';
    return '<button class="node n-' + s.id + (thin ? ' thin' : '') + sel + '" data-act="mvto:' + s.id + '" aria-label="' + t('Move to') + ' ' + sname(s.id) + '">' +
      '<b>' + t(s.n) + '</b>' + (thin ? '' : '<small>' + s.d + '</small>') + '<span class="nap">' + inner + '</span>' + (s.view ? '<small>' + t('View only') + '</small>' : '') + '</button>';
  };

  MC.pages.mover = () => {
    const apps = MC.APPS.filter((a) => a.inst);
    const rows = apps.map((a) => {
      const w = where(a.id);
      return '<button class="mv-row' + (S.mvApp === a.id ? ' on' : '') + '" data-act="mvapp:' + a.id + '">' + MC.appIcon(a.id, 76) +
        '<div class="mv-t"><b>' + h(MC.appName(a.id)) + '</b><small>' + (w ? t('On') + ' ' + sname(w) : t('Not on a screen')) + '</small></div>' +
        (S.mvApp === a.id ? ic('check') : '') + '</button>';
    }).join('');
    const mir = MC.SCREENS.filter((s) => s.id !== 'main').map((s) =>
      '<div class="mir-row">' + ic(s.ico, 44) + '<div class="grow"><b>' + t(s.n) + '</b><small class="muted">' + s.d + (s.view ? ' - ' + t('View only') : '') + '</small></div>' +
      MC.sw(S.mirror[s.id], t('Copy Main to') + ' ' + t(s.n), 'mirror:' + s.id) + '</div>').join('');
    return MC.tabs('mover') + '<div class="pbody">' +
      '<div class="card mv-apps col"><h2>1. ' + t('Pick an app') + '</h2><div class="sub">' + t('Only apps you installed are listed') + '</div><div class="scroll mv-list" data-scroll="mva">' + rows + '</div></div>' +
      '<div class="card mv-map"><h2>2. ' + t('Pick a target screen') + '</h2><div class="sub">' + h(t('Tap a screen on the cabin map to move') + ' ' + MC.appName(S.mvApp)) + '</div>' +
      '<div class="cabin">' + cabinSvg() + MC.SCREENS.map(node).join('') + '<span class="cab-lbl l-front">' + t('Front of the car') + '</span></div></div>' +
      '<div class="card mv-side col"><h2>' + t('Show a copy of Main on...') + '</h2><div class="sub">' + t('A copy only: the same picture on both screens. To keep using Main for something else, move the app instead.') + '</div>' + mir +
      '<div class="undo">' + ic('info') + '<span>' + t('Off by default. Moving an app takes it off its old screen; a copy leaves it on Main.') + '</span></div></div></div>';
  };

  MC.acts.mvapp = (id) => { S.mvApp = id; MC.refresh(); };
  MC.acts.mvto = (sid) => MC.moveApp(S.mvApp, sid);
  MC.acts.mirror = (sid) => {
    S.mirror[sid] = !S.mirror[sid];
    MC.refresh();
    MC.toast(S.mirror[sid] ? t('Mirroring Main to') + ' ' + sname(sid) : t('Mirror off') + ': ' + sname(sid));
    if (S.mirrorSheet) MC.sheetBuild();
  };
})();
