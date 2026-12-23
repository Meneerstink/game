package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_GOBLIN_13468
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
        hitpoints = 300
        attack = 117
        strength = 117
        defence = 70
        magic = 117
        ranged = 117
    }
    bonuses {
        defenceStab = 70
        defenceSlash = 70
        defenceCrush = 70
        defenceMagic = 70
        defenceRanged = 70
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
        experience = 35.0
        assignment = SlayerAssignment.GHOST
    }
}
