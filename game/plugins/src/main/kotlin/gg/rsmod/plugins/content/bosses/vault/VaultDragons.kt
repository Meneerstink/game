package gg.rsmod.plugins.content.bosses.vault

import gg.rsmod.game.model.Graphic
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmCombat
import gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLife
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.vault.VaultDragonRules.Attack
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.DragonfireFormula
import gg.rsmod.plugins.content.combat.formula.DragonfireTable
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.mechanics.poison.Poison
import kotlin.math.max

/**
 * Rune and adamant dragons of the Lithkren Vault (DONOR-2312-BAZEN-KLEIN). The attacks, their projectiles and graphics are Zenyte's
 * RuneDragon/AdamantDragon (Near-Reality); the choices and numbers are in [VaultDragonRules]. Ids are OSRS ids: the dragons, their
 * sequences and the three new spotanims go through [BossIds], the other spotanims are the same in the 667 cache.
 */
object VaultDragons {
    const val RUNE = 8031
    const val ADAMANT = 8030
    const val LIGHTNING = 8032

    const val ANIM_BITE = 80
    const val ANIM_BREATH = 81
    const val ANIM_BLOCK = 89
    const val ANIM_HEADBUTT = 91
    const val ANIM_DEATH = 92

    private const val GFX_SPLASH = 85
    private const val GFX_RUNE_MAGIC_HIT = 163
    private const val GFX_ADAMANT_MAGIC_HIT = 166
    private const val GFX_LIFE_LEECH = 753
    private const val GFX_BLOOD_FORFEIT = 754
    private const val GFX_POISON_HIT = 1487
    private const val PROJ_POISON = 1486
    private const val PROJ_LIGHTNING = 1488

    /** The cycle until which a rune dragon's sparks burn. */
    private val SPARKS_UNTIL = AttributeKey<Int>()

    val SEQS = listOf(ANIM_BITE, ANIM_BREATH, ANIM_BLOCK, ANIM_HEADBUTT, ANIM_DEATH)
    val SPOTS = listOf(GFX_POISON_HIT, PROJ_POISON, PROJ_LIGHTNING)

    fun ready(): Boolean = BossIds.ready(npcs = listOf(RUNE, ADAMANT, LIGHTNING), seqs = SEQS, spots = SPOTS, regions = listOf(LithkrenVault.REGION))

    private fun seq(osrs: Int) = BossIds.seq(osrs) ?: -1

    /** Zenyte's (gfx, start height, end height, delay, angle, duration); the flight grows 5 client cycles a tile. */
    private class Shot(val gfx: Int, val from: Int, val to: Int, val delay: Int, val angle: Int, val time: Int) {
        fun lifespan(distance: Int) = delay + time + distance * 5

        fun ticks(distance: Int) = max(1, lifespan(distance) / 30)
    }

    // OSRS shoots spotanim 54; in this client that is a flat red diamond, so the breath is the 393 every other dragon here uses.
    private val DRAGONFIRE = Shot(393, 30, 30, 38, 10, 28)
    private val RUNE_MAGIC = Shot(162, 35, 30, 41, 5, 28)
    private val ADAMANT_MAGIC = Shot(165, 35, 30, 41, 5, 28)
    private val BOLT = Shot(27, 38, 36, 41, 5, 21)
    private val LIGHTNING_SHOT by lazy { Shot(BossIds.spot(PROJ_LIGHTNING) ?: -1, 35, 0, 41, 10, 41) }
    private val POISON_SHOT by lazy { Shot(BossIds.spot(PROJ_POISON) ?: -1, 35, 0, 41, 10, 101) }
    private val POISON_SPLASH by lazy { Shot(BossIds.spot(PROJ_POISON) ?: -1, 0, 0, 41, 20, 41) }

    suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        val world = npc.world
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            if (Combat.inMeleeReach(npc, target, 1) && !VaultDragonRules.closeIsDistance(world.random(2))) {
                melee(npc, target)
            } else if (npc.moveToAttackRange(it, target, distance = VaultDragonRules.REACH, projectile = true)) {
                distance(npc, target)
            }
            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    private fun isRune(npc: Npc) = npc.id == BossIds.npc(RUNE)

