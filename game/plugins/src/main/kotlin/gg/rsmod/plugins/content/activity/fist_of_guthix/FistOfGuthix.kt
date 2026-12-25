package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.magic.SpellMetadata
import gg.rsmod.plugins.content.magic.SpellType
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.skills.summoning.BeastOfBurden

/**
 * Fist of Guthix: two players, two rounds, one hunts and one is hunted. Rules: RuneScape Wiki "Fist of Guthix"; code after the donor
 * darkanrs `minigames/fistofguthix` (revision 727, the same cave); dialogue Void-634. This object answers the questions other systems
 * ask: who may fight whom, what may be eaten, drunk and cast. The match itself is [FogMatch], the waiting room [FogQueue].
 */
object FistOfGuthix {
    val MATCH = AttributeKey<FogMatch>()

    val STONES = listOf(Items.STONE_OF_POWER, Items.STONE_OF_POWER_12846, Items.STONE_OF_POWER_12847, Items.STONE_OF_POWER_12848, Items.STONE_OF_POWER_12849)
    const val ELEMENTAL_RUNE = Items.ELEMENTAL_RUNE
    const val CATALYTIC_RUNE = Items.CATALYTIC_RUNE
    const val TOKEN = Items.FIST_OF_GUTHIX_TOKEN
    const val BANDAGES = Items.BANDAGES_12853
    const val TELE_ORB = Items.TELEORB

    /** Handed out in the waiting room for both rounds together. */
    val SUPPLIES = listOf(Item(BANDAGES, 5), Item(CATALYTIC_RUNE, 300), Item(ELEMENTAL_RUNE, 1000), Item(TELE_ORB, 1))

    /** Five bandages, two piles of runes and the orb. */
    const val SUPPLY_SLOTS = 8
    val MATCH_ITEMS: Set<Int> = STONES.toSet() + SUPPLIES.map { it.id }

    private const val BANDAGE_PERCENT = 15
    private val HUNTED_SPELLS = setOf("Vengeance", "Cure Me", "Dream")

    fun matchOf(player: Player): FogMatch? = player.attr[MATCH]

    fun isPlaying(player: Player): Boolean = matchOf(player) != null

    private fun isBusy(player: Player): Boolean = isPlaying(player) || FogQueue.isWaiting(player)

    /** The two players of one match. */
    fun areOpponents(a: Player, b: Player): Boolean = matchOf(a)?.let { it.other(a) === b && matchOf(b) === it } == true

    /**
     * Who may fight whom around this minigame, asked before the Deadman rules (levels, protection, safe zones): opponents may, nobody else
     * may touch a player who is waiting (without food and potions) or playing. Null = not our business.
     */
    fun fightRule(attacker: Player, target: Player): Boolean? =
        when {
            areOpponents(attacker, target) -> true
            isBusy(attacker) || isBusy(target) -> false
            else -> null
        }

    /** Why [attacker] may not hit [target] right now with [style], asked on every swing. */
    fun attackRefusal(attacker: Player, target: Pawn, style: CombatClass): String? {
        val match = matchOf(attacker)
        if (match == null) return "That player is playing Fist of Guthix.".takeIf { target is Player && isBusy(target) }
        if (target !== match.other(attacker)) return "You can only fight your own opponent."
        return when {
            !match.roundActive -> "The round hasn't started."
            match.inHouse(match.other(attacker)) -> "Your quarry is hiding inside a house."
            match.inHouse(attacker) -> "You can't fight from inside a house."
            match.isHunted(attacker) && attacker.equipment[EquipmentType.WEAPON.id]?.id in STONES -> "You can't fight while holding the stone."
            match.isHunted(attacker) && style == CombatClass.MAGIC -> "The hunted can't use combat magic."
            else -> null
        }
    }

