import pathlib
B='app/src/main/java/sk/perun/weather/ui/'
def rep(name,pairs):
    p=pathlib.Path(B+name)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(name,n,old[:80])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
    print('patched',name)
TIP=(
    '    val sunDate=w.time.toLocalDate()\n'
    '    val sunToday=remember(sunDate,w.zone,w.latitude,w.longitude) { skySunDay(sunDate,w.zone,w.latitude,w.longitude) }\n'
    '    val sunBefore=remember(sunDate,w.zone,w.latitude,w.longitude) { skySunDay(sunDate.minusDays(1),w.zone,w.latitude,w.longitude) }\n'
    '    val sunKnown=sunToday.seconds>=0 && sunBefore.seconds>=0\n'
    '    val sunChange=if(sunKnown) sunToday.seconds-sunBefore.seconds else 0L\n'
    '    val sunSpan=uiText(R.string.sky_min_s,abs(sunChange)/60,abs(sunChange)%60)\n'
    '    val sunTip=when { !sunKnown->uiText(R.string.sky_day_change_unknown);sunChange>0->uiText(R.string.sky_tip_day_longer)+" · +"+sunSpan;sunChange<0->uiText(R.string.sky_tip_day_shorter)+" · −"+sunSpan;else->uiText(R.string.sky_tip_day_same) }\n'
)
rep('SunMoonScreen.kt',[
    ('private data class SkySunDay(','internal data class SkySunDay('),
    ('private fun skySunDay(','internal fun skySunDay('),
])
rep('Overview.kt',[
    ('uiText(R.string.ui_teraz_e6989b57)+w.time.format(DateTimeFormatter.ofPattern("HH:mm")),null)','sunTip,null)'),
    ('    val specs=listOf(',TIP+'    val specs=listOf('),
])
