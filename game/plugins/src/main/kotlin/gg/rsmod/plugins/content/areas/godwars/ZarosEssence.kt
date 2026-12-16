package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs

/** OSRS Kill count#Zaros, with the three spiritual creatures mapped to the 667 Ancient Prison NPCs. */
object ZarosEssence {
    // God Wars Dungeon#Protection items, including the equivalent 667 equipment names.
    private val equipment = setOf(
        "ancient godsword", "ancient staff", "ancient sceptre", "blood ancient sceptre", "ice ancient sceptre",
        "smoke ancient sceptre", "shadow ancient sceptre", "ancient crozier",
        "venator bow", "venator bow (uncharged)", "zaryte crossbow", "zaryte bow",
        "book of darkness", "ancient book", "ancient kiteshield", "ancient d'hide shield",
        "ancient coif", "ancient full helm", "ancient mitre", "ancient halo", "hood of darkness",
        "ancient ceremonial mask", "ancient ceremonial hood", "torva full helm", "virtus mask",
        "imbued ancient max hood", "ancient cloak", "imbued ancient cape", "imbued ancient cape (deadman)",
        "imbued ancient max cape", "ancient platebody", "ancient d'hide body", "ancient body",
        "ancient robe top", "torva platebody", "virtus robe top", "ancient ceremonial top",
        "ancient platelegs", "ancient chaps", "ancient plateskirt", "ancient robe legs",
        "torva platelegs", "virtus robe bottom", "virtus robe legs", "ancient ceremonial legs",
        "ancient bracers", "ancient vambraces", "zaryte vambraces", "ancient ceremonial gloves",
        "ancient d'hide boots", "ancient ceremonial boots", "ancient blessing", "ancient stole",
    )

    fun base(npcId: Int): Int =
        when (npcId) {
            Npcs.ANCIENT_WARRIOR, Npcs.ANCIENT_RANGER, Npcs.FUMUS, Npcs.UMBRA, Npcs.CRUOR, Npcs.GLACIES -> 2
            Npcs.BLOOD_REAVER -> 3
            Npcs.ANCIENT_MAGE, Npcs.NEX -> 5
            else -> 0
        }

    fun wearing(player: Player): Int =
        (0 until player.equipment.capacity).count { slot ->
            val item = player.equipment[slot] ?: return@count false
            val name = item.getName(player.world.definitions).lowercase().removeSuffix(" (l)")
            item.id == Items.DAMAGED_BOOK_19616 || name in equipment
        }

    fun bonus(pieces: Int, rollPercent: () -> Int): Int {
        val guaranteed = pieces / 5
        val chance = pieces % 5 * 20
        return guaranteed + if (chance > 0 && rollPercent() < chance) 1 else 0
    }
}
