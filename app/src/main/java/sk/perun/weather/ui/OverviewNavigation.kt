package sk.perun.weather.ui

import androidx.compose.runtime.staticCompositionLocalOf

internal data class OverviewNavigation(
    val openForecast: (String) -> Unit,
    // The "perun_alert" target (AlertsNavigation.kt): a warning, "danger:<date>" or null for the remembered tab.
    val openAlerts: (String?) -> Unit,
    val openSunMoon: () -> Unit = {},
    val openMarine: (String) -> Unit = {},
    val openAir: (String) -> Unit = {},
)
internal val LocalOverviewNavigation = staticCompositionLocalOf { OverviewNavigation({}, {}) }
