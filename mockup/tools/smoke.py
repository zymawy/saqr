"""Click-through smoke test with real mouse clicks. Usage: python3 tools/smoke.py"""
import pathlib
from playwright.sync_api import sync_playwright

URL = (pathlib.Path(__file__).resolve().parent.parent / 'index.html').as_uri()
ok = True
def check(name, cond):
    global ok
    print(('PASS ' if cond else 'FAIL ') + name)
    ok = ok and bool(cond)

with sync_playwright() as pw:
    b = pw.chromium.launch()
    pg = b.new_page(viewport={'width': 2560, 'height': 1440})
    errs = []
    pg.on('pageerror', lambda e: errs.append(str(e)))
    pg.goto(URL + '?bare=1#home'); pg.wait_for_timeout(300)
    # 1 floating launcher cluster
    pg.click('.mc'); pg.wait_for_timeout(450)
    check('cluster opens with 9 ring buttons (Mirror and Hide button among them) and 7 app bubbles (5 pins + 2 recents that are not pinned)',
          pg.eval_on_selector_all('#menu.open .mi.glass, #menu.open .mi.owner', 'e=>e.length') == 9 and pg.eval_on_selector_all('#menu.open .mi.bub', 'e=>e.length') == 7)
    boxes = pg.eval_on_selector_all('.mi', 'e=>e.map(x=>{const r=x.getBoundingClientRect();return [r.width,r.height]})')
    check('menu targets >= 64 dp (96 px at 240 dpi)', all(w >= 95.9 and h >= 95.9 for w, h in boxes))
    # Every button is a circle, so the gap is the centre distance minus the radii.
    GAPJS = """() => { const r=[...document.querySelectorAll('.mi .mg,.mc')].map(e=>e.getBoundingClientRect()); let m=1e9;
      for(let i=0;i<r.length;i++)for(let j=i+1;j<r.length;j++){const a=r[i],b=r[j];
        m=Math.min(m,Math.hypot(a.left+a.width/2-b.left-b.width/2,a.top+a.height/2-b.top-b.height/2)-(a.width+b.width)/2);} return m; }"""
    check('cluster buttons >= 12 dp (18 px) apart', pg.evaluate(GAPJS) >= 17.9)
    ONSCREEN = "() => [...document.querySelectorAll('.mi')].every(e=>{const r=e.getBoundingClientRect(),s=document.getElementById('screen').getBoundingClientRect();return r.left>=s.left&&r.right<=s.right&&r.top>=s.top&&r.bottom<=s.bottom})"
    check('whole cluster on screen', pg.evaluate(ONSCREEN))
    pg.evaluate("MC.state.menuSide='right'; MC.menuBuild()"); pg.wait_for_timeout(450)
    check('right side: gaps hold and the cluster stays on screen', pg.evaluate(GAPJS) >= 17.9 and pg.evaluate(ONSCREEN))
    pg.evaluate("MC.state.menuSide='left'; MC.menuBuild()"); pg.wait_for_timeout(450)
    check('home: top tabs, 5 favourites + Add, 2 recents, 3 cabin cards, no "--" tiles', pg.locator('.cab').count() == 3 and pg.locator('.cab [data-act^="mirror"]').count() == 0 and pg.locator('.hom-q [data-act^="mirror"]').count() == 0 and pg.locator('#page .tabs button').count() == 6 and pg.locator('.hom-row:not(.sm) .hom-app').count() == 6
          and pg.locator('.hom-row.sm .hom-app').count() == 2 and '--' not in pg.inner_text('#page'))
    # hiding asks first, and Home offers the way back
    pg.click('.mi[data-act="mi:hide"]'); pg.wait_for_timeout(300)
    check('Hide button asks before hiding', pg.evaluate('MC.state.btn.hidden') is False and pg.locator('#ovl .dlg').count() == 1)
    pg.click('[data-act="dlg:1"]'); pg.wait_for_timeout(300)
    check('hidden: Home shows the way back', pg.evaluate('MC.state.btn.hidden') is True and pg.locator('.hom-ban').count() == 1)
    pg.click('.hom-ban [data-act="bshow"]'); pg.wait_for_timeout(300)
    check('banner brings the button back', pg.evaluate('MC.state.btn.hidden') is False and pg.locator('.hom-ban').count() == 0)
    pg.click('.mc'); pg.wait_for_timeout(450)
    pg.click('.mi.send'); pg.wait_for_timeout(400)
    check('send sheet open', pg.locator('.sh-panel').count() == 1)
    pg.click('[data-act="sendto:roof"]'); pg.wait_for_timeout(400)
    check('app moved to roof', pg.evaluate('MC.state.screens.roof') == 'maps')
    # running apps: one Close per app, MicroG greyed, Close all asks first
    pg.evaluate("MC.state.screens.rear='vlc'; MC.state.screens.stripL='quran'; MC.refresh()")
    pg.click('.hom-q [data-act="running"]'); pg.wait_for_timeout(300)
    n = pg.locator('[data-act^="runclose:"]').count()
    check('running apps lists what is on the screens and greys MicroG', n >= 2 and pg.locator('.sh-line.run.off').count() == 1)
    pg.click('[data-act="runall:ask"]'); pg.wait_for_timeout(200)
    check('Close all asks before closing anything', pg.locator('[data-act^="runclose:"]').count() == n and pg.locator('[data-act="runall:yes"]').count() == 1)
    pg.click('[data-act="runall:no"]'); pg.wait_for_timeout(200)
    pg.click('[data-act^="runclose:"]'); pg.wait_for_timeout(300)
    check('Close closes one app', pg.locator('[data-act^="runclose:"]').count() == n - 1)
    pg.click('.sh-panel [data-act="sheet-close"]'); pg.wait_for_timeout(300)
    pg.evaluate("MC.state.screens.rear=null; MC.state.screens.stripL='maps'; MC.refresh()")
    # 2 all apps from Home (the in-app edge handle is gone; the launcher's tray button opens the same grid)
    check('no edge handle', pg.locator('#edge').count() == 0)
    pg.click('.hom-q [data-act="go:grid"]'); pg.wait_for_timeout(500)
    check('All apps opens grid', pg.evaluate('MC.state.grid') is True)
    pg.fill('#gs', 'quran'); pg.wait_for_timeout(200)
    check('grid search filters', pg.eval_on_selector_all('#g-tiles .g-tile', 'e=>e.length') == 1)
    pg.click('[data-act="grid-close"]')
    # 3 mover + 4 sound + 5 apps + 7 settings via tabs
    pg.evaluate("MC.go('mover')"); pg.click('[data-act="mvapp:vlc"]'); pg.click('[data-act="mvto:rear"]')
    check('mover assigns vlc to rear', pg.evaluate('MC.state.screens.rear') == 'vlc')
    pg.click('[data-act="mirror:roof"]'); check('mirror toggles', pg.evaluate('MC.state.mirror.roof') is True)
    pg.evaluate("MC.go('sound')"); pg.click('[data-act="scene:kids"]')
    check('kids scene: kids tv on the roof, sound untouched', pg.evaluate('MC.state.screens.roof') == 'kids' and pg.evaluate('MC.state.audio.roof') == 'front')
    pg.click('[data-act="addscene"]'); pg.fill('#sc-name', 'Desert camp'); pg.click('[data-act="dlg:1"]')
    check('custom scene added', pg.evaluate('MC.state.scenes.length') == 3)
    pg.evaluate("MC.go('apps')")
    check('apps page: every row has Open and Move to, Uninstall only behind more', pg.locator('[data-act^="mi:app:"]').count() > 0 and pg.locator('[data-act^="uninst:"]').count() == 0)
    pg.click('[data-act="amore:vlc"]'); pg.click('[data-act="uninst:vlc"]'); pg.click('[data-act="dlg:1"]')
    check('uninstall removes app', pg.evaluate("MC.app('vlc').inst") is False)
    pg.evaluate("MC.go('settings')"); pg.click('[data-act="tog:adas"]')
    check('toggle asks confirm and stays off', pg.locator('.dlg').count() == 1 and pg.evaluate('MC.state.toggles.adas') is False)
    pg.click('[data-act="dlg:0"]'); check('cancel keeps off', pg.evaluate('MC.state.toggles.adas') is False)
    pg.click('[data-act="tog:ped"]'); pg.click('[data-act="dlg:1"]'); check('confirm turns on', pg.evaluate('MC.state.toggles.ped') is True)
    for tab in ['today', 'trips', 'fuel', 'cost', 'health', 'service', 'off']:
        pg.evaluate("MC.go('dash')"); pg.click(f'[data-act="dtab:{tab}"]')
    # language
    pg.evaluate("MC.acts.lang()"); pg.wait_for_timeout(200)
    # Left-hand-drive car: Arabic flips text only, the driver side stays left.
    X = "(s)=>{const r=document.querySelector(s).getBoundingClientRect();return [r.left,r.right]}"
    check('arabic flips dir, menu stays docked left', pg.evaluate("document.getElementById('screen').dir") == 'rtl' and pg.evaluate("MC.state.menuSide") == 'left')
    check('RTL menu button on left half', pg.evaluate(X, '.mc')[1] < 1280)
    check('RTL Driver A/C far left, Passenger A/C far right', pg.evaluate(X, '.bbar .hv:first-child')[0] < 100 and pg.evaluate(X, '.bbar .hv:last-child')[1] > 2460)
    pg.click('.mc'); pg.wait_for_timeout(450)
    check('RTL app row still runs to the right of the button', pg.evaluate("Math.min(...[...document.querySelectorAll('.mi.bub')].map(e=>e.getBoundingClientRect().left))") > pg.evaluate(X, '.mc')[1])
    check('menu gaps hold in RTL', pg.evaluate(GAPJS) >= 17.9)
    pg.evaluate("MC.state.dash.tab='today'; MC.go('dash')")
    check('idle cost = shown litres x price', '0.4 ' in pg.inner_text('.d-bot') and '0.87' in pg.inner_text('.d-bot'))
    FIT = """()=>{let m=-1e9;for(const lang of ['en','ar']){if(MC.state.lang!==lang)MC.acts.lang();for(const side of ['left','right']){MC.state.menuSide=side;for(const u of ['km','mi']){MC.state.units.dist=u;
      for(const x of MC.TRIPS){MC.state.dash.trip=x.id;MC.state.dash.tab='trips';MC.go('dash');const td=document.querySelector('.td'),s=document.querySelector('.sts').getBoundingClientRect();
      m=Math.max(m,td.scrollHeight-td.clientHeight,s.bottom-td.getBoundingClientRect().bottom,s.bottom-document.querySelector('.bbar').getBoundingClientRect().top);}}}}return m}"""
    check('trip detail fits its card, nothing under the bottom bar (all trips, en/ar, km/mi, menu left/right)', pg.evaluate(FIT) <= 0)
    check('no JS errors', not errs)
    if errs: print(errs)
    b.close()
raise SystemExit(0 if ok else 1)
