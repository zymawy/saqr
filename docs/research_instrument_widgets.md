# Instrument widgets on display 2 (com.autolink.instrument): what hides them

Source: jadx output of ALNaviService.apk. Paths below are relative to
`.../scratchpad/alnavi/src/sources/com/autolink/instrument/` (code) and
`.../scratchpad/alnavi/src/resources/` (res). Read-only analysis, nothing run on the car.

## Short answer

The widgets are hidden by an unprotected dynamic broadcast:

```
adb shell am broadcast -a com.autolink.instrument.visible --ei status 2 -p com.autolink.instrument
```

`status=2` hides the widget row, the clock and the full-screen music strip. The instrument
window stays on display 2 but its background is transparent, so the app underneath shows
through. `status=0` restores. `status=1` hides the widgets but keeps the clock at the right end.
Nothing in the APK listens to tasks or windows on display 2, so there is no automatic
"third-party app on bar" mode. Somebody has to send this broadcast. In stock firmware that is
most likely the SmartScene app (it runs on the car as `SmartScene_log`, pid 4157 in
`car_logcat.txt`); the shop app probably sends it too.

## 1. What controls widget visibility on display 2

Window: `PresentationManager.initInstrumentPresentation()` (presentation/PresentationManager.java:205-218)
creates an `InstrumentPresentation` (an `android.app.Presentation`) on `Utils.initDisplay()`
(utils/Utils.java:59-70). That method picks `DisplayManager.getDisplays()[1]` by array index,
not by display id; on this car that is display 2.

- Window is 4032x284 with background `@drawable/shape_bg` (presentation/BasePresentation.java:23-28).
  `shape_bg` is `@android:color/transparent` in both `res/drawable/shape_bg.xml` and
  `res/drawable-night/shape_bg.xml`. Hidden children leave the window fully transparent.
- Layout `res/layout/activity_presentation_d01.xml`:
  - `rv_widget` RecyclerView, 2000px wide, marginStart dp_1500 (lines 7-16): the round widgets.
  - `widget_clock_view` 430px, right edge (lines 34-40): the clock.
  - `full_music_layout` (lines 41-48), `iv_charge`/`iv_charge_bg` 3200px charge animation (17-33).
  - `nav_item` TBT at x=958 (67-74), BT/CarPlay phone cards (49-66).

Visibility state lives in `InstrumentPresentation.isVisibleStatue` (presentation/InstrumentPresentation.java:64),
an in-memory int, set only by `showSmartScene(int, boolean)` (lines 335-363):

| status | rv_widget | clock | full music | nav TBT |
|---|---|---|---|---|
| 1 | GONE | VISIBLE | GONE | allowed (lines 339-342, 358-362) |
| 2 | GONE | GONE | GONE | disallowed, `setAllowNavi(false)` (lines 343-347, 358-361) |
| 0 / other | restored per music/charge/rear-mirror state | shown unless full music | per state | allowed (lines 348-356) |

Other code paths respect `isVisibleStatue != 0` and keep widgets hidden:
`onNeedFullScreen` (lines 211, 215-222), `isChargeOrDisCharging` (409-412),
`showRearviewMirrorStreamingMediaMenu` (453-456), `instrumentModeMenu` only re-shows when
charging or full music is on (433-439).

Other things that hide widgets (not usable as triggers from outside):
- Charging state from car properties: `PresentationManager.isChargeOrDisCharging` (498-515) driven by
  BMS/OBC callbacks in InstrumentService.java:456-513. Hides `rv_widget` only.
- Full-screen music from the media service: MediaManager.java:51-58, InstrumentPresentation.java:204-224.
  Replaces widgets with the music strip, not empty.
