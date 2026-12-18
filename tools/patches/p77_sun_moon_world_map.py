import sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,n=1):
    s=load(path)
    if new and new in s and old not in new: return
    k=s.count(old)
    if k!=n: errors.append('%s: expected %d, found %d: %s'%(path,n,k,old[:100])); return
    files[path]=s.replace(old,new)
def create(path,content):
    files[path]=content

# 1. Update strings_sun_moon_extra.xml
edit("app/src/main/res/values/strings_sun_moon_extra.xml",
    "</resources>",
    '''    <string name="sky_map_title" formatted="false">"Svetová mapa dňa a noci"</string>
    <string name="sky_mode_map" formatted="false">"Zobraziť mapu dňa a noci"</string>
    <string name="sky_mode_chart" formatted="false">"Zobraziť graf výšky na oblohe"</string>
</resources>''')

# 2. Add subsolar, sublunar, terminatorLat to SunMoonMath.kt
edit("app/src/main/java/sk/perun/weather/ui/SunMoonMath.kt",
    "    fun phaseName(index:Int)=",
    '''    /** Subsolar point at [time]: latitude (declination) and longitude in degrees. */
    fun subsolar(time: Instant): Pair<Double, Double> {
        val jd = time.epochSecond / 86400.0 + 2440587.5; val t = (jd - 2451545.0) / 36525.0; val eps = rad(23.439281)
        val mean = rad(norm(357.52911 + 35999.05029 * t))
        val solarLon = rad(norm(280.46646 + 36000.76983 * t + (1.914602 - .004817 * t) * sin(mean) + .019993 * sin(2 * mean)))
        val sunRa = norm(deg(atan2(cos(eps) * sin(solarLon), cos(solarLon))))
        val sunDec = deg(asin(sin(eps) * sin(solarLon)))
        val gmst = norm(280.46061837 + 360.98564736629 * (jd - 2451545.0) + .000387933 * t * t - t * t * t / 38710000.0)
        var sunLon = norm(sunRa - gmst)
        if (sunLon > 180.0) sunLon -= 360.0
        return sunDec to sunLon
    }
    /** Sublunar point at [time]: latitude (declination), longitude and illumination percentage. */
    fun sublunar(time: Instant): Triple<Double, Double, Int> {
        val jd = time.epochSecond / 86400.0 + 2440587.5; val t = (jd - 2451545.0) / 36525.0; val eps = rad(23.439281)
        val lp = norm(218.3164477 + 481267.88123421 * t)
        val d = rad(norm(297.8501921 + 445267.1114034 * t)); val m = rad(norm(357.5291092 + 35999.0502909 * t))
        val p = rad(norm(134.9633964 + 477198.8675055 * t)); val f = rad(norm(93.2720950 + 483202.0175233 * t))
        val ml = lp + 6.289 * sin(p) - 1.274 * sin(2 * d - p) + .658 * sin(2 * d) - .186 * sin(m) - .059 * sin(2 * p - 2 * d) - .057 * sin(p - 2 * d + m) + .053 * sin(p + 2 * d) + .046 * sin(2 * d - m) + .041 * sin(p - m) - .035 * sin(d) - .031 * sin(p + m)
        val mb = rad(5.128 * sin(f) + .281 * sin(p + f) - .278 * sin(f - p) - .173 * sin(2 * d - f) + .055 * sin(2 * d + f - p) + .046 * sin(2 * d - f - p) + .033 * sin(f + 2 * p))
        val lr = rad(norm(ml))
        val moonRa = norm(deg(atan2(sin(lr) * cos(eps) - tan(mb) * sin(eps), cos(lr))))
        val moonDec = deg(asin(sin(mb) * cos(eps) + cos(mb) * sin(eps) * sin(lr)))
        val gmst = norm(280.46061837 + 360.98564736629 * (jd - 2451545.0) + .000387933 * t * t - t * t * t / 38710000.0)
        var moonLon = norm(moonRa - gmst)
        if (moonLon > 180.0) moonLon -= 360.0
        val elongation = norm(ml - norm(280.4665 + 36000.7698 * t))
        val illum = ((1 - cos(rad(elongation))) / 2 * 100).roundToInt().coerceIn(0, 100)
        return Triple(moonDec, moonLon, illum)
    }
    /** Latitude of the day/night terminator at longitude [lon] for a given subsolar point. */
    fun terminatorLat(lon: Double, sunLat: Double, sunLon: Double): Double {
        val hour = rad(lon - sunLon)
        val tanDec = tan(rad(sunLat))
        if (abs(tanDec) < 1e-6) return if (cos(hour) >= 0) 90.0 else -90.0
        return deg(atan(-cos(hour) / tanDec)).coerceIn(-89.9, 89.9)
    }
    fun phaseName(index:Int)=''')

# 3. Insert mode button and conditional display in SunMoonScreen.kt
edit("app/src/main/java/sk/perun/weather/ui/SunMoonScreen.kt",
    "    var picker by remember { mutableStateOf(false) }",
    '''    var picker by remember { mutableStateOf(false) }
    var showMap by remember { mutableStateOf(false) }
    var mapOffsetSec by remember { mutableLongStateOf(0L) }''')

edit("app/src/main/java/sk/perun/weather/ui/SunMoonScreen.kt",
    "    SkyChart(zone,l,now,startSec,{ seconds->startSec=(startSec+seconds).coerceIn(minSec,maxSec) },cursor,{ cursor=it },span)",
    '''    if (!showMap) {
        SkyChart(zone,l,now,startSec,{ seconds->startSec=(startSec+seconds).coerceIn(minSec,maxSec) },cursor,{ cursor=it },span)
    } else {
        val mapTime = remember(date, mapOffsetSec, zone) { date.atStartOfDay(zone).toInstant().plusSeconds(mapOffsetSec) }
        SunMoonMapCard(
            location = l,
            time = mapTime,
            zone = zone,
            onTimeShift = { shift -> mapOffsetSec = (mapOffsetSec + shift).coerceIn(0L, 86399L) },
        )
    }''')

edit("app/src/main/java/sk/perun/weather/ui/SunMoonScreen.kt",
    '''        Box(Modifier.height(48.dp).clip(pill).background(SkyPanel).border(1.dp,SkyGrid,pill).clickable(role=Role.Button,onClickLabel=uiText(R.string.ui_dnesok_e2299229),onClick={ choose(today()) }).padding(horizontal=18.dp),contentAlignment=Alignment.Center) { Text(uiText(R.string.ui_teraz_6172392c),color=SkyBlue,fontSize=14.sp,fontWeight=FontWeight.SemiBold) }''',
    '''        Box(Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(SkyPanel).border(1.dp,SkyGrid,androidx.compose.foundation.shape.CircleShape).clickable(role=Role.Button,onClickLabel=uiText(if (showMap) R.string.sky_mode_chart else R.string.sky_mode_map),onClick={ showMap = !showMap }),contentAlignment=Alignment.Center) {
            Icon(if (showMap) PerunIcons.Chart else PerunIcons.Map,contentDescription=uiText(if (showMap) R.string.sky_mode_chart else R.string.sky_mode_map),tint=SkyBlue,modifier=Modifier.size(22.dp))
        }
        Box(Modifier.height(48.dp).clip(pill).background(SkyPanel).border(1.dp,SkyGrid,pill).clickable(role=Role.Button,onClickLabel=uiText(R.string.ui_dnesok_e2299229),onClick={ choose(today()); mapOffsetSec = (now - today().atStartOfDay(zone).toEpochSecond()).coerceIn(0L, 86399L) }).padding(horizontal=18.dp),contentAlignment=Alignment.Center) { Text(uiText(R.string.ui_teraz_6172392c),color=SkyBlue,fontSize=14.sp,fontWeight=FontWeight.SemiBold) }''')

if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for x in errors: print(' -',x)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\\n') as fh: fh.write(s)
    print('wrote',path)
