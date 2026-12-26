package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.skills.mining.RockType

/**
 * The right-click abilities on the familiar itself that are their own power and need no scroll (owner 2026-12-26 "ja bouw alle 5").
 * Void UnicornStallion / SmokeDevil / KaramthulhuOverlord / DesertWyrm, Darkan BarkerToad and Interactions. The other named options
 * (Drain, Special, Strike, Fireball, Ash-blast) have no such power in any donor and keep casting the scroll's special move.
 */
object FamiliarAbilities {
    /** Void CURE_COST and the smoke devil's / overlord's price, in summoning points (Darkan's Cure asks 2 as well). */
    const val POINTS = 2

    /** Void `spiral(7)` and 2009scape getClosestRock: how far the wyrm looks for rocks. */
    const val BURROW_RADIUS = 7
    const val BURROW_CYCLES = 8

    /**
     * What the wyrm digs up, best first. 2009scape DesertWyrmNPC only takes rocks below silver; Void has no limit, which would make a
     * desert wyrm beside a runite rock an endless source of runite ore.
     */
    val BURROW_ROCKS = listOf(RockType.IRON, RockType.TIN, RockType.COPPER, RockType.CLAY)

    private val BURROWING_UNTIL = AttributeKey<Int>()

    /** @return true when [option] is a power of its own; false leaves it to the special move. */
    fun use(
        player: Player,
        familiar: Npc,
        option: String,
    ): Boolean {
        when (SummoningPouchData.values.firstOrNull { it.npc == familiar.id } to option.lowercase()) {
            SummoningPouchData.UNICORN_STALLION to "cure" -> cure(player, familiar)
            SummoningPouchData.SMOKE_DEVIL to "flames" ->
                spell(player, familiar, animation = 7816, graphic = -1, projectile = 1473, sound = DUST_DEVIL_FIRE, impactSound = DUST_DEVIL_FIRE_IMPACT)
            SummoningPouchData.KARAMTHULHU_OVERLORD to "drown" ->
                spell(player, familiar, animation = 7970, graphic = 1474, projectile = 1477, sound = KARAMTHULHU_ATTACK)
            SummoningPouchData.DESERT_WYRM to "burrow" -> burrow(player, familiar)
            SummoningPouchData.BARKER_TOAD to "cannon" -> cannon(player, familiar)
            else -> return false
        }
        return true
    }

    private fun cure(
        player: Player,
        familiar: Npc,
    ) {
        if (!Poison.isPoisoned(player)) {
            player.message("You're not suffering from poison!")
            return
        }
        if (!Familiar.spendPoints(player, POINTS)) return
        familiar.animate(8267)
        familiar.graphic(1356)
        FamiliarAudio.play(player, HEALING_AURA_SOUND)
        Poison.cure(player)
        player.message("Your unicorn stallion cures your poison.")
    }

    private fun spell(
        player: Player,
        familiar: Npc,
        animation: Int,
        graphic: Int,
        projectile: Int,
        sound: Int,
        impactSound: Int? = null,
    ) {
        if (Familiar.currentPoints(player) < POINTS) {
            player.message(Familiar.NOT_ENOUGH_POINTS)
            return
        }
        if (strike(player, familiar, { normalHit(familiar, it) }, animation, graphic, projectile, HitType.MAGIC, sound, impactSound)) Familiar.spendPoints(player, POINTS)
    }

    /** Flames and Drown never miss but hit no harder than the familiar's own attack (as in Void), on players too. */
    private fun normalHit(
        familiar: Npc,
        target: Pawn,
    ): Int = SummoningCombatDefinitions.getByNpc(familiar.id)?.let { FamiliarCombat.maxHitAgainst(it, target) } ?: 0

    /**
     * The cannonball: Toad Bark's damage on a monster. NERF-2612: on a player the toad's own hit against players - the owner's figures
     * know no familiar special that hurts players harder than that (it did 30, and never missed).
     */
    fun cannonHit(
        familiar: Npc,
        target: Pawn,
    ): Int = if (target is Player) normalHit(familiar, target) else SummoningSpecialMoves.TOAD_BARK_MAX_HIT

    /** Darkan BarkerToad.shootCannonball: a loaded cannonball needs no scroll; the scroll (Toad Bark) needs no cannonball. */
    private fun cannon(
        player: Player,
        familiar: Npc,
    ) {
        if (!FamiliarPerks.toadLoaded(familiar)) {
            player.message("Your toad needs to be loaded with a cannonball first.")
            return
        }
        if (strike(player, familiar, { cannonHit(familiar, it) }, 7703, 1401, 1402, HitType.RANGE, BARKER_TOAD_SPECIAL_ATTACK)) FamiliarPerks.unloadToad(familiar)
    }

    /** One extra-strong attack in place of a normal one, on whoever the familiar or else its owner is fighting. */
    private fun strike(
        player: Player,
        familiar: Npc,
        /** The hardest hit on that target, x10. */
        maxHit: (Pawn) -> Int,
        animation: Int,
        graphic: Int,
        projectile: Int,
        hitType: HitType,
        sound: Int,
        impactSound: Int? = null,
    ): Boolean {
        val target = familiar.getCombatTarget() ?: player.getCombatTarget()
        if (target == null) {
            player.message("Your familiar has no target to attack.")
            return false
        }
        return FamiliarCombat.strike(player, familiar, target, maxHit(target).toDouble(), animation, graphic, projectile, hitType, sound, impactSound)
    }

    /** The best ore of the rocks with these object ids, or null. */
    fun burrowOre(objects: Collection<Int>): Int? = BURROW_ROCKS.firstOrNull { rock -> rock.objectIds.any { it in objects } }?.reward

    private fun burrow(
        player: Player,
        familiar: Npc,
    ) {
        val world = player.world
        if ((familiar.attr[BURROWING_UNTIL] ?: 0) > world.currentCycle) return
        val rocks =
            (-BURROW_RADIUS..BURROW_RADIUS).flatMap { x ->
                (-BURROW_RADIUS..BURROW_RADIUS).mapNotNull { z -> world.getObject(player.tile.transform(x, z), ObjectType.INTERACTABLE)?.id }
            }.toSet()
        val ore = burrowOre(rocks)
        if (ore == null) {
            player.message("There are no rocks around here for the desert wyrm to mine from!")
            return
        }
        familiar.attr[BURROWING_UNTIL] = world.currentCycle + BURROW_CYCLES + 1
        familiar.animate(7800)
        familiar.graphic(1412)
        world.queue {
            wait(BURROW_CYCLES)
            if (!player.isOnline || Familiar.current(player) !== familiar) return@queue
            Familiar.call(player)
            world.spawn(GroundItem(ore, 1, familiar.tile, player))
        }
    }

    /** 2009scape UnicornStallionNPC plays HEALING_AURA for its Cure option too. */
    private const val HEALING_AURA_SOUND = 4372

    // Official names (lore_...): RuneLite SoundEffectID of the byte-equal OSRS synth.
    private const val DUST_DEVIL_FIRE = 4311
    private const val DUST_DEVIL_FIRE_IMPACT = 4286
    private const val KARAMTHULHU_ATTACK = 4179
    private const val BARKER_TOAD_SPECIAL_ATTACK = 4310
}
