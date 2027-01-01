package gg.rsmod.plugins.content.objs

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ObjectDef

/**
 * Ordinary chests, cupboards, wardrobes, crates and the like (night run 26-12): about 2,000 of them answered "Nothing interesting happens"
 * to 'Open' and 'Search'. In OSRS they open, are empty ("You search the crate but find nothing.") and can be shut again.
 *
 * The cache lists a run of closed forms followed by the same run of open ones (375-377 / 378-380, 367-369 / 370-372), or a pair with a
 * small gap (2191 / 2194). [openForm] follows that order and only accepts a loc of the same kind and size that can be searched or shut.
 */
object ContainerLocs {
    private val KINDS = listOf("chest", "cupboard", "wardrobe", "drawers", "closet", "locker", "coffin")
    private val SEARCHED =
        KINDS + listOf("crate", "crates", "box", "boxes", "sack", "sacks", "barrel", "barrels", "bookcase", "bookshelf", "bookshelves", "shelf",
            "shelves", "dresser", "basket", "trunk", "table", "desk", "bed", "bedside table")
    private const val MAX_GAP = 3

    /**
     * Closed forms whose open one does not follow them in the cache (night run 31-12): the loc right before it, or the nearest one with the
     * model that every other chest or chest of drawers with this closed model opens into (1249 -> 1226, 5272 -> 5273, 12959 -> 25071,
     * 36497 -> 36487, 32110 -> 32139).
     */
    val OPEN_ELSEWHERE =
        mapOf(
            2995 to 378, 9762 to 378, 25793 to 5273, 32010 to 32009, 40093 to 40092, 29400 to 29399, 30928 to 30927,
            17466 to 24322, 44293 to 44305,
            // SNELPLAN-3112 R3: the wardrobe of Karamja and its open form share model 5531 (36084 shut, 36092 open); 2380 is 1249 -> 1226 again.
            33963 to 37053, 2380 to 378,
        )

    /**
     * Open forms no shut loc of the map leads to, so they could never be closed: the shut loc with the same frame (390 and 388 share model
     * 36091; 5163 is the open chest 32139 of the pair 29400 / 29399).
     */
    private val SHUT_ELSEWHERE = mapOf(390 to 388, 5163 to 29400)

    private fun ObjectDef.has(vararg names: String) = options.any { o -> o != null && names.any { it.equals(o, ignoreCase = true) } }

    fun kind(name: String): String? = name.lowercase().split(' ').lastOrNull()?.takeIf { it in KINDS }

    /** The noun for "You search the ... but find nothing.", or null for a loc this file leaves alone. */
    fun searchNoun(name: String): String? {
        val low = name.lowercase().removePrefix("closed ").removePrefix("open ").removePrefix("opened ")
        return low.takeIf { it in SEARCHED || low.split(' ').last() in SEARCHED }
    }

    private fun closed(def: ObjectDef?) = def != null && kind(def.name) != null && def.has("open") && !def.has("search for traps", "pick-lock", "unlock")

    private fun opened(def: ObjectDef?, like: ObjectDef) =
        def != null && kind(def.name) == kind(like.name) && !def.has("open") && def.has("shut", "close") &&
            def.width == like.width && def.length == like.length

    fun openForm(definitions: DefinitionSet, id: Int): Int? {
        fun def(i: Int) = definitions.getNullable(ObjectDef::class.java, i)
        val def = def(id)?.takeIf { closed(it) } ?: return null
        var first = id
        while (closed(def(first - 1)) && kind(def(first - 1)!!.name) == kind(def.name)) first--
        var last = id
        while (closed(def(last + 1)) && kind(def(last + 1)!!.name) == kind(def.name)) last++
        val run = last - first + 1
        (id + run).takeIf { opened(def(it), def) }?.let { return it }
        return (last + 1..last + MAX_GAP).firstOrNull { opened(def(it), def) } ?: OPEN_ELSEWHERE[id]?.takeIf { opened(def(it), def) }
    }

    /** The closed form an open one goes back to: of the closed locs before it whose [openForm] it is, the first of the run. */
    fun closedForm(definitions: DefinitionSet, id: Int): Int? =
        (id - 12 until id).firstOrNull { openForm(definitions, it) == id }
            ?: SHUT_ELSEWHERE[id] ?: OPEN_ELSEWHERE.entries.firstOrNull { it.value == id && openForm(definitions, it.key) == id }?.key
}
