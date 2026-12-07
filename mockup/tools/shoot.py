"""Headless screenshots of every screen. Usage: python3 tools/shoot.py [--missing]
Opens file:// index.html, no network. Needs: pip install playwright (chromium already cached)."""
import sys, pathlib
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parent.parent
URL = (ROOT / 'index.html').as_uri()
SHOTS = ROOT / 'shots'; SHOTS.mkdir(exist_ok=True)
MAIN = (2560, 1440)
SHOTS_LIST = [
  ('01-home', 'home', {}), ('01b-home-menu-open', 'home', {'menu': 'open'}), ('02-app-grid', 'grid', {}), ('03-screen-mover', 'mover', {}),
  ('04-sound', 'sound', {}), ('05-app-manager', 'apps', {}), ('06a-dash-today', 'dash', {'tab': 'today'}), ('06b-dash-trips', 'dash', {'tab': 'trips'}),
  ('06c-dash-fuel', 'dash', {'tab': 'fuel'}), ('06d-dash-cost', 'dash', {'tab': 'cost'}), ('06e-dash-health', 'dash', {'tab': 'health'}),
  ('06f-dash-service', 'dash', {'tab': 'service'}), ('06g-dash-offroad', 'dash', {'tab': 'off'}), ('07-settings', 'settings', {}),
]
DEVS = [('08-rear', 'rear', (1920, 480)), ('09-roof', 'roof', (2880, 1620)), ('10-strip-left', 'stripL', (4032, 284)), ('11-strip-right', 'stripR', (4032, 284))]

def q(extra, lang, theme):
    p = ['bare=1'] + [f'{k}={v}' for k, v in extra.items()]
    if lang: p.append('lang=ar')
    if theme: p.append(f'theme={theme}')
    return '?' + '&'.join(p)

with sync_playwright() as pw:
    b = pw.chromium.launch()
    errors, missing = [], set()
    def grab(name, hash_, size, extra, lang=False, theme=None):
        pg = b.new_page(viewport={'width': size[0], 'height': size[1]})
        pg.on('pageerror', lambda e: errors.append(f'{name}: {e}'))
        pg.on('console', lambda m: errors.append(f'{name}: {m.text}') if m.type == 'error' else None)
        pg.goto(URL + q(extra, lang, theme) + '#' + hash_)
        pg.wait_for_timeout(700)
        if not lang: pg.screenshot(path=str(SHOTS / f'{name}.png'))
        missing.update(pg.evaluate('[...MC.missing]'))
        pg.close()
    only_missing = '--missing' in sys.argv
    for name, h, extra in SHOTS_LIST:
        grab(name, h, MAIN, extra, lang=only_missing)
    for name, h, size in DEVS:
        grab(name, h, size, {}, lang=only_missing)
    if not only_missing:
        pg = b.new_page(viewport={'width': MAIN[0], 'height': MAIN[1]})
        pg.goto(URL + q({'menu': 'open'}, True, None) + '#home'); pg.wait_for_timeout(700); pg.screenshot(path=str(SHOTS / '12-home-arabic-menu-open.png')); pg.close()
        pg = b.new_page(viewport={'width': MAIN[0], 'height': MAIN[1]})
        pg.goto(URL + q({}, True, 'light') + '#settings'); pg.wait_for_timeout(700); pg.screenshot(path=str(SHOTS / '13-settings-arabic-light.png')); pg.close()
    INTER = [
      ('14-send-to-screen-sheet', 'home', {}, None, False, "MC.acts.mi('send')"),
      ('15-toggle-confirm-dialog', 'settings', {}, None, False, "document.querySelectorAll('.st-col').forEach(c=>c.scrollTop=9999); MC.acts.tog('adas')"),
      ('07b-settings-system-toggles', 'settings', {}, None, False, "document.querySelectorAll('.st-col').forEach(c=>c.scrollTop=9999)"),
      ('16-add-scene-dialog', 'sound', {}, None, False, "MC.acts.addscene()"),
      ('17-install-usb-dialog', 'apps', {}, None, False, "MC.acts['inst-usb']()"),
      ('18-install-qr-dialog', 'apps', {}, None, False, "MC.acts['inst-qr']()"),
      ('19-mover-light-moved', 'mover', {}, 'light', False, "MC.acts.mirror('rear'); MC.acts.mvto('roof')"),
      ('20-grid-search-arabic', 'grid', {}, None, True, "document.getElementById('gs').value='قر'; MC.ins.gsearch('قر')"),
      ('21-dash-trips-arabic-light', 'dash', {'tab': 'trips'}, 'light', True, ""),
      ('22-dash-today-arabic-light', 'dash', {'tab': 'today'}, 'light', True, ""),
      ('23-hide-button-sheet', 'home', {}, None, False, "MC.acts.hideask()"),
      ('24-button-saqr-mark', 'home', {}, None, False, "MC.state.btn.face='saqr'; MC.state.menuOpen=false; MC.refresh()"),
      ('25-settings-floating-button', 'settings', {}, None, False, "document.querySelectorAll('.st-col')[1].scrollTop=760"),
    ]
    for name, h, extra, theme, ar, js in INTER:
        if only_missing: continue
        pg = b.new_page(viewport={'width': MAIN[0], 'height': MAIN[1]})
        pg.on('pageerror', lambda e: errors.append(f'{e}'))
        pg.goto(URL + q(extra, ar, theme) + '#' + h); pg.wait_for_timeout(500)
        if js: pg.evaluate(js); pg.wait_for_timeout(600)
        pg.screenshot(path=str(SHOTS / f'{name}.png')); pg.close()
    b.close()
print('JS errors:', errors or 'none')
if only_missing: print('Untranslated:', sorted(missing))
