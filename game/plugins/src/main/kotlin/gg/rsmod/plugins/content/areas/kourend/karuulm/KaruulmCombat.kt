package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLife
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.DragonfireFormula
import gg.rsmod.plugins.content.combat.formula.DragonfireTable
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.mechanics.poison.Poison
import kotlin.math.abs
import kotlin.math.max

/**
 * Wyrm, drake and hydra of the Karuulm Slayer Dungeon and their superiors. Order of the fight: Zenyte (kebos/konar/npc); numbers and
 * rules: OSRS Wiki (23-12-2026), which wins where they differ - the hydra spits poison on every twelfth attack (Zenyte: a 30 second
 * clock) and the superiors have their own specials.
 */
object KaruulmCombat : CombatScript() {
    override val ids =
        intArrayOf(
            KaruulmIds.WYRM, KaruulmIds.DRAKE, KaruulmIds.HYDRA,
            KaruulmIds.SHADOW_WYRM, KaruulmIds.GUARDIAN_DRAKE, KaruulmIds.COLOSSAL_HYDRA,
        )

    const val RANGE = 8
    const val WYRM_IDLE_TICKS = 8 // 5 seconds without a fight
    const val DRAKE_ATTACKS_PER_BREATH = 7
    const val HYDRA_STYLE_ATTACKS = 3
    const val HYDRA_POISON_EVERY = 12
    const val HYDRA_POOL_TICKS = 17
    const val COLOSSAL_SPECIAL_EVERY = 6 // after every five standard attacks
    const val COLOSSAL_LIGHTNING_MAX = 18
    const val COLOSSAL_LIGHTNING_LOCK = 4
    const val COLOSSAL_LIGHTNING_TICKS = 11
    const val SMASH_TICKS = 3
    const val SMASH_MIN = 30
    const val SMASH_MAX = 39

    /** Attacks since the last special; kept when a fight ends (Wiki: leaving combat does not reset a hydra's sequence). */
    val ATTACKS = AttributeKey<Int>()

    /** Standard attacks in the hydra's current style, and that style (true = magic). */
    val STYLE_ATTACKS = AttributeKey<Int>()
    val STYLE_MAGIC = AttributeKey<Boolean>()
    val LAST_FIGHT = AttributeKey<Int>()

    /** What the hydra does with its next attack. */
    enum class HydraAttack { MAGIC, RANGED, SPECIAL }

    /**
     * The hydra's own order: three attacks per style, and every [every]th attack is the special, which does not count towards the
     * three. The first style is random.
     */
    fun nextHydraAttack(npc: Npc, every: Int): HydraAttack {
        val n = (npc.attr[ATTACKS] ?: 0) + 1
        if (n >= every) {
            npc.attr[ATTACKS] = 0
            return HydraAttack.SPECIAL
        }
        npc.attr[ATTACKS] = n
        var magic = npc.attr[STYLE_MAGIC] ?: (npc.world.random(1) == 0)
        var used = npc.attr[STYLE_ATTACKS] ?: 0
        if (used >= HYDRA_STYLE_ATTACKS) {
            magic = !magic
            used = 0
        }
        npc.attr[STYLE_MAGIC] = magic
        npc.attr[STYLE_ATTACKS] = used + 1
        return if (magic) HydraAttack.MAGIC else HydraAttack.RANGED
    }

    fun isActive(wyrm: Npc) = wyrm.getTransmogId() == KaruulmIds.WYRM_ACTIVE

    /** Hit or fighting: it rears up (wyrm_transition_up). Returns true when it was still lying down. */
    fun wakeWyrm(npc: Npc): Boolean {
        npc.attr[LAST_FIGHT] = npc.world.currentCycle
        if (isActive(npc) || npc.isDead()) return false
        npc.setTransmogId(KaruulmIds.WYRM_ACTIVE)
        npc.animate(KaruulmIds.WYRM_UP)
        val life = WildernessBossLife.token(npc)
        npc.world.queue {
            while (WildernessBossLife.active(npc, life) && isActive(npc)) {
                wait(1)
                settleWyrm(npc)
            }
        }
        return true
    }

