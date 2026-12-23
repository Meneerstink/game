package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType

val ids = intArrayOf(Npcs.ICE_WARRIOR, Npcs.ICE_WARRIOR_145, Npcs.ICE_WARRIOR_3073)

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed)

on_npc_pre_death(Npcs.ICE_WARRIOR_3073) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.ICE_WARRIOR_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 30
            attackStyle = StyleType.SLASH
        }
        stats {
            hitpoints = 590
            attack = 47
            strength = 47
            defence = 47
        }
        bonuses {
            defenceStab = 30
            defenceSlash = 40
            defenceCrush = 20
            defenceMagic = 10
            defenceRanged = 30
        }
        anims {
            attack = Anims.ATTACK_RAPIER
            block = Anims.BLOCK_RAPIER
            death = Anims.KNIGHT_DEATH
        }
        aggro {
            radius = 5
        }
        slayer {
            assignment = SlayerAssignment.ICE_WARRIOR
            level = 1
            experience = 59.0
        }
    }
}