    private fun distance(npc: Npc, target: Pawn) {
        val world = npc.world
        val attack =
            if (isRune(npc)) {
                val sparks = (npc.attr[SPARKS_UNTIL] ?: 0) > world.currentCycle
                VaultDragonRules.rune(world.random(7), sparks, npc.getCurrentLifepoints() >= npc.getMaximumLifepoints())
            } else {
                VaultDragonRules.adamant(world.random(5))
            }
        // The specials are aimed at players; anything else that fights a dragon gets its breath.
        when (if (target is Player) attack else Attack.DRAGONFIRE) {
            Attack.MAGIC ->
                if (isRune(npc)) magic(npc, target, RUNE_MAGIC, GFX_RUNE_MAGIC_HIT, VaultDragonRules.RUNE_MAGIC_MAX)
                else magic(npc, target, ADAMANT_MAGIC, GFX_ADAMANT_MAGIC_HIT, VaultDragonRules.ADAMANT_MAGIC_MAX)
            Attack.LIGHTNING -> lightning(npc, target as Player)
            Attack.LEECH -> leech(npc, target as Player)
            Attack.POISON -> poison(npc, target as Player)
            Attack.FORFEIT -> forfeit(npc, target as Player)
            else -> dragonfire(npc, target)
        }
    }

    // ------------------------------------------------------------------ the shared attacks

