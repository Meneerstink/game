package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType

val ids = intArrayOf(Npcs.ICE_GIANT, Npcs.ICE_GIANT_3072, Npcs.ICE_GIANT_4685, Npcs.ICE_GIANT_4686, Npcs.ICE_GIANT_4687)

// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed).

on_npc_pre_death(Npcs.ICE_GIANT_3072, Npcs.ICE_GIANT_4685, Npcs.ICE_GIANT_4686, Npcs.ICE_GIANT_4687) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GIANT_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 5
            respawnDelay = 30
            attackStyle = StyleType.SLASH
        }
        stats {
            hitpoints = 700
            attack = 40
            strength = 40
            defence = 40
        }
        bonuses {
            attackBonus = 29
            strengthBonus = 31
            defenceSlash = 3
            defenceCrush = 2
        }
        anims {

            attack = Anims.ICE_GIANT_ATTACK
            block = Anims.ICE_GIANT_BLOCK
            death = Anims.ICE_GIANT_DEATH
        }
        aggro {
            radius = 5
        }
        slayer {
            assignment = SlayerAssignment.ICE_GIANT
            level = 1
            experience = 70.0
        }
    }
}
