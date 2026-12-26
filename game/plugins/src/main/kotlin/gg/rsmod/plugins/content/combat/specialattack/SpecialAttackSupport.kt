package gg.rsmod.plugins.content.combat.specialattack

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedProjectile
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import gg.rsmod.plugins.content.mechanics.pvp.CityGuards

/**
 * Shared helpers for the bulk special-attack import (2026-09-10). Mechanics are ported from the
 * 2009scape special handlers (content/global/handlers/item/equipment/special) with 2011 wiki
 * values; these helpers keep every weapon plugin down to its own numbers and visuals.
 */
object SpecialAttackSupport {
    /**
     * Rolls and deals one melee hit. [accuracy]/[damage] are the special multipliers; [minFraction]
     * sets a guaranteed floor as a fraction of the max hit. Returns the damage dealt in real
     * hitpoints.
     */
    fun meleeHit(
        player: Player,
        target: Pawn,
        accuracy: Double = 1.0,
        damage: Double = 1.0,
        delay: Int = 1,
        minFraction: Double = 0.0,
        forceLand: Boolean = false,
        /** Forced defence style of the accuracy roll (OSRS DPS calculator `getNPCDefenceRoll`); `null` = the current style. */
        defenceStyle: gg.rsmod.game.model.combat.StyleType? = null,
        traceSpecial: String? = null,
        onHit: (Int) -> Unit = {},
    ): Int {
        val world = player.world
        val maxHit = MeleeCombatFormula.getMaxHit(player, target, specialAttackMultiplier = damage)
        val acc =
            if (defenceStyle != null) {
                MeleeCombatFormula.getAccuracyAgainst(player, target, accuracy, defenceStyle)
            } else {
                MeleeCombatFormula.getAccuracy(player, target, specialAttackMultiplier = accuracy)
            }
        val roll = if (forceLand) null else world.randomDouble()
        val landHit = roll == null || acc >= roll
        if (traceSpecial != null && roll != null) {
            GearTrace.event("ACCURACY_ROLL", player, target) {
                "special=$traceSpecial accuracy=$acc roll=$roll landed=$landHit maxHit=$maxHit"
            }
        }
        val pawnHit =
            player.dealHit(
                target = target,
                minHit = (maxHit * minFraction).coerceAtLeast(0.1),
                maxHit = maxHit.coerceAtLeast(0.2),
                landHit = landHit,
                delay = delay,
                hitType = HitType.MELEE,
            )
        val dealt = pawnHit.hit.hitmarks.sumOf { it.damage }
        if (landHit && dealt > 0) {
            pawnHit.hit.addAction { onHit(dealt) }
        }
        return if (landHit) dealt else 0
    }

