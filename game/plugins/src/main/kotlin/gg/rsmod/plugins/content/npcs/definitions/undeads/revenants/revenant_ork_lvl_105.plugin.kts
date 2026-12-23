package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_ORK
val dropCombatLevel = 105
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_ORK_SPAWN)
}

set_combat_def(id) {
    configs {
        attackSpeed = 5
        respawnDelay = 30
    }
    species {
        +NpcSpecies.UNDEAD
    }
    stats {
        hitpoints = 1080
        attack = 218
        strength = 218
        defence = 107
        magic = 218
        ranged = 228
    }
    bonuses {
        defenceStab = 107
        defenceSlash = 107
        defenceCrush = 107
        defenceMagic = 107
        defenceRanged = 107
    }
    anims {
        attack = Anims.REVENANT_ORK_MELEE_ATTACK
        block = Anims.REVENANT_ORK_BLOCK
        death = Anims.REVENANT_ORK_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 105.0
        assignment = SlayerAssignment.GHOST
    }
}
