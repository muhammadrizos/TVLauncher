package uz.tvlauncher

/**
 * Pure list helpers (no Android imports) so they are unit-testable.
 * HiddenStore: set of hidden package names.
 * FeaturedStore: ordered list of featured package names.
 */
object HiddenStore {
    fun parse(raw: String?): MutableSet<String> {
        if (raw.isNullOrBlank()) return LinkedHashSet()
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toCollection(LinkedHashSet())
    }

    fun serialize(set: Set<String>): String = set.joinToString(",")

    /** @return true if the package is now hidden */
    fun toggle(set: MutableSet<String>, pkg: String): Boolean =
        if (set.remove(pkg)) false else set.add(pkg).let { true }
}

object FeaturedStore {
    fun parse(raw: String?): MutableList<String> {
        if (raw.isNullOrBlank()) return mutableListOf()
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
    }

    fun serialize(list: List<String>): String = list.joinToString(",")

    fun add(list: MutableList<String>, pkg: String): Boolean {
        if (list.contains(pkg)) return false
        return list.add(pkg)
    }

    fun remove(list: MutableList<String>, pkg: String): Boolean = list.remove(pkg)

    fun move(list: MutableList<String>, pkg: String, delta: Int): Boolean {
        val i = list.indexOf(pkg)
        if (i < 0) return false
        val j = (i + delta).coerceIn(0, list.size - 1)
        if (i == j) return false
        list.removeAt(i)
        list.add(j, pkg)
        return true
    }
}