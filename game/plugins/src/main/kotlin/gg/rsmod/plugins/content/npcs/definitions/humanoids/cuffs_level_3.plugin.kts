package gg.rsmod.plugins.content.npcs.definitions.humanoids

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed)

set_combat_def(Npcs.CUFFS) {
    configs {
        attackSpeed = 4
        respawnDelay = 25
    }
    stats {
        hitpoints = 70
        attack = 1
        strength = 1
        defence = 3
        magic = 1
        ranged = 1
    }
    bonuses {
        defenceStab = 5
        defenceSlash = 5
        defenceCrush = 5
        defenceMagic = 5
        defenceRanged = 5
    }
    anims {
        attack = Anims.ATTACK_PUNCH
        death = Anims.HUMAN_DEATH
        block = Anims.BLOCK_ONE_HAND
    }
}