    /** Five seconds without a fight: it lies down again with full health. */
    fun settleWyrm(npc: Npc) {
        if (!isActive(npc) || npc.isDead()) return
        if (npc.world.currentCycle - (npc.attr[LAST_FIGHT] ?: 0) < WYRM_IDLE_TICKS) return
        val life = WildernessBossLife.token(npc)
        npc.attr[LAST_FIGHT] = npc.world.currentCycle
        npc.animate(KaruulmIds.WYRM_DOWN)
        npc.world.queue {
            wait(1)
            if (!WildernessBossLife.active(npc, life)) return@queue
            npc.setTransmogId(-1)
            npc.removeCombatTarget()
            npc.setCurrentLifepoints(npc.getMaximumLifepoints())
        }
    }

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            if (npc.moveToAttackRange(it, target, distance = RANGE, projectile = true)) {
                npc.attr[LAST_FIGHT] = npc.world.currentCycle
                attack(npc, target)
            }
            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    fun attack(npc: Npc, target: Pawn) {
        when (npc.id) {
            // Rearing up takes its first turn.
            KaruulmIds.WYRM -> if (!wakeWyrm(npc)) wyrm(npc, target, melee = 10, magic = 13)
            KaruulmIds.SHADOW_WYRM -> wyrm(npc, target, melee = 28, magic = 28)
            KaruulmIds.DRAKE -> {
                val attacks = npc.attr[ATTACKS] ?: 0
                if (attacks >= DRAKE_ATTACKS_PER_BREATH && target is Player) {
                    npc.attr[ATTACKS] = 0
                    volcanicBreath(npc, target)
                } else {
                    npc.attr[ATTACKS] = attacks + 1
                    drake(npc, target, 15)
                }
            }
            KaruulmIds.GUARDIAN_DRAKE -> {
                val attacks = npc.attr[ATTACKS] ?: 0
                if (attacks >= DRAKE_ATTACKS_PER_BREATH && target is Player) {
                    npc.attr[ATTACKS] = 0
                    // Wiki: the breath only while the player is out of melee distance, the back smash only while he is in it.
                    if (near(npc, target)) smash(npc, target) else volcanicBreath(npc, target)
                } else {
                    npc.attr[ATTACKS] = attacks + 1
                    drake(npc, target, 35)
                }
            }
            KaruulmIds.HYDRA ->
                when (nextHydraAttack(npc, HYDRA_POISON_EVERY)) {
                    HydraAttack.MAGIC -> magic(npc, target, KaruulmIds.HYDRA_MAGIC, HYDRA_MAGIC, 22)
                    HydraAttack.RANGED -> ranged(npc, target, KaruulmIds.HYDRA_RANGED, HYDRA_RANGED, 22)
                    HydraAttack.SPECIAL -> poison(npc, target)
                }
            KaruulmIds.COLOSSAL_HYDRA ->
                when (nextHydraAttack(npc, COLOSSAL_SPECIAL_EVERY)) {
                    HydraAttack.MAGIC -> magic(npc, target, KaruulmIds.COLOSSAL_MAGIC, HYDRA_MAGIC, 34)
                    HydraAttack.RANGED -> ranged(npc, target, KaruulmIds.COLOSSAL_RANGED, HYDRA_RANGED, 34)
                    HydraAttack.SPECIAL -> lightning(npc, target)
                }
        }
    }

    // -------------------------------------------------------------------------------------------------------------- projectiles

    /** Zenyte's (gfx, start height, end height, delay, angle, duration); the flight grows 5 client cycles a tile. */
    class Shot(val gfx: Int, val from: Int, val to: Int, val delay: Int, val angle: Int, val time: Int) {
        fun lifespan(distance: Int) = delay + time + distance * 5

        fun ticks(distance: Int) = max(1, lifespan(distance) / 30)
    }

    private val WYRM_MAGIC = Shot(KaruulmIds.PROJ_WYRM, 43, 10, 33, 10, 18)
    private val DRAKE_RANGED = Shot(KaruulmIds.PROJ_DRAKE, 22, 33, 37, 20, 20)
    private val VOLCANIC = Shot(KaruulmIds.PROJ_VOLCANIC, 22, 10, 37, 35, 80)
    private val HYDRA_MAGIC = Shot(KaruulmIds.PROJ_HYDRA_MAGIC, 22, 12, 37, 10, 30)
    private val HYDRA_RANGED = Shot(KaruulmIds.PROJ_HYDRA_RANGED, 42, 32, 37, 2, 15)
    private val POISON = Shot(KaruulmIds.PROJ_POISON, 42, 0, 37, 2, 15)

    fun distance(npc: Npc, tile: Tile): Int {
        val size = npc.getSize()
        val dx = max(0, max(npc.tile.x - tile.x, tile.x - (npc.tile.x + size - 1)))
        val dz = max(0, max(npc.tile.z - tile.z, tile.z - (npc.tile.z + size - 1)))
        return max(dx, dz)
    }

    /** Right next to it, corners included (Wiki: drakes hit players who stand diagonally from them). */
    fun near(npc: Npc, target: Pawn): Boolean = distance(npc, target.tile) <= 1

    /** Sends [shot] at [target]; the ticks until it lands. */
    private fun shoot(npc: Npc, target: Pawn, shot: Shot): Int {
        val d = distance(npc, target.tile)
        npc.world.spawn(npc.createProjectile(target, shot.gfx, shot.from, shot.to, shot.delay, shot.angle, shot.lifespan(d)))
        return shot.ticks(d)
    }

