package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.ZOMBIE_4393, Npcs.ZOMBIE_5377, Npcs.ZOMBIE_5378)
// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed); the extras are added to it.
val extras =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 30)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 17)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 14)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 2)
            nothing(slots = 937)
        }
    }

DropTableFactory.registerExtras(extras, *ids)

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 5
            respawnDelay = 35
        }
        stats {
            hitpoints = 400
            attack = 35
            strength = 40
            defence = 40
        }
        bonuses {
            attackStab = 0
            attackCrush = 0
            defenceStab = 0
            defenceSlash = 0
            defenceCrush = 0
            defenceMagic = 0
            defenceRanged = 0
        }
        anims {
            attack = Anims.ZOMBIE_ATTACK
            block = Anims.ZOMBIE_BLOCK
            death = Anims.ZOMBIE_DEATH
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.ZOMBIE
            level = 1
            experience = 30.0
        }
    }
}
