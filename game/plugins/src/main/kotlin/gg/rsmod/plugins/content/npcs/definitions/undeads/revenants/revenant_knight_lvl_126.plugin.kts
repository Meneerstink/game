package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_KNIGHT
val dropCombatLevel = 126
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_KNIGHT_SPAWN)
}

set_combat_def(id) {
    configs {
        attackSpeed = 5
        respawnDelay = 30
        poisonDamage = 6
    }
    species {
        +NpcSpecies.UNDEAD
    }
    stats {
        hitpoints = 1430
        attack = 215
        strength = 215
        defence = 115
        magic = 230
        ranged = 230
    }
    bonuses {
        defenceStab = 115
        defenceSlash = 115
        defenceCrush = 115
        defenceMagic = 115
        defenceRanged = 115
    }
    anims {
        attack = Anims.REVENANT_KNIGHT_MELEE_ATTACK
        block = Anims.REVENANT_KNIGHT_BLOCK
        death = Anims.REVENANT_KNIGHT_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 143.0
        assignment = SlayerAssignment.GHOST
    }
}
