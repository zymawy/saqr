/* Sound control per screen + scenes. */
(function () {
  const MC = window.MC, S = MC.state, t = MC.t, ic = MC.ic, h = MC.h;
  const OPTS = [['front', 'Front', 'speaker'], ['rear', 'Rear', 'speaker'], ['all', 'All', 'speaker'], ['headphones', 'Headphones', 'headphones']];
  const OPT_LONG = { front: 'Front speakers', rear: 'Rear speakers', all: 'All speakers', headphones: 'Headphones' };
  const sname = (id) => t(MC.SCREENS.find((s) => s.id === id).n);

  const sceneLines = (sc) => {
    const l = [];
    Object.keys(sc.screens).forEach((k) => l.push(ic('tv', 30) + '<span>' + sname(k) + ': ' + h(MC.appName(sc.screens[k])) + '</span>'));
    Object.keys(sc.audio).forEach((k) => l.push(ic('speaker', 30) + '<span>' + t('Sound') + ' ' + sname(k) + ': ' + t(OPT_LONG[sc.audio[k]]) + '</span>'));
    return l.map((x) => '<div class="sc-l">' + x + '</div>').join('');
  };
  const isActive = (sc) => Object.keys(sc.screens).every((k) => S.screens[k] === sc.screens[k]) && Object.keys(sc.audio).every((k) => S.audio[k] === sc.audio[k]);

  MC.applyScene = (id) => {
    const sc = S.scenes.find((x) => x.id === id); if (!sc) return;
    Object.keys(sc.screens).forEach((k) => {
      Object.keys(S.screens).forEach((o) => { if (S.screens[o] === sc.screens[k] && o !== k) S.screens[o] = null; });
      S.screens[k] = sc.screens[k]; if (k !== 'main') S.mirror[k] = false;
    });
    Object.assign(S.audio, sc.audio);
    S.activeScene = id;
    MC.refresh();
    MC.toast(t('Scene on') + ': ' + MC.L(sc.n));
  };
  MC.acts.scene = (id) => MC.applyScene(id);

  MC.pages.sound = () => {
    const rows = MC.SCREENS.map((s) => {
      const app = S.screens[s.id];
      return '<div class="s-row"><div class="s-name">' + ic(s.ico, 52) + '<div><b>' + t(s.n) + '</b><small>' + (app ? MC.appIcon(app, 30) + ' ' + h(MC.appName(app)) : t('Idle')) + '</small></div></div>' +
        '<div class="seg" role="radiogroup" aria-label="' + t('Speakers for') + ' ' + t(s.n) + '">' + OPTS.map((o) =>
          '<button class="' + (S.audio[s.id] === o[0] ? 'on' : '') + '" role="radio" aria-checked="' + (S.audio[s.id] === o[0]) + '" data-act="aud:' + s.id + ':' + o[0] + '">' + ic(o[2], 32) + t(o[1]) + '</button>').join('') + '</div>' +
        '<div class="s-vol">' + ic('speaker', 40) + '<input type="range" min="0" max="30" value="' + S.vol[s.id] + '" data-in="vol" data-id="' + s.id + '" aria-label="' + t('Volume') + ' ' + t(s.n) + '"><b class="vv">' + S.vol[s.id] + '</b></div></div>';
    }).join('');
    const scenes = S.scenes.map((sc) =>
      '<div class="scene' + (isActive(sc) ? ' act' : '') + '"><div class="row"><span class="sc-i">' + ic(sc.ico, 44) + '</span><b class="sc-n">' + h(MC.L(sc.n)) + '</b><span class="sp"></span>' +
      (isActive(sc) ? '<span class="pill acc">' + ic('check', 26) + t('Active') + '</span>' : '') + '</div>' + sceneLines(sc) +
      '<div class="row"><button class="btn sm pri" data-act="scene:' + sc.id + '">' + ic('play', 30) + t('Activate') + '</button>' +
      (sc.builtin ? '' : '<button class="btn sm" data-act="delscene:' + sc.id + '" aria-label="' + t('Delete scene') + '">' + ic('trash', 30) + t('Delete') + '</button>') + '</div></div>').join('');
    return MC.tabs('sound') + '<div class="pbody"><div class="card s-main col"><h2>' + t('Where does each screen play sound?') + '</h2><div class="sub">' + t('Pick the speakers per screen. The driver keeps navigation voice.') + '</div><div class="s-rows">' + rows + '</div></div>' +
      '<div class="card s-scenes col"><h2>' + t('Scenes') + '</h2><div class="sub">' + t('One tap sets screens and sound together') + '</div><div class="scroll sc-list" data-scroll="scn">' + scenes + '</div>' +
      '<button class="btn pri" data-act="addscene">' + ic('plus') + t('Add scene') + '</button></div></div>';
  };

  MC.acts.aud = (arg) => {
    const [sid, v] = arg.split(':');
    S.audio[sid] = v; S.activeScene = null; MC.refresh();
    MC.toast(sname(sid) + ': ' + t(OPT_LONG[v]));
  };
  MC.ins.vol = (v, el) => { S.vol[el.dataset.id] = +v; el.parentNode.querySelector('.vv').textContent = v; };
  MC.acts.delscene = (id) => { S.scenes = S.scenes.filter((x) => x.id !== id); MC.refresh(); };
  MC.acts.addscene = () => MC.dialog({
    title: t('New scene'),
    body: '<div class="muted">' + t('Saves what is on each screen and where the sound plays right now.') + '</div><input class="field" id="sc-name" placeholder="' + t('Scene name, for example Desert camp') + '" value="">',
    actions: [
      { label: t('Cancel') },
      { label: t('Save scene'), kind: 'pri', icon: 'check', fn: () => {
        const nm = (document.getElementById('sc-name').value || '').trim() || t('My scene');
        const scr = {}; Object.keys(S.screens).forEach((k) => { if (S.screens[k]) scr[k] = S.screens[k]; });
        S.scenes.push({ id: 'u' + Date.now(), n: { en: nm, ar: nm }, ico: 'star', screens: scr, audio: Object.assign({}, S.audio) });
        MC.refresh(); MC.toast(t('Scene saved') + ': ' + nm);
      } }
    ]
  });
})();
