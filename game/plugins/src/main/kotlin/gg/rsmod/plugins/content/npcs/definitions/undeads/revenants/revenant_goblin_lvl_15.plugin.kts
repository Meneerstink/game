package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_GOBLIN
val dropCombatLevel = 15
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_GOBLIN_SPAWN)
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
        hitpoints = 140
        attack = 105
        strength = 105
        defence = 55
        magic = 105
        ranged = 105
    }
    bonuses {
        defenceStab = 55
        defenceSlash = 55
        defenceCrush = 55
        defenceMagic = 55
        defenceRanged = 55
    }
    anims {
        attack = Anims.REVENANT_GOBLIN_MELEE_ATTACK
        block = Anims.REVENANT_GOBLIN_BLOCK
        death = Anims.REVENANT_GOBLIN_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 25.0
        assignment = SlayerAssignment.GHOST
    }
}
