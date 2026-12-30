package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids =
    intArrayOf(
        Npcs.ABERRANT_SPECTRE,
        Npcs.ABERRANT_SPECTRE_1605,
        Npcs.ABERRANT_SPECTRE_1607,
        Npcs.ABERRANT_SPECTRE_7801,
        Npcs.ABERRANT_SPECTRE_7802,
        Npcs.ABERRANT_SPECTRE_7803,
        Npcs.ABERRANT_SPECTRE_7804,
    )

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed); the charms are added to it

val charms =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 120)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 60)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 40)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 50)
            nothing(slots = 730)
        }
    }

DropTableFactory.registerExtras(charms, *ids)

on_npc_pre_death(Npcs.ABERRANT_SPECTRE_1605, Npcs.ABERRANT_SPECTRE_1607, Npcs.ABERRANT_SPECTRE_7802, Npcs.ABERRANT_SPECTRE_7803, Npcs.ABERRANT_SPECTRE_7804) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.SPECTRE_DEATH)
}

ids.forEach {
    on_npc_spawn(it) {
        npc.animate(Anims.ABERRANT_SPECTRE_SPAWN)
    }
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 15
        }
        stats {
            hitpoints = 900
            attack = 1
            strength = 1
            defence = 90
            magic = 105
            ranged = 1
        }
        bonuses {
            defenceStab = 20
            defenceSlash = 20
            defenceCrush = 20
            defenceMagic = 0
            defenceRanged = -15
        }
        anims {
            attack = Anims.ABERRANT_SPECTRE_ATTACK
            death = Anims.ABERRANT_SPECTRE_DEATH
            block = Anims.ABERRANT_SPECTRE_BLOCK
        }
        aggro {
            radius = 6
            aggroMinutes = 10
        }
        slayer {
            assignment = SlayerAssignment.ABERRANT_SPECTRE
            level = 60
            experience = 90.0
        }
    }
}
