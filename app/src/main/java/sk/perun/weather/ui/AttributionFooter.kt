package sk.perun.weather.ui

import sk.perun.weather.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/** A source named in the footer line: label and the page it opens. */
internal data class FooterSource(val label:String,val url:String)
internal const val EffisLicence="https://forest-fire.emergency.copernicus.eu/about-effis/data-license"
/**
 * The sources of the footer line of a screen, in this order: Open-Meteo when the screen shows its data, MeteoAlarm
 * when it shows MeteoAlarm alerts, EFFIS when it shows the EFFIS fire danger. Short names only, so the line stays
 * short; the licences and full credits (CC BY 4.0, EUMETNET, the EFFIS credit) are in the More sheet.
 */
internal fun footerSources(openMeteo:Boolean,meteoAlarm:Boolean,effis:Boolean,noaa:Boolean=false):List<FooterSource> = listOfNotNull(
    FooterSource("Open-Meteo","https://open-meteo.com/").takeIf { openMeteo },
    FooterSource("MeteoAlarm","https://meteoalarm.org/en/live/").takeIf { meteoAlarm },
    FooterSource("EFFIS",EffisLicence).takeIf { effis },
    FooterSource("NOAA SWPC","https://www.swpc.noaa.gov/").takeIf { noaa },
)

/**
 * Packs items of the given widths into centred lines no wider than [max]: a separator of [sep] goes between items on
 * one line, an item that does not fit starts a new line (no separator at the line ends). Returns the indices per line.
 */
internal fun footerLines(widths:List<Int>,sep:Int,max:Int):List<List<Int>> {
    val lines=mutableListOf<MutableList<Int>>();var used=0
    widths.forEachIndexed { i,w ->
        val line=lines.lastOrNull()
        if(line!=null && used+sep+w<=max) { line+=i;used+=sep+w } else { lines+=mutableListOf(i);used=w }
    }
    return lines
}

// meteoAlarm: the screen shows MeteoAlarm alerts for this place; openMeteo: it shows Open-Meteo data (on the Alerts
// screen only with the local estimates); effis: it shows the EFFIS fire danger (Alerts, the Now tile).
@Composable internal fun AttributionFooter(note:String?=null,meteoAlarm:Boolean=false,openMeteo:Boolean=true,effis:Boolean=false,noaa:Boolean=false,naturalEarth:Boolean=false) {
    val uri=LocalUriHandler.current
    var open by remember { mutableStateOf(false) }
    if(note!=null) Text(note,Modifier.fillMaxWidth().padding(top=8.dp),color=ForecastMuted,fontSize=12.sp,textAlign=TextAlign.Center)
    val earth=FooterSource(uiText(R.string.sky_credit),"https://www.naturalearthdata.com/downloads/110m-physical-vectors/")
    val sources=footerSources(openMeteo,meteoAlarm,effis,noaa)+if(naturalEarth) listOf(earth) else emptyList()
    // The sources and More flow as one centred line and wrap at the separators onto as many lines as needed.
    FooterLine(sources.size+1,Modifier.fillMaxWidth().padding(vertical=8.dp)) {
        sources.forEach { f ->
            Text(f.label,Modifier.clickable { uri.openUri(f.url) }.padding(vertical=8.dp),color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
        }
        Text(uiText(R.string.ui_viac_66c91b9a),Modifier.clickable { open=true }.padding(vertical=8.dp),color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
        repeat(sources.size) { Text(" · ",Modifier.padding(vertical=8.dp),color=ForecastMuted,fontSize=12.sp) }
    }
    if(open) AlertDialog(
        onDismissRequest={open=false},
        containerColor=Color(0xFF202833),
        titleContentColor=Color(0xFFE8EAF0),
        textContentColor=ForecastMuted,
        title={Text(uiText(R.string.ui_zdroje_udajov_dbbe1dcb))},
        text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(18.dp)) {
            if(naturalEarth) SourceEntry(uiText(R.string.sky_map_title),uiText(R.string.sky_earth_full),earth.url)
            SourceEntry(uiText(R.string.ui_aktualne_pocasie_e2638e4d),"Open-Meteo (CC BY 4.0)","https://open-meteo.com/")
            SourceEntry(uiText(R.string.ui_predpoved_20fdfd9d),"Open-Meteo (CC BY 4.0)","https://open-meteo.com/")
            SourceEntry(uiText(R.string.ui_kvalita_ovzdusia_08946dda),"Open-Meteo · CAMS/Copernicus","https://open-meteo.com/en/docs/air-quality-api")
            SourceEntry(uiText(R.string.ui_pel_ca4a713f),"Open-Meteo · CAMS/Copernicus","https://open-meteo.com/en/docs/air-quality-api")
            SourceEntry(uiText(R.string.ui_nowcast_zrazok_753057c8),uiText(R.string.ui_librewxr_zaloha_open_meteo_91902c11),"https://librewxr.net/")
            SourceEntry(uiText(R.string.ui_burkove_bunky_a_blesky_cc129d3b),"LibreWXR","https://librewxr.net/")
            SourceEntry(uiText(R.string.ui_vystrahy_d88f15ec),"EUMETNET – MeteoAlarm","https://meteoalarm.org/en/live/")
            Text(uiText(R.string.sources_meteoalarm_delay),fontSize=12.sp)
            SourceEntry(uiText(R.string.sources_alert_areas),uiText(R.string.sources_alert_areas_credit),"https://github.com/NiklasJordan/meteoalarm")
            SourceEntry(uiText(R.string.ui_vystrahy_dalsi_zdroj_foss_predvoleny_96081ceb),"KDE FOSS Public Alert Server","https://alerts.kde.org/")
            SourceEntry(uiText(R.string.ui_vystrahy_dalsi_zdroj_volitelny_9b32d6b9),"LibreWXR","https://librewxr.net/")
            Text(uiText(R.string.ui_vystrahy_doplnaju_aj_lokalne_odhady_z_predpovede_lokalny_o_cfa8a6ab),fontSize=12.sp)
            SourceEntry(uiText(R.string.tile_aurora),"NOAA Space Weather Prediction Center","https://www.swpc.noaa.gov/")
            SourceEntry(uiText(R.string.sources_effis),"$EffisCredit (CC BY 4.0)",EffisLicence)
            // Satellite fires: Sentinel-3 detections come through EFFIS, VIIRS and MODIS from NASA FIRMS.
            Text(sentinelCreditText(LocalDate.now().year),fontSize=12.sp)
            SourceEntry(uiText(R.string.sources_firms),"$FirmsSource (LANCE)",FirmsSite)
            Text(FirmsAcknowledgement,fontSize=12.sp)
            Text(uiText(R.string.ui_contains_modified_copernicus_atmosphere_monitoring_service_d82a97ef, LocalDate.now().year),fontSize=12.sp)
            Text(uiText(R.string.ui_europska_komisia_ani_ecmwf_nezodpovedaju_za_pouzitie_infor_85a94267),fontSize=12.sp)
            SourceEntry(uiText(R.string.ui_licencia_udajov_open_meteo_5b91d58f),"Creative Commons Attribution 4.0","https://creativecommons.org/licenses/by/4.0/")
        }},
        confirmButton={TextButton(onClick={open=false}) {Text(uiText(R.string.ui_zavriet_7c32fd0b),color=Color(0xFF4FC3F7))}},
    )
}