- Rear-view mirror streaming media: cluster int `REARVIEW_MIRROR_SWITCH` (InstrumentService.java:319-321, 373-374).
- OTA mode dismisses the whole presentation: InstrumentService.java:101-104 -> PresentationManager.java:599-605.
- Cluster card list (which widgets exist) from `CarProThemeManager.getClusterCardList()` /
  `onClusterCardListChanged` (InstrumentService.java:172-177, 213-219). An empty list might empty the row,
  but it is set by the car settings/theme service, not by this APK.

No `Settings.*` key, `SystemProperties` value or car property in this APK controls widget visibility.
Settings keys it reads are cosmetic: `CLUSTER_DAY_NIGHT_MODE` (Constant.java:5, InstrumentService.java:405),
`ss.fuel.consumption.unit`, `time_12_24`, tyre pressure unit, privacy flags, `persist.vendor.autolink.theme_mode`
(manager/ThemeManager.java:74). `com.autolink.link.navi.state` (manager/CPNaviHelper.java:108-128) only
changes AMap cruise/navi protocol messages.

## 2. External entry points

Manifest (`resources/AndroidManifest.xml`): `sharedUserId="android.uid.system"` (line 3),
`targetSdkVersion=31` (line 13), `persistent=true` (line 48).

| Entry point | Where | Permission | Effect on bar | Reachable by shell / 3rd-party app |
|---|---|---|---|---|
| Broadcast `com.autolink.instrument.visible`, int extra `status`, string extra `package` (logged only) | InstrumentService.java:67-69, 222-245 | None. `registerReceiver(receiver, filter)` with no flags and no permission; targetSdk 31 means the dynamic receiver is exported. Not in the APK's `<protected-broadcast>` list (manifest 39-41). | Hides/shows widgets, clock, music, nav TBT | Yes, both, unless the framework declares this action protected (not checkable from this APK; one `am broadcast` test answers it) |
| `InstrumentService` exported, action `com.autolink.instrument.action` | manifest 65-71; `onBind` returns null (InstrumentService.java:134-136), no `onStartCommand` | None | None. Starting it only runs `onCreate` if not already running | Yes, but useless |
| `InstrumentDataService` exported, AIDL `INaviService` | manifest 72-74; InstrumentDataService.java:93-123; INaviService.java:38-41 | None | None. Methods are `registerNaviServiceCallBack`, `unRegisterNaviServiceCallBack`, `CrossRoadOpen(bool)` (compass/pitch sensor feed) | Yes, but no UI effect |
| `com.landmark.bluetooth.external.ExternalService` exported | manifest 76-79 | None | Bluetooth phone data, not visibility | Not relevant |
| `MainActivity` exported launcher | manifest 56-64; start/MainActivity.java:53-58 | None | Test UI, does nothing to the presentation | Not relevant |
| VHAL test broadcasts `ACTION_on*` | manager/TestBroadcastReceiver.java:11-37, 54-65 | None | Fake sensor values for widgets | Not relevant to hiding |
| Cluster ints `HMI_MENU_STATE`, `CARD_SWITCH`, `RIGHT_WARNING`, `REARVIEW_MIRROR_SWITCH`, `THEME_MODE` | InstrumentService.java:350-376 via `ClusterInteractionManager` | autolink system service | Edit mode, card rotation, nav allow, rear-mirror mode | No (MCU/system service side) |
| `CarClusterListener` (card list, card theme, clock theme) | InstrumentService.java:172-207 | autolink theme service | Which widgets, theme, clock style | Only via car Settings UI |

## 3. Is there an automatic "nav app / 3rd-party app on display 2" mode?

No. The APK has no `TaskStackListener`, `getRunningTasks`, window or display-change listener
(grep of the package finds only a `getDisplayId()` log call in utils/Utils.java:63). Navigation
state (NavigationManager.java:262-300, `setShowPresentation`) only shows/hides the small TBT card
(`nav_item`), never the widgets. `NaviWatcher` (utils/NaviWatcher.java) is unused. CarPlay/AA
(`CPAAManager`, `CPNaviHelper`) only drive the phone card and AMap protocol messages. HiCar has a
listener interface (hicar/OnNaviStateListener.java) with no visibility effect.

