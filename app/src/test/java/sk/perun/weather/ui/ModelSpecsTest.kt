package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSpecsTest {
    @Test fun everyModelHasItsSpec() {
        assertEquals(emptyList<String>(),LocationModelCatalogue.weather.map { it.id }.filter { it!="best_match" && ModelSpecs.of(it)==null })
    }

    @Test fun regionalModelsOfAPlace() {
        val bratislava=ModelSpecs.regionalFor(48.15,17.11).map { it.id }
        assertTrue("dwd_icon_d2" in bratislava); assertTrue("chmi_aladin_central_europe_2km" in bratislava)
        assertFalse("ncep_hrrr_conus" in bratislava); assertFalse("jma_msm" in bratislava)
        assertTrue("ncep_hrrr_conus" in ModelSpecs.regionalFor(40.7,-74.0).map { it.id })
        val km=bratislava.map { ModelSpecs.of(it)!!.km }
        assertEquals(km.sorted(),km)
    }

    @Test fun globalModelsAreTheRest() {
        val g=ModelSpecs.global().map { it.id }
        assertFalse("best_match" in g); assertFalse("dwd_icon_d2" in g); assertTrue("ecmwf_ifs" in g); assertTrue("dwd_icon_seamless" in g)
        assertEquals(LocationModelCatalogue.weather.size-1,g.size+LocationModelCatalogue.weather.count { ModelSpecs.of(it.id)?.regional==true })
    }
}
