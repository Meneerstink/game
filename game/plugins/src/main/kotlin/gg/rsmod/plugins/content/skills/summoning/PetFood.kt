package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.items.food.Consumable
import gg.rsmod.plugins.content.items.food.ConsumableTable
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.food.Foods
import java.io.File

/**
 * PETHD-2912 (owner 2026-12-29: "elke soort food kunnen gebruiken op de battlepet als die minder HP heeft de hp balk in de summoning tab moet dus ook mee
 * veranderen"): food used on your own wounded combat pet heals it as much as it would heal you, never above its maximum. It costs the food and the time a
 * bite takes: you can't eat and feed at once. Follower Details draws the hitpoints the pet has, so its bar goes up by itself.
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

    enum class Result { NOT_YOURS, NOT_HUNGRY, WAIT, FED }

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
        if (player.timers.has(FOOD_DELAY)) return Result.WAIT
        val meal = meal(item, player.skills.getMaxLevel(Skills.CONSTITUTION)) ?: return Result.NOT_HUNGRY
        if (player.inventory[slot]?.id != item || !player.inventory.remove(item = item, beginSlot = slot).hasSucceeded()) return Result.WAIT
        if (meal.left != -1) player.inventory.add(item = meal.left, beginSlot = slot)
        val healed = minOf(meal.heals, max - now)
        pet.setCurrentLifepoints(now + healed)
        player.timers[FOOD_DELAY] = meal.ticks
        player.playSound(Sfx.EAT)
        PetMessages.note(player, fighter, "Ate it all up: +$healed hitpoints.")
        return Result.FED
    }
}
