package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GdacsAreaTest {
    @Test fun theAffectedAreaIsReadAndThePointLeftOut() {
        val g="""{"features":[{"geometry":{"type":"Point","coordinates":[1,2]},"properties":{"Class":"Point_Centroid"}},{"geometry":{"type":"Polygon","coordinates":[[[10.0,20.0],[11.0,20.0],[11.0,21.0],[10.0,20.0]]]},"properties":{"Class":"Poly_Affected"}}]}"""
        assertEquals(listOf(listOf(20.0 to 10.0,20.0 to 11.0,21.0 to 11.0,20.0 to 10.0)),parseGdacsArea(g))
    }
    @Test fun aMultiPolygonGivesOneRingPerPart() {
        val g="""{"features":[{"geometry":{"type":"MultiPolygon","coordinates":[[[[10.0,20.0],[11.0,20.0],[11.0,21.0],[10.0,20.0]]],[[[30.0,40.0],[31.0,40.0],[31.0,41.0],[32.0,41.0],[30.0,40.0]]]]},"properties":{"Class":"Poly_Affected"}}]}"""
        assertEquals(2,parseGdacsArea(g).size)
    }
    @Test fun otherClassesGiveNothing() {
        val g="""{"features":[{"geometry":{"type":"Polygon","coordinates":[[[10.0,20.0],[11.0,20.0],[11.0,21.0],[10.0,20.0]]]},"properties":{"Class":"Poly_Global"}}]}"""
        assertEquals(emptyList<List<Pair<Double,Double>>>(),parseGdacsArea(g))
    }
    @Test fun aBigRingIsSimplified() {
        val ring=(0 until 1000).map { i -> val a=2*Math.PI*i/1000; 10+Math.cos(a)*0.5 to 20+Math.sin(a)*0.5 }.let { it+it.first() }
        val out=simplifyGdacsRing(ring)
        assertTrue(out.size<=250)
        assertEquals(out.first(),out.last())
    }
    @Test fun theRingsSurviveTheDisk() {
        val a=listOf(listOf(1.0 to 2.0,3.0 to 4.0,5.0 to 6.0,1.0 to 2.0))
        assertEquals(a,decodeGdacsRings(org.json.JSONArray(encodeGdacsRings(a).toString())))
    }
}