    /** The shared activity rules ([gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions]). */
    fun activityRefusal(player: Player, action: RestrictedAction): String? {
        if (!isPlaying(player)) return if (action == RestrictedAction.AID && FogQueue.isWaiting(player)) "You can't help a player in the waiting room." else null
        return when (action) {
            RestrictedAction.EAT -> "You can't eat that in the arena; use your bandages."
            RestrictedAction.DRINK -> "You can't drink potions in the arena."
            RestrictedAction.TELEPORT -> "You can't teleport out of the arena; use a forfeit tunnel to leave."
            // SUMMON is allowed: FOLLOWERS-OVERAL-2512 (owner 2026-12-25: 'alle pets en familiars moeten overal in kunnen').
            RestrictedAction.AID -> "You can't help a player who is playing Fist of Guthix."
            else -> null
        }
    }

    /** The hunter casts combat spells only (the runes are free here), the hunted only Vengeance, Cure Me and Dream. */
    fun spellRefusal(player: Player, spell: SpellMetadata?): String? {
        val match = matchOf(player) ?: return null
        if (spell == null || spell.name in HUNTED_SPELLS) return null
        if (match.isHunted(player)) return "The hunted may only cast Vengeance, Cure Me and Dream."
        return "You can only cast combat spells in the arena.".takeIf { spell.spellType != SpellType.COMBAT_SPELL_TYPE }
    }

    /**
     * What [required] (rune id -> amount) costs in elemental and catalytic runes inside the arena; null when there are not enough
     * ([gg.rsmod.plugins.content.magic.MagicSpells.runePlan]).
     */
    fun runeCost(required: Map<Int, Int>, free: (Int) -> Boolean, elemental: Int, catalytic: Int): Map<Int, Int>? {
        val needed = required.filter { it.value > 0 && !free(it.key) }
        val elements = needed.filterKeys { it in ELEMENTS }.values.sum()
        val others = needed.filterKeys { it !in ELEMENTS }.values.sum()
        if (elements > elemental || others > catalytic) return null
        return mapOf(ELEMENTAL_RUNE to elements, CATALYTIC_RUNE to others).filterValues { it > 0 }
    }

    private val ELEMENTS = setOf(Items.AIR_RUNE, Items.WATER_RUNE, Items.EARTH_RUNE, Items.FIRE_RUNE)

    /**
     * What may not come along (RuneScape Wiki: food, runes, potions, "skilling supplies that cannot be equipped", noted items): everything
     * that is not worn, except the tokens and coins.
     */
    fun isForbidden(player: Player, item: Item): Boolean {
        if (item.id == TOKEN || item.id == Items.COINS_995) return false
        val def = player.world.definitions.getNullable(ItemDef::class.java, item.id) ?: return true
        return def.noted || def.equipSlot < 0 || item.id in STONES
    }

    /** What a follower carries follows the same rule as the backpack: followers may come along (owner 2026-12-25), smuggling may not. */
    fun forbiddenItem(player: Player): Item? =
        (
            player.inventory.rawItems.asSequence() + player.equipment.rawItems.asSequence() +
                BeastOfBurden.activeContainer(player)?.rawItems?.asSequence().orEmpty()
        ).filterNotNull().firstOrNull { it.id !in MATCH_ITEMS && isForbidden(player, it) }

    fun giveSupplies(player: Player) = SUPPLIES.forEach { player.inventory.add(it.id, it.amount) }

    /** Everything of the game that a player may never keep. */
    fun takeSupplies(player: Player) {
        for (id in MATCH_ITEMS) {
            val held = player.inventory.getItemCount(id)
            if (held > 0) player.inventory.remove(id, held)
        }
        takeStones(player)
    }

    fun takeStones(player: Player) {
        for (id in STONES) {
            val held = player.inventory.getItemCount(id)
            if (held > 0) player.inventory.remove(id, held)
        }
        val worn = player.equipment[EquipmentType.WEAPON.id] ?: return
        if (worn.id !in STONES) return
        player.equipment[EquipmentType.WEAPON.id] = null
        gg.rsmod.game.action.EquipAction.onItemUnequip(player, worn.id, EquipmentType.WEAPON.id)
        player.addBlock(gg.rsmod.game.sync.block.UpdateBlockType.APPEARANCE)
    }

    fun bandageHeal(maximum: Int): Int = maximum * BANDAGE_PERCENT / 100
}
