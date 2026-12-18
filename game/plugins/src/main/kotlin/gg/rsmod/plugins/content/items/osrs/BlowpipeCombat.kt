package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.refreshBonuses
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.strategy.ranged.AvasDevices
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedProjectile
import gg.rsmod.plugins.content.combat.venom

/** Firing side of the Toxic blowpipe (see [Blowpipe] for the sourced charge rules). */
object BlowpipeCombat {
    private const val WEAPON_SLOT = 3

    /**
     * OSRS Wiki "Hit delay": thrown weapons and the blowpipe use 1 + floor(distance / 6); Toxic Siphon hits after 2 ticks
     * at distance 4 or 5. This server schedules ranged hits one tick after the wiki count (its bow delay is
     * 2 + floor((3 + distance) / 6) against the wiki's 1 + ...), and the same offset is kept here.
     */
    fun hitDelay(
        distance: Int,
        special: Boolean,
    ): Int = (if (special && distance in 4..5) 2 else 1 + distance / 6) + 1

    /**
     * Toxic Siphon projectile, Kronos special/ranged/ToxicBlowpipe.java:15 `new Projectile(1043, 35, 36, 32, 39, 3, 15, 105)`
     * (gfx, start height, end height, delay, duration start, duration per extra tile, curve, offset); Kronos
     * PlayerCombat.attackWithBlowpipe sends ONLY this projectile for the special (no dart projectile). OSRS 1043 = local
     * [OsrsGfx.TOXIC_BLOWPIPE_SPECIALATTACK].
     */
    const val SIPHON_START_HEIGHT = 35
    const val SIPHON_END_HEIGHT = 36
    const val SIPHON_DELAY = 32
    const val SIPHON_DURATION_START = 39
    const val SIPHON_DURATION_PER_TILE = 3
    const val SIPHON_CURVE = 15
    const val SIPHON_OFFSET = 105

    /** Kronos Projectile.send: duration = durationStart + durationIncrement * max(0, distance - 1); end cycle = delay + duration. */
    fun siphonEndCycle(distance: Int): Int = SIPHON_DELAY + SIPHON_DURATION_START + SIPHON_DURATION_PER_TILE * maxOf(0, distance - 1)

    /**
     * Fires one blowpipe shot when a charged blowpipe is wielded: the loaded dart's projectile (667 dart graphics) or, for
     * Toxic Siphon, the Kronos siphon projectile; the thrown sound, and the charge cost of the shot. Returns false when no
     * blowpipe with darts is wielded.
     */
    fun fire(
        player: Player,
        target: Pawn,
        siphon: Boolean = false,
    ): Boolean {
        val pipe = player.getEquipment(EquipmentType.WEAPON)?.takeIf { Blowpipe.isCharged(it.id) } ?: return false
        val dart = Blowpipe.dart(pipe) ?: return false
        val world = player.world
        if (siphon) {
            world.spawn(
                player.createProjectile(
                    target = target,
                    gfx = OsrsGfx.TOXIC_BLOWPIPE_SPECIALATTACK,
                    startHeight = SIPHON_START_HEIGHT,
                    endHeight = SIPHON_END_HEIGHT,
                    angle = SIPHON_CURVE,
                    steepness = SIPHON_OFFSET,
                    delay = SIPHON_DELAY,
                    lifespan = siphonEndCycle(player.tile.getDistance(target.tile)),
                ),
            )
        } else {
            RangedProjectile.values.firstOrNull { dart.itemId in it.items }?.let { world.spawn(player.createProjectile(target, it.gfx, it.type)) }
        }
        player.playSound(Sfx.THROWN)
        // Ava's devices do not work through metallic torso armour (AvasDevices).
        val capeId = if (AvasDevices.interferes(player)) null else player.getEquipment(EquipmentType.CAPE)?.id?.let {
            gg.rsmod.plugins.content.skills.RangingSkillcape.attractionDevice(player, it)
        }
        val cost = Blowpipe.spendShot(pipe, world.randomDouble(), world.randomDouble(), capeId)
        player.equipment[WEAPON_SLOT] = cost.result
        if (cost.result.id != pipe.id) player.refreshBonuses()
        return true
    }

    /** OSRS Wiki "Toxic blowpipe": a 25% chance of inflicting venom per attack (toxic / blazing blowpipe only). */
    fun rollVenom(
        player: Player,
        target: Pawn,
    ) {
        val weapon = player.getEquipment(EquipmentType.WEAPON)?.id
        if (Blowpipe.Pipe.forItem(weapon)?.toxic != true) {
            gg.rsmod.game.model.GearTrace.event("VENOM_INELIGIBLE", player, target) { "weaponAtImpact=$weapon" }
            return
        }
        val roll = player.world.randomDouble()
        val triggered = roll < Blowpipe.VENOM_CHANCE
        gg.rsmod.game.model.GearTrace.event("VENOM_ROLL", player, target) {
            "roll=$roll triggered=$triggered weaponAtImpact=$weapon"
        }
        if (triggered) target.venom()
    }
}
