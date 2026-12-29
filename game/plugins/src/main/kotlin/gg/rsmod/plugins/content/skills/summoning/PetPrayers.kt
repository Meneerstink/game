package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.ext.sendRunEnergy
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses

/**
 * PETSPEC-2912 (owner 2026-12-29: "sommige combat pets willen we ancient curses geven en sommige ruinous prayers ... we pakken dus de effecten maar flink
 * generfd"), divided anew the same afternoon: "witch krijgt purge alleen boven de hoofd coldblooded krijgt leech ranged en leech magic flink generfd en
 * soulsplit boven de hoofd ... alle effecten flink generfd met echte animaties". Much weaker than the player's own prayers, on monsters and players alike.
 *  - Cold Blooded, Ancient Curses: Soul Split heals him [SOUL_SPLIT_HEAL] on a hit; Leech Ranged and Leech Magic each take one level at [LEECH_CHANCE] in a
 *    hundred hits (the curse's own chance), never more than [LEECH_FLOOR] under the enemy's own level.
 *  - Slow Death, Ancient Curses ("allooord voor alles"): Leech Magic likewise, and Leech Energy takes [LEECH_ENERGY] run energy of a player.
 *  - Witch, Ruinous Powers: Purge takes [PURGE_DRAIN] prayer point of a player on a hit.
 *  - Deadman, Turmoil: the first [TURMOIL_CYCLES] cycles of a fight his highest hit is [TURMOIL_EXTRA] more.
 * The icon is in the npc definition; Turmoil and the Leeches have none in 2011 either.
 */
object PetPrayers {
    const val SOUL_SPLIT_HEAL = 1
    const val PURGE_DRAIN = 1
    const val TURMOIL_CYCLES = 50
    const val TURMOIL_EXTRA = 1
    const val LEECH_CHANCE = 20.0
    const val LEECH_FLOOR = 3
    const val LEECH_ENERGY = 3.0

    /** The headicon of the pet's npc definition, both copies. */
    val ICONS: Map<FightingPet, PrayerIcon> = mapOf(UniquePet.COLD_BLOODED to PrayerIcon.SOUL_SPLIT, UniquePet.SPOOKY_QUEEN to PrayerIcon.RUINOUS_PURGE)

    /** Tried in this order after a hit; like a player's, one leech a hit. */
    val LEECHES: Map<FightingPet, List<AncientCurse>> =
        mapOf(
            UniquePet.COLD_BLOODED to listOf(AncientCurse.LEECH_RANGED, AncientCurse.LEECH_MAGIC),
            UniquePet.ZURIEL to listOf(AncientCurse.LEECH_MAGIC, AncientCurse.LEECH_ENERGY),
        )

    // The flights, impacts and sounds of AncientCurses.applySoulSplit and applySapLeech.
    private const val SOULS = 2263
    private const val SOULS_IMPACT = 2264
    private const val FLIGHT_HEIGHT = 35
    private const val FLIGHT_DELAY = 5
    private const val FLIGHT_LIFESPAN = 20
    private const val ONE_TICK = 30
    private const val LEECH_CAST_SOUND = 8109
    private const val LEECH_IMPACT_SOUND = 8110

    /** The cycle his fight began and that of his last attack. */
    private val FIGHT = AttributeKey<Pair<Int, Int>>()

    /** Turmoil's extra on this attack; 0 for everybody else and when it has worn off. */
    fun turmoil(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ): Int {
        if (pet != UniquePet.DEADMAN) return 0
        val now = npc.world.currentCycle
        val fight = npc.attr[FIGHT]
        val began = if (fight == null || now - fight.second > PetMessages.FIGHT_MEMORY) now else fight.first
        npc.attr[FIGHT] = began to now
        if (began == now) {
            npc.graphic(PetArrows.onPet(AncientCurses.TURMOIL_ACTIVATION_GRAPHIC))
            PetMessages.prays(owner, pet, target, PetMessages.TURMOIL)
        }
        return if (now - began < TURMOIL_CYCLES) TURMOIL_EXTRA else 0
    }

