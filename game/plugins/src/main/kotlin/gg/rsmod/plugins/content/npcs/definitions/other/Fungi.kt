package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.combat.getCombatTarget

object Fungi {
    val forms = mapOf(Npcs.FUNGI to Npcs.MUTATED_ZYGOMITE, Npcs.FUNGI_3345 to Npcs.MUTATED_ZYGOMITE_3347)
    private const val LEASH_RADIUS = 12

    fun pick(player: Player, fungus: Npc): Npc? {
        val form = forms[fungus.id] ?: return null
        if (!fungus.isSpawned() || fungus.isDead()) return null
        val world = fungus.world
        val zygomite = Npc(form, Tile(fungus.tile), world).apply {
            respawns = false
            walkRadius = 0
        }

        // Retire the Pick target in the same game tick, before any other queued click can run.
        fungus.stopMovement()
        world.remove(fungus)
        if (!world.spawn(zygomite)) {
            world.spawn(fungus)
            return null
        }

        player.animate(Anims.REACH_DOWN_PULL_UP)
        zygomite.animate(Anims.ANIM_2982)
        world.queue {
            wait(2)
            if (zygomite.isSpawned() && world.players.contains(player)) zygomite.attack(player)
            wait(4)
            while (zygomite.isSpawned() && (zygomite.isDead() || stillFighting(fungus, zygomite))) {
                wait(2)
            }
            if (zygomite.isSpawned()) {
                zygomite.resetInteractions()
                world.remove(zygomite)
            } else if (zygomite.isDead()) {
                wait(zygomite.combatDef.respawnDelay)
            }
            fungus.tile = Tile(fungus.spawnTile)
            world.spawn(fungus)
        }
        return zygomite
    }

    private fun stillFighting(fungus: Npc, zygomite: Npc): Boolean {
        val target = zygomite.getCombatTarget()
        return target is Player && fungus.world.players.contains(target) && target.isAlive() &&
            target.tile.isWithinRadius(fungus.spawnTile, LEASH_RADIUS) &&
            (zygomite.timers.has(ACTIVE_COMBAT_TIMER) || zygomite.tile.isWithinRadius(target.tile, 2))
    }
}
