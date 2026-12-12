package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.skills.crafting.tanning.TanningData

/** N72C, OSRS Wiki and the revision 2686 spell descriptors.
 * Processing uses the ordinary rune, pouch and staff payment.
 * No quest or diary requirement, per the owner's N72 decision.
 *
 * This is the effect layer. Do not register these buttons until the player cast animation has
 * been sourced and the matching cache assets have been applied. A spot sequence does not
 * establish the player cast animation. No guessed visual id or silent working button is added.
 */
object LunarProcessingSpells {
    const val MAX_BATCH = 5
    const val SPIN_MAGIC_XP = 75.0
    const val SPIN_CRAFTING_XP = 15.0
    const val TAN_MAGIC_XP = 81.0
    const val RECHARGE_MAGIC_XP = 97.5
    const val SPIN_TICKS = 5
    const val TAN_TICKS = 3
    private val HARD_LEATHER = AttributeKey<Boolean>("spell_tan_hard_leather")
    private val CAST = TimerKey("spell_lunar_processing_delay", tickOffline = true)

    fun hardLeather(player: Player): Boolean = player.attr[HARD_LEATHER] == true
    fun setHardLeather(player: Player, hard: Boolean) { player.attr[HARD_LEATHER] = hard }

    /** Only native unnoted hides. Keep the ordinary tanner and the 667 Make Leather spell intact. */
    fun tanningProducts(hard: Boolean): Map<Int, Int> = TanningData.values
        .filter { it.rawItemId != Items.COWHIDE || (it.tannedId == Items.HARD_LEATHER) == hard }
        .associate { it.rawItemId to it.tannedId }

    /** Returns the number processed. Failure never consumes runes, changes items, or awards XP.
     * All changes occur in one server cycle, with no dialogue, delay, or queued inventory snapshot.
     * Callers may queue ONE new cast after the cooldown; that new call must recheck live state.
     */
    fun spin(player: Player): Int = process(player, SpellbookData.SPIN_FLAX,
        mapOf(Items.FLAX to Items.BOW_STRING), SPIN_TICKS, SPIN_MAGIC_XP, SPIN_CRAFTING_XP,
        "You don't have any flax to spin.")

    fun tan(player: Player): Int = process(player, SpellbookData.TAN_LEATHER,
        tanningProducts(hardLeather(player)), TAN_TICKS, TAN_MAGIC_XP, 0.0,
        "You have no hides to tan.")

    private val rechargeProducts = buildMap {
        listOf(Items.AMULET_OF_GLORY, Items.AMULET_OF_GLORY_1, Items.AMULET_OF_GLORY_2, Items.AMULET_OF_GLORY_3)
            .forEach { put(it, Items.AMULET_OF_GLORY_4) }
        listOf(Items.AMULET_OF_GLORY_T, Items.AMULET_OF_GLORY_T1, Items.AMULET_OF_GLORY_T2, Items.AMULET_OF_GLORY_T3)
            .forEach { put(it, Items.AMULET_OF_GLORY_T4) }
        listOf(Items.SKILLS_NECKLACE, Items.SKILLS_NECKLACE_1, Items.SKILLS_NECKLACE_2, Items.SKILLS_NECKLACE_3)
            .forEach { put(it, Items.SKILLS_NECKLACE_4) }
        listOf(Items.COMBAT_BRACELET, Items.COMBAT_BRACELET_1, Items.COMBAT_BRACELET_2, Items.COMBAT_BRACELET_3)
            .forEach { put(it, Items.COMBAT_BRACELET_4) }
    }

    fun recharge(player: Player): Int = process(player, SpellbookData.RECHARGE_DRAGONSTONE,
        rechargeProducts, null, RECHARGE_MAGIC_XP, 0.0,
        "You have no dragonstone jewellery to recharge.", player.inventory.capacity)

    private fun process(
        player: Player,
        spell: SpellbookData,
        products: Map<Int, Int>,
        ticks: Int?,
        magicXp: Double,
        craftingXp: Double,
        emptyMessage: String,
        limit: Int = MAX_BATCH,
    ): Int {
        if (player.isLocked() || player.getCurrentLifepoints() <= 0 || player.timers.has(CAST)) return 0
        if (ActivityRestrictions.refuse(player, RestrictedAction.UTILITY_SPELL)) return 0
        val data = MagicSpells.getMetadata(spell.uniqueId) ?: return 0
        val batch = player.inventory.toMap().entries.sortedBy { it.key }.asSequence()
            .filter { (_, item) -> item.amount == 1 && item.id in products }
            .take(limit).map { (slot, item) -> slot to Item(products.getValue(item.id)).copyAttr(item) }.toList()
        if (batch.isEmpty()) { player.message(emptyMessage); return 0 }
        // Validate after material preflight so an empty attempt never marks a Fountain of Rune cast.
        // Pass the actual unique id to enforce the spellbook as well as level and runes.
        if (!MagicSpells.canCast(player, data.lvl, data.runes, data.sprite)) return 0
        // In-place one-for-one conversion also succeeds in a completely full inventory.
        // None of these raw/product ids is a rune; payment cannot invalidate a selected slot.
        if (ticks != null) player.timers[CAST] = ticks
        MagicSpells.removeRunes(player, data.runes, data.sprite)
        batch.forEach { (slot, item) -> player.inventory[slot] = item }
        player.addXp(Skills.MAGIC, magicXp, checkBrawlingGloves = true)
        if (craftingXp > 0) player.addXp(Skills.CRAFTING, craftingXp * batch.size, checkBrawlingGloves = true)
        return batch.size
    }
}
