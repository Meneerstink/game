package gg.rsmod.plugins.content.bosses.giants

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.combat.poison

/**
 * Bryophyta in her cave under the Varrock Sewers (OSRS Wiki "Bryophyta", "Growthling"): melee beside her, a poisonous magic attack
 * from anywhere, and below three quarters of her health three growthlings that shield her until an axe or secateurs has felled them.
 */
class BryophytaFight(player: Player, map: InstancedMap) : GiantFight(player, GiantLairs.BRYOPHYTA, map) {
    private class Growthling(val npc: Npc, val bornAt: Int)

    private val growthlings = mutableListOf<Growthling>()
    private val felled = mutableListOf<Npc>()
    private var lastGoneAt = -GiantRules.GROWTHLING_PAUSE_TICKS

    private fun isGrowthling(npc: Npc) = growthlings.any { it.npc === npc }

    override fun fight(npc: Npc) {
        tickGrowthlings()
        npc.facePawn(player)
        val beside = meleeReach(npc)
        if (!beside) chase(npc)
        if (tick < nextAt) return
        nextAt = tick + GiantRules.ATTACK_TICKS
        if (GiantRules.callsGrowthlings(npc.getCurrentLifepoints(), npc.getMaximumLifepoints(), growthlings.size, tick - lastGoneAt, world.random(4))) {
            call(npc)
            return
        }
        if (beside && world.random(1) == 0) {
            animate(npc, ANIM_MELEE)
            attack(npc, CombatClass.MELEE, GiantRules.BRYOPHYTA_MELEE_MAX, 0)
        } else {
            cast(npc)
        }
    }

    private fun cast(npc: Npc) {
        val target = player
        val delay = 2 + distance(npc) / 5
        animate(npc, ANIM_MAGIC)
        shoot(npc, target, Flight(SPOT_FLIGHT, start = 30, end = delay * 30, from = 60, to = 31))
        val prays = target.isProtectedFrom(CombatClass.MAGIC)
        val accurate = attack(npc, CombatClass.MAGIC, GiantRules.BRYOPHYTA_MAGIC_MAX, delay) {
            if (!prays && world.random(3) == 0) target.poison(GiantRules.POISON)
        }
        if (accurate) BossIds.spot(SPOT_IMPACT)?.let { target.graphic(it, 124, delay * 30) }
        else target.graphic(SPOT_SPLASH, 124, delay * 30)
    }

    private fun call(npc: Npc) {
        animate(npc, ANIM_MAGIC)
        val under = Tile(player.tile)
        repeat(GiantRules.GROWTHLINGS) {
            val at = (1..8).map { under.transform(world.random(-2..2), world.random(-2..2)) }
                .firstOrNull { map?.area?.contains(it) == true && !world.collision.isClipped(it) } ?: under
            spawn(GROWTHLING, at)?.let { growthlings += Growthling(it, tick) }
        }
    }

    private fun tickGrowthlings() {
        for (growthling in growthlings.toList()) {
            val npc = growthling.npc
            if (!alive(npc)) continue
            npc.facePawn(player)
            if (!meleeReach(npc)) {
                chase(npc)
                continue
            }
            if ((tick - growthling.bornAt) % GiantRules.GROWTHLING_ATTACK_TICKS != 0) continue
            animate(npc, ANIM_GROWTHLING_ATTACK)
            attack(npc, CombatClass.MELEE, GiantRules.GROWTHLING_MAX, 0)
        }
    }

    override fun damageTaken(npc: Npc, attacker: Pawn, type: HitType, damage: Int): Int = when {
        npc === boss -> GiantRules.bryophytaDamage(damage, growthlings.size)
        isGrowthling(npc) ->
            GiantRules.growthlingDamage(damage, npc.getCurrentLifepoints(), GiantLairs.wearsCutter(player) || felled.any { it === npc })
        else -> damage
    }

    /** The axe or secateurs used on a weak growthling. */
    fun fell(npc: Npc) {
        if (!isGrowthling(npc) || felled.any { it === npc }) return
        felled += npc
        npc.hit(damage = npc.getCurrentLifepoints(), source = player)
    }

    override fun onNpcDeath(npc: Npc) {
        if (growthlings.removeAll { it.npc === npc }) {
            felled.removeAll { it === npc }
            lastGoneAt = tick
            return
        }
        if (npc === boss && !dying) {
            growthlings.toList().forEach { remove(it.npc) }
            growthlings.clear()
            felled.clear()
        }
        super.onNpcDeath(npc)
    }

    companion object {
        const val NPC = 8195
        const val GROWTHLING = 8194
        const val ANIM_BLOCK = 4657
        private const val ANIM_MELEE = 4658
        const val ANIM_DEATH = 4659
        private const val ANIM_MAGIC = 7173
        const val ANIM_GROWTHLING_BLOCK = 3260
        const val ANIM_GROWTHLING_ATTACK = 3262
        const val ANIM_GROWTHLING_DEATH = 3263
        private const val SPOT_FLIGHT = 139
        private const val SPOT_IMPACT = 140
        /** The rev 667 splash, the same number as in OSRS. */
        private const val SPOT_SPLASH = 85

        fun ready() = BossIds.ready(
            npcs = listOf(NPC, GROWTHLING), regions = listOf(12955),
            locs = listOf(GiantLairs.LOC_BRYOPHYTA_GATE, GiantLairs.LOC_BRYOPHYTA_EXIT, GiantLairs.LOC_BRYOPHYTA_LOGS, GiantLairs.LOC_BRYOPHYTA_CHEST),
            seqs = listOf(ANIM_BLOCK, ANIM_MELEE, ANIM_DEATH, ANIM_MAGIC, ANIM_GROWTHLING_BLOCK, ANIM_GROWTHLING_ATTACK, ANIM_GROWTHLING_DEATH),
            spots = listOf(SPOT_FLIGHT, SPOT_IMPACT)) && BossIds.item(22374) != null
    }
}
