package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_HELLHOUND
val dropCombatLevel = 90
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_HELLHOUND_SPAWN)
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
        hitpoints = 800
        attack = 220
        strength = 220
        defence = 100
        magic = 220
        ranged = 220
    }
    bonuses {
        defenceStab = 100
        defenceSlash = 100
        defenceCrush = 100
        defenceMagic = 100
        defenceRanged = 100
    }
    anims {
        attack = Anims.REVENANT_HELLHOUND_MELEE_ATTACK
        block = Anims.REVENANT_HELLHOUND_BLOCK
        death = Anims.REVENANT_HELLHOUND_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 80.0
        assignment = SlayerAssignment.GHOST
    }
}
