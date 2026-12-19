package org.andstatus.todoagenda.calendar

/** One synced calendar row, reduced to what the "show shared calendars once" rule needs. */
data class CalendarCopy(
    val id: Long,
    val ownerAccount: String?,
    val accountName: String?,
    val accessLevel: Int,
)

/** Pure selection rule, no Android types. */
object SharedCalendars {
    /**
     * Calendars with the same owner account are copies of one calendar synced through several accounts.
     * Keeps the copy whose account is the owner, else the highest access level, else the lowest id.
     * [copies] holds only calendars that are active, so a lone selected copy is never dropped.
     */
    fun idsToKeep(
        copies: List<CalendarCopy>,
        enabled: Boolean,
    ): Set<Long> {
        if (!enabled) return copies.map { it.id }.toSet()
        val keep = HashSet<Long>()
        val groups = HashMap<String, MutableList<CalendarCopy>>()
        for (c in copies) {
            val owner = c.ownerAccount?.trim()?.lowercase()
            if (owner.isNullOrEmpty()) keep.add(c.id) else groups.getOrPut(owner) { ArrayList() }.add(c)
        }
        for ((owner, group) in groups) {
            val owned = group.filter { it.accountName?.trim()?.lowercase() == owner }
            val best =
                if (owned.isNotEmpty()) {
                    owned.minBy { it.id }
                } else {
                    group.sortedWith(compareByDescending<CalendarCopy> { it.accessLevel }.thenBy { it.id }).first()
                }
            keep.add(best.id)
        }
        return keep
    }
}
