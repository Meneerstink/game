package gg.rsmod.plugins.content.npcs.definitions.humanoids

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.CHAOS_DWARF, Npcs.CHAOS_DWARF_8778)

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed); the charms are added to it
val charms =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 100)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 50)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 20)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 20)
            nothing(slots = 810)
        }
    }

DropTableFactory.registerExtras(charms, *ids)

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 50
        }
        stats {
            hitpoints = 610
            attack = 38
            strength = 42
            defence = 28
            magic = 1
            ranged = 1
        }
        bonuses {
            attackStab = 13
            attackCrush = 9
            defenceStab = 40
            defenceSlash = 34
            defenceCrush = 25
            defenceMagic = 10
            defenceRanged = 35
        }
        anims {
            attack = Anims.DWARF_ATTACK
            death = Anims.DWARF_DEATH
            block = Anims.DWARF_BLOCK
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.DWARF
            level = 1
            experience = 61.0
        }
    }
}
