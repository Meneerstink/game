package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_DRAGON
val dropCombatLevel = 135
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_DRAGON_SPAWN)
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
        hitpoints = 1550
        attack = 250
        strength = 250
        defence = 125
        magic = 250
        ranged = 250
    }
    bonuses {
        defenceStab = 125
        defenceSlash = 125
        defenceCrush = 125
        defenceMagic = 125
        defenceRanged = 125
    }
    anims {
        attack = Anims.REVENANT_DRAGON_MELEE_ATTACK
        block = Anims.REVENANT_DRAGON_BLOCK
        death = Anims.REVENANT_DRAGON_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 155.0
        assignment = SlayerAssignment.GHOST
    }
}