// The first [count] children are the items, the rest the separators (one fewer). Items are packed by footerLines and
// every line is centred; an item wider than the screen wraps inside itself, so nothing is ever clipped.
@Composable private fun FooterLine(count:Int,modifier:Modifier,content:@Composable ()->Unit) {
    Layout(content=content,modifier=modifier) { measurables,constraints->
        val width=if(constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val loose=constraints.copy(minWidth=0,minHeight=0)
        val items=measurables.take(count).map { it.measure(loose) }
        val seps=measurables.drop(count).map { it.measure(loose) }
        val sepWidth=seps.firstOrNull()?.width ?: 0
        val lines=footerLines(items.map { it.width },sepWidth,width)
        var sepIndex=0
        val rows=lines.map { line -> line to line.drop(1).map { seps[sepIndex++] } }
        val rowWidth={ line:List<Int> -> line.sumOf { items[it].width }+sepWidth*(line.size-1) }
        val heights=rows.map { (line,s) -> maxOf(line.maxOf { items[it].height },s.maxOfOrNull { it.height } ?: 0) }
        val w=if(constraints.hasBoundedWidth) width else lines.maxOfOrNull(rowWidth) ?: 0
        layout(w,heights.sum()) {
            var y=0
            rows.forEachIndexed { r,(line,s) ->
                val h=heights[r];var x=((w-rowWidth(line))/2).coerceAtLeast(0)
                line.forEachIndexed { k,i ->
                    if(k>0) { val sp=s[k-1];sp.placeRelative(x,y+(h-sp.height)/2);x+=sp.width }
                    val it=items[i];it.placeRelative(x,y+(h-it.height)/2);x+=it.width
                }
                y+=h
            }
        }
    }
}

@Composable private fun SourceEntry(title:String,label:String,url:String) {
    val uri=LocalUriHandler.current
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(title,color=Color(0xFFE8EAF0),fontSize=14.sp)
        Text(label,Modifier.clickable { uri.openUri(url) },fontSize=12.sp,color=ForecastMuted,textDecoration=TextDecoration.Underline)
    }
}