The only "map mode" is the smart-scene broadcast with `status=2`. The `package` extra suggests the
sender identifies itself; it is ignored apart from logging (InstrumentService.java:242).

## 4. Ways to make the widgets hide, ranked

1. **Smart-scene broadcast, status 2.** Best fit.
   ```
   adb shell am broadcast -a com.autolink.instrument.visible --ei status 2 -p com.autolink.instrument
   # restore:
   adb shell am broadcast -a com.autolink.instrument.visible --ei status 0 -p com.autolink.instrument
   ```
   From an app: `sendBroadcast(new Intent("com.autolink.instrument.visible").setPackage("com.autolink.instrument").putExtra("status", 2))`.
   No permission needed on the sender side per this APK.
   - Persistence: none. `isVisibleStatue` is a field; a process restart (boot, crash) resets it to 0.
     Nothing is written to Settings or SharedPreferences.
   - Can come back: the charge-animation end handler sets `rv_widget` VISIBLE without checking
     `isVisibleStatue` (InstrumentPresentation.java:116-128, line 124-125). Plugging/unplugging a
     charger, or the SmartScene app sending its own `status=0`, will re-show widgets. An app on the bar
     should re-send `status=2` when it comes to front and periodically, and send `status=0` on exit.
   - Safety: hides energy %, tyre, steering angle, compass, clock and the bar's TBT card. These are
     comfort widgets on display 2. Speed, warnings and telltales are on the main cluster (cluster
     display and MCU side, `ClusterInteractionManager`, `DISPLAY_CLUSTER_ID = 1` at InstrumentService.java:52),
     which this app does not draw. Tyre pressure warnings also exist on the main cluster through the MCU,
     but the bar copy of tyre data disappears. Low risk.
   - Unknown: if the framework adds this action to its protected-broadcast list, shell and third-party
     sends fail with a SecurityException. Test once.

2. **Smart-scene broadcast, status 1.** Same command with `--ei status 1`. Widgets go, the 430px clock at
   the right end stays, nav TBT stays allowed. Use if a clock on the bar is wanted. Same risk profile.

3. **Change the cluster card list in car Settings** (theme/card editor that feeds
   `onClusterCardListChanged`, InstrumentService.java:174-176). If the settings UI allows removing every
   card, the row empties. Persistent car setting, user-reversible, only through the stock Settings UI;
   whether an empty list is allowed is not visible in this APK.

4. **Force-stop / disable the instrument app** (`am force-stop com.autolink.instrument`, `pm disable-user`).
   Removes the whole presentation. Not recommended: it is a persistent system-uid app, the system restarts
   it, it also handles cluster theme, weather, Bluetooth phone data and navigation info to the cluster.
   `pm disable-user` touches a system app, which the project rules forbid.

Not usable: Settings keys (none control visibility), `InstrumentService` start intent (no handler),
`INaviService` AIDL (sensor feed only), OTA mode (FOTA service only), charging state (car property).

## Open points

- The "small car image at the right end" in the shop app screenshot is not from this APK's layouts
  (`widget_clock.xml` has no car image; `iv_charge` is 3200px wide). It is likely the shop app's own
  view or another system window on display 2.
- Confirm on the car with a single `am broadcast ... --ei status 2` and watch logcat for
  `SmartSceneReceiver isVisible:2` and `InstrumentPresentation showSmartScene isShow 2`
  (InstrumentService.java:242, InstrumentPresentation.java:336).

## Bar regions

Follow-up after the on-car test: `status=2` removed the energy % and km the owner reads while driving.
All x values are px on display 2 (4032x284). Source: `res/layout/activity_presentation_d01.xml`,
`res/values/dimens.xml` (`dp_N` = N px, e.g. line 207 `dp_1500` = 1500px), `res/layout/item_widget.xml`,
`adapter/WidgetAdapter.java:91-120`, `utils/WidgetListManager.java`.

