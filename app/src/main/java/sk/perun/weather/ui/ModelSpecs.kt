package sk.perun.weather.ui

import sk.perun.weather.R

/**
 * What the source editor says about a forecast model: its grid in km, the forecast length in hours, whether it is a
 * combination of models (seamless), whether it is no longer updated and, for a regional model, a generous
 * latitude-longitude box. The box only orders the candidates; the availability check of the location decides.
 * Values follow the model pages of the Open-Meteo documentation.
 */
internal data class ModelSpec(val km:Double,val hours:Int,val seamless:Boolean=false,val box:List<Double>?=null,val stale:Boolean=false) {
    val regional get()=box!=null
    fun covers(lat:Double,lon:Double)=box==null || (lat in box[0]..box[1] && lon in box[2]..box[3])
}

internal object ModelSpecs {
    private val Us=listOf(21.0,53.0,-134.0,-60.0)
    private val NorthAmerica=listOf(20.0,90.0,-170.0,-40.0)
    private val Canada=listOf(40.0,75.0,-145.0,-50.0)
    private val CanadaWest=listOf(45.0,62.0,-140.0,-110.0)
    private val JapanKorea=listOf(20.0,48.0,120.0,152.0)
    private val Korea=listOf(31.0,40.0,122.0,133.0)
    private val Europe=listOf(27.0,72.0,-25.0,46.0)
    private val CentralEurope=listOf(43.0,58.0,-4.0,21.0)
    private val France=listOf(37.0,56.0,-12.0,16.0)
    private val SouthEurope=listOf(33.0,48.0,-5.0,22.0)
    private val Nordic=listOf(52.0,72.0,0.0,32.0)
    private val Netherlands=listOf(49.0,56.0,0.0,10.0)
    private val DmiEurope=listOf(35.0,75.0,-30.0,40.0)
    private val Uk=listOf(48.0,62.0,-12.0,4.0)
    private val Alps=listOf(41.0,51.0,0.0,17.0)
    private val Austria=listOf(43.0,51.0,7.0,19.0)
    private val AlpeAdria=listOf(42.0,51.0,5.0,21.0)
    private val AladinCe=listOf(41.0,56.0,2.0,28.0)
    private val Czechia=listOf(47.0,52.0,11.0,20.0)
    private fun r(km:Double,hours:Int,box:List<Double>?=null,stale:Boolean=false)=ModelSpec(km,hours,false,box,stale)
    private fun s(hours:Int,stale:Boolean=false)=ModelSpec(0.0,hours,true,null,stale)
    private val all:Map<String,ModelSpec> = mapOf(
        "ecmwf_ifs" to r(9.0,360),
        "ecmwf_ifs025" to r(25.0,360),
        "ecmwf_aifs025_single" to r(28.0,360),
        "cma_grapes_global" to r(15.0,240),
        "bom_access_global" to r(15.0,240,stale=true),
        "ncep_gfs_seamless" to s(384),
        "ncep_gfs_global" to r(13.0,384),
        "ncep_hrrr_conus" to r(3.0,18,Us),
        "ncep_nbm_conus" to r(2.5,264,Us),
        "ncep_aigfs025" to r(25.0,384),
        "ncep_nam_conus" to r(3.0,60,Us,true),
        "ncep_hgefs025_ensemble_mean" to r(25.0,240),
        "ncep_rrfs_north_america" to r(13.0,84,NorthAmerica),
        "ncep_rrfs_conus" to r(3.0,84,Us),
        "jma_seamless" to s(264),
        "jma_msm" to r(5.0,96,JapanKorea),
        "jma_gsm" to r(55.0,264),
        "kma_seamless" to s(288,true),
        "kma_ldps" to r(1.5,48,Korea,true),
        "kma_gdps" to r(13.0,288,stale=true),
        "dwd_icon_seamless" to s(180),
        "dwd_icon_global" to r(13.0,180),
        "dwd_icon_global_native" to r(13.0,180),
        "dwd_aicon_global_native" to r(13.0,180),
        "dwd_icon_eu" to r(6.5,120,Europe),
        "dwd_icon_eu_native" to r(6.5,120,Europe),
        "dwd_icon_d2" to r(2.1,48,CentralEurope),
        "dwd_icon_d2_native" to r(2.1,48,CentralEurope),
        "dwd_icon_d2_ruc_native" to r(2.1,27,CentralEurope),
        "cmc_gem_seamless" to s(240),
        "cmc_gem_gdps" to r(15.0,240),
        "cmc_gem_rdps" to r(10.0,84,NorthAmerica),
        "cmc_gem_hrdps" to r(2.5,48,Canada),
        "cmc_gem_hrdps_west" to r(1.0,48,CanadaWest),
        "meteofrance_seamless" to s(96),
        "meteofrance_arpege_world" to r(25.0,96),
        "meteofrance_arpege_europe" to r(11.0,96,Europe),
        "meteofrance_arome_france" to r(2.5,48,France),
        "meteofrance_arome_france_hd" to r(1.5,48,France),
        "italia_meteo_arpae_icon_2i" to r(2.0,72,SouthEurope),
        "metno_seamless" to s(360),
        "metno_nordic" to r(1.0,60,Nordic),
        "knmi_harmonie_arome_europe" to r(5.5,60,Europe),
        "knmi_seamless" to s(360),
        "knmi_harmonie_arome_netherlands" to r(2.0,60,Netherlands),
        "dmi_seamless" to s(360),
        "dmi_harmonie_arome_europe" to r(2.0,60,DmiEurope),
        "ukmo_global_deterministic_10km" to r(10.0,168),
        "ukmo_uk_deterministic_2km" to r(2.0,48,Uk),
        "ukmo_seamless" to s(168),
        "meteoswiss_icon_seamless" to s(120),
        "meteoswiss_icon_ch2" to r(2.0,120,Alps),
        "meteoswiss_icon_ch1" to r(1.0,33,Alps),
        "geosphere_seamless" to s(360),
        "geosphere_claef_austria" to r(1.0,60,AlpeAdria),
        "geosphere_arome_austria" to r(2.5,60,Austria,true),
        "chmi_aladin_seamless" to s(360),
        "chmi_aladin_central_europe_2km" to r(2.3,72,AladinCe),
        "chmi_aladin_cz_1km" to r(1.0,72,Czechia),
    )
    fun of(id:String):ModelSpec? = all[id]
    /** Models that are no longer updated go last, combinations after single models, finer grids first. */
    private fun order(id:String):Double {
        val s=all[id] ?: return 9999.0
        return (if(s.stale) 10000.0 else 0.0)+(if(s.seamless) 500.0 else s.km)
    }
    /** Regional models whose box holds the place and which are still updated, the finest first. */
    fun regionalFor(lat:Double,lon:Double):List<LocationModelChoice> =
        LocationModelCatalogue.weather.filter { all[it.id]?.let { s -> s.regional && !s.stale && s.covers(lat,lon) }==true }.sortedBy { order(it.id) }
    /** Everything else except best_match, still selectable by hand. */
    fun global(lat:Double,lon:Double):List<LocationModelChoice> {
        val regional=regionalFor(lat,lon).map { it.id }.toSet()
        return LocationModelCatalogue.weather.filter { it.id!="best_match" && it.id !in regional }.sortedBy { order(it.id) }
    }
}

private fun modelNumber(v:Double):String = if (v==Math.floor(v)) v.toInt().toString() else String.format(java.util.Locale.getDefault(),"%.1f",v)
/** "2,1 km · 27 h", "kombinácia modelov · 15 dní", with "neaktualizuje sa" for a model that is no longer updated; null without a spec. */
internal fun modelSpecText(id:String):String? {
    val s=ModelSpecs.of(id) ?: return null
    val length=if (s.hours<=72) uiText(R.string.model_hours,s.hours) else { val d=s.hours/24; uiQuantityText(R.plurals.model_days,d,d) }
    val base=if (s.seamless) uiText(R.string.model_spec_seamless,length) else uiText(R.string.model_spec,modelNumber(s.km),length)
    return if (s.stale) base+" · "+uiText(R.string.model_stale) else base
}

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
