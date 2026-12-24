package gg.rsmod.plugins.content.bosses.giants

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.ForcedMovement
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.giants.GiantRules.Club
import gg.rsmod.plugins.content.bosses.giants.GiantRules.OborAttack
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula

/**
 * Obor in his pit under the hill giants. Which attack he picks is the OSRS Wiki's ([GiantRules.oborAttack]); how the attacks look is
 * the donor's (Zenyte `Obor.java`): the club, the club that throws the player back, the pummel that knocks them down and the stamp.
 */
class OborFight(player: Player, map: InstancedMap) : GiantFight(player, GiantLairs.OBOR, map) {
    private var approaching = false

    override fun fight(npc: Npc) {
        npc.facePawn(player)
        val beside = meleeReach(npc)
        if (beside) approaching = false
        else if (approaching || distance(npc) > GiantRules.REACH) chase(npc)
        if (tick < nextAt) return
        nextAt = tick + GiantRules.ATTACK_TICKS
        val missiles = player.isProtectedFrom(CombatClass.RANGED)
        when (GiantRules.oborAttack(beside, player.isProtectedFrom(CombatClass.MELEE), missiles, world.random(5))) {
            OborAttack.MELEE -> swing(npc)
            OborAttack.RANGED -> {
                stamp(npc, missiles)
                if (!beside) approaching = GiantRules.oborApproaches(missiles, world.random(2))
            }
        }
    }

    private fun swing(npc: Npc) {
        when (GiantRules.club(world.random(11))) {
            Club.PLAIN -> {
                animate(npc, ANIM_CLUB)
                attack(npc, CombatClass.MELEE, GiantRules.OBOR_MELEE_MAX, 0)
            }
            Club.KNOCKBACK -> {
                animate(npc, ANIM_CLUB)
                attack(npc, CombatClass.MELEE, GiantRules.OBOR_MELEE_MAX, 0)
                knockBack(npc)
            }
            Club.KNOCKDOWN -> {
                animate(npc, ANIM_PUMMEL)
                attack(npc, CombatClass.MELEE, GiantRules.OBOR_MELEE_MAX, 0)
                player.stun(GiantRules.KNOCKDOWN_STUN_TICKS)
                animate(player, ANIM_PLAYER_DOWN)
            }
        }
    }

    /** Away from him in a straight line, up to the first obstacle. */
    private fun knockBack(npc: Npc) {
        val target = player
        val from = Tile(target.tile)
        val way = away(npc, from)
        var landing = from
        for (i in 0 until GiantRules.KNOCKBACK_TILES) {
            val next = landing.step(way)
            if (map?.area?.contains(next) != true || !world.collision.canStep(landing, way)) break
            landing = next
        }
        if (landing.sameAs(from)) return
        target.queue(TaskPriority.STRONG) {
            target.forceMove(this, ForcedMovement.of(from, landing, clientDuration1 = 0, clientDuration2 = 30,
                directionAngle = way.getOpposite().angle, lockState = LockState.DELAY_ACTIONS))
        }
    }

    private fun away(npc: Npc, from: Tile): Direction {
        val size = npc.getSize()
        val dx = Integer.signum(from.x - from.x.coerceIn(npc.tile.x, npc.tile.x + size - 1))
        val dz = Integer.signum(from.z - from.z.coerceIn(npc.tile.z, npc.tile.z + size - 1))
        return COMPASS.firstOrNull { it.getDeltaX() == dx && it.getDeltaZ() == dz } ?: Direction.SOUTH
    }

    /** The ground shakes and rocks fall: ranged, and Protect from Missiles only halves it. */
    private fun stamp(npc: Npc, missiles: Boolean) {
        val target = player
        animate(npc, ANIM_STAMP)
        animate(target, ANIM_PLAYER_SHAKEN)
        target.shakeCamera(frequency = 12, index = 3, time = 25, center = 12, amplitude = 25)
        later(2) { if (target.isOnline) target.resetCamera() }
        BossIds.spot(SPOT_DUST)?.let { world.spawn(TileGraphic(Tile(target.tile), it, 0)) }
        BossIds.spot(SPOT_ROCKS)?.let { target.graphic(it, 92) }
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        val accurate = RangedCombatFormula.getUnprotectedAccuracy(npc, target) >= world.randomDouble()
        npc.dealHit(target = target, maxHit = GiantRules.stampMax(missiles).toDouble(), landHit = accurate, delay = 1,
            hitType = HitType.RANGE, applyDeflectProtection = false)
    }

    companion object {
        const val NPC = 7416
        const val ANIM_BLOCK = 4651
        private const val ANIM_CLUB = 4652
        const val ANIM_DEATH = 4653
        private const val ANIM_PUMMEL = 4666
        private const val ANIM_STAMP = 7183
        private const val ANIM_PLAYER_DOWN = 7210
        private const val ANIM_PLAYER_SHAKEN = 7212
        private const val SPOT_ROCKS = 60
        private const val SPOT_DUST = 140

        private val COMPASS = listOf(Direction.NORTH, Direction.NORTH_EAST, Direction.EAST, Direction.SOUTH_EAST, Direction.SOUTH,
            Direction.SOUTH_WEST, Direction.WEST, Direction.NORTH_WEST)

        fun ready() = BossIds.ready(
            npcs = listOf(NPC), regions = listOf(12441),
            locs = GiantLairs.LOCS_OBOR_GATE.map { it.first } + GiantLairs.LOCS_OBOR_EXIT + GiantLairs.LOC_OBOR_ROCKS + GiantLairs.LOC_OBOR_CHEST,
            seqs = listOf(ANIM_BLOCK, ANIM_CLUB, ANIM_DEATH, ANIM_PUMMEL, ANIM_STAMP, ANIM_PLAYER_DOWN, ANIM_PLAYER_SHAKEN),
            spots = listOf(SPOT_ROCKS, SPOT_DUST)) && BossIds.item(20754) != null
    }
}
