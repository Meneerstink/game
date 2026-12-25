package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.content.bosses.BossRetrieval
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
    if (AlchemicalHydra.session(player)?.inside() == true) AlchemicalHydra.leave(player)
    else if (BossRetrieval.holds(player, AlchemicalHydra.ORRVOR)) {
        player.queue {
            orrvor("I have some items of yours here human. I'd recommend you collect them before returning to the lair.")
            if (options("Enter the lair and risk losing those items.", "No - stay out.", title = "Do you wish to proceed?") == 1) AlchemicalHydra.enter(player)
        }
    } else AlchemicalHydra.enter(player)
}

// Orrvor quo Maten (OSRS Wiki transcript): guards the lair and keeps the items of a death in it.
BossRetrieval.register(AlchemicalHydra.ORRVOR)

suspend fun QueueTask.orrvor(text: String) = chatNpc(text, npc = KaruulmIds.ORRVOR, facialExpression = FacialExpression.CALM_TALK)

suspend fun QueueTask.collect(asked: Boolean) {
    val holder = AlchemicalHydra.ORRVOR
    if (!BossRetrieval.holds(player, holder)) {
        orrvor((if (asked) "I do not." else "I don't have anything for you human.") + " If I did have any of your items, but you died before collecting them, they'll now be lost.")
        return
    }
    if (asked) orrvor("I do. I suppose you want them back.")
    val fee = BossRetrieval.due(player, holder)
    if (fee > 0 && options("Yes.", "No.", title = "Pay ${"%,d".format(java.util.Locale.ENGLISH, fee)} coins to get your items back?") != 1) return
    when (BossRetrieval.retrieve(player, holder)) {
        BossRetrieval.Result.EMPTY -> Unit
        BossRetrieval.Result.NO_COINS -> player.message("You don't have enough coins with you or in your bank to pay the fee.")
        BossRetrieval.Result.NO_SPACE -> player.message("You don't have enough inventory space to collect your items.")
        BossRetrieval.Result.RETRIEVED ->
            player.message(if (BossRetrieval.holds(player, holder)) "You don't have enough inventory space to collect the rest of your items." else "You collect your items from Orrvor quo Maten.")
    }
}

if (if_npc_has_option(KaruulmIds.ORRVOR, "collect")) {
    on_npc_option(npc = KaruulmIds.ORRVOR, option = "collect") { player.queue { collect(asked = false) } }
    on_npc_option(npc = KaruulmIds.ORRVOR, option = "talk-to") {
        player.queue {
            orrvor("Human.")
            when (options("What are you doing here?", "Do you have any of my items?", "I have to go.")) {
                1 -> {
                    chatPlayer("What are you doing here?")
                    orrvor("This passage leads to the lair of what your kind call the Alchemical Hydra. It is an ancient beast, the only one of its kind.")
                    orrvor("I am here to protect it. For protecting it will protect the balance. I make sure that only those who have permission can fight it.")
                    chatPlayer("How do I get permission?")
                    orrvor("Only Konar quo Maten can grant permission to fight the Alchemical Hydra. She will rarely grant this permission when the beast needs calming.")
                    when (options("Do you have any of my items?", "Thanks for the information.")) {
                        1 -> { chatPlayer("Do you have any of my items?"); collect(asked = true) }
                        2 -> chatPlayer("Thanks for the information.")
                    }
                }
                2 -> { chatPlayer("Do you have any of my items?"); collect(asked = true) }
                3 -> chatPlayer("I have to go.")
            }
        }
    }
}
DOORS.forEach { door ->
    shortcut(door, "open") { AlchemicalHydra.door(player) }
    shortcut(door, "quick-open") { AlchemicalHydra.door(player) }
}
