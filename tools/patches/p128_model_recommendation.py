import pathlib
U='app/src/main/java/sk/perun/weather/ui/'
T='app/src/test/java/sk/perun/weather/ui/'
R='app/src/main/res/'
pathlib.Path(U+'ModelSpecs.kt').write_text(r'''package sk.perun.weather.ui

import sk.perun.weather.R
import kotlin.math.roundToInt

/**
 * What the source editor says about a forecast model: its finest grid in km, its forecast length in days, whether it is a
 * combination of models (seamless) and, for a regional model, a generous latitude-longitude box it may cover. The box
 * only preselects models; the availability check of the location decides. Values follow the Open-Meteo model table.
 */
internal data class ModelSpec(val km:Double,val days:Double,val seamless:Boolean=false,val box:List<Double>?=null) {
    val regional get()=box!=null
    fun covers(lat:Double,lon:Double)=box==null || (lat in box[0]..box[1] && lon in box[2]..box[3])
}

internal object ModelSpecs {
    private val Us=listOf(21.0,53.0,-134.0,-60.0)
    private val NorthAmerica=listOf(20.0,80.0,-170.0,-40.0)
    private val Canada=listOf(40.0,75.0,-145.0,-50.0)
    private val CanadaWest=listOf(45.0,62.0,-140.0,-110.0)
    private val Japan=listOf(20.0,48.0,120.0,152.0)
    private val Korea=listOf(31.0,40.0,122.0,133.0)
    private val Europe=listOf(27.0,72.0,-25.0,46.0)
    private val CentralEurope=listOf(43.0,58.0,-4.0,21.0)
    private val France=listOf(37.0,56.0,-12.0,16.0)
    private val Italy=listOf(35.0,48.0,5.0,20.0)
    private val Nordic=listOf(52.0,72.0,0.0,32.0)
    private val Netherlands=listOf(49.0,56.0,0.0,10.0)
    private val DmiEurope=listOf(35.0,75.0,-30.0,40.0)
    private val Uk=listOf(48.0,62.0,-12.0,4.0)
    private val Alps=listOf(41.0,51.0,0.0,17.0)
    private val Austria=listOf(43.0,51.0,7.0,19.0)
    private val AladinCe=listOf(41.0,56.0,2.0,28.0)
    private val Czechia=listOf(47.0,52.0,11.0,20.0)
    private val all:Map<String,ModelSpec> = mapOf(
        "ecmwf_ifs" to ModelSpec(9.0,15.0),
        "ecmwf_ifs025" to ModelSpec(25.0,15.0),
        "ecmwf_aifs025_single" to ModelSpec(25.0,15.0),
        "cma_grapes_global" to ModelSpec(15.0,10.0),
        "bom_access_global" to ModelSpec(15.0,10.0),
        "ncep_gfs_seamless" to ModelSpec(3.0,16.0,true),
        "ncep_gfs_global" to ModelSpec(13.0,16.0),
        "ncep_hrrr_conus" to ModelSpec(3.0,2.0,box=Us),
        "ncep_nbm_conus" to ModelSpec(3.0,11.0,box=Us),
        "ncep_aigfs025" to ModelSpec(25.0,16.0),
        "ncep_nam_conus" to ModelSpec(3.0,2.5,box=Us),
        "ncep_hgefs025_ensemble_mean" to ModelSpec(25.0,16.0),
        "jma_seamless" to ModelSpec(5.0,11.0,true),
        "jma_msm" to ModelSpec(5.0,4.0,box=Japan),
        "jma_gsm" to ModelSpec(55.0,11.0),
        "kma_seamless" to ModelSpec(1.5,12.0,true),
        "kma_ldps" to ModelSpec(1.5,2.0,box=Korea),
        "kma_gdps" to ModelSpec(13.0,12.0),
        "dwd_icon_seamless" to ModelSpec(2.2,7.5,true),
        "dwd_icon_global" to ModelSpec(11.0,7.5),
        "dwd_icon_global_native" to ModelSpec(13.0,7.5),
        "dwd_aicon_global_native" to ModelSpec(13.0,7.5),
        "dwd_icon_eu" to ModelSpec(7.0,5.0,box=Europe),
        "dwd_icon_eu_native" to ModelSpec(7.0,5.0,box=Europe),
        "dwd_icon_d2" to ModelSpec(2.2,2.0,box=CentralEurope),
        "dwd_icon_d2_native" to ModelSpec(2.2,2.0,box=CentralEurope),
        "dwd_icon_d2_ruc_native" to ModelSpec(2.2,0.5,box=CentralEurope),
        "cmc_gem_seamless" to ModelSpec(2.5,10.0,true),
        "cmc_gem_gdps" to ModelSpec(15.0,10.0),
        "cmc_gem_rdps" to ModelSpec(10.0,3.5,box=NorthAmerica),
        "cmc_gem_hrdps" to ModelSpec(2.5,2.0,box=Canada),
        "cmc_gem_hrdps_west" to ModelSpec(1.0,2.0,box=CanadaWest),
        "meteofrance_seamless" to ModelSpec(1.5,4.0,true),
        "meteofrance_arpege_world" to ModelSpec(25.0,4.0),
        "meteofrance_arpege_europe" to ModelSpec(10.0,4.0,box=Europe),
        "meteofrance_arome_france" to ModelSpec(2.5,2.0,box=France),
        "meteofrance_arome_france_hd" to ModelSpec(1.5,2.0,box=France),
        "italia_meteo_arpae_icon_2i" to ModelSpec(2.0,3.0,box=Italy),
        "metno_seamless" to ModelSpec(1.0,2.5,true),
        "metno_nordic" to ModelSpec(1.0,2.5,box=Nordic),
        "knmi_harmonie_arome_europe" to ModelSpec(5.5,2.5,box=Europe),
        "knmi_seamless" to ModelSpec(2.0,2.5,true),
        "knmi_harmonie_arome_netherlands" to ModelSpec(2.0,2.5,box=Netherlands),
        "dmi_seamless" to ModelSpec(2.0,2.5,true),
        "dmi_harmonie_arome_europe" to ModelSpec(2.0,2.5,box=DmiEurope),
        "ukmo_global_deterministic_10km" to ModelSpec(10.0,7.0),
        "ukmo_uk_deterministic_2km" to ModelSpec(2.0,5.0,box=Uk),
        "ukmo_seamless" to ModelSpec(2.0,7.0,true),
        "meteoswiss_icon_seamless" to ModelSpec(1.0,5.0,true),
        "meteoswiss_icon_ch2" to ModelSpec(2.0,5.0,box=Alps),
        "meteoswiss_icon_ch1" to ModelSpec(1.0,1.5,box=Alps),
        "geosphere_seamless" to ModelSpec(2.5,2.5,true),
        "geosphere_arome_austria" to ModelSpec(2.5,2.5,box=Austria),
        "chmi_aladin_seamless" to ModelSpec(1.0,3.0,true),
        "chmi_aladin_central_europe_2km" to ModelSpec(2.3,3.0,box=AladinCe),
        "chmi_aladin_cz_1km" to ModelSpec(1.0,3.0,box=Czechia),
    )
    fun of(id:String):ModelSpec? = all[id]
    /** Regional models whose box holds the place, the finest first. */
    fun regionalFor(lat:Double,lon:Double):List<LocationModelChoice> =
        LocationModelCatalogue.weather.filter { all[it.id]?.let { s -> s.regional && s.covers(lat,lon) }==true }.sortedBy { all.getValue(it.id).km }
    /** The global models and the combinations, the finest first. */
    fun global():List<LocationModelChoice> =
        LocationModelCatalogue.weather.filter { it.id!="best_match" && all[it.id]?.regional!=true }.sortedBy { all[it.id]?.km ?: 99.0 }
}

private fun modelNumber(v:Double):String = if (v==Math.floor(v)) v.toInt().toString() else String.format(appLocale(),"%.1f",v)
/** "2,2 km \u00B7 2 dni" or "kombin\u00E1cia modelov \u00B7 7 dn\u00ED"; null for a model without a spec. */
internal fun modelSpecText(id:String):String? {
    val s=ModelSpecs.of(id) ?: return null
    val days=uiQuantityText(R.plurals.model_days,s.days.roundToInt().coerceAtLeast(1),modelNumber(s.days))
    return if (s.seamless) uiText(R.string.model_spec_seamless,days) else uiText(R.string.model_spec,modelNumber(s.km),days)
}
''',encoding='utf-8')
sk=r'''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="model_spec">%1$s km · %2$s</string>
    <string name="model_spec_seamless">kombinácia modelov · %1$s</string>
    <string name="model_best_match_note">Kombinuje najvhodnejšie modely pre túto lokalitu</string>
    <string name="model_group_regional">Regionálne modely pre túto lokalitu</string>
    <string name="model_group_global">Globálne modely</string>
    <plurals name="model_days">
        <item quantity="one">%s deň</item>
        <item quantity="few">%s dni</item>
        <item quantity="many">%s dňa</item>
        <item quantity="other">%s dní</item>
    </plurals>
</resources>
'''
en=r'''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="model_spec">%1$s km · %2$s</string>
    <string name="model_spec_seamless">combination of models · %1$s</string>
    <string name="model_best_match_note">Combines the most suitable models for this location</string>
    <string name="model_group_regional">Regional models for this location</string>
    <string name="model_group_global">Global models</string>
    <plurals name="model_days">
        <item quantity="one">%s day</item>
        <item quantity="other">%s days</item>
    </plurals>
</resources>
'''
pathlib.Path(R+'values/strings_models.xml').write_text(sk,encoding='utf-8')
pathlib.Path(R+'values-en/strings_models.xml').write_text(en,encoding='utf-8')
p=pathlib.Path(U+'LocationSourceEditor.kt')
s=p.read_text(encoding='utf-8')
old=r'''                SourceSection.Weather->LocationModelCatalogue.weather.forEach {m->
                    SourceChoiceRow(m.label,weather==m.id,weather==m.id && weatherStatus==ModelStatus.Checking) {note=null;weather=m.id;controller.check(m.id,false)}
                }'''
