package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType

val ids = intArrayOf(Npcs.CATABLEPON)
// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki Catablepon, DROPS-OSRS-DIFF-REST2/21); gerold door bulk_npc_drop_tables (on_npc_killed)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.CATABLEPON_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            deathDelay = 2
            respawnDelay = 20
            attackStyle = StyleType.STAB
            /**
             * Todo: Add weaken spell once it is implemented. Cast Anim 4272
             */
        }
        stats {
            hitpoints = 400
            attack = 45
            strength = 40
            defence = 40
            magic = 60
        }
        bonuses {
            defenceStab = 40
            defenceSlash = 30
            defenceCrush = 20
            defenceMagic = 20
            defenceRanged = 40
        }
        anims {
            attack = Anims.CATABLEPON_ATTACK
            block = Anims.CATABLEPON_BLOCK
            death = Anims.CATABLEPON_DEATH
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.CATABLEPON
            level = 1
            experience = 40.0
        }
    }
}
