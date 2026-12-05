package sk.perun.weather.ui

import java.time.LocalDate

/*
 * Where an entry point opens the Alerts screen. The "perun_alert" extra (and the Now screen) carries one of:
 *  - "nearby:<id>"   the Nearby events tab with that event opened ("nearby:" alone: just the tab),
 *  - "danger:<date>" the Alerts tab, the fire danger section with that day opened ("danger:" alone: the section),
 *  - "warnings:"     just the Alerts tab (the summary notification),
 *  - anything else   the Alerts tab with that warning opened (its alertRef),
 *  - blank or none   the remembered tab, nothing opened (bottom bar, shortcut, widget).
 */
internal const val DangerFocusPrefix="danger:"
internal const val WarningsTabFocus="warnings:"

/** The opened fire danger day; [tick] makes two taps on the same day two targets. */
internal data class DangerFocus(val day: LocalDate?,val tick: Long)

/** The resolved target: the tab and at most one item to open; [explicit] is false when the remembered tab applies. */
internal data class AlertsTarget(val tab: Int,val alert: String?=null,val nearby: String?=null,val danger: Boolean=false,val dangerDay: LocalDate?=null,val explicit: Boolean=true)

internal fun alertsTarget(extra: String?,remembered: Int): AlertsTarget {
    val e=extra?.trim().orEmpty()
    return when {
        e.isEmpty() ->AlertsTarget(remembered.coerceIn(0,1),explicit=false)
        e.startsWith(NearbyFocusPrefix) ->AlertsTarget(1,nearby=e.removePrefix(NearbyFocusPrefix).ifBlank { null })
        e.startsWith(DangerFocusPrefix) ->AlertsTarget(0,danger=true,dangerDay=runCatching { LocalDate.parse(e.removePrefix(DangerFocusPrefix)) }.getOrNull())
        e==WarningsTabFocus ->AlertsTarget(0)
        else ->AlertsTarget(0,alert=e)
    }
}

/**
 * The tab of the Alerts screen: the [remembered] preference and a temporary [override] from an explicit target.
 * A target shows its tab without writing the preference; the preference changes only by the user's own choice
 * (a tab tap, the bottom bar while on the screen) or after staying on the targeted tab ([onDwell]).
 */
internal data class AlertsTabState(val remembered: Int,val override: Int?=null) {
    val shown: Int get()=override ?: remembered
    fun onTarget(t: AlertsTarget): AlertsTabState = copy(override=t.tab.takeIf { t.explicit && it!=remembered })
    /** The bottom bar: on the Alerts screen it switches the shown tab and keeps it; from elsewhere it opens the remembered one. */
    fun onNavTap(onAlerts: Boolean): AlertsTabState = if (onAlerts) AlertsTabState(1-shown) else copy(override=null)
    fun onTab(tab: Int): AlertsTabState = AlertsTabState(tab.coerceIn(0,1))
    fun onDwell(): AlertsTabState = override?.let { AlertsTabState(it) } ?: this
}

/** How long the targeted tab has to stay on screen (app in the foreground) before it becomes the remembered one. */
internal const val AlertsTabDwellMillis=15_000L
