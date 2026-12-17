package gg.rsmod.plugins.content.npcs.definitions.humanoids

/**
 * Handles the Al-Kharid warrior definitions.
 * Drops: data/cfg/npcs/drop-tables.json row 18 (OSRS Wiki Al Kharid warrior, members rows); the easy clue rolls via
 * data/cfg/clue/npc-sources.json. DROPS-OSRS-DIFF-REST2/22: the old hand-written table here (coins 5, no energy potion,
 * minor herb table 84/1024) won over the bulk row, so it is gone.
 * TODO Add a way for all surrounding warriors to attack player if one becomes under attack
 * @author Kevin Senez <ksenez94@gmail.com>
 */

val NPC_ID = Npcs.ALKHARID_WARRIOR

on_npc_pre_death(NPC_ID) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.HUMAN_DEATH)
}

set_combat_def(npc = NPC_ID) {
    configs {
        attackSpeed = 4
        respawnDelay = 25
    }
    stats {
        hitpoints = 190
        attack = 7
        strength = 5
        defence = 4
    }
    bonuses {
        attackBonus = 10
        strengthBonus = 9
        defenceStab = 12
        defenceSlash = 15
        defenceCrush = 10
        defenceMagic = -1
        defenceRanged = 12
    }
    anims {
        attack = Anims.ATTACK_SLASH
        block = Anims.BLOCK_LONGSWORD
        death = Anims.HUMAN_DEATH
    }
}
