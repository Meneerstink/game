package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.MOSS_GIANT, Npcs.MOSS_GIANT_1587, Npcs.MOSS_GIANT_1588, Npcs.MOSS_GIANT_4688)

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed); the charms are added to it
val charms =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 360)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 30)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 30)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 7)
            nothing(slots = 573)
        }
        // DONOR-2312-BAZEN-KLEIN: the key to Bryophyta's lair (OSRS 1/150).
        tertiary("mossy_key", 150) { osrs(22374, slots = 1) }
    }

DropTableFactory.registerExtras(charms, *ids)

on_npc_pre_death(Npcs.MOSS_GIANT_1587, Npcs.MOSS_GIANT_1588, Npcs.MOSS_GIANT_4688) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GIANT_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 6
            respawnDelay = 30
            attackStyle = StyleType.CRUSH
        }
        stats {
            hitpoints = 600
            attack = 30
            strength = 30
            defence = 30
        }
        bonuses {
            attackStab = 33
            attackCrush = 31
        }
        anims {
            attack = Anims.GIANT_ATTACK
            death = Anims.GIANT_DEATH
            block = Anims.GIANT_BLOCK
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.MOSS_GIANT
            level = 1
            experience = 60.0
        }
    }
}