new=r'''                SourceSection.Weather->{
                    // Regional models that may cover the place are checked when the list opens; those without data here are left out.
                    val regional=remember(key) {ModelSpecs.regionalFor(location.latitude,location.longitude)}
                    LaunchedEffect(key) {regional.forEach {controller.check(it.id,false)}}
                    LocationModelCatalogue.weather.firstOrNull {it.id=="best_match"}?.let {m->
                        ModelChoiceRow(m.label,uiText(R.string.model_best_match_note),weather==m.id,weather==m.id && weatherStatus==ModelStatus.Checking) {note=null;weather=m.id;controller.check(m.id,false)}
                    }
                    val shown=regional.filter {controller.statusOf(it.id)!=ModelStatus.NoData}
                    if(shown.isNotEmpty()) ModelGroupHeading(uiText(R.string.model_group_regional))
                    shown.forEach {m->
                        ModelChoiceRow(m.label,modelSpecText(m.id),weather==m.id,controller.statusOf(m.id)==ModelStatus.Checking) {note=null;weather=m.id;controller.check(m.id,false)}
                    }
                    ModelGroupHeading(uiText(R.string.model_group_global))
                    ModelSpecs.global().forEach {m->
                        ModelChoiceRow(m.label,modelSpecText(m.id),weather==m.id,weather==m.id && weatherStatus==ModelStatus.Checking) {note=null;weather=m.id;controller.check(m.id,false)}
                    }
                }'''