    private fun shoot(npc: Npc, target: Tile, shot: Shot): Int {
        val d = distance(npc, target)
        npc.world.spawn(npc.createProjectile(target, shot.gfx, shot.from, shot.to, shot.delay, shot.angle, shot.lifespan(d)))
        return shot.ticks(d)
    }

    private fun sound(npc: Npc, id: Int) = npc.world.spawn(AreaSound(npc.getCentreTile(), id, 10, 1))

    private fun magic(npc: Npc, target: Pawn, anim: Int, shot: Shot, maxHit: Int) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(anim)
        val delay = shoot(npc, target, shot)
        val land = MagicCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = maxHit.toDouble(), landHit = land, delay = delay, hitType = HitType.MAGIC)
    }

    private fun ranged(npc: Npc, target: Pawn, anim: Int, shot: Shot, maxHit: Int) {
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        npc.animate(anim)
        val delay = shoot(npc, target, shot)
        val land = RangedCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = maxHit.toDouble(), landHit = land, delay = delay, hitType = HitType.RANGE)
    }

    // --------------------------------------------------------------------------------------------------------------------- wyrm

    /** One in three slashes in reach, magic otherwise. */
    private fun wyrm(npc: Npc, target: Pawn, melee: Int, magic: Int) {
        if (Combat.inMeleeReach(npc, target, 1) && npc.world.random(2) == 0) {
            npc.prepareAttack(CombatClass.MELEE, StyleType.SLASH, WeaponStyle.AGGRESSIVE)
            npc.animate(KaruulmIds.WYRM_MELEE)
            val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
            npc.dealHit(target = target, maxHit = melee.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE)
        } else {
            magic(npc, target, KaruulmIds.WYRM_MAGIC, WYRM_MAGIC, magic)
        }
    }

    // -------------------------------------------------------------------------------------------------------------------- drake

    /** 'Ranged melee' up close (melee animation, Ranged roll, stopped by Protect from Missiles), a ranged shot otherwise. */
    private fun drake(npc: Npc, target: Pawn, maxHit: Int) {
        if (near(npc, target) && npc.world.random(2) == 0) {
            npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
            npc.animate(KaruulmIds.DRAKE_MELEE)
            sound(npc, KaruulmIds.SOUND_DRAKE_ATTACK)
            val land = RangedCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
            npc.dealHit(target = target, maxHit = maxHit.toDouble(), landHit = land, delay = 1, hitType = HitType.RANGE)
        } else {
            sound(npc, KaruulmIds.SOUND_DRAKE_RANGED)
            ranged(npc, target, KaruulmIds.DRAKE_RANGED, DRAKE_RANGED, maxHit)
        }
    }

    /**
     * Damage of one of the four breath hits: 6-8 bare, 0-4 with one form of dragonfire protection, nothing with a shield plus an
     * antifire potion or with a super antifire. Protect from Magic does not help (Wiki 'Dragonfire': drakes are unaffected by it).
     */
    fun breathRange(protection: DragonfireFormula.Protection): IntRange =
        when {
            protection.immune || protection.potion == DragonfireTable.Potion.SUPER_ANTIFIRE -> 0..0
            protection.shield && protection.potion == DragonfireTable.Potion.ANTIFIRE -> 0..0
            protection.shield || protection.potion == DragonfireTable.Potion.ANTIFIRE -> 0..4
            else -> 6..8
        }

    /** A glowing rock at the tile the player stands on; one step aside is enough. */
    private fun volcanicBreath(npc: Npc, target: Player) {
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        val tile = Tile(target.tile)
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(KaruulmIds.DRAKE_RANGED)
        sound(npc, KaruulmIds.SOUND_DRAKE_SPECIAL)
        val delay = shoot(npc, tile, VOLCANIC)
        world.queue {
            wait(delay)
            if (!WildernessBossLife.active(npc, life)) return@queue
            if (!target.isOnline || target.isDead() || !target.tile.sameAs(tile)) {
                world.spawn(TileGraphic(tile, KaruulmIds.GFX_VOLCANIC_MISS, 0))
                return@queue
            }
            repeat(4) {
                if (!target.isOnline || target.isDead() || !WildernessBossLife.active(npc, life)) return@queue
                target.hit(world.random(breathRange(DragonfireFormula.protectionOf(target))), HitType.REGULAR_HIT, source = npc)
                wait(1)
            }
        }
    }

    /** The guardian drake's back lights up; whoever is still next to it when it comes down is hit through prayer and stunned. */
    private fun smash(npc: Npc, target: Player) {
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        npc.animate(KaruulmIds.GUARDIAN_DRAKE_SMASH)
        sound(npc, KaruulmIds.SOUND_DRAKE_ATTACK)
        world.queue {
            wait(SMASH_TICKS)
            if (!WildernessBossLife.active(npc, life) || !target.isOnline || target.isDead() || !near(npc, target)) return@queue
            target.hit(world.random(SMASH_MIN..SMASH_MAX), HitType.REGULAR_HIT, source = npc)
            target.stun(3)
        }
    }

    // -------------------------------------------------------------------------------------------------------------------- hydra

    /** OSRS 1655-1661 per direction the spit flew (Zenyte PoisonPhase.directionMap; south-east shares the pool of south). */
    fun poolGfx(npc: Npc, tile: Tile): Int {
        val centre = npc.getCentreTile()
        val step = POOL_STEPS.indexOf((tile.x - centre.x).coerceIn(-1, 1) to (tile.z - centre.z).coerceIn(-1, 1))
        return KaruulmIds.GFX_POISON_POOLS.first + step.coerceAtLeast(0)
    }

    // South, south-west, west, north-west, north, north-east, east.
    private val POOL_STEPS = listOf(0 to -1, -1 to -1, -1 to 0, -1 to 1, 0 to 1, 1 to 1, 1 to 0)

    /**
     * Three pools: the player's own tile and two others near him. The landing splash covers 3x3; after that a pool deals 4 every two
     * ticks to whoever stands in it, 1-2 with poison immunity (Wiki).
     */
    private fun poison(npc: Npc, target: Pawn) {
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        val base = Tile(target.tile)
        npc.animate(KaruulmIds.HYDRA_SPECIAL)
        val tiles = mutableListOf(base)
        val around = (-2..2).flatMap { x -> (-2..2).map { z -> base.transform(x, z) } }.filter { max(abs(it.x - base.x), abs(it.z - base.z)) == 2 }
        around.shuffled(java.util.Random(world.random(Int.MAX_VALUE - 1).toLong())).filterNot { world.collision.isClipped(it) }.take(2).forEach { tiles += it }
        tiles.forEach { tile ->
            val delay = shoot(npc, tile, POISON)
            world.queue {
                wait(delay)
                if (!WildernessBossLife.active(npc, life)) return@queue
                world.spawn(TileGraphic(tile, KaruulmIds.GFX_POISON_SPLASH, 0))
                val victim = target as? Player ?: return@queue
                if (inSplash(victim, tile)) burn(npc, victim)
                wait(1)
                world.spawn(TileGraphic(tile, poolGfx(npc, tile), 0))
                for (t in 1..HYDRA_POOL_TICKS) {
                    wait(1)
                    if (!victim.isOnline || victim.isDead() || !WildernessBossLife.active(npc, life)) return@queue
                    if (t % 2 == 0 && victim.tile.sameAs(tile)) burn(npc, victim)
                }
            }
        }
    }

    private fun inSplash(player: Player, tile: Tile) =
        player.isOnline && !player.isDead() && player.tile.height == tile.height && player.tile.isWithinRadius(tile, 1)

    private fun burn(npc: Npc, player: Player) {
        val immune = Poison.isImmune(player)
        if (immune) player.message("Your poison immunity reduces the damage taken from the acidic pool.")
        player.hit(if (immune) 1 + player.world.random(1) else 4, HitType.POISON, source = npc)
        if (player.world.random(3) == 0) player.poison(4)
    }

    /**
     * Colossal hydra: a ball of electricity that splits into two currents which chase the player a tile a tick; caught: up to 18 and
     * no moving or attacking for 4 ticks. The current's looks are the Alchemical Hydra's (OSRS 1664-1666).
     */
    private fun lightning(npc: Npc, target: Pawn) {
        val world = npc.world
        val victim = target as? Player ?: return
        val life = WildernessBossLife.token(npc)
        npc.animate(KaruulmIds.COLOSSAL_SPECIAL)
        val base = Tile(victim.tile)
        listOf(base.transform(-3, 0), base.transform(3, 0)).forEach { start ->
            world.queue {
                wait(3)
                var at = start
                for (t in 1..COLOSSAL_LIGHTNING_TICKS) {
                    if (!WildernessBossLife.active(npc, life) || !victim.isOnline || victim.isDead()) return@queue
                    at = at.transform((victim.tile.x - at.x).coerceIn(-1, 1), (victim.tile.z - at.z).coerceIn(-1, 1))
                    world.spawn(TileGraphic(at, KaruulmHydraIds.GFX_LIGHTNING, 0))
                    if (at.sameAs(victim.tile)) {
                        victim.hit(1 + world.random(COLOSSAL_LIGHTNING_MAX - 1), HitType.REGULAR_HIT, source = npc)
                        victim.stun(COLOSSAL_LIGHTNING_LOCK)
                        return@queue
                    }
                    wait(1)
                }
            }
        }
    }
}
