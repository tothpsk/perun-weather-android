import pathlib
U='app/src/main/java/sk/perun/weather/ui/'
T='app/src/test/java/sk/perun/weather/ui/'
R='app/src/main/res/'
def sub(path,old,new,n=1):
    p=pathlib.Path(path);s=p.read_text(encoding='utf-8')
    assert s.count(old)==n,(path,old,s.count(old))
    p.write_text(s.replace(old,new),encoding='utf-8')
sub(U+'LocationModelCatalogue.kt','        ncep_hrrr_conus|NCEP HRRR CONUS\n','        ncep_hrrr_conus|NCEP HRRR CONUS\n        ncep_rrfs_north_america|NCEP RRFS North America\n        ncep_rrfs_conus|NCEP RRFS CONUS\n')
sub(U+'LocationModelCatalogue.kt','        geosphere_arome_austria|GeoSphere AROME Austria\n','        geosphere_arome_austria|GeoSphere AROME Austria\n        geosphere_claef_austria|GeoSphere C-LAEF Austria\n')
sub(U+'ModelSpecs.kt','    private val Austria=listOf(43.0,51.0,7.0,19.0)\n','    private val Austria=listOf(43.0,51.0,7.0,19.0)\n    private val AlpeAdria=listOf(42.0,51.0,5.0,21.0)\n')
sub(U+'ModelSpecs.kt','        "jma_seamless" to s(264),\n','        "ncep_rrfs_north_america" to r(13.0,84,NorthAmerica),\n        "ncep_rrfs_conus" to r(3.0,84,Us),\n        "jma_seamless" to s(264),\n')
sub(U+'ModelSpecs.kt','        "geosphere_seamless" to s(360),\n','        "geosphere_seamless" to s(360),\n        "geosphere_claef_austria" to r(1.0,60,AlpeAdria),\n')
p=pathlib.Path(U+'ModelSpecs.kt')
p.write_text(p.read_text(encoding='utf-8')+r'''
/** The (i) text of a model: how best_match works, or what a seamless model is a combination of; null when there is none. */
internal fun modelInfoText(id:String):String? = when(id) {
    "best_match"->uiText(R.string.model_info_best_match)
    "dwd_icon_seamless"->uiText(R.string.model_info_icon)
    "ncep_gfs_seamless"->uiText(R.string.model_info_gfs)
    "jma_seamless"->uiText(R.string.model_info_jma)
    "cmc_gem_seamless"->uiText(R.string.model_info_gem)
    "meteofrance_seamless"->uiText(R.string.model_info_meteofrance)
    "metno_seamless"->uiText(R.string.model_info_metno)
    "knmi_seamless"->uiText(R.string.model_info_knmi)
    "dmi_seamless"->uiText(R.string.model_info_dmi)
    "ukmo_seamless"->uiText(R.string.model_info_ukmo)
    "meteoswiss_icon_seamless"->uiText(R.string.model_info_meteoswiss)
    "geosphere_seamless"->uiText(R.string.model_info_geosphere)
    "chmi_aladin_seamless"->uiText(R.string.model_info_chmi)
    else->null
}
''',encoding='utf-8')
sk='''    <string name="model_info_best_match">Predvolený výber Open-Meteo. Základ tvoria globálne modely ICON, GFS a ECMWF IFS; podľa polohy sa pridajú jemnejšie regionálne modely, napríklad ICON EU a ICON-D2 v strednej Európe. Pre každú veličinu a hodinu platí najjemnejší dostupný model. Ak údaj nemá, doplní ho hrubší model s plynulým prechodom. Perun rovnako dopĺňa veličiny, ktoré vybraný model nemá, z Best match.</string>
    <string name="model_info_icon">Kombinuje ICON Global (13 km), ICON EU (6,5 km) a ICON-D2 (2,1 km, v strednej Európe aj s RUC). Pre každú hodinu platí najjemnejší dostupný model.</string>
    <string name="model_info_gfs">NOAA GFS (13 km) doplnený jemnejšími modelmi NOAA pre Severnú Ameriku. Inde platí GFS.</string>
    <string name="model_info_jma">JMA GSM (55 km, globálny) a MSM (5 km, Japonsko a Kórea).</string>
    <string name="model_info_gem">Globálny a regionálne modely kanadskej služby GEM spojené do jednej predpovede.</string>
    <string name="model_info_meteofrance">Globálny ARPEGE spojený s vysoko rozlíšeným AROME.</string>
    <string name="model_info_metno">MET Nordic (1 km) na prvých 2,5 dňa, potom ECMWF IFS HRES (9 km) až do 15 dní.</string>
    <string name="model_info_knmi">HARMONIE AROME od KNMI (Holandsko a Belgicko 2 km, Európa 5,5 km) na 2,5 dňa, potom ECMWF IFS HRES (9 km).</string>
    <string name="model_info_dmi">HARMONIE AROME od DMI (2 km) na 2,5 dňa, potom ECMWF IFS HRES (9 km).</string>
    <string name="model_info_ukmo">UKMO Global (10 km) spojený s modelom UKV (2 km) pre Spojené kráľovstvo a Írsko.</string>
    <string name="model_info_meteoswiss">MeteoSwiss ICON CH1 (1 km) a ICON CH2 (2 km).</string>
    <string name="model_info_geosphere">C-LAEF AlpeAdria (1 km) na 2,5 dňa, potom ECMWF IFS HRES (9 km).</string>
    <string name="model_info_chmi">ALADIN ČHMÚ: česká doména (1 km), stredoeurópska (2,3 km) a po 3 dňoch ECMWF IFS HRES (9 km).</string>
</resources>'''
en='''    <string name="model_info_best_match">The default Open-Meteo selection. The base is made of the global models ICON, GFS and ECMWF IFS; finer regional models are added by location, for example ICON EU and ICON-D2 in Central Europe. For each variable and hour the finest available model applies. Where it has no value, a coarser model fills in with a smooth transition. Perun likewise fills in from Best match the variables that the chosen model lacks.</string>
    <string name="model_info_icon">Combines ICON Global (13 km), ICON EU (6.5 km) and ICON-D2 (2.1 km, with RUC in Central Europe). For each hour the finest available model applies.</string>
    <string name="model_info_gfs">NOAA GFS (13 km) completed with finer NOAA models for North America. Elsewhere GFS applies.</string>
    <string name="model_info_jma">JMA GSM (55 km, global) and MSM (5 km, Japan and Korea).</string>
    <string name="model_info_gem">The global and regional models of the Canadian GEM service combined into one forecast.</string>
    <string name="model_info_meteofrance">The global ARPEGE combined with the high-resolution AROME.</string>
    <string name="model_info_metno">MET Nordic (1 km) for the first 2.5 days, then ECMWF IFS HRES (9 km) up to 15 days.</string>
    <string name="model_info_knmi">KNMI HARMONIE AROME (Netherlands and Belgium 2 km, Europe 5.5 km) for 2.5 days, then ECMWF IFS HRES (9 km).</string>
    <string name="model_info_dmi">DMI HARMONIE AROME (2 km) for 2.5 days, then ECMWF IFS HRES (9 km).</string>
    <string name="model_info_ukmo">UKMO Global (10 km) combined with the UKV model (2 km) for the United Kingdom and Ireland.</string>
    <string name="model_info_meteoswiss">MeteoSwiss ICON CH1 (1 km) and ICON CH2 (2 km).</string>
    <string name="model_info_geosphere">C-LAEF AlpeAdria (1 km) for 2.5 days, then ECMWF IFS HRES (9 km).</string>
    <string name="model_info_chmi">CHMI ALADIN: the Czech domain (1 km), the Central European domain (2.3 km) and, after 3 days, ECMWF IFS HRES (9 km).</string>
</resources>'''
sub(R+'values/strings_models.xml','</resources>',sk)
sub(R+'values-en/strings_models.xml','</resources>',en)
E=U+'LocationSourceEditor.kt'
sub(E,'private fun ModelChoiceRow(label:String,detail:String?,selected:Boolean,busy:Boolean,onSelect:()->Unit) {','private fun ModelChoiceRow(label:String,detail:String?,selected:Boolean,busy:Boolean,info:String?=null,onSelect:()->Unit) {')
sub(E,'        if(busy) CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp,color=EditorAccent)\n    }\n}\n@Composable private fun ModelGroupHeading','        if(info!=null) SettingsInfo(info)\n        if(busy) CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp,color=EditorAccent)\n    }\n}\n@Composable private fun ModelGroupHeading')
sub(E,'weather==m.id && weatherStatus==ModelStatus.Checking) {note=null;weather=m.id;controller.check(m.id,false)}','weather==m.id && weatherStatus==ModelStatus.Checking,modelInfoText(m.id)) {note=null;weather=m.id;controller.check(m.id,false)}',2)
sub(T+'ModelSpecsTest.kt','    @Test fun specTextHasHoursAndDays() {',r'''    @Test fun newModelsAreKnown() {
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

    @Test fun specTextHasHoursAndDays() {''')
print('p130 applied')
