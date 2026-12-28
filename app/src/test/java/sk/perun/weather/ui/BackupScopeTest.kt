package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupScopeTest {
    @Test fun settingsAreKept() {
        assertTrue(backupKeeps("perun_locations","locations"))
        assertTrue(backupKeeps("perun_widgets","bg_17"))
        assertTrue(backupKeeps("perun_widget_day","rows_17"))
        assertTrue(backupKeeps("perun_notifications","rules"))
        assertTrue(backupKeeps("perun_background","intervalMinutes"))
        // The rules and the nearby events settings stay.
        assertTrue(backupKeeps("perun_notifications","enabled"))
        assertTrue(backupKeeps("perun_notifications","alertLocations"))
        assertTrue(backupKeeps("perun_events","lightningMinutes"))
        assertTrue(backupKeeps("perun_events","fireDays"))
        assertTrue(backupKeeps("perun_events","showFires"))
    }

    @Test fun notificationStateIsLeftOut() {
        // What was already announced: earthquakes, fires, and per rule and place the hold flag, the storm and the danger day.
        assertFalse(backupKeeps("perun_notifications","nearbyQuakes"))
        assertFalse(backupKeeps("perun_notifications","nearbyFires"))
        assertFalse(backupKeeps("perun_notifications","nearbyGdacs"))
        assertFalse(backupKeeps("perun_notifications","rule_1733490000000_nbl_48.15,17.11"))
        assertFalse(backupKeeps("perun_notifications","rule_1733490000000_nbd_48.15,17.11"))
        assertFalse(backupKeeps("perun_notifications","rule_1733490000000_48.15,17.11"))
    }

    @Test fun autoBackupLeavesOutTheSameStores() {
        val xml=sequenceOf(java.io.File("src/main/res/xml/data_extraction_rules.xml"),java.io.File("app/src/main/res/xml/data_extraction_rules.xml")).first { it.exists() }.readText()
        fun excluded(section: String)=Regex("<$section>(.*?)</$section>",RegexOption.DOT_MATCHES_ALL).find(xml)!!.groupValues[1]
            .let { Regex("""<exclude domain="sharedpref" path="([a-z_]+)\.xml" />""").findAll(it).map { m -> m.groupValues[1] }.toSet() }
        assertEquals(BackupSkipStores,excluded("cloud-backup"))
        assertEquals(BackupSkipStores,excluded("device-transfer"))
        val manifest=sequenceOf(java.io.File("src/main/AndroidManifest.xml"),java.io.File("app/src/main/AndroidManifest.xml")).first { it.exists() }.readText()
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
    }

    @Test fun cachesAndStateAreLeftOut() {
        assertFalse(backupKeeps("perun_widget_alerts","gps"))
        assertFalse(backupKeeps("perun_model_availability","x"))
        assertFalse(backupKeeps("perun_current_location","fixTime"))
        assertFalse(backupKeeps(WidgetBackup.PendingStore,"pending"))
        assertFalse(backupKeeps("perun_background","lastSuccess"))
        assertFalse(backupKeeps("perun_notifications","sentAlerts"))
        assertFalse(backupKeeps("perun_widget_day","date_17"))
        assertFalse(backupKeeps("perun_widget_day","at_17"))
        assertFalse(backupKeeps("perun_forecast","owm_api_key"))
        assertFalse(backupKeeps("other","x"))
    }

    @Test fun widgetKindsHaveTheirStores() {
        assertTrue(WidgetBackup.storeOf("CompactWidget")=="perun_widgets")
        assertTrue(WidgetBackup.storeOf("DayHoursWidget")=="perun_widget_day")
        assertTrue(WidgetBackup.storeOf("SkyWidget")=="perun_widget_sky")
    }
}
