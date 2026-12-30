package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.items.food.Consumable
import gg.rsmod.plugins.content.items.food.ConsumableTable
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.food.Foods
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import java.io.File

/**
 * PETHD-2912 (owner 2026-12-29: "elke soort food kunnen gebruiken op de battlepet als die minder HP heeft de hp balk in de summoning tab moet dus ook mee
 * veranderen"): food used on your own wounded combat pet heals it as much as it would heal you, never above its maximum. It costs the food and the time a
 * bite takes: you can't eat and feed at once. Follower Details draws the hitpoints the pet has, so its bar goes up by itself.
 *
 * PETS-TIERS-3012 (owner 2026-12-30: "je mag ze alleen te eten geven in pvm of in safezone"): never while he or his owner fights a player, a familiar or
 * another battle pet, not even in a safe zone or with a monster beside it; else in a safe zone, or while one of them fights a monster ([refusal]).
 */
object PetFood {
    /** [heals] hitpoints, [left] what is left of it (-1 = nothing). */
    class Meal(val heals: Int, val left: Int, val ticks: Int)

    /** The edible items outside the food table (consumables.tsv); drinks are no food. */
    private val others: Map<Int, Consumable> by lazy {
        val file = listOf("./data/cfg/consumables.tsv", "../../data/cfg/consumables.tsv").map(::File).firstOrNull { it.isFile }
        file?.let { ConsumableTable.read(it) }.orEmpty().filter { !it.drink && it.healMax > 0 }.associateBy { it.id }
    }

    private val table = Food.values.associateBy { it.item }

    /** Every item a pet eats. */
    val ITEMS: Set<Int> by lazy { table.keys + others.keys }

    /** What [item] gives. Food that heals by chance (a kebab, snails) gives a pet what it gives at least; nothing gives less than 1. */
    fun meal(
        item: Int,
        hitpointsLevel: Int,
    ): Meal? {
        table[item]?.let { return Meal((Foods.levelHeal(it, hitpointsLevel) ?: it.hitpoints).coerceAtLeast(1), it.replacement, it.tickDelay) }
        return others[item]?.let { Meal((it.healMin / Food.LEDGER_UNITS_PER_HITPOINT).coerceAtLeast(1), it.leftover, it.ticks) }
    }

    enum class Result { NOT_YOURS, NOT_HUNGRY, NOT_HERE, WAIT, FED }

    /** A fight lasts this long after the last attack, as the combat timer (17 ticks = 10 seconds). */
    const val FIGHT_TICKS = 17

    /** The cycle of the last attack between him or his follower and somebody else's side, and with a monster. */
    private val PVP_AT = AttributeKey<Int>(resetOnDeath = true)
    private val PVM_AT = AttributeKey<Int>(resetOnDeath = true)

    /** The player [pawn] is or fights for; null for a monster, a private one of a player's too. */
    private fun side(pawn: Pawn): Player? = pawn as? Player ?: (pawn as? Npc)?.takeIf { it.publicOwner }?.owner

    /** Every attack in the game (Combat.postAttack): remembered for both sides. */
    fun fought(
        attacker: Pawn,
        target: Pawn,
    ) {
        val from = side(attacker)
        val to = side(target)
        if (from === to) return
        val key = if (from != null && to != null) PVP_AT else PVM_AT
        listOfNotNull(from, to).forEach { it.attr[key] = it.world.currentCycle }
    }

    private fun fights(
        player: Player,
        key: AttributeKey<Int>,
    ): Boolean = player.attr[key]?.let { player.world.currentCycle - it < FIGHT_TICKS } == true

    /** Why [player]'s pet may not eat now, null when it may. */
    fun refusal(player: Player): String? =
        when {
            fights(player, PVP_AT) -> PetMessages.NO_FOOD_IN_PVP
            fights(player, PVM_AT) || AreaState.isSafe(player.tile, player.world.gameContext.home) -> null
            else -> PetMessages.FOOD_NOT_HERE
        }

    /** The food in [slot] for [pet]. [Result.NOT_HUNGRY] when it has all its hitpoints: nothing is used up. */
    fun feed(
        player: Player,
        pet: Npc,
        item: Int,
        slot: Int,
    ): Result {
        val fighter = BarrowsPets.fighter(pet.id)
        if (Pets.current(player) !== pet || fighter == null) return Result.NOT_YOURS
        val max = pet.getMaximumLifepoints()
        val now = pet.getCurrentLifepoints()
        if (pet.isDead() || now <= 0) return Result.WAIT
        if (now >= max) return Result.NOT_HUNGRY
        refusal(player)?.let {
            player.message(it.replace("{pet}", fighter.petName))
            return Result.NOT_HERE
        }
        if (player.timers.has(FOOD_DELAY)) return Result.WAIT
        val meal = meal(item, player.skills.getMaxLevel(Skills.CONSTITUTION)) ?: return Result.NOT_HUNGRY
        if (player.inventory[slot]?.id != item || !player.inventory.remove(item = item, beginSlot = slot).hasSucceeded()) return Result.WAIT
        if (meal.left != -1) player.inventory.add(item = meal.left, beginSlot = slot)
        val healed = minOf(meal.heals, max - now)
        pet.setCurrentLifepoints(now + healed)
        player.timers[FOOD_DELAY] = meal.ticks
        player.playSound(Sfx.EAT)
        PetMessages.ate(player, fighter, player.world.definitions.getNullable(ItemDef::class.java, item)?.name.orEmpty().ifEmpty { "meal" }, healed)
        return Result.FED
    }
}