    /** After a hit of his that hurt [target]. */
    fun hit(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ) {
        when (pet) {
            UniquePet.COLD_BLOODED -> soulSplit(owner, npc, pet, target)
            UniquePet.SPOOKY_QUEEN -> purge(owner, npc, pet, target)
        }
        LEECHES[pet]?.firstOrNull { npc.world.percentChance(LEECH_CHANCE) && leech(owner, npc, pet, target, it) }
    }

    private fun fly(
        from: Pawn,
        to: Pawn,
        graphic: Int,
        delay: Int = FLIGHT_DELAY,
    ) = from.world.spawn(from.createProjectile(to, graphic, FLIGHT_HEIGHT, FLIGHT_HEIGHT, angle = 0, steepness = 0, delay = delay, lifespan = FLIGHT_LIFESPAN))

    /** The souls fly out, and back with what they took. */
    private fun soulSplit(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ) {
        if (npc.isDead() || npc.getCurrentLifepoints() >= npc.getMaximumLifepoints()) return
        npc.setCurrentLifepoints(minOf(npc.getMaximumLifepoints(), npc.getCurrentLifepoints() + SOUL_SPLIT_HEAL))
        fly(npc, target, SOULS)
        FamiliarAudio.play(owner, AncientCurses.SOUL_SPLIT_HIT_SOUND, at = npc.tile)
        soulsReturn(owner, npc, target)
        PetMessages.prays(owner, pet, target, PetMessages.SOUL_SPLIT)
    }

    private fun soulsReturn(
        owner: Player,
        npc: Npc,
        target: Pawn,
    ) {
        target.graphic(SOULS_IMPACT, delay = ONE_TICK)
        fly(target, npc, SOULS, delay = ONE_TICK + FLIGHT_DELAY)
        FamiliarAudio.play(owner, AncientCurses.SOUL_SPLIT_RETURN_SOUND, delay = ONE_TICK, at = target.tile)
    }

    /** OSRS shows nothing for Purge itself; what flies to her is how the game shows drained prayer everywhere else, the souls of Soul Split. */
    private fun purge(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ) {
        if (target !is Player || target.getCurrentPrayerPoints() <= 0) return
        target.decreasePrayerPoints(PURGE_DRAIN)
        soulsReturn(owner, npc, target)
        PetMessages.prays(owner, pet, target, PetMessages.PURGE)
    }

    /** One level, or some run energy, of what [curse] leeches; false, and nothing to be seen, when he may take no more. */
    fun leech(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
        curse: AncientCurse,
    ): Boolean {
        if (curse == AncientCurse.LEECH_ENERGY) {
            if (target !is Player || target.runEnergy <= 0.0) return false
            target.runEnergy = (target.runEnergy - LEECH_ENERGY).coerceAtLeast(0.0)
            target.sendRunEnergy(target.runEnergy.toInt())
        } else {
            val skill = curse.drains.single()
            if (SpecialAttackSupport.currentLevel(target, skill) <= maxOf(1, SpecialAttackSupport.baseLevel(target, skill) - LEECH_FLOOR)) return false
            SpecialAttackSupport.drain(target, skill, 1)
        }
        curse.castAnimation?.let { npc.animate(it) }
        curse.castGraphic?.let { npc.graphic(PetArrows.onPet(it)) }
        curse.projectileGraphic?.let { fly(npc, target, it) }
        curse.targetGraphic?.let { target.graphic(it, delay = ONE_TICK) }
        FamiliarAudio.play(owner, LEECH_CAST_SOUND, at = npc.tile)
        FamiliarAudio.play(owner, LEECH_IMPACT_SOUND, delay = ONE_TICK, at = target.tile)
        PetMessages.prays(owner, pet, target, PetMessages.LEECHES.getValue(curse))
        return true
    }
}
