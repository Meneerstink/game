package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_HOBGOBLIN
val dropCombatLevel = 60
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_HOBGOBLIN_SPAWN)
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
        hitpoints = 880
        attack = 178
        strength = 178
        defence = 92
        magic = 178
        ranged = 178
    }
    bonuses {
        defenceStab = 92
        defenceSlash = 92
        defenceCrush = 92
        defenceMagic = 92
        defenceRanged = 92
    }
    anims {
        attack = Anims.REVENANT_HOBGOBLIN_MELEE_ATTACK
        block = Anims.REVENANT_HOBGOBLIN_BLOCK
        death = Anims.REVENANT_HOBGOBLIN_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 72.0
        assignment = SlayerAssignment.GHOST
    }
}
