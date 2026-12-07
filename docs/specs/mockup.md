Task: build a clickable HTML mockup of "MyCar", a personal app for a Jetour G700 head unit (Android Automotive 14). Design only, no Kotlin.

Repo: MyCar (you work in your own worktree). Read docs/PLAN.md first, sections A, B, C, D and "UX bar".

Deliverable: one folder `mockup/` with `index.html` (+ optional css/js files, no build step, no CDN except cdnjs/jsdelivr with pinned versions). Opens by double-click in a browser.

Canvas: exactly 2560x1440 CSS px (the main screen), scaled to fit the browser window. A switcher shows the other screens at real size too: Rear 1920x480, Roof 2880x1620, Strip 4032x284.

Screens to mock (all clickable, fake data is fine):
1. Home: stock-car look underneath (status bar top, bottom bar with A/C "Lo", FM 106.0) with a user wallpaper of the car. Our radial floating menu docked on the LEFT edge: center button; tap expands an arc with Back, Home, Close, 4-6 pinned apps, "Send to screen". Greeting card: car nickname, outside temp, fuel range.
2. Edge swipe from the left edge opens a full app grid (searchable).
3. Screen mover: pick an app, pick a target screen (Main / Rear / Roof / Strip L / Strip R) from a visual map of the cabin. Mirror toggle per screen.
4. Sound control: per screen, choose speakers (Front / Rear / All / Headphones). Scenes: "Kids" (cartoon on Roof, sound Rear), "Trip" (maps on Strip, music Main), user can add scenes.
5. App manager: installed sideloaded apps, install from USB / URL / phone QR, updates available badge, uninstall.
6. My car dashboard: today card (km, time, cost, fuel used), trip list, trip detail with route map placeholder + speed chart, fuel log with fill-ups, monthly cost chart, idle time, health (tires 4 values, coolant, 12V, outside temp), service reminders, off-road page (pitch, roll, altitude).
7. Settings: car nickname, photo, theme colour, menu side, icon size, pinned apps, units, fuel price SAR/L (91 and 95). "System toggles" section, all OFF by default: brightness, clock sync, ADAS voice mute, pedestrian sound, each with a warning line and a confirm dialog.

Rules:
- Touch targets >= 64 px at this density. Every icon has a label or is unambiguous. No emoji as icons (use inline SVG).
- Dark theme default (car), light theme toggle. Colours as CSS variables.
- Motion: spring-like open/close on the radial menu (CSS transitions ok), 200-300 ms.
- Arabic support: one toggle flips the whole UI to Arabic RTL (menu docks right in RTL). Real Arabic strings, not lorem.
- Fake numbers must look realistic for a G700 in Saudi Arabia (SAR, km, 91/95 fuel).
- No file over 500 lines; split CSS/JS into files if needed.
- Do not touch anything outside mockup/. No adb, never connect to any car or device.

Evidence for done: list of files, a screenshot of each of the 7 screens (headless Chrome or Playwright, saved to mockup/shots/), and commit on your branch. Report with worker_done.
