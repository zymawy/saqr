package app.mycar.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.cardata.FuelGrade
import app.mycar.core.WheelAction
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McField
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.McSwitch
import app.mycar.ui.components.Muted
import app.mycar.ui.components.Pill
import app.mycar.ui.components.SegOption
import app.mycar.ui.components.Segmented
import app.mycar.ui.components.T
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.MAX_PINS
import app.mycar.ui.data.MIN_PINS
import app.mycar.ui.data.PinChange
import app.mycar.ui.data.Settings
import app.mycar.ui.data.Wallpaper
import app.mycar.ui.data.label
import app.mycar.ui.data.stepPrice
import app.mycar.ui.data.togglePin
import app.mycar.ui.format.DistUnit
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.format.PressUnit
import app.mycar.ui.format.TempUnit
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.menu.MenuSide
import app.mycar.ui.theme.AccentChoices
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import java.math.BigDecimal

/** Two scrolling columns: identity, look and menu on the reading side; units, fuel, button and system toggles beside it. */
@Composable
fun SettingsScreen(deps: AppDeps, settings: Settings, apps: List<CarApp>, onHideButton: () -> Unit) {
    val set = deps.settings::update
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(26.dp)) {
            IdentityCard(settings, set)
            LookCard(settings, set)
            MenuCard(settings, apps, set)
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(26.dp)) {
            UnitsCard(settings, set)
            FuelPriceCard(settings, set)
            FloatingButtonCard(deps, onHideButton)
            SystemTogglesCard(settings, set)
            GesturesCard(deps)
            deps.previewLongBar?.let { preview ->
                LongBarSettingsCard(
                    settings.longBar, settings.longBarZoom, preview,
                    save = { region -> set { it.copy(longBar = region) } },
                    saveZoom = { zoom -> set { it.copy(longBarZoom = zoom) } },
                )
            }
            deps.wheelButtons?.let { controls ->
                WheelButtonsCard(controls, settings.wheelActions) { code, action ->
                    set { current ->
                        val actions = if (action == WheelAction.NONE) current.wheelActions - code
                        else current.wheelActions + (code to action)
                        current.copy(wheelActions = actions)
                    }
                }
            }
            deps.shizuku?.let { ShizukuSettingsCard(it) }
        }
    }
}

