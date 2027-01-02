package gg.rsmod.plugins.content.skills.mining

/*
 * SPELER-20270102-43 (owner: "mine crust werkt niet"): the crust on the lava channels of the Lava Flow Mine under Keldagrim had no handler.
 * RuneScape Wiki "Lava Flow Mine": trains Mining "without gaining ores", prospecting names the level 68 requirement. Timing, experience and
 * texts from the 718 donor Log-nx/Open718 LavaFlowMine.java: 65-80 experience a strike, the next strike 1 to 21 ticks later.
 */

/** Every crust on the channels, and the nameless channel floor under it with the same option (57183-57185). */
val CRUSTS = (57169..57172) + (57174..57177) + (57179..57185)

val CRUST_LEVEL = 68
val CRUST_SWING_TICKS = 16

CRUSTS.forEach { crust ->
    on_obj_option(obj = crust, option = "mine") {
        val rock = player.getInteractingGameObj()
        player.queue {
            val pick = crustPickaxe(player)
            if (pick == null) {
                messageBox("You need a pickaxe to mine this rock. You do not have a pickaxe<br><br>which you have the Mining level to use.")
                return@queue
            }
            if (player.skills.getCurrentLevel(Skills.MINING) < CRUST_LEVEL) {
                messageBox("You need a Mining level of $CRUST_LEVEL to mine this rock.")
                return@queue
            }
            player.faceTile(rock.tile)
            player.filterableMessage("You swing your pick at the rock.")
            var sinceSwing = CRUST_SWING_TICKS
            var untilStrike = 1 + world.random(20)
            while (crustPickaxe(player) != null) {
                if (sinceSwing >= CRUST_SWING_TICKS) {
                    player.animate(pick.animation)
                    sinceSwing = 0
                }
                wait(1)
                sinceSwing++
                if (--untilStrike > 0) continue
                untilStrike = 1 + world.random(20)
                player.addXp(Skills.MINING, (65 + world.random(15)).toDouble(), checkBrawlingGloves = true)
                player.filterableMessage("You mine away some crust.")
                gg.rsmod.plugins.content.items.SkillOutfits.mined(player)
            }
            player.animate(Anims.RESET)
        }
    }
}

/** The best pickaxe the player carries or wears and has the Mining level for. */
fun crustPickaxe(player: Player): PickaxeType? =
    PickaxeType.values.reversed().firstOrNull {
        player.skills.getMaxLevel(Skills.MINING) >= it.level && (player.equipment.contains(it.item) || player.inventory.contains(it.item))
    }
