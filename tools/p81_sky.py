def transform(s):
    start=s.index('        val jd=time.epochSecond')
    end=s.index('        return SkyPoint(',start)
    body=s[start:end]
    a=s.index('        val t=',s.index('private fun altitude('))
    b=s.index('        val h=',a)
    sid=s[a:b].replace('+lon)',')')
    assert 'moonDec=' in body and 'sidereal=' in sid
    return s[:start]+'''        val (jd,sunRa,sunDec,moonRa,moonDec,elongation)=coordinates(time)
'''+s[end:].rstrip()[:-1]+'''
    private data class Coordinates(val jd:Double,val sunRa:Double,val sunDec:Double,val moonRa:Double,val moonDec:Double,val elongation:Double)
    private fun coordinates(time:Instant):Coordinates {
'''+body+'''        return Coordinates(jd,sunRa,sunDec,moonRa,moonDec,elongation)
    }
    data class World(val sunLat:Double,val sunLon:Double,val moonLat:Double,val moonLon:Double,val waxing:Boolean) {
        private val dec=Math.toRadians(sunLat)
        private val vertical=sin(dec)
        private val horizontal=cos(dec)
        private val threshold=sin(Math.toRadians(-0.833))
        fun night(lat:Double,lon:Double):Boolean {
            val phi=Math.toRadians(lat)
            return sin(phi)*vertical+cos(phi)*horizontal*cos(Math.toRadians(lon-sunLon)) < threshold
        }
    }
    fun world(time:Instant):World {
        val (jd,sunRa,sunDec,moonRa,moonDec,elongation)=coordinates(time)
'''+sid+'''        fun longitude(ra:Double)=norm(ra-sidereal+180.0)-180.0
        return World(sunDec,longitude(sunRa),moonDec,longitude(moonRa),elongation<180.0)
    }
}
'''