@Composable
internal fun SettingsCard(title: String, sub: String? = null, content: @Composable () -> Unit) {
    McCard {
        T(title, style = McType.h2)
        if (sub != null) Muted(sub)
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingRow(label: String, content: @Composable () -> Unit) {
    FlowRow(
        Modifier.heightIn(min = 84.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        T(label, Modifier.width(250.dp), style = McType.bodyBold)
        content()
    }
}

@Composable
private fun IdentityCard(settings: Settings, set: ((Settings) -> Settings) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    val toast = LocalToast.current
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            // Keep read access across restarts where the picker allows it.
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            set { it.copy(photoUri = uri.toString(), wallpaper = Wallpaper.PHOTO) }
        }
    }
    SettingsCard(t("My car")) {
        SettingRow(t("Car nickname")) {
            McField(settings.nickname.get(lang), { text ->
                set { it.copy(nickname = if (lang == Lang.AR) it.nickname.copy(ar = text) else it.nickname.copy(en = text)) }
            }, Modifier.width(420.dp), label = t("Car nickname"))
        }
        SettingRow(t("App name")) {
            McField(settings.appName.get(lang), { text ->
                set { it.copy(appName = if (lang == Lang.AR) it.appName.copy(ar = text) else it.appName.copy(en = text)) }
            }, Modifier.width(420.dp), label = t("App name"))
        }
        SettingRow(t("Home background")) {
            val photo = settings.wallpaper == Wallpaper.PHOTO && settings.photoUri != null
            Segmented(listOf(SegOption(t("Gradient")), SegOption(t("My photo"))), if (photo) 1 else 0, { i ->
                // "My photo" with nothing chosen yet stays on the gradient until a photo is picked below.
                set { it.copy(wallpaper = if (i == 1 && it.photoUri != null) Wallpaper.PHOTO else Wallpaper.GRADIENT) }
            }, label = t("Home background"))
            val noPicker = tr("No photo picker on this system", lang)
            McButton(t("Choose photo"), {
                try {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } catch (_: ActivityNotFoundException) {
                    toast(noPicker)
                }
            }, icon = McIcon.IMAGE)
        }
    }
}

@Composable
private fun LookCard(settings: Settings, set: ((Settings) -> Settings) -> Unit) {
    val c = Mc.colors
    SettingsCard(t("Look")) {
        SettingRow(t("Theme colour")) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AccentChoices.forEachIndexed { i, argb ->
                    val on = settings.accent == argb
                    val name = "${t("Theme colour")} ${i + 1}"
                    Box(
                        Modifier.size(84.dp).clip(CircleShape).background(Color(argb)).border(6.dp, if (on) c.text else Color.Transparent, CircleShape)
                            .clickable(role = Role.RadioButton) { set { it.copy(accent = argb) } }.semantics { contentDescription = name },
                        contentAlignment = Alignment.Center,
                    ) { if (on) Ic(McIcon.CHECK, 36.dp, tint = Color(0xFF111111)) }
                }
            }
        }
        SettingRow(t("Mode")) {
            Segmented(listOf(SegOption(t("Dark"), McIcon.MOON), SegOption(t("Light"), McIcon.SUN)), if (settings.dark) 0 else 1, { i -> set { it.copy(dark = i == 0) } }, label = t("Mode"))
        }
        SettingRow(t("Language")) {
            Segmented(listOf(SegOption("English"), SegOption("العربية")), settings.lang.ordinal, { i -> set { it.copy(lang = Lang.entries[i]) } }, label = t("Language"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuCard(settings: Settings, apps: List<CarApp>, set: ((Settings) -> Settings) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    val toast = LocalToast.current
    SettingsCard(t("Floating launcher")) {
        SettingRow(t("Side")) {
            Segmented(listOf(SegOption(t("Left")), SegOption(t("Right"))), settings.menuSide.ordinal, { i -> set { it.copy(menuSide = MenuSide.entries[i]) } }, label = t("Menu side"))
        }
        SettingRow(t("Dim behind menu")) {
            McSwitch(settings.dimBehindMenu, t("Dim behind menu"), { set { it.copy(dimBehindMenu = !it.dimBehindMenu) } })
        }
        SettingRow(t("Pinned apps")) {
            Pill("${settings.pins.ordered.size} / $MAX_PINS")
            Muted(t("Choose 4 to 6"))
        }
        val tooFew = tr("Keep at least 4 pinned apps", lang)
        val tooMany = tr("At most 6 pinned apps", lang)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            apps.filter { it.installed && !it.system }.forEach { app ->
                val on = app.component in settings.pins.ordered
                val shape = RoundedCornerShape(40.dp)
                Row(
                    Modifier.heightIn(min = 76.dp).clip(shape).background(if (on) c.accent.copy(alpha = 0.18f) else c.surface2)
                        .border(3.dp, if (on) c.accent else c.line, shape)
                        .clickable(role = Role.Checkbox) {
                            when (val change = settings.togglePin(app.component)) {
                                is PinChange.Changed -> set { change.settings }
                                PinChange.TooFew -> toast(tooFew)
                                PinChange.TooMany -> toast(tooMany)
                            }
                        }
                        .padding(start = 10.dp, end = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app, 56.dp)
                    T(app.name.get(lang), style = McType.label, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun UnitsCard(settings: Settings, set: ((Settings) -> Settings) -> Unit) {
    val units = settings.units
    SettingsCard(t("Units")) {
        SettingRow(t("Distance")) {
            Segmented(listOf(SegOption(t("km")), SegOption(t("mi"))), units.dist.ordinal, { i -> set { it.copy(units = units.copy(dist = DistUnit.entries[i])) } }, label = t("Distance"))
        }
        SettingRow(t("Temperature")) {
            Segmented(listOf(SegOption("°C"), SegOption("°F")), units.temp.ordinal, { i -> set { it.copy(units = units.copy(temp = TempUnit.entries[i])) } }, label = t("Temperature"))
        }
        SettingRow(t("Tire pressure")) {
            Segmented(listOf(SegOption(t("bar")), SegOption(t("psi")), SegOption(t("kPa"))), units.press.ordinal, { i -> set { it.copy(units = units.copy(press = PressUnit.entries[i])) } }, label = t("Tire pressure"))
        }
    }
}

@Composable
private fun FuelPriceCard(settings: Settings, set: ((Settings) -> Settings) -> Unit) {
    val fmt = LocalFmt.current
    SettingsCard(t("Fuel price")) {
        FuelGrade.entries.forEach { grade ->
            SettingRow(grade.label) {
                Stepper(
                    "${fmt.n((settings.prices[grade] ?: BigDecimal.ZERO).toDouble(), 2)} ${t("SAR/L")}",
                    "${grade.label} -0.01", "${grade.label} +0.01",
                    onDown = { set { it.stepPrice(grade, up = false) } },
                    onUp = { set { it.stepPrice(grade, up = true) } },
                )
            }
        }
        SettingRow(t("Default grade")) {
            Segmented(FuelGrade.entries.map { SegOption(it.label) }, settings.grade.ordinal, { i -> set { it.copy(grade = FuelGrade.entries[i]) } }, label = t("Default grade"))
        }
    }
}

/** Minus, value, plus. Both buttons are 72 targets. */
@Composable
internal fun Stepper(value: String, downLabel: String, upLabel: String, onDown: () -> Unit, onUp: () -> Unit, enabled: Boolean = true) {
    val c = Mc.colors
    val shape = RoundedCornerShape(22.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(Triple("-", downLabel, onDown), Triple("+", upLabel, onUp)).forEachIndexed { i, (sign, label, action) ->
            if (i == 1) T(value, Modifier.width(260.dp), style = McType.h1.copy(fontSize = 40.sp), align = TextAlign.Center, color = if (enabled) c.text else c.muted, maxLines = 1)
            Box(
                Modifier.size(72.dp).clip(shape).background(c.surface2).border(2.dp, c.line, shape)
                    .clickable(enabled, role = Role.Button, onClick = action).semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) { T(sign, style = McType.h1.copy(fontSize = 44.sp), color = if (enabled) c.text else c.muted) }
        }
    }
}
