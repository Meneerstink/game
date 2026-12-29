package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.getLastHitBy
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses

/**
 * PETSPEC-2912 (owner 2026-12-29: "sommige combat pets willen we ancient curses geven en sommige ruinous prayers ... maximaal 3 combat pets zoiezo witch is 1
 * van en cold blooded we pakken dus de effecten maar flink generfd", then "volg je advies voor alles"): the three pets that pray, much weaker than the
 * player's own prayers, on monsters and players alike.
 *  - Witch, Ancient Curses: Soul Split heals herself [SOUL_SPLIT_HEAL] on a hit; Wrath hurts her enemy next to her by [WRATH_DAMAGE] when she falls.
 *  - Cold Blooded, Ruinous Powers: Purge takes [PURGE_DRAIN] prayer point of a player on a hit.
 *  - Deadman, Turmoil: the first [TURMOIL_CYCLES] cycles of a fight his highest hit is [TURMOIL_EXTRA] more.
 * The icon over the first two is in their npc definition (Turmoil has none in 2011 either).
 */
object PetPrayers {
    const val SOUL_SPLIT_HEAL = 1
    const val WRATH_DAMAGE = 2
    const val PURGE_DRAIN = 1
    const val TURMOIL_CYCLES = 50
    const val TURMOIL_EXTRA = 1

    /** The headicon of the pet's npc definition, both copies. */
    val ICONS: Map<FightingPet, PrayerIcon> = mapOf(UniquePet.SPOOKY_QUEEN to PrayerIcon.SOUL_SPLIT, UniquePet.COLD_BLOODED to PrayerIcon.RUINOUS_PURGE)

    private const val SOUL_SPLIT_GRAPHIC = 2264
    private const val WRATH_GRAPHIC = 2259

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
            PetMessages.prays(owner, pet, target)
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
            UniquePet.SPOOKY_QUEEN -> {
                if (npc.isDead() || npc.getCurrentLifepoints() >= npc.getMaximumLifepoints()) return
                npc.setCurrentLifepoints(minOf(npc.getMaximumLifepoints(), npc.getCurrentLifepoints() + SOUL_SPLIT_HEAL))
                target.graphic(SOUL_SPLIT_GRAPHIC)
                PetMessages.prays(owner, pet, target)
            }
            UniquePet.COLD_BLOODED -> {
                if (target !is Player || target.getCurrentPrayerPoints() <= 0) return
                target.decreasePrayerPoints(PURGE_DRAIN)
                PetMessages.prays(owner, pet, target)
            }
            else -> return
        }
    }

    /** The Witch falls: whoever she fought, standing next to her, is hurt - never killed by it, and never somebody else who walks by. */
    fun wrath(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
    ) {
        if (pet != UniquePet.SPOOKY_QUEEN) return
        npc.world.spawn(TileGraphic(npc.tile, id = WRATH_GRAPHIC, height = 0))
        val enemy = npc.getCombatTarget() ?: npc.getLastHitBy() ?: return
        if (enemy === owner || !enemy.isAlive() || enemy.tile.height != npc.tile.height || !enemy.tile.isWithinRadius(npc.tile, enemy.getSize())) return
        if (enemy is Player && !(enemy.tile.isMulti(npc.world) && npc.tile.isMulti(npc.world))) return
        val damage = minOf(WRATH_DAMAGE, enemy.getCurrentLifepoints() - 1)
        if (damage <= 0) return
        enemy.hit(damage = damage)
        PetMessages.wrath(owner, pet, enemy)
    }
}