### 1. Region map (default D01 layout)

| x range (px) | View id (layout) | What | Drawn by this APK |
|---|---|---|---|
| 0 - 958 | none | Nothing from this APK. On the car this area holds READY / gear / HEV text, so another layer draws it | No |
| 958 - ~1300 | `nav_item` (`NaviItem`, activity_presentation_d01.xml:67-74, `marginStart=958px`, wrap_content) | Turn-by-turn card, only while navigating and `isAllowNavi()` | Yes, usually GONE |
| 1316 - 1542, y 72-212 | `blue_toothPhone_layout` / `cpaa_phone_layout` (49-66, 226x140) | Phone call card, only during a BT or CarPlay/AA call | Yes, usually GONE |
| 1500 - 3500 | `rv_widget` RecyclerView (7-16, width 2000px, marginStart `dp_1500`, `layoutDirection=ltr`) | Round widget row | Yes |
|  slot 1: 1500 - 1890 | `widget_container` (item_widget.xml, 390x284; `WidgetAdapter.java:116` forces 390x284) | card[0] | |
|  slot 2: 1890 - 2280 | same | card[1] | |
|  slot 3: 2280 - 2670 | same | card[2] | |
|  slot 4: 2670 - 3060 | same | card[3] | |
|  slot 5: 3060 - 3450 | same | card[4] | |
| 3450 - 3602 | none | Gap | No |
| 3602 - 4032 | `widget_clock_view` (34-40, 430px, constrained right) holding `widget_clock.xml` | Clock, date, weather | Yes |
| 1512 - 4032 | `full_music_layout` (41-48, `dp_2520`, marginLeft `dp_1512`) | Full-screen music strip, GONE unless the media service asks | Yes, usually GONE |
| 832 - 4032 | `iv_charge_bg` / `iv_charge` (17-33, `dp_3200`, constrained right) | Charging animation, about 5 s | Yes, usually GONE |

Slot count: the row holds 5 slots of 390px (1950px in a 2000px RecyclerView). `widgetTypeList`
defaults to 5 entries (WidgetListManager.java:56). The order of the cards is not in this APK: it comes
from the theme service through `CarProThemeManager.getClusterCardList()` (InstrumentService.java:213-217), and the
capture logs do not contain a `getClusterCardList data is:` line. Read it on the car with
`logcat | grep -E "getClusterCardList data is|changeWidget widgetList"`.
`initTestData()` (InstrumentPresentation.java:176-184) shows a test order Media, Energy, Tyre, Compass, Sunrise.
The code never calls it.

Card ids (WidgetListManager.java:34-54, 89-114): 1 Media, 2 Energy, 3 Tyre, 4 Compass, 5 Sunrise, 6 FourWD,
7 Veer, 8 Wading depth, 9 Angle (steering/pitch), 10 Suspension, 11 Wheel, 12 Altitude/pressure, 13 Car status,
14 Energy info, 15 Energy 4WD, 16 Schedule, 17 Time, 18 Since-reset, 19 Four-wheel load (D01P only), 20 Number time.

### 2. Which views show what

| Data | View | Source |
|---|---|---|
| Battery SOC % | card 2 `EnergyWidget`, `widget_energy.xml` ids `tv_normal_energy_battery_road`, `tv_energy_battery_road`, `tv_minimalism_energy_battery_road` (unit `%`) | `BMS_SOCLIGHT` (manager/WidgetCarManager.java:371, 390, 642-643) |
| Trip km + avg kWh/100km and fuel consumption | card 14 `EnergyInfoWidget`, `widget_energy_info.xml` `tv_energy_info_num_length_round`, `..._ele_round`, `..._oil_round`, title "Current Trip" | `thisMileage` from the cluster int list, index 2 (WidgetCarManager.java:474, 726) |
| Since-reset km + consumption | card 18 `SelfResettingWidget`, `widget_self_resetting.xml` | same manager, "self" values |
| Tyre pressure/temp/warnings | card 3 `TyreWidget`, `widget_tyre.xml` | TPMS car properties |
| Remaining range (km to empty) | Not in this APK. No range/endurance field in `WidgetCarManager` or any widget | Elsewhere |
| Fuel tank level % | Not in this APK (only avg fuel consumption) | Elsewhere |