    private fun melee(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MELEE, StyleType.SLASH, WeaponStyle.AGGRESSIVE)
        npc.animate(seq(if (npc.world.random(1) == 0) ANIM_BITE else ANIM_HEADBUTT))
        val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = VaultDragonRules.MELEE_MAX.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE)
    }

    private fun shoot(npc: Npc, target: Pawn, shot: Shot): Int {
        val d = KaruulmCombat.distance(npc, target.tile)
        npc.world.spawn(npc.createProjectile(target, shot.gfx, shot.from, shot.to, shot.delay, shot.angle, shot.lifespan(d)))
        return shot.ticks(d)
    }

    private fun shoot(npc: Npc, target: Tile, shot: Shot): Int {
        val d = KaruulmCombat.distance(npc, target)
        npc.world.spawn(npc.createProjectile(target, shot.gfx, shot.from, shot.to, shot.delay, shot.angle, shot.lifespan(d)))
        return shot.ticks(d)
    }

    private fun dragonfire(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(seq(ANIM_BREATH), priority = true)
        val delay = shoot(npc, target, DRAGONFIRE)
        npc.dealHit(target = target, formula = DragonfireFormula(DragonfireTable.Type.METALLIC), delay = delay)
    }

    private fun magic(npc: Npc, target: Pawn, shot: Shot, hitGfx: Int, maxHit: Int) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(seq(ANIM_BREATH), priority = true)
        val d = KaruulmCombat.distance(npc, target.tile)
        val delay = shoot(npc, target, shot)
        val land = MagicCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        target.graphic(Graphic(if (land) hitGfx else GFX_SPLASH, 92, shot.lifespan(d)))
        npc.dealHit(target = target, maxHit = maxHit.toDouble(), landHit = land, delay = delay, hitType = HitType.MAGIC)
    }

    private fun alive(npc: Npc, life: Any, target: Player) = WildernessBossLife.active(npc, life) && target.isOnline && !target.isDead()

    // ------------------------------------------------------------------ rune dragon

    /** Two sparks fly to tiles beside the player, creep after him and burn whoever stands next to them. */
    private fun lightning(npc: Npc, target: Player) {
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        val spark = BossIds.npc(LIGHTNING) ?: return dragonfire(npc, target)
        val base = Tile(target.tile)
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(seq(ANIM_BREATH), priority = true)
        var longest = 0
        VaultDragonRules.lightningTiles(world.random(3)).forEach { (dx, dz) ->
            val tile = base.transform(dx, dz)
            val delay = shoot(npc, tile, LIGHTNING_SHOT)
            longest = max(longest, delay)
            world.queue {
                wait(delay)
                if (!alive(npc, life, target)) return@queue
                val bolt = Npc(spark, tile, world)
                bolt.respawns = false
                bolt.walkRadius = 0
                world.spawn(bolt)
                for (tick in 1..VaultDragonRules.LIGHTNING_TICKS) {
                    wait(1)
                    if (!alive(npc, life, target) || target.tile.height != bolt.tile.height) break
                    if (target.tile.isWithinRadius(bolt.tile, VaultDragonRules.LIGHTNING_REACH)) {
                        val boots = target.equipment.contains(Items.INSULATED_BOOTS)
                        target.hit(world.random(VaultDragonRules.lightningDamage(boots)), HitType.REGULAR_HIT, source = npc)
                    } else {
                        bolt.walkTo(target.tile, detectCollision = true)
                    }
                }
                world.remove(bolt)
            }
        }
        npc.attr[SPARKS_UNTIL] = world.currentCycle + longest + VaultDragonRules.LIGHTNING_TICKS
    }

    /** The enchanted onyx bolt: through Protect from Missiles, and the dragon heals what it dealt. */
    private fun leech(npc: Npc, target: Player) {
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        npc.animate(seq(ANIM_BREATH), priority = true)
        val delay = shoot(npc, target, BOLT)
        val land = RangedCombatFormula.getAccuracy(npc, target) >= world.randomDouble()
        val damage = if (land) world.random(VaultDragonRules.LEECH_MAX) else 0
        world.queue {
            wait(delay)
            if (!alive(npc, life, target)) return@queue
            val dealt = damage.coerceAtMost(target.getCurrentLifepoints())
            target.hit(dealt, if (dealt > 0) HitType.RANGE else HitType.BLOCK, source = npc)
            if (dealt <= 0) return@queue
            target.graphic(GFX_LIFE_LEECH)
            npc.setCurrentLifepoints((npc.getCurrentLifepoints() + dealt).coerceAtMost(npc.getMaximumLifepoints()))
        }
    }

    // ------------------------------------------------------------------ adamant dragon

    /** A poison pool where the player stood, then one or two splashes two tiles further; each hurts within two tiles. */
    private fun poison(npc: Npc, target: Player) {
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        val pool = Tile(target.tile)
        val hitGfx = BossIds.spot(GFX_POISON_HIT) ?: return dragonfire(npc, target)
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(seq(ANIM_BREATH), priority = true)
        val delay = shoot(npc, pool, POISON_SHOT)

        fun land(tile: Tile) {
            world.spawn(TileGraphic(tile, hitGfx, 92))
            if (target.tile.height != tile.height || !target.tile.isWithinRadius(tile, VaultDragonRules.POISON_REACH)) return
            target.hit(world.random(VaultDragonRules.poisonDamage(Poison.isImmune(target))), HitType.POISON, source = npc)
        }
        world.queue {
            wait(delay)
            if (!alive(npc, life, target)) return@queue
            land(pool)
            val splashes = VaultDragonRules.splashTiles(world.random(3), 1 + world.random(1)).map { (dx, dz) -> pool.transform(dx, dz) }
            val shot = POISON_SPLASH
            val flight = shot.lifespan(2)
            splashes.forEach { tile ->
                world.spawn(
                    Projectile.Builder().setGfx(gfx = shot.gfx).setHeights(startHeight = shot.from, endHeight = shot.to)
                        .setTiles(start = pool, target = tile).setSlope(angle = shot.angle, steepness = 64)
                        .setTimes(delay = shot.delay, lifespan = flight).build(),
                )
            }
            wait(shot.ticks(2))
            if (!alive(npc, life, target)) return@queue
            splashes.forEach(::land)
        }
    }

    /** The enchanted ruby bolt: the dragon gives up a tenth of its health to take a fifth of the player's, through any prayer. */
    private fun forfeit(npc: Npc, target: Player) {
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        npc.animate(seq(ANIM_BREATH), priority = true)
        val delay = shoot(npc, target, BOLT)
        world.queue {
            wait(delay)
            if (!alive(npc, life, target)) return@queue
            val damage = VaultDragonRules.forfeitDamage(target.getCurrentLifepoints())
            if (damage > 0) target.graphic(GFX_BLOOD_FORFEIT)
            val cost = VaultDragonRules.forfeitCost(npc.getCurrentLifepoints())
            // The price never kills the dragon: its last hitpoint is the player's to take.
            if (cost > 0) npc.setCurrentLifepoints((npc.getCurrentLifepoints() - cost).coerceAtLeast(1))
            target.hit(damage, if (damage > 0) HitType.RANGE else HitType.BLOCK, source = npc)
        }
    }
}
