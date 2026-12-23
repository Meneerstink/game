package gg.rsmod.plugins.content.npcs.definitions.humanoids

val ids = intArrayOf(Npcs.MARKET_GUARD_2236)

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.HUMAN_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 5
            respawnDelay = 50
        }
        stats {
            hitpoints = 220
            attack = 17
            strength = 18
            defence = 13
            magic = 1
            ranged = 1
        }
        bonuses {
            attackStab = 9
            attackCrush = 7
            defenceStab = 24
            defenceSlash = 14
            defenceCrush = 19
            defenceMagic = 4
            defenceRanged = 16
        }
        anims {
            attack = Anims.ATTACK_SLASH
            death = Anims.HUMAN_DEATH
            block = Anims.BLOCK_SHIELD
        }
    }
}