assert s.count(old)==1,s.count(old)
s=s.replace(old,new)
anchor=r'''@Composable private fun SourceChoiceRow('''
assert s.count(anchor)==1
s=s.replace(anchor,r'''/** A model with its grid and forecast length under the name. */
@Composable private fun ModelChoiceRow(label:String,detail:String?,selected:Boolean,busy:Boolean,onSelect:()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=52.dp).clickable(role=Role.RadioButton,onClick=onSelect),verticalAlignment=Alignment.CenterVertically) {
        RadioButton(selected=selected,onClick=null,colors=RadioButtonDefaults.colors(selectedColor=EditorAccent,unselectedColor=EditorMuted))
        Column(Modifier.weight(1f).padding(start=8.dp,top=4.dp,bottom=4.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(label,color=EditorText)
            detail?.let {Text(it,color=EditorMuted,fontSize=12.sp)}
        }
        if(busy) CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp,color=EditorAccent)
    }
}
@Composable private fun ModelGroupHeading(text:String) {
    Text(text,Modifier.padding(top=14.dp,bottom=4.dp),color=EditorMuted,fontSize=12.sp,fontWeight=FontWeight.Bold)
}
'''+anchor)
p.write_text(s,encoding='utf-8')
pathlib.Path(T+'ModelSpecsTest.kt').write_text(r'''package sk.perun.weather.ui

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
''',encoding='utf-8')
print('p128 applied')
