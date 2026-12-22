package gg.rsmod.plugins.content.npcs.definitions.animals

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

/**
 * @author Alycia <https://github.com/alycii>
 */
val ids = intArrayOf(Npcs.HELLHOUND)

val table = DropTableFactory
val hellhound =
    table.build {
        guaranteed {
            obj(Items.VILE_ASHES) // OSRS Wiki: always, no bones (DROPS-ASHES-REST-1712)
        }
        main {
            total(1000)
            obj(Items.GOLD_CHARM, slots = 690)
            obj(Items.GREEN_CHARM, slots = 50)
            obj(Items.CRIMSON_CHARM, slots = 50)
            obj(Items.BLUE_CHARM, slots = 10)
            nothing(slots = 200)
        }
    }

table.register(hellhound, *ids)


on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 89
        }
        stats {
            hitpoints = 1160
            attack = 105
            strength = 104
            defence = 102
            magic = 1
            ranged = 1
        }
        anims {
            attack = Anims.HELLHOUND_ATTACK
            death = Anims.HELLHOUND_DEATH
            block = Anims.HELLHOUND_BLOCK
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.HELLHOUNDS
            level = 1
            experience = 116.0
        }
    }
}
