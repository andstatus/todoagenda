package org.andstatus.todoagenda.task

class Priority private constructor(val value: Int = 0) : Comparable<Priority> {
    // Smaller positive values come first. Zero means no priority and sorts last.
    override fun compareTo(other: Priority): Int =
        when {
            value == other.value -> 0
            value == 0 -> 1
            other.value == 0 -> -1
            else -> value.compareTo(other.value)
        }

    override fun equals(other: Any?): Boolean = other is Priority && value == other.value

    override fun hashCode(): Int = value

    companion object {
        val NONE = Priority()

        fun priority(value: Int?): Priority =
            if (value == null || value <= 0) NONE else Priority(value)
    }
}
