package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmIds

// OSRS-ONTBREKEND-2012/13 (nachtlijst 20-12): the superior Slayer monsters - combat definitions, drops and death (SlayerSuperiors).
// Owned foes (SlayerSuperiors.spawn): respawnDelay 0, they never come back by themselves.

SlayerSuperiors.registerDrops()

SlayerSuperiors.ROSTER.forEach { s ->
    set_combat_def(s.id) {
        configs {
            attackSpeed = if (s.id == KaruulmIds.COLOSSAL_HYDRA) 6 else 4
            respawnDelay = 0
            attackStyle = when (s.style) {
                SlayerSuperiors.Style.MAGIC -> StyleType.MAGIC
                SlayerSuperiors.Style.RANGED -> StyleType.RANGED
                else -> s.melee
            }
            if (s.style == SlayerSuperiors.Style.OWN) {
                waitFullDeathAnimation = true
                poisonImmune = s.id != KaruulmIds.COLOSSAL_HYDRA
                venomImmune = s.id != KaruulmIds.COLOSSAL_HYDRA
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
            if (s.id == KaruulmIds.SHADOW_WYRM) { strengthBonus = 30; magicDamageBonus = 30 }
            if (s.id == KaruulmIds.GUARDIAN_DRAKE) { strengthBonus = 12; attackRanged = 40 }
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

on_npc_combat(*SlayerSuperiorCombat.ids) {
    npc.queue { SlayerSuperiorCombat.handleSpecialCombat(this) }
}

on_npc_death(*SlayerSuperiors.IDS) {
    SlayerSuperiors.drop(world, npc.killer() ?: return@on_npc_death, npc)
}

on_item_on_npc(item = Items.ROCK_HAMMER, npc = 15399) {
    SlayerEquipment.finish(player, player.getInteractingNpc())
}

// Test/admin: `::superior <monster npc id>` = the superior of that monster appears for you as after a lucky task kill (owned, leaves,
// loot = superior table + 3 rolls of the monster). For the testers and the owner; the real chance is SlayerSuperiors.roll.
on_command("superior", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    val id = player.getCommandArgs().firstOrNull()?.toIntOrNull()
    val name = id?.let { world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, it)?.name }
    val superior = name?.let { SlayerSuperiors.forInferior(it) }
    if (id == null || superior == null) {
        player.message("Usage: ::superior <npc id of a monster with a superior, e.g. 1615 abyssal demon>")
        return@on_command
    }
    if (!SlayerSuperiors.spawn(player, superior, id, player.tile)) player.message("No superior: it could not spawn here.")
}
