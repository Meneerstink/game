package gg.rsmod.plugins.content.npcs.definitions.animals

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.SEAGULL_6115, Npcs.SEAGULL_6116)

val table = DropTableFactory
val seagull =
    table.build {
        guaranteed {
            obj(Items.BONES)
        }
    }

table.register(seagull, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.SEAGULL_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 25
        }
        stats {
            hitpoints = if (it == Npcs.SEAGULL_6116) 100 else 60 // AUDIT-2612: OSRS Wiki, level 3 has 10
            attack = 1
            strength = 1
            defence = 1
            magic = 1
            ranged = 1
        }
        bonuses {
            attackStab = -47
            attackCrush = -42
            defenceStab = -42
            defenceSlash = -42
            defenceCrush = -42
            defenceMagic = -42
            defenceRanged = -42
        }
        anims {
            attack = Anims.SEAGULL_ATTACK
            death = Anims.SEAGULL_DEATH
            block = Anims.DUCK_BLOCK
        }
        slayer {
            level = 1
            experience = if (it == Npcs.SEAGULL_6116) 10.0 else 6.0
            assignment = SlayerAssignment.BIRD
        }
    }
}
