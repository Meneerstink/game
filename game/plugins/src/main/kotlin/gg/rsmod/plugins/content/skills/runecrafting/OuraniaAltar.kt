package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilSkilling
import gg.rsmod.plugins.content.skills.summoning.BeastOfBurden
import gg.rsmod.plugins.content.skills.summoning.SkillingPets

/**
 * The Ourania Altar (night run 26-12: the altar and the ladder to its cave did nothing, while the spell and the tablet bring people there).
 *
 * OSRS Wiki "Ourania Altar" and "Module:Ourania Altar Table" (numbers of Mod Ash, 4 October 2020): pure essence only, no level or quest
 * asked, one random rune per essence, 1.7 times the normal experience. A number up to 10,000 is picked per essence and compared with the
 * row of the crafter's level band. The medium Ardougne diary gives a chance on one extra rune, without experience.
 */
object OuraniaAltar {
    const val XP_MULTIPLIER = 1.7
    const val RANGE = 10_000

    /** [bonus] = chance in 1000 on a second rune with the medium Ardougne diary. [rune] = null for soul runes (no altar of their own here). */
    enum class Craft(val id: Int, val xp: Double, val bonus: Int, val rune: Rune?) {
        SOUL(Items.SOUL_RUNE, 11.0, 100, null),
        BLOOD(Items.BLOOD_RUNE, 10.5, 150, Rune.BLOOD),
        DEATH(Items.DEATH_RUNE, 10.0, 175, Rune.DEATH),
        LAW(Items.LAW_RUNE, 9.5, 200, Rune.LAW),
        NATURE(Items.NATURE_RUNE, 9.0, 225, Rune.NATURE),
        ASTRAL(Items.ASTRAL_RUNE, 8.7, 250, Rune.ASTRAL),
        CHAOS(Items.CHAOS_RUNE, 8.5, 250, Rune.CHAOS),
        COSMIC(Items.COSMIC_RUNE, 8.0, 250, Rune.COSMIC),
        BODY(Items.BODY_RUNE, 7.5, 250, Rune.BODY),
        FIRE(Items.FIRE_RUNE, 7.0, 250, Rune.FIRE),
        EARTH(Items.EARTH_RUNE, 6.5, 250, Rune.EARTH),
        WATER(Items.WATER_RUNE, 6.0, 250, Rune.WATER),
        MIND(Items.MIND_RUNE, 5.5, 250, Rune.MIND),
        AIR(Items.AIR_RUNE, 5.0, 250, Rune.AIR),
    }

    /** Lowest level of the band to the upper bounds (exclusive) in the order of [Craft]. */
    val BANDS: List<Pair<Int, IntArray>> =
        listOf(
            1 to intArrayOf(2, 7, 15, 30, 60, 105, 165, 250, 400, 700, 1300, 2500, 5000, 10000),
            10 to intArrayOf(3, 9, 21, 45, 85, 145, 225, 400, 1000, 2200, 4600, 6700, 8500, 10000),
            20 to intArrayOf(8, 23, 55, 110, 220, 430, 850, 1650, 3250, 4750, 6150, 7500, 8800, 10000),
            30 to intArrayOf(20, 60, 120, 250, 500, 1000, 2000, 4000, 5300, 6500, 7600, 8500, 9300, 10000),
            40 to intArrayOf(40, 120, 240, 500, 1000, 2000, 4000, 5500, 6500, 7300, 8050, 8750, 9400, 10000),
            50 to intArrayOf(80, 250, 600, 1300, 2650, 4150, 5250, 6250, 7000, 7700, 8350, 8950, 9500, 10000),
            60 to intArrayOf(100, 300, 700, 1500, 3050, 4450, 5500, 6450, 7200, 7900, 8500, 9050, 9550, 10000),
            70 to intArrayOf(200, 700, 1700, 3500, 5000, 6200, 7100, 7800, 8300, 8700, 9100, 9400, 9700, 10000),
            80 to intArrayOf(400, 1000, 2450, 3900, 5250, 6300, 7100, 7800, 8400, 8900, 9300, 9600, 9800, 10000),
            90 to intArrayOf(650, 1650, 3300, 4750, 6100, 7100, 7800, 8400, 8900, 9300, 9600, 9800, 9900, 10000),
            99 to intArrayOf(900, 2200, 3750, 5200, 6550, 7500, 8100, 8600, 9000, 9300, 9600, 9800, 9900, 10000),
        )

    /** The rune a roll of 0 until [RANGE] gives at [level]. */
    fun pick(level: Int, roll: Int): Craft {
        val bounds = BANDS.last { level >= it.first || it.first == 1 }.second
        return Craft.values()[bounds.indexOfFirst { roll < it }]
    }

    fun craft(player: Player) {
        val essence = player.inventory.getItemCount(Items.PURE_ESSENCE)
        val carried = if (essence > 0) player.inventory.remove(item = Items.PURE_ESSENCE, amount = essence).completed else 0
        val taken = carried + BeastOfBurden.takeEssence(player, listOf(Items.PURE_ESSENCE))
        if (taken <= 0) return
        val level = player.skills.getCurrentLevel(Skills.RUNECRAFTING)
        val diary = Diaries.claimed(player, Diaries.Diary.ARDOUGNE) >= 2
        val made = (0 until taken).map { pick(level, player.world.random(RANGE - 1)) }.groupingBy { it }.eachCount()
        for ((craft, count) in made.toSortedMap()) {
            val extra = if (diary) (0 until count).count { player.world.random(999) < craft.bonus } else 0
            val runes = SigilSkilling.runecraftYield(player, count + extra)
            val left = runes - player.inventory.add(craft.id, runes, assureFullInsertion = false).completed
            if (left > 0) player.world.spawn(gg.rsmod.game.model.entity.GroundItem(craft.id, left, player.tile, player))
            craft.rune?.let { SkillingPets.runecraft(player, it, count) }
        }
        gg.rsmod.plugins.content.items.SkillOutfits.runecrafted(player, taken)
        player.addXp(Skills.RUNECRAFTING, made.entries.sumOf { (craft, count) -> craft.xp * count } * XP_MULTIPLIER)
    }

    fun canCraft(player: Player): Boolean {
        if (player.inventory.contains(Items.PURE_ESSENCE) || BeastOfBurden.essenceHeld(player, listOf(Items.PURE_ESSENCE)) > 0) return true
        player.message("You do not have any pure essence to bind.")
        return false
    }
}
