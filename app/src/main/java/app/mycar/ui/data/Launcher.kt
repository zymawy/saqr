package app.mycar.ui.data

import app.mycar.core.AppComponent

const val MAX_RECENTS = 3

/**
 * The launcher's app row: the user's pins in their order, then the most recent other apps.
 * [recentPackages] is newest first. System apps, uninstalled apps and anything already pinned are left out.
 */
fun launcherRow(pins: List<AppComponent>, recentPackages: List<String>, apps: List<CarApp>, maxRecents: Int = MAX_RECENTS): List<CarApp> {
    val usable = apps.filter { it.installed }
    val pinned = pins.mapNotNull { pin -> usable.firstOrNull { it.component == pin } }.distinctBy { it.id }.take(MAX_PINS)
    val taken = pinned.map { it.component.packageName }.toSet()
    val recents = recentPackages.distinct().filterNot { it in taken }
        .mapNotNull { name -> usable.firstOrNull { it.component.packageName == name && !it.system } }
        .take(maxRecents)
    return pinned + recents
}
