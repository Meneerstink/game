package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.removeCombatTarget

/*
 * LIJST 24-12 point 3: the people and animals of Great Kourend that came with OSRS import "kourend-surface" (OsrsNpcImportTool).
 * Their tiles, stats, drops, shops and conversations are data (work/run-2412/kourend/people.py, shops.py, praat_*.py):
 * data/cfg/npcs/kourend-surface-spawns.json, osrs-combat-defs.json, osrs-drop-tables.json, transcript-dialogue.json,
 * data/cfg/shops/wiki-shops.json; ids in data/cfg/npcs/kourend-people.tsv. Here only what data cannot say.
 */

// Sand crabs (OSRS Wiki Sand Crab): "Sandy rocks" until a player stands next to them, then a Sand Crab that attacks. The rocks
// come back when the crab is dead (OSRS respawn about 10 seconds) or left alone. Same build as the catacombs' sandy boulder.
val SAND_CRABS = mapOf(15630 to 15629, 15803 to 15802) // Sandy rocks -> Sand Crab (OSRS 5936 -> 5935, 7207 -> 7206)

// The imported OSRS sand crab animations 1312-1314 (attack, block, death).
val SAND_CRAB_ATTACK = 17608
val SAND_CRAB_BLOCK = 17609
val SAND_CRAB_DEATH = 17610

SAND_CRABS.forEach { (rocks, crabId) ->
    set_combat_def(rocks) {
        configs {
            attackSpeed = 4
            respawnDelay = 16
            attackStyle = StyleType.CRUSH
        }
        stats {
            hitpoints = 600
            attack = 1
            strength = 1
            defence = 1
        }
        anims {
            attack = SAND_CRAB_ATTACK
            block = SAND_CRAB_BLOCK
            death = SAND_CRAB_DEATH
        }
        aggro {
            searchDelay = 0
            radius = 1
            alwaysAggro()
        }
    }
    on_npc_combat(npc = rocks) {
        val rock = npc
        val target = rock.getCombatTarget() as? Player ?: return@on_npc_combat
        val crab = Npc(crabId, rock.tile, world)
        crab.walkRadius = 5
        crab.respawns = false
        rock.stopMovement()
        rock.removeCombatTarget()
        rock.resetInteractions()
        rock.resetFacePawn()
        val at = rock.spawnTile
        world.remove(rock)
        world.spawn(crab)
        world.queue {
            wait(1)
            if (crab.isSpawned() && !crab.isDead() && target.isOnline && !target.isDead()) {
                crab.facePawn(target)
                crab.attack(target)
            }
            var idle = 0
            while (crab.isSpawned() && !crab.isDead()) {
                wait(1)
                idle = if (crab.getCombatTarget() == null) idle + 1 else 0
                if (idle >= 50) world.remove(crab)
            }
            if (idle < 50) wait(16)
            val next = Npc(rocks, at, world)
            next.respawns = true
            world.spawn(next)
        }
    }
}

// Forthos Dungeon: Eodan the tanner on his OSRS tile (OpenRune forthos_dungeon; OSRS options Talk-to, Tan-hides).
val EODAN = 16018 // OSRS 8711
spawn_npc(npc = EODAN, x = 1808, z = 9952, walkRadius = 2)
on_npc_option(npc = EODAN, option = "tan-hides") { openTanningInterface(player) }
