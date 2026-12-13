package sk.perun.weather.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsDetailsTest {
    private fun event(type: GdacsType)=GdacsEvent(type,type.code+":1",1L,GdacsLevel.Green,"X","",0.0,0.0,Instant.EPOCH,Instant.EPOCH,null,null,true,null,0.0,0.0)
    private val track=listOf(listOf(1.0 to 2.0,3.0 to 4.0))
    private val points=listOf(GdacsTrackPoint(1.0,2.0,Instant.EPOCH,true,false),GdacsTrackPoint(3.0,4.0,Instant.EPOCH.plusSeconds(3600),true,true))
    @Test fun aCycloneIsCompleteWithItsTrackAndItsPoints() {
        val tc=event(GdacsType.Cyclone)
        assertFalse(GdacsDetails.complete(tc,GdacsDetail(exposed=5)))
        assertFalse(GdacsDetails.complete(tc,GdacsDetail(track=track)))
        assertFalse(GdacsDetails.complete(tc,GdacsDetail(points=points)))
        assertTrue(GdacsDetails.complete(tc,GdacsDetail(track=track,points=points)))
        assertTrue(GdacsDetails.complete(event(GdacsType.Volcano),GdacsDetail(vei=3)))
    }
}
