package sk.perun.weather.ui

import sk.perun.weather.R

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val AuroraChannel="perun_aurora"

// The hours of the next 24 with a chance to see the aurora (the Kp of NOAA reaches what the place needs, it is dark and the sky is not overcast), with their Kp.
private class AuroraNight(val zone:ZoneId,val hours:Map<Long,Int>)

private fun auroraChanceHours(l:Location,model:String,now:Instant):AuroraNight? {
    val kp=loadKp(now) ?: return null
    val series=SixDayWidgets.loadSeries(l,model)
    val cloud=series.of("cloud_cover")
    val need=neededKp(l.latitude,l.longitude)
    val to=now.epochSecond+24*3600
    val out=LinkedHashMap<Long,Int>()
    series.times.forEachIndexed { i,t ->
        if(t+3600<=now.epochSecond || t>=to) return@forEachIndexed
        val point=kp.at(Instant.ofEpochSecond(t)) ?: return@forEachIndexed
        val sun=runCatching { SunMoonMath.position(Instant.ofEpochSecond(t),l.latitude,l.longitude).sun }.getOrDefault(0.0)
        val k=kpInt(point.kp)
        if(auroraBlock(k,need,sun,cloud[i])==null) out[t]=k
    }
    return AuroraNight(series.zone,out)
}

/**
 * One notification for the next night with a chance to see the aurora, at most once a night and place. Called for every place the
 * background refresh loads, when the notification is on and the aurora source of the place is on.
 */
@SuppressLint("MissingPermission")
internal suspend fun checkAurora(c:Context,l:Location,p:SharedPreferences) {
    val source=LocationSourceStore(c).read(l)
    if(!auroraEnabled(l,source) || !Notifier.permitted(c)) return
    val found=try { withContext(Dispatchers.IO) { auroraChanceHours(l,source.weatherModel,Instant.now()) } } catch(e:CancellationException) { throw e } catch(e:Exception) { null } ?: return
    val first=found.hours.keys.minOrNull() ?: return
    fun night(t:Long)=Instant.ofEpochSecond(t).atZone(found.zone).minusHours(12).toLocalDate()
    val id=night(first).toString()
    val key=BackgroundRefresh.locationKey(l)
    val stored="auroraNight."+key
    if(p.getString(stored,null)==id) return
    val mine=found.hours.filterKeys { night(it).toString()==id }.toSortedMap()
    val windows=mutableListOf<Pair<Long,Long>>()
    for(t in mine.keys) { val w=windows.lastOrNull(); if(w!=null && w.second==t) windows[windows.lastIndex]=w.first to t+3600 else windows+=t to t+3600 }
    val f=DateTimeFormatter.ofPattern("HH:mm")
    fun clock(t:Long,end:Boolean)=Instant.ofEpochSecond(t).atZone(found.zone).format(f).let { if(end && it=="00:00") "24:00" else it }
    val times=windows.take(3).joinToString(", ") { (a,b) -> clock(a,false)+"–"+clock(b,true) }+(if(windows.size>3) " +"+(windows.size-3) else "")
    val text=uiText(R.string.nt_aurora_text,times,mine.values.maxOrNull() ?: 0)
    val nid=("aurora:"+key).hashCode()
    c.getSystemService(NotificationManager::class.java)?.createNotificationChannel(NotificationChannel(AuroraChannel,uiText(R.string.nt_aurora_channel),NotificationManager.IMPORTANCE_DEFAULT))
    val open=(c.packageManager.getLaunchIntentForPackage(c.packageName) ?: Intent()).apply {
        data=android.net.Uri.parse("perun://aurora/"+nid)
        putExtra("perun_route","forecast?chart=aurora")
        putExtra("perun_location",key)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
    val pending=PendingIntent.getActivity(c,nid,open,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification=NotificationCompat.Builder(c,AuroraChannel).setSmallIcon(R.drawable.ic_notification).setContentTitle(notifyPlace(l)).setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(pending).setAutoCancel(true).build()
    NotificationManagerCompat.from(c).notify(nid,notification)
    p.edit().putString(stored,id).apply()
}
