package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSpecsTest : ResourceStringsTestBase() {
    private val ids get()=LocationModelCatalogue.weather.map { it.id }.filter { it!="best_match" }

    @Test fun everyModelHasItsSpec() {
        assertEquals(emptyList<String>(),ids.filter { ModelSpecs.of(it)==null })
        assertTrue(ids.all { ModelSpecs.of(it)!!.hours>0 })
    }

    @Test fun regionalModelsOfAPlace() {
        val bratislava=ModelSpecs.regionalFor(48.15,17.11).map { it.id }
        assertTrue("dwd_icon_d2" in bratislava); assertTrue("chmi_aladin_central_europe_2km" in bratislava)
        assertFalse("ncep_hrrr_conus" in bratislava); assertFalse("jma_msm" in bratislava)
        assertTrue("ncep_hrrr_conus" in ModelSpecs.regionalFor(40.7,-74.0).map { it.id })
        val km=bratislava.map { ModelSpecs.of(it)!!.km }
        assertEquals(km.sorted(),km)
    }

    @Test fun modelsNoLongerUpdatedAreNeverRecommended() {
        val stale=ids.filter { ModelSpecs.of(it)!!.stale }
        assertTrue("geosphere_arome_austria" in stale)
        assertTrue(stale.none { it in ModelSpecs.regionalFor(48.15,17.11).map { m->m.id } })
        val global=ModelSpecs.global(48.15,17.11).map { it.id }
        assertTrue("geosphere_arome_austria" in global)
        assertEquals(global.filter { it in stale },global.takeLast(stale.size).filter { it in stale })
    }

    @Test fun everyModelIsInExactlyOneSection() {
        val regional=ModelSpecs.regionalFor(49.06,20.30).map { it.id }
        val global=ModelSpecs.global(49.06,20.30).map { it.id }
        assertTrue(regional.intersect(global.toSet()).isEmpty())
        assertEquals(ids.toSet(),(regional+global).toSet())
        assertTrue("ncep_hrrr_conus" in global)
    }

    @Test fun newModelsAreKnown() {
        assertFalse("ncep_rrfs_conus" in ModelSpecs.regionalFor(48.15,17.11).map { it.id })
        assertTrue("ncep_rrfs_conus" in ModelSpecs.global(48.15,17.11).map { it.id })
        assertTrue("ncep_rrfs_conus" in ModelSpecs.regionalFor(40.7,-74.0).map { it.id })
        assertTrue("geosphere_claef_austria" in ModelSpecs.regionalFor(48.15,17.11).map { it.id })
        assertFalse("geosphere_arome_austria" in ModelSpecs.regionalFor(48.15,17.11).map { it.id })
    }

    @Test fun infoForBestMatchAndCombinations() {
        assertTrue(modelInfoText("best_match")!!.isNotBlank())
        assertEquals(emptyList<String>(),ids.filter { ModelSpecs.of(it)!!.seamless && !it.startsWith("kma") && modelInfoText(it)==null })
        assertEquals(null,modelInfoText("ecmwf_ifs"))
    }

    @Test fun specTextHasHoursAndDays() {
        assertTrue(modelSpecText("dwd_icon_d2_ruc_native")!!.contains("27"))
        assertTrue(modelSpecText("ecmwf_ifs")!!.contains("15"))
        assertTrue(modelSpecText("geosphere_arome_austria")!!.isNotBlank())
    }
}
