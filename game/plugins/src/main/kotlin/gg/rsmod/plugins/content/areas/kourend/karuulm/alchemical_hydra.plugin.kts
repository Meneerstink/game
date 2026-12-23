package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.content.combat.formula.ElementalWeakness
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.skills.agility.shortcut

// DONOR-2312-KOUREND-MONSTERS: the Alchemical Hydra (AlchemicalHydra.kt). Stats: OSRS Wiki 23-12-2026.

val ROCKS = 71785
val DOORS = intArrayOf(71790, 71791)

set_combat_def(KaruulmHydraIds.HYDRA) {
    configs {
        attackSpeed = 6
        respawnDelay = AlchemicalHydra.RESPAWN
        attackStyle = StyleType.MAGIC
        waitFullDeathAnimation = true
        poisonImmune = true
        venomImmune = true
    }
    species { +NpcSpecies.DRAGON }
    stats {
        hitpoints = 11_000
        attack = 100
        strength = 100
        defence = 100
        magic = 260
        ranged = 260
    }
    bonuses {
        attackMagic = 45
        magicDamageBonus = 20
        attackRanged = 45
        rangedStrengthBonus = 20
        defenceStab = 75
        defenceSlash = 150
        defenceCrush = 150
        defenceMagic = 150
        defenceRanged = 45
    }
    anims {
        attack = KaruulmHydraIds.POISON_MAGIC
        death = KaruulmHydraIds.DEATH
    }
    slayer {
        assignment = SlayerAssignment.HYDRAS
        level = 95
        experience = 1320.0
    }
}

ElementalWeakness.idOverrides[KaruulmHydraIds.HYDRA] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 50)

on_npc_combat(npc = KaruulmHydraIds.HYDRA) {
    npc.queue { AlchemicalHydra.handleSpecialCombat(this) }
}

// Every life starts in the poison phase with its shield up.
on_npc_spawn(KaruulmHydraIds.HYDRA) {
    val hydra = npc
    hydra.setTransmogId(-1)
    val session = AlchemicalHydra.session(hydra) ?: return@on_npc_spawn
    session.reset()
    hydra.hitModifier = { AlchemicalHydra.onHit(session, it) }
}

// It sinks down (8257) and lies as its dead form (8622) while it finishes (8258).
on_npc_pre_death(KaruulmHydraIds.HYDRA) {
    val hydra = npc
    AlchemicalHydra.session(hydra)?.let {
        it.fires.clear()
        it.pools.clear()
    }
    world.queue {
        wait(2)
        if (!hydra.isDead()) return@queue
        hydra.setTransmogId(KaruulmHydraIds.HYDRA_DEAD)
        hydra.animate(KaruulmHydraIds.DEATH_DEAD_FORM)
    }
}

on_npc_death(KaruulmHydraIds.HYDRA) {
    val killer = npc.killer() ?: return@on_npc_death
    val items = DropTableFactory.getDrop(killer, npc.id, rate = DropTableFactory.killRate(killer, npcId = npc.id)) ?: return@on_npc_death
    DropTableFactory.giveDrop(world, killer, npc.id, npc.getCentreTile(), KaruulmDrops.inOrder(killer, items))
}

shortcut(ROCKS, "climb") {
    if (AlchemicalHydra.session(player)?.inside() == true) AlchemicalHydra.leave(player) else AlchemicalHydra.enter(player)
}
DOORS.forEach { door ->
    shortcut(door, "open") { AlchemicalHydra.door(player) }
    shortcut(door, "quick-open") { AlchemicalHydra.door(player) }
}
