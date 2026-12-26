package gg.rsmod.plugins.content.npcs.definitions.critters

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.GIANT_RAT, Npcs.GIANT_RAT_87, Npcs.GIANT_RAT_446, Npcs.GIANT_RAT_950, Npcs.GIANT_RAT_4926)

val table = DropTableFactory
val rat =
    table.build {
        guaranteed {
            obj(Items.BONES)
            obj(Items.RAW_RAT_MEAT)
        }
    }

table.register(rat, *ids)

on_npc_pre_death(Npcs.GIANT_RAT_950, Npcs.GIANT_RAT_4926) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.RAT_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 30
        }
        stats {
            hitpoints = if (it == Npcs.GIANT_RAT_87 || it == Npcs.GIANT_RAT_4926) 100 else 50 // AUDIT-2612: OSRS Wiki, level 6 has 10
            attack = 2
            strength = 3
            defence = 2
            magic = 1
            ranged = 1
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
            attack = Anims.GIANT_RAT_ATTACK
            death = Anims.GIANT_RAT_DEATH
            block = Anims.GIANT_RAT_BLOCK
        }
    }
}
