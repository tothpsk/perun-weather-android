package sk.perun.weather.ui

import android.content.SharedPreferences
import java.text.Collator
import java.util.Locale

/**
 * Order of the Nearby events list. Newest is the order of 1.6.0; Nearest by the distance (a storm and a fire by their
 * nearest strike or detection); Strength by the magnitude, the strike count or the detection count, largest first, which
 * only compares within one type, so it always groups; Alphabetical by the card title. Ties go newest first.
 * [ascending] is the default direction of the values: newest, largest first are descending; nearest, A-Z ascending.
 */
internal enum class EventSort(val key: String,val ascending: Boolean) {
    Newest("newest",false), Nearest("nearest",true), Strength("strength",false), Alphabetical("az",true);
    companion object { fun of(key: String?)=entries.firstOrNull { it.key==key } ?: Newest }
}
/**
 * The sort, its direction and the type grouping; Strength always groups, whatever was saved. [reversed] turns the default
 * direction of the sort around (oldest, farthest, weakest first, Z-A).
 */
internal data class EventOrder(val sort: EventSort=EventSort.Newest,val grouped: Boolean=false,val reversed: Boolean=false) {
    val groups: Boolean get()=grouped || sort==EventSort.Strength
    /** The direction of the values: up is ascending (oldest, nearest, weakest, A first), down descending. */
    val ascending: Boolean get()=sort.ascending!=reversed
    /** A choice in the menu: another sort starts in its default direction; Strength turns grouping on (and keeps it on afterwards, as it is shown). */
    fun choose(s: EventSort)=EventOrder(s,grouped || s==EventSort.Strength,if (s==sort) reversed else false)
    /** The direction in the menu: false the default of the sort, true the opposite. */
    fun direction(r: Boolean)=copy(reversed=r)
    /** The grouping switch; it is disabled while Strength is selected, so it changes nothing then. */
    fun toggleGroup()=if (sort==EventSort.Strength) this else copy(grouped=!grouped)
}
internal const val EventSortKey="eventsSort"
internal const val EventGroupKey="eventsGroup"
internal const val EventReversedKey="eventsReversed"
internal fun readEventOrder(p: SharedPreferences)=EventOrder(EventSort.of(p.getString(EventSortKey,null)),p.getBoolean(EventGroupKey,false),p.getBoolean(EventReversedKey,false))
internal fun writeEventOrder(p: SharedPreferences,o: EventOrder) {
    p.edit().putString(EventSortKey,o.sort.key).putBoolean(EventGroupKey,o.grouped).putBoolean(EventReversedKey,o.reversed).apply()
}

/** One block of the list: a type with its heading when grouped, otherwise one block without a type. */
internal data class NearbyGroup(val type: NearbyType?,val items: List<NearbyItem>)

internal val NearbyItem.itemType: NearbyType get()=when (this) {
    is NearbyItem.Quake ->NearbyType.Earthquake; is NearbyItem.Lightning ->NearbyType.Lightning; is NearbyItem.Fire ->NearbyType.Fire
    is NearbyItem.Disaster ->NearbyType.Disaster
}
internal val NearbyItem.sortKm: Double get()=when (this) {
    is NearbyItem.Quake ->event.distanceKm; is NearbyItem.Lightning ->storm.nearestKm; is NearbyItem.Fire ->fire.nearestKm
    is NearbyItem.Disaster ->event.distanceKm
}
/** Magnitude, strike count, detection count or the GDACS alert level (1 green to 3 red); null for an earthquake without a magnitude. */
internal val NearbyItem.sortStrength: Double? get()=when (this) {
    is NearbyItem.Quake ->event.magnitude; is NearbyItem.Lightning ->storm.count.toDouble(); is NearbyItem.Fire ->fire.count.toDouble()
    is NearbyItem.Disaster ->(event.level.ordinal+1).toDouble()
}
/** Titles in the order of the app language: an accented letter right after its base letter, case ignored. */
internal fun titleCollator(locale: Locale): Comparator<String> {
    val c=Collator.getInstance(locale).apply { strength=Collator.SECONDARY }
    return Comparator { a,b -> c.compare(a,b) }
}

/**
 * The list in the chosen order. [title] is the card title, null while it is not known yet; such items and the ones with
 * a missing value (an earthquake without a magnitude, a NaN distance) go last in both directions. Ties go newest first in
 * both directions too; only the values themselves are reversed. Grouped: earthquakes, storms, fires, empty groups left out.
 */
internal fun sortNearby(items: List<NearbyItem>,order: EventOrder,title: (NearbyItem)->String?,collator: Comparator<String>): List<NearbyGroup> {
    val newest=compareByDescending<NearbyItem> { it.time }.thenBy { it.id }
    val titles=if (order.sort==EventSort.Alphabetical) items.associate { it.id to title(it)?.trim()?.takeIf { t -> t.isNotEmpty() } } else emptyMap()
    // The values of the sort, ascending; null is missing.
    val missing: (NearbyItem)->Boolean
    val values: Comparator<NearbyItem>
    when (order.sort) {
        EventSort.Newest ->{ missing={ false }; values=compareBy<NearbyItem> { it.time } }
        EventSort.Nearest ->{ missing={ it.sortKm.isNaN() }; values=compareBy<NearbyItem> { it.sortKm } }
        EventSort.Strength ->{ missing={ it.sortStrength.let { s -> s==null || s.isNaN() } }; values=compareBy<NearbyItem> { it.sortStrength ?: 0.0 } }
        EventSort.Alphabetical ->{ missing={ titles[it.id]==null }; values=Comparator { a,b -> collator.compare(titles[a.id] ?: "",titles[b.id] ?: "") } }
    }
    val cmp=compareBy<NearbyItem> { missing(it) }.then(Comparator { a,b ->
        // Two missing values are equal; the tie goes newest first.
        if (missing(a) || missing(b)) 0 else if (order.ascending) values.compare(a,b) else values.compare(b,a)
    }).then(newest)
    if (!order.groups) return listOf(NearbyGroup(null,items.sortedWith(cmp))).filter { it.items.isNotEmpty() }
    return NearbyType.entries.mapNotNull { t -> items.filter { it.itemType==t }.takeIf { it.isNotEmpty() }?.let { NearbyGroup(t,it.sortedWith(cmp)) } }
}
