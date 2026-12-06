package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AlertsNavigationTest {
    @Test fun targetsFromExtras() {
        // No target: the remembered tab, nothing opened.
        for (r in 0..1) {
            assertEquals(AlertsTarget(r,explicit=false),alertsTarget(null,r))
            assertEquals(AlertsTarget(r,explicit=false),alertsTarget("  ",r))
        }
        // A warning: the Alerts tab whatever was remembered.
        assertEquals(AlertsTarget(0,alert="cap|123"),alertsTarget("cap|123",1))
        // A nearby event, or the nearby summary (just the tab).
        assertEquals(AlertsTarget(1,nearby="us7000abc"),alertsTarget(NearbyFocusPrefix+"us7000abc",0))
        assertEquals(AlertsTarget(1),alertsTarget(NearbyFocusPrefix,0))
        // The warning summary: just the Alerts tab.
        assertEquals(AlertsTarget(0),alertsTarget(WarningsTabFocus,1))
        // Fire danger: the Alerts tab, its section and day; a bad or missing date still opens the section.
        assertEquals(AlertsTarget(0,danger=true,dangerDay=LocalDate.of(2026,7,14)),alertsTarget(DangerFocusPrefix+"2026-07-14",1))
        assertEquals(AlertsTarget(0,danger=true),alertsTarget(DangerFocusPrefix,1))
        assertEquals(AlertsTarget(0,danger=true),alertsTarget(DangerFocusPrefix+"x",0))
        // Every target names one thing at most.
        listOf("cap|1",NearbyFocusPrefix+"a",DangerFocusPrefix+"2026-07-14",WarningsTabFocus).map { alertsTarget(it,0) }.forEach { t ->
            assertTrue(listOfNotNull(t.alert,t.nearby,if (t.danger) "d" else null).size<=1)
        }
    }

    @Test fun explicitTargetOverridesWithoutWritingTheRememberedTab() {
        val nearbyRemembered=AlertsTabState(1)
        val warning=nearbyRemembered.onTarget(alertsTarget("cap|1",1))
        assertEquals(0,warning.shown); assertEquals(1,warning.remembered)
        // Staying there makes it the remembered tab.
        assertEquals(AlertsTabState(0),warning.onDwell())
        // A tab tap is the user's choice: written, override gone.
        assertEquals(AlertsTabState(1),warning.onTab(1)); assertEquals(AlertsTabState(0),warning.onTab(0))
        // The bottom bar on the Alerts screen switches from the shown tab and keeps it.
        assertEquals(AlertsTabState(1),warning.onNavTap(true))
        // The bottom bar from elsewhere opens the remembered tab.
        assertEquals(AlertsTabState(1),warning.onNavTap(false))
        // A target on the remembered tab needs no override; a target without one clears it.
        assertNull(AlertsTabState(0).onTarget(alertsTarget("cap|1",0)).override)
        assertNull(warning.onTarget(alertsTarget(null,1)).override)
        // Two targets in a row: the second wins.
        val second=warning.onTarget(alertsTarget(NearbyFocusPrefix+"x",1))
        assertEquals(1,second.shown); assertNull(second.override)
        val third=AlertsTabState(0).onTarget(alertsTarget(NearbyFocusPrefix+"x",0)).onTarget(alertsTarget(DangerFocusPrefix+"2026-07-14",0))
        assertEquals(0,third.shown); assertNull(third.override)
        // Without an override the dwell changes nothing.
        assertEquals(AlertsTabState(1),AlertsTabState(1).onDwell())
        assertFalse(AlertsTabDwellMillis<5_000)
    }
}