    /**
     * Fires the equipped ammunition at [target] as a special shot: spawns the ammo projectile,
     * consumes one piece of ammo (dropping it under the target with the normal 80% chance) and
     * deals a ranged hit. Returns -1 when no usable ammo is equipped.
     */
    fun rangedShot(
        player: Player,
        target: Pawn,
        accuracy: Double = 1.0,
        damage: Double = 1.0,
        delay: Int = -1,
        minFraction: Double = 0.0,
        forceLand: Boolean = false,
        projectileGfx: Int = -1,
        projectileDelayOffset: Int = 0,
        consumeAmmo: Boolean = true,
        /** Non-null for crossbow specials that interact with enchanted bolt effects (Armadyl Eye, Evoke). */
        boltSpecial: gg.rsmod.plugins.content.combat.strategy.ranged.ammo.EnchantedBolts.Special? = null,
        /** A special with its own max hit formula (Snapshot) replaces the formula's max hit; [damage] is then ignored. */
        maxHitOverride: ((ammoId: Int) -> Double)? = null,
        traceShot: String? = null,
        onHit: (Int) -> Unit = {},
    ): Int {
        val world = player.world
        // Ammo slot first, then a worn Dizana's quiver's stored ammo (RangedAmmo).
        val fired = gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.fired(player)
        val ammo = fired?.item
        val ammoProjectile = ammo?.let { a -> RangedProjectile.values.firstOrNull { a.id in it.items } }
        if (ammo == null || ammoProjectile == null) {
            player.message("You have no ammo left in your quiver.")
            return -1
        }
        val gfx = if (projectileGfx > -1) projectileGfx else ammoProjectile.gfx
        val projectile = player.createProjectile(target, gfx, ammoProjectile.type)
        ammoProjectile.drawback?.let { player.graphic(it) }
        world.spawn(projectile)
        val hitDelay = if (delay > -1) delay else 1 + Math.ceil(player.tile.getDistance(target.tile) * 0.3).toInt() + projectileDelayOffset

        if (consumeAmmo) {
            // Same retrieval rule as a normal shot (Ava's devices / upgraded quiver): specials used to ignore the devices.
            val outcome = gg.rsmod.plugins.content.combat.strategy.ranged.AvasDevices.outcome(player, world.random(99), target)
            if (outcome != gg.rsmod.plugins.content.combat.strategy.ranged.AvasDevices.AmmoOutcome.RECOVERED) {
                gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.consume(player, fired!!, 1)
            }
            if (outcome == gg.rsmod.plugins.content.combat.strategy.ranged.AvasDevices.AmmoOutcome.DROPPED) {
                gg.rsmod.plugins.content.activity.duel_arena.DuelArenaRules.dropAmmo(player, ammo.id, 1, target.tile)
            }
        }

        val maxHit = maxHitOverride?.invoke(ammo.id) ?: RangedCombatFormula.getMaxHit(player, target, specialAttackMultiplier = damage)
        val acc = RangedCombatFormula.getAccuracy(player, target, specialAttackMultiplier = accuracy)
        val roll = if (forceLand) null else world.randomDouble()
        val rolledHit = roll == null || acc >= roll
        if (traceShot != null && roll != null) {
            GearTrace.event("ACCURACY_ROLL", player, target) {
                "special=$traceShot ammo=${ammo.id} accuracy=$acc roll=$roll landed=$rolledHit maxHit=$maxHit"
            }
        }
        val shot =
            boltSpecial?.let {
                gg.rsmod.plugins.content.combat.strategy.ranged.ammo.EnchantedBolts
                    .resolve(player, target, ammo.id, rolledHit, maxHit, it, world.randomDouble())
            }
        val landHit = shot?.landHit ?: rolledHit
        val pawnHit =
            player.dealHit(
                target = target,
                minHit = if (shot?.bolt != null) shot.minHit else (maxHit * minFraction).coerceAtLeast(0.1),
                maxHit = if (shot?.bolt != null) shot.maxHit else maxHit.coerceAtLeast(0.2),
                landHit = landHit,
                delay = hitDelay,
                hitType = HitType.RANGE,
                bonusDamage = shot?.bonusDamage ?: 0,
            )
        val dealt = pawnHit.hit.hitmarks.sumOf { it.damage }
        if (gg.rsmod.plugins.content.items.osrs.DizanasQuiver.applies(player)) {
            gg.rsmod.plugins.content.items.osrs.DizanasQuiver.afterShot(player)
        }
        if (shot?.bolt != null) {
            pawnHit.hit.addAction {
                gg.rsmod.plugins.content.combat.strategy.ranged.ammo.EnchantedBolts.afterHit(shot, player, target, dealt)
            }
        }
        if (landHit && dealt > 0) {
            pawnHit.hit.addAction { onHit(dealt) }
        }
        return if (landHit) dealt else 0
    }

    /**
     * Every other attackable pawn within one tile of [target] that the caster may hit, for the
     * target-based area attacks (OSRS Wiki Multicombat area). Self-based or unverified 667
     * specials explicitly retain requireCasterMulti; secondary victims always remain in multi.
     */
    fun adjacentTargets(
        player: Player,
        target: Pawn,
        radius: Int = 1,
        requireCasterMulti: Boolean = false,
    ): List<Pawn> {
        val world = player.world
        if ((requireCasterMulti && !player.tile.isMulti(world)) || !target.tile.isMulti(world)) return emptyList()
        val tiles = (-radius..radius).asSequence().flatMap { x ->
            (-radius..radius).asSequence().map { z -> target.tile.transform(x, z) }
        }
        return splashTargets(player, target, tiles).toList()
    }

