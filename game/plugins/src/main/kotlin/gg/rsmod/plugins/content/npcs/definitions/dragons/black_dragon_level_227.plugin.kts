package gg.rsmod.plugins.content.npcs.definitions.dragons

val ids =
    intArrayOf(
        Npcs.BLACK_DRAGON,
        Npcs.BLACK_DRAGON_4673,
        Npcs.BLACK_DRAGON_4674,
        Npcs.BLACK_DRAGON_4675,
        Npcs.BLACK_DRAGON_4676,
    )

// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed).

on_npc_pre_death(Npcs.BLACK_DRAGON_4673) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.DRAGON_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 30
        }
        species {
            +NpcSpecies.BASIC_DRAGON
            +NpcSpecies.FIERY
        }
        stats {
            hitpoints = 1900
            attack = 200
            strength = 200
            defence = 200
            magic = 100
            ranged = 1
        }
        bonuses {
            defenceStab = 50
            defenceSlash = 70
            defenceCrush = 70
            defenceMagic = 60
            defenceRanged = 50
        }
        anims {
            attack = Anims.DRAGON_ATTACK
            block = Anims.DRAGON_BLOCK
            death = Anims.DRAGON_DEATH
        }
        aggro {
            radius = 4
        }
    }
}
