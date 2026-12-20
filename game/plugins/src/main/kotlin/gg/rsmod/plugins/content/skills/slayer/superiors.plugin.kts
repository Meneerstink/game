package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.combat.StyleType

// OSRS-ONTBREKEND-2012/13 (nachtlijst 20-12): the superior Slayer monsters - combat definitions, drops and death (SlayerSuperiors).
// Owned foes (SlayerSuperiors.spawn): respawnDelay 0, they never come back by themselves.

SlayerSuperiors.registerDrops()

SlayerSuperiors.ROSTER.forEach { s ->
    set_combat_def(s.id) {
        configs {
            attackSpeed = 4
            respawnDelay = 0
            attackStyle = when (s.style) {
                SlayerSuperiors.Style.MAGIC -> StyleType.MAGIC
                SlayerSuperiors.Style.RANGED -> StyleType.RANGED
                else -> s.melee
            }
        }
        stats {
            hitpoints = s.hp * 10
            attack = s.att
            strength = s.str
            defence = s.def
            magic = s.mag
            ranged = s.rng
        }
        bonuses {
            defenceStab = s.defence[0]
            defenceSlash = s.defence[1]
            defenceCrush = s.defence[2]
            defenceMagic = s.defence[3]
            defenceRanged = s.defence[4]
            // Marble gargoyle: ranged strength +20 (osrsbox).
            if (s.id == 15399) rangedStrengthBonus = 20
        }
        anims {
            attack = s.attackAnim
            block = s.blockAnim
            death = s.deathAnim
        }
        s.species?.let { kind -> species { +kind } }
        slayer {
            assignment = s.assignment
            level = s.slayerLevel
            experience = s.slayerXp
            // Marble gargoyle: smashed with a rock hammer like a gargoyle (gargoyle_lvl_111.plugin.kts).
            if (s.id == 15399) deathBlowLifepoints = 80
        }
    }
}

on_npc_combat(*SlayerSuperiors.IDS) {
    npc.queue { SlayerSuperiorCombat.handleSpecialCombat(this) }
}

on_npc_death(*SlayerSuperiors.IDS) {
    SlayerSuperiors.drop(world, npc.killer() ?: return@on_npc_death, npc)
}

on_item_on_npc(item = Items.ROCK_HAMMER, npc = 15399) {
    SlayerEquipment.finish(player, player.getInteractingNpc())
}
