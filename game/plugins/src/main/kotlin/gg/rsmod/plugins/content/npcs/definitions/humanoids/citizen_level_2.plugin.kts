package gg.rsmod.plugins.content.npcs.definitions.humanoids

val ids =
    intArrayOf(
        Npcs.MAN,
        Npcs.MAN_2,
        Npcs.MAN_3,
        Npcs.MAN_24,
        Npcs.WOMAN_BRUNETTE_LONGSKIRT_4,
        Npcs.WOMAN_BRUNETTE_PONYTAIL_5,
        Npcs.WOMAN_WOMAN_BLOND_PONYTAIL_6,
        Npcs.MAN_16,
        Npcs.MAN_3223,
        Npcs.WOMAN_BLOND_LONGSKIRT_3226,
        Npcs.MAN_12346,
        Npcs.MAN_170,
        Npcs.MAN_3915,
        Npcs.MAN_5923,
        Npcs.WOMAN_25,
        Npcs.WOMAN_BLOND_5924,
    )

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed)

on_npc_pre_death(Npcs.MAN_2, Npcs.MAN_3, Npcs.WOMAN_BRUNETTE_PONYTAIL_5, Npcs.WOMAN_WOMAN_BLOND_PONYTAIL_6, Npcs.MAN_3915) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.HUMAN_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 25
        }
        stats {
            hitpoints = 70
            attack = 1
            strength = 1
            defence = 1
            magic = 1
            ranged = 1
        }
        bonuses {
            attackStab = 0
            attackCrush = 0
            defenceStab = -21
            defenceSlash = -21
            defenceCrush = -21
            defenceMagic = -21
            defenceRanged = -21
        }
        anims {
            attack = Anims.ATTACK_PUNCH
            death = Anims.HUMAN_DEATH
            block = Anims.BLOCK_UNARMED
        }
    }
}
