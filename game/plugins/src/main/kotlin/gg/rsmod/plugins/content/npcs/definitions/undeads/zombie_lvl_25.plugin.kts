package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.ZOMBIE_76)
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
            hitpoints = 300
            attack = 19
            strength = 21
            defence = 16
        }
        bonuses {
            attackStab = 5
            attackCrush = 7
            defenceStab = 9
            defenceSlash = 8
            defenceCrush = 12
            defenceMagic = 10
            defenceRanged = 11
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
