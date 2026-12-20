package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell

/**
 * OSRS-IMPORT audit round 2026-09-17b, "Virtus robes" (OSRS Wiki raw wikitext): "Each piece of Virtus robes gives a
 * 2% magic damage bonus for a total of 6%" - already applied generically through each piece's own items.yml
 * `magic_damage` field, no code needed for that part. "When using combat spells from Ancient Magicks, an additional
 * 3% magic damage is given per piece, taking the bonus to 5% per piece for a total of 15% for the full set" - this
 * conditional extra was entirely missing before this fix.
 *
 * OSRS-ONTBREKEND-2012/14a (owner 20-12 'optie 1': the 667 Virtus REPLACED by OSRS Virtus, OSRS look and stats, never broken,
 * dropped by Nex, in the Drop Viewer and the collection log): the OSRS pieces are imported (batch virtus, tx-20261220-061839):
 * mask 26018 (OSRS 26241), robe top 26019 (26243), robe bottom 26020 (26245) - OSRS stats in items.yml (2 % magic damage each,
 * 78 Magic + 75 Defence), no degrading, tradeable. Only those count for the Ancient Magicks bonus. The 667 pieces stay out of the
 * game (RemovedItems.UNOBTAINABLE_IDS); a copy a player still holds becomes the OSRS piece at login ([migrate], before the purge).
 */
object VirtusRobes {
    const val ANCIENT_MAGICKS_BONUS_PER_PIECE = 0.03
    private const val ANCIENT_MAGICKS_INTERFACE_ID = 193

    const val MASK = 26018
    const val ROBE_TOP = 26019
    const val ROBE_BOTTOM = 26020

    val PIECES = setOf(MASK, ROBE_TOP, ROBE_BOTTOM)

    /** 667 Virtus (intact, used and broken; unnoted) -> the OSRS piece. Noted 667 copies stay with the login purge. */
    val FROM_667: Map<Int, Int> =
        mapOf(
            Items.VIRTUS_MASK to MASK, Items.VIRTUS_MASK_20161 to MASK, Items.VIRTUS_MASK_BROKEN to MASK,
            Items.VIRTUS_ROBE_TOP to ROBE_TOP, Items.VIRTUS_ROBE_TOP_20165 to ROBE_TOP, Items.VIRTUS_ROBE_TOP_BROKEN to ROBE_TOP,
            Items.VIRTUS_ROBE_LEGS to ROBE_BOTTOM, Items.VIRTUS_ROBE_LEGS_20169 to ROBE_BOTTOM, Items.VIRTUS_ROBE_LEGS_BROKEN to ROBE_BOTTOM,
        )

    /** Login: every held 667 Virtus piece becomes the OSRS piece in place (same slot); returns how many changed. */
    fun migrate(player: Player): Int = player.containers.values.sumOf { migrate(it) }

    fun migrate(container: ItemContainer): Int {
        var changed = 0
        for (slot in 0 until container.capacity) {
            val item = container[slot] ?: continue
            val target = FROM_667[item.id] ?: continue
            container[slot] = Item(target, item.amount)
            changed++
        }
        return changed
    }

    private fun worn(player: Player): Set<Int> = EquipmentType.values().mapNotNull { player.getEquipment(it)?.id }.toSet()

    /** Extra magic damage fraction (0.03 per worn intact piece) for an Ancient Magicks spell; 0 outside that spellbook. */
    fun ancientMagicksBonus(
        pawn: Pawn,
        spell: CombatSpell?,
    ): Double {
        if (pawn !is Player || spell == null || spell.interfaceId != ANCIENT_MAGICKS_INTERFACE_ID) return 0.0
        return ANCIENT_MAGICKS_BONUS_PER_PIECE * PIECES.count { it in worn(pawn) }
    }
}
