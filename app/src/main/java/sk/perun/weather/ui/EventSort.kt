package sk.perun.weather.ui

import android.content.SharedPreferences
import java.text.Collator
import java.util.Locale

/**
 * Order of the Nearby events list. Newest is the order of 1.6.0; Nearest by the distance (a storm and a fire by their
 * nearest strike or detection); Strength by the magnitude, the strike count or the detection count, largest first, which
 * only compares within one type, so it always groups; Alphabetical by the card title. Ties go newest first.
 */
internal enum class EventSort(val key: String) {
    Newest("newest"), Nearest("nearest"), Strength("strength"), Alphabetical("az");
    companion object { fun of(key: String?)=entries.firstOrNull { it.key==key } ?: Newest }
}
/** The sort and the type grouping; Strength always groups, whatever was saved. */
internal data class EventOrder(val sort: EventSort=EventSort.Newest,val grouped: Boolean=false) {
    val groups: Boolean get()=grouped || sort==EventSort.Strength
    /** A choice in the menu: Strength turns grouping on (and keeps it on afterwards, as it is shown). */
    fun choose(s: EventSort)=EventOrder(s,grouped || s==EventSort.Strength)
    /** The grouping switch; it is disabled while Strength is selected, so it changes nothing then. */
    fun toggleGroup()=if (sort==EventSort.Strength) this else copy(grouped=!grouped)
}
internal const val EventSortKey="eventsSort"
internal const val EventGroupKey="eventsGroup"
internal fun readEventOrder(p: SharedPreferences)=EventOrder(EventSort.of(p.getString(EventSortKey,null)),p.getBoolean(EventGroupKey,false))
internal fun writeEventOrder(p: SharedPreferences,o: EventOrder) { p.edit().putString(EventSortKey,o.sort.key).putBoolean(EventGroupKey,o.grouped).apply() }

/** One block of the list: a type with its heading when grouped, otherwise one block without a type. */
internal data class NearbyGroup(val type: NearbyType?,val items: List<NearbyItem>)

internal val NearbyItem.itemType: NearbyType get()=when (this) {
    is NearbyItem.Quake ->NearbyType.Earthquake; is NearbyItem.Lightning ->NearbyType.Lightning; is NearbyItem.Fire ->NearbyType.Fire
}
internal val NearbyItem.sortKm: Double get()=when (this) {
    is NearbyItem.Quake ->event.distanceKm; is NearbyItem.Lightning ->storm.nearestKm; is NearbyItem.Fire ->fire.nearestKm
}
/** Magnitude, strike count or detection count; null for an earthquake without a magnitude. */
internal val NearbyItem.sortStrength: Double? get()=when (this) {
    is NearbyItem.Quake ->event.magnitude; is NearbyItem.Lightning ->storm.count.toDouble(); is NearbyItem.Fire ->fire.count.toDouble()
}
/** Titles in the order of the app language: an accented letter right after its base letter, case ignored. */
internal fun titleCollator(locale: Locale): Comparator<String> {
    val c=Collator.getInstance(locale).apply { strength=Collator.SECONDARY }
    return Comparator { a,b -> c.compare(a,b) }
}

/**
 * The list in the chosen order. [title] is the card title, null while it is not known yet (it then goes last in
 * Alphabetical); missing values (an earthquake without a magnitude, a NaN distance) also go last. Grouped: earthquakes,
 * storms, fires, empty groups left out.
 */
internal fun sortNearby(items: List<NearbyItem>,order: EventOrder,title: (NearbyItem)->String?,collator: Comparator<String>): List<NearbyGroup> {
    val newest=compareByDescending<NearbyItem> { it.time }.thenBy { it.id }
    val cmp: Comparator<NearbyItem> = when (order.sort) {
        EventSort.Newest ->newest
        EventSort.Nearest ->compareBy<NearbyItem> { it.sortKm.isNaN() }.thenBy { it.sortKm }.then(newest)
        EventSort.Strength ->compareBy<NearbyItem> { it.sortStrength?.takeUnless { s -> s.isNaN() }==null }.thenByDescending { it.sortStrength ?: 0.0 }.then(newest)
        EventSort.Alphabetical -> {
            val titles=items.associate { it.id to title(it)?.trim()?.takeIf { t -> t.isNotEmpty() } }
            Comparator<NearbyItem> { a,b ->
                val ta=titles[a.id]; val tb=titles[b.id]
                when {
                    ta==null && tb==null ->0; ta==null ->1; tb==null ->-1
                    else ->collator.compare(ta,tb)
                }
            }.then(newest)
        }
    }
    if (!order.groups) return listOf(NearbyGroup(null,items.sortedWith(cmp))).filter { it.items.isNotEmpty() }
    return NearbyType.entries.mapNotNull { t -> items.filter { it.itemType==t }.takeIf { it.isNotEmpty() }?.let { NearbyGroup(t,it.sortedWith(cmp)) } }
}
