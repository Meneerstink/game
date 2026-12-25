package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*

/**
 * Marks of grace and the graceful outfit (OSRS Wiki "Graceful outfit", "Grace's Graceful Clothing"; import batch `OsrsItemImportTool graceful`, npc
 * batch `grace`). The weight of the worn pieces is `equipped_weight` in items.yml (-25 kg for the set).
 */
object Graceful {
    const val MARK_OF_GRACE = 26389 // OSRS 11849
    const val HOOD = 26390 // 11850
    const val CAPE = 26391 // 11852
    const val TOP = 26392 // 11854
    const val LEGS = 26393 // 11856
    const val GLOVES = 26394 // 11858
    const val BOOTS = 26395 // 11860
    const val AMYLASE_PACK = 26396 // 12641
    const val GRACE = 16019 // npc 5919

    /** "A pack containing 100 crystals of amylase." */
    const val AMYLASE_PER_PACK = 100

    /** Piece -> extra run energy restoration in percent. */
    val PIECES = mapOf(HOOD to 3, TOP to 4, LEGS to 4, GLOVES to 3, BOOTS to 3, CAPE to 3)

    /** "adding up to 20%, wearing the full graceful outfit gives an additional 10% bonus, giving a total of 30%". */
    fun restorePercent(worn: Collection<Int>): Int {
        val pieces = PIECES.filterKeys { it in worn }
        return pieces.values.sum() + if (pieces.size == PIECES.size) 10 else 0
    }

    /** The factor on the natural run energy restoration. */
    fun restoreFactor(player: Player): Double = 1.0 + restorePercent(player.equipment.rawItems.mapNotNull { it?.id }) / 100.0
}