    /** Sweep reserves one of the ten NPC or three player hits for the primary target. */
    fun sweepTargets(player: Player, target: Pawn): List<Pawn> {
        if (target.getSize() > 1 || !target.tile.isMulti(player.world)) return emptyList()
        val tiles = sweepTiles(player.tile, target.tile)
        return splashTargets(player, target, tiles.asSequence()).take(if (target is Player) 2 else 9).toList()
    }

    internal fun sweepTiles(attacker: Tile, target: Tile): List<Tile> {
        // Void DragonHalberd.kt: straight swings reach across the target; diagonal swings use both cardinals.
        val direction = Direction.between(attacker, target)
        val x = direction.getDeltaX()
        val z = direction.getDeltaZ()
        return if (direction.isDiagonal()) {
            listOf(target, target.transform(x, 0), target.transform(0, z))
        } else {
            listOf(target, target.transform(z, -x), target.transform(-z, x))
        }
    }

    fun shoveDestination(attacker: Tile, victim: Tile, collision: CollisionManager): Tile? {
        val forward = Direction.between(attacker, victim)
        if (collision.canStep(victim, forward)) return victim.step(forward)

        // The OSRS Dragon spear can push around an obstacle only when moving east or west.
        val preferredSide = when (forward) {
            Direction.EAST -> Direction.NORTH
            Direction.WEST -> Direction.SOUTH
            else -> return null
        }
        for (side in listOf(preferredSide, preferredSide.getOpposite())) {
            val corner = victim.step(side)
            if (collision.canStep(victim, side) && collision.canStep(corner, forward)) return corner.step(forward)
        }
        return null
    }

    private fun splashTargets(player: Player, target: Pawn, tiles: Sequence<Tile>): Sequence<Pawn> =
        tiles.flatMap { tile ->
            val chunk = player.world.chunks.get(tile, createIfNeeded = false) ?: return@flatMap emptySequence()
            val candidates: List<Pawn> = if (target is Player) {
                chunk.getEntities<Player>(tile, EntityType.PLAYER, EntityType.CLIENT)
            } else {
                chunk.getEntities<Npc>(tile, EntityType.NPC)
            }
            candidates.asSequence()
        }.filter { it !== player && it !== target }.distinct().filter { canSplash(player, it) }

    /**
     * The one silent attackability check for every secondary victim of an area attack (Burst/Barrage, chinchompas, area specials).
     * Every can_attack hook (breach PvP protection, Deadman guards, Castle Wars / Soul Wars teams, Duel Arena rules) gates player
     * victims too - combat run 2026-09-29: the player branch skipped the hooks, so a barrage in the multi-way Castle Wars or Soul
     * Wars arenas froze and damaged the caster's own team mates.
     */
    fun canSplash(
        attacker: Pawn,
        other: Pawn,
    ): Boolean {
        if (other.isDead() || other.invisible || !other.tile.isMulti(attacker.world)) return false
        if (other is Npc && other.attr[Combat.OWNER_ONLY_TARGET_ATTR] == true &&
            other.owner != null && other.owner !== attacker) return false
        // BARROWS-PETS-2: a fighting pet has an Attack option, so an area attack must not catch the attacker's own pet or one whose owner is safe.
        if (other is Npc && attacker is Player && gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(other.id) &&
            !gg.rsmod.plugins.content.skills.summoning.BarrowsPets.mayBeAttackedBy(other, attacker)) return false
        return when (other) {
            is Npc -> other.isSpawned() &&
                // N24: a player's splash reads the definition his client shows (an awake strykewyrm's transmog), like Combat.canEngage.
                (if (attacker is Player) gg.rsmod.plugins.content.combat.Combat.attackOptionDef(other) else other.def).isAttackable() && other.combatDef.lifepoints != -1 && other.getCurrentLifepoints() > 0 &&
                // Deadman guards are no can_attack hook (Combat.canAttack refuses them for the primary target): a splash on a guard the
                // attacker may not attack - unskulled, outside the guarded zone, any Wizguard - was hit all the same.
                !(attacker is Player && CityGuards.isGuard(other) && !CityGuards.mayBeAttackedBy(other, attacker)) &&
                // The Slayer gate, likewise primary-only before (owner 2026-10-01): no splash on a monster above the attacker's Slayer level.
                !(attacker is Player && gg.rsmod.plugins.content.combat.Combat.slayerLevelTooLow(attacker, other)) &&
                attacker.world.plugins.canAttack(attacker, other, false)
            is Player -> {
                if (!other.isOnline || !other.lock.canBeAttacked()) return false
                // AreaState.canPlayersFight already enforces the shared combat-level range (owner +/-14)
                // (Deadman PvP guards plan, 2026-09-16); no separate check needed here.
                if (attacker is Player && !AreaState.canPlayersFight(attacker, other)) return false
                attacker.world.plugins.canAttack(attacker, other, false)
            }
            else -> false
        }
    }

