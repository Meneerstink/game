package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide.Flag
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide.Progress
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassCaves.hurt

// QUESTS-VOLLEDIG 10: Regicide, the barrel bomb: sulphur, coal tar, quicklime, the fractional still of Rimmington and the mixing (Darkan
// RegicideIngredients.kt / FractionalStill.kt). The still window 286 draws itself from varps 330 (total) and 331 (gauges, valves):
// cache scripts 2027-2031.
object RegicideBomb {
    const val BOMB = Items.BARREL_BOMB_3219
    const val UNFUSED = Items.BARREL_BOMB
    private const val EMPTY_POT = 1931
    private const val GRIND_ANIM = 364

    const val STILL = 286
    const val COAL_BUTTON = 22
    const val LESS_PRESSURE = 27
    const val MORE_PRESSURE = 28
    const val LESS_TAR = 29
    const val MORE_TAR = 30
    private const val TOTAL_VARP = 330
    private const val GAUGE_VARP = 331
    const val FULL = 25
    private const val LIMIT = 12
    private val GREEN = 7..9

    /** Heat and pressure run from 0 to 12, the valves from 0 to 2. */
    class Still(val tile: Tile) {
        var heat = 0
        var pressure = 0
        var heatTicks = 0
        var pressureValve = 0
        var tarValve = 0
        var total = 0

        fun addCoal() {
            heatTicks = 6
            heat = (heat + 3).coerceAtMost(LIMIT)
        }

        /** Two game cycles of distilling; false when the still blew its valves. */
        fun step(): Boolean {
            if (heatTicks > 0) {
                heatTicks--
            } else {
                heat = (heat - 1).coerceAtLeast(0)
                heatTicks = 6
            }
            pressure = (pressure + tarValve - pressureValve * 2).coerceAtLeast(0)
            if (heat >= LIMIT || pressure >= LIMIT) return false
            if (heat in GREEN && pressure in GREEN && tarValve > 0) total++
            return true
        }

        fun gauges(): Int =
            (1 shl pressure.coerceIn(0, LIMIT)) or (1 shl (13 + heat.coerceIn(0, LIMIT))) or (1 shl (26 + pressureValve)) or (1 shl (29 + tarValve))
    }

    private val stillKey = AttributeKey<Still>()

    fun forget(player: Player) {
        player.attr.remove(stillKey)
    }

    // ---- ingredients ------------------------------------------------------------------------------------------------------------

    /** Takes [used] (all of them) and gives [result]; nothing happens when one is missing. */
    private fun swap(player: Player, result: Int, vararg used: Int): Boolean {
        if (used.any { !player.inventory.contains(it) }) return false
        used.forEach { player.inventory.remove(it) }
        player.inventory.add(result)
        return true
    }

    fun takeSulphur(player: Player) {
        if (player.inventory.freeSlotCount == 0) {
            player.message("You don't have enough inventory space.")
            return
        }
        player.inventory.add(Items.SULPHUR)
        player.message("You break off a piece of the formation.")
    }

    fun fillWithTar(player: Player) {
        if (swap(player, Items.BARREL_OF_COALTAR, Items.BARREL_3216)) player.message("You fill the barrel with tar.")
    }

    fun grindSulphur(player: Player) {
        if (!swap(player, Items.GROUND_SULPHUR, Items.SULPHUR)) return
        player.animate(GRIND_ANIM)
        player.message("You grind the sulphur to dust.")
    }

    fun grindQuicklime(player: Player) {
        if (!player.inventory.contains(Items.QUICKLIME)) return
        player.animate(GRIND_ANIM)
        if (swap(player, Items.POT_OF_QUICKLIME, Items.QUICKLIME, EMPTY_POT)) {
            player.message("You grind the quicklime to dust.")
        } else {
            player.inventory.remove(Items.QUICKLIME)
            player.message("You spill the quicklime dust and burn yourself. You need an empty pot to hold it.")
            player.hurt(5)
        }
    }

    fun heatLimestone(player: Player) {
        if (!swap(player, Items.QUICKLIME, Items.LIMESTONE)) return
        player.message("You heat the limestone in the furnace and take out a block of quicklime.")
        if (player.getEquipment(EquipmentType.GLOVES) == null) player.hurt(8)
    }