"Middle" of the bar is x ~1500-2700, which is widget slots 1-3. Every card, including Energy (2) and
Energy info (14), lives inside the same `rv_widget`, so the energy cards sit in whichever slot the card list puts them.

### 3. Any mode that hides only the middle?

No. Every switch in this APK works on the whole `rv_widget`, never on one slot:

- `showSmartScene`: 1 = row GONE, clock kept; 2 = row, clock, music GONE; any other value = restore
  (InstrumentPresentation.java:339-356). No value hides part of the row.
- Full-screen music (`onNeedFullScreen`, 204-224): hides the row and the clock and draws the music strip over
  1512-4032. That is worse, and only the media service triggers it.
- Nav card (`refreshNavLayout`, 265-283; `NaviItem.showTBT`): only toggles `nav_item`, never the row.
- Rear-mirror streaming (445-459), charging (407-420), edit mode (433-439): whole row.
- Card list: `changeWidget(int[])` (372-390) would render only the cards given, e.g. `[2,14]` gives Energy +
  Energy info in slots 1-2 (1500-2280), which is the middle, not the sides. The list only arrives through
  `ICarClusterListener.onClusterCardListChanged` from the theme service (InstrumentService.java:172-177).
  The client `ICarProThemeService` in this APK exposes getters only (`TRANSACTION_getClusterCardList` etc.,
  com/autolink/theme/ICarProThemeService.java:71-73). No broadcast or Settings key sets it. Changing it means the car
  Settings card editor: a persistent setting, and it still packs cards from the left starting at x=1500.
- `CARD_SWITCH` (InstrumentService.java:355-365 -> `leftButtonClick`/`rightButtonClick`, 296-319) rotates the
  in-memory order, non-persistent, but it comes from the cluster MCU (steering-wheel keys in edit mode), and all
  5 cards stay visible.

Layout limits: the row starts at fixed x=1500 and is LTR, so cards always fill from slot 1 (left of centre).
Even a 2-card list sits at 1500-2280, the exact area the shop app uses.

### 4. READY / P R N D / HEV text

Not drawn by this APK. No layout or string contains READY, a PRND gear strip or HEV
(grep of `res/layout`, `res/values/strings.xml`; the only matches are in `R.java` ids). Gear is read only inside
`EnergyFourWDWidget` (widget/d01/EnergyFourWDWidget.java:34-35, 97, 122) to pick front/rear motor graphics.
The left region 0-958 is empty in `activity_presentation_d01.xml`. That text comes from another layer: the
cluster/MCU render path or another system window on display 2. The same goes for range km and fuel level,
if the owner sees them there. `status=2` does not touch that layer.

### Best non-persistent way to free only the middle

Nothing in this APK does it. Options, best first:

1. **`status=2`, then redraw the cards the owner needs inside our own window on display 2.** Show SOC % and
   trip km at the edges our app controls, for example 3450-4032 where the clock was. Data: `BMS_SOCLIGHT`
   via the autolink CarManager (what WidgetCarManager uses), and trip km from the cluster int list, index 2.
   Range and fuel level are not in this APK and would need another source. This is non-persistent and the
   only way to get "middle free, energy kept". Re-send `status=2` after charging events (see section 4, item 1).
2. **`status=0` and put the shop app in a region the instrument app does not draw.** On this layout that is
   only 0-958 (left, may clash with READY/gear) and 3450-3602 (152px). Not useful for a map.
3. **Card editor in car Settings** (persistent, owner's choice): reduce the list to the cards he needs. They
   still occupy 1500-2280 (the middle), so this does not free the middle. Listed only to rule it out.