    /** Drains [amount] current levels of [skill] (player skill index) on any pawn, never below zero. */
    fun drain(
        target: Pawn,
        skill: Int,
        amount: Int,
    ) {
        if (amount <= 0) return
        when (target) {
            is Player -> {
                val cur = target.skills.getCurrentLevel(skill)
                target.skills.setCurrentLevel(skill, (cur - amount).coerceAtLeast(0))
            }
            is Npc -> {
                val index =
                    when (skill) {
                        Skills.ATTACK -> NpcSkills.ATTACK
                        Skills.STRENGTH -> NpcSkills.STRENGTH
                        Skills.DEFENCE -> NpcSkills.DEFENCE
                        Skills.MAGIC -> NpcSkills.MAGIC
                        Skills.RANGED -> NpcSkills.RANGED
                        else -> return
                    }
                val cur = target.stats.getCurrentLevel(index)
                target.stats.setCurrentLevel(index, (cur - amount).coerceAtLeast(0))
            }
        }
    }

    /** Snipe and Backstab only drain Defence at or above the target's base level. */
    fun drainUndrainedDefence(target: Pawn, damage: Int) {
        if (currentLevel(target, Skills.DEFENCE) >= baseLevel(target, Skills.DEFENCE)) {
            drain(target, Skills.DEFENCE, damage)
        }
    }

    /** Base (unboosted, undrained) level of [skill] (player skill index) for any pawn. */
    fun baseLevel(
        target: Pawn,
        skill: Int,
    ): Int =
        when (target) {
            is Player -> target.skills.getMaxLevel(skill)
            is Npc ->
                when (skill) {
                    Skills.ATTACK -> target.stats.getMaxLevel(NpcSkills.ATTACK)
                    Skills.STRENGTH -> target.stats.getMaxLevel(NpcSkills.STRENGTH)
                    Skills.DEFENCE -> target.stats.getMaxLevel(NpcSkills.DEFENCE)
                    Skills.MAGIC -> target.stats.getMaxLevel(NpcSkills.MAGIC)
                    Skills.RANGED -> target.stats.getMaxLevel(NpcSkills.RANGED)
                    else -> 0
                }
            else -> 0
        }

    /** Current level of [skill] (player skill index) for any pawn. */
    fun currentLevel(
        target: Pawn,
        skill: Int,
    ): Int =
        when (target) {
            is Player -> target.skills.getCurrentLevel(skill)
            is Npc ->
                when (skill) {
                    Skills.ATTACK -> target.stats.getCurrentLevel(NpcSkills.ATTACK)
                    Skills.STRENGTH -> target.stats.getCurrentLevel(NpcSkills.STRENGTH)
                    Skills.DEFENCE -> target.stats.getCurrentLevel(NpcSkills.DEFENCE)
                    Skills.MAGIC -> target.stats.getCurrentLevel(NpcSkills.MAGIC)
                    Skills.RANGED -> target.stats.getCurrentLevel(NpcSkills.RANGED)
                    else -> 0
                }
            else -> 0
        }
}