    fun mix(player: Player, barrel: Int, powder: Int, result: Int) {
        if (!swap(player, result, barrel, powder)) return
        if (powder == Items.POT_OF_QUICKLIME) player.inventory.add(EMPTY_POT)
        val name = if (powder == Items.POT_OF_QUICKLIME) "quicklime" else "sulphur"
        if (result == UNFUSED) {
            player.message("You mix the $name dust into the naphtha and seal the barrel. Now it only needs a fuse.")
        } else {
            player.message("You mix the $name dust into the naphtha.")
        }
    }

    fun addFuse(player: Player) {
        if (swap(player, BOMB, UNFUSED, Items.STRIP_OF_CLOTH)) player.message("You push the cloth through a hole in the barrel to make a fuse.")
    }

    // ---- the still ----------------------------------------------------------------------------------------------------------------

    private fun knowsStill(player: Player): Boolean {
        if (Regicide.reached(player, Progress.DESTROY_TENT)) return true
        player.message(
            if (Regicide.progress(player) == Progress.PREPARE_BOMB) "You should show the Big book of bangs to the chemist first." else "You don't know how to use the still.",
        )
        return false
    }

    fun fillStill(player: Player) {
        if (!knowsStill(player)) return
        if (Regicide.has(player, Flag.STILL_LOADED)) {
            player.message("The still is already full.")
        } else if (swap(player, Items.BARREL_3216, Items.BARREL_OF_COALTAR)) {
            Regicide.mark(player, Flag.STILL_LOADED)
            player.message("You pour the tar into the still.")
        }
    }

    fun openStill(player: Player, tile: Tile) {
        if (!knowsStill(player)) return
        if (!Regicide.has(player, Flag.STILL_LOADED)) {
            player.message("You need to fill the still with coal tar before using it.")
            return
        }
        if (!player.inventory.contains(Items.BARREL_3216)) {
            player.message("You need an empty barrel to collect the naphtha.")
            return
        }
        val still = Still(tile)
        player.attr[stillKey] = still
        show(player, still)
        player.openInterface(STILL, InterfaceDestination.MAIN_SCREEN)
        player.queue(TaskPriority.WEAK) {
            while (player.attr[stillKey] === still && player.isInterfaceVisible(STILL)) {
                wait(2)
                if (player.attr[stillKey] !== still || !player.isInterfaceVisible(STILL)) break
                if (!still.step()) {
                    Regicide.mark(player, Flag.STILL_LOADED, on = false)
                    player.message("The still got too hot or the pressure got too high. You have to start again.")
                    break
                }
                show(player, still)
                if (still.total >= FULL) {
                    collect(player)
                    break
                }
            }
            closeStill(player)
        }
    }

    private fun show(player: Player, still: Still) {
        player.setVarp(GAUGE_VARP, still.gauges())
        player.setVarp(TOTAL_VARP, still.total)
    }

    private fun collect(player: Player) {
        if (!swap(player, Items.BARREL_OF_NAPHTHA, Items.BARREL_3216)) return
        Regicide.mark(player, Flag.STILL_LOADED, on = false)
        player.message("You collect the naphtha in the barrel.")
    }

    fun closeStill(player: Player) {
        player.attr.remove(stillKey)
        if (player.isInterfaceVisible(STILL)) player.closeInterface(STILL)
    }

    fun press(player: Player, button: Int) {
        val still = player.attr[stillKey] ?: return
        when (button) {
            COAL_BUTTON -> if (player.inventory.remove(Items.COAL).hasSucceeded()) still.addCoal() else player.message("You need some coal.")
            LESS_PRESSURE -> still.pressureValve = (still.pressureValve - 1).coerceAtLeast(0)
            MORE_PRESSURE -> still.pressureValve = (still.pressureValve + 1).coerceAtMost(2)
            LESS_TAR -> still.tarValve = (still.tarValve - 1).coerceAtLeast(0)
            MORE_TAR -> still.tarValve = (still.tarValve + 1).coerceAtMost(2)
        }
        show(player, still)
    }
}
