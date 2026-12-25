package gg.rsmod.plugins.content.activity.champions

import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.combat.strategy.RangedCombatStrategy

/**
 * The champions that do not simply hit in melee (OSRS Wiki, their own pages): the goblin casts and can drain prayer, the skeleton and the hobgoblin
 * shoot, the lesser demon claws or casts. Animations: data/cfg/npcs/combat-defs.json (2009scape). SOURCE_GAP: no source names the
 * goblin's spell or how much prayer it takes - an earth strike and 1-3 points are used; the lesser demon mixes both styles in melee range half and half.
 */
object ChampionCombatScript : CombatScript() {
    override val ids = intArrayOf(Npcs.GOBLIN_CHAMPION, Npcs.SKELETON_CHAMPION, Npcs.HOBGOBLIN_CHAMPION, Npcs.LESSER_DEMON_CHAMPION)

    /** OSRS Wiki, the max hit on each champion's page. */
    private val MAX_HIT = mapOf(Npcs.GOBLIN_CHAMPION to 4, Npcs.SKELETON_CHAMPION to 5, Npcs.HOBGOBLIN_CHAMPION to 6, Npcs.LESSER_DEMON_CHAMPION to 15)

    private const val RANGE = 8
    private const val DEMON_MAGIC_MAX = 14
    private const val DEMON_CAST_ANIM = 69

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            if (npc.moveToAttackRange(it, target, distance = RANGE, projectile = true)) attack(npc, target)
            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    private fun attack(npc: Npc, target: Pawn) {
        val max = MAX_HIT.getValue(npc.id)
        when (npc.id) {
            Npcs.GOBLIN_CHAMPION -> cast(npc, target, npc.combatDef.attackAnimation, Gfx.EARTH_STRIKE_PROJ, Gfx.EARTH_STRIKE_IMPACT, max, drains = true)
            Npcs.SKELETON_CHAMPION -> shoot(npc, target, Gfx.IRON_ARROW_IN_FLIGHT, max)
            Npcs.HOBGOBLIN_CHAMPION -> shoot(npc, target, Gfx.BRONZE_JAVELIN_IN_FLIGHT, max)
            else ->
                if (npc.tile.isWithinRadius(target.tile, npc.getSize()) && npc.world.random(1) == 0) {
                    npc.prepareAttack(CombatClass.MELEE, StyleType.SLASH, WeaponStyle.AGGRESSIVE)
                    npc.animate(npc.combatDef.attackAnimation)
                    val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
                    npc.dealHit(target = target, maxHit = max.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE)
                } else {
                    cast(npc, target, DEMON_CAST_ANIM, Gfx.FIRE_STRIKE_PROJ, Gfx.FIRE_STRIKE_IMPACT, DEMON_MAGIC_MAX, drains = false)
                }
        }
    }

    private fun shoot(npc: Npc, target: Pawn, projectile: Int, max: Int) {
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        npc.animate(npc.combatDef.attackAnimation)
        npc.world.spawn(npc.createProjectile(target, projectile, ProjectileType.ARROW))
        val delay = RangedCombatStrategy.getHitDelay(npc.getCentreTile(), target.getCentreTile())
        val land = RangedCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = max.toDouble(), landHit = land, delay = delay, hitType = HitType.RANGE)
    }

    private fun cast(npc: Npc, target: Pawn, anim: Int, projectile: Int, impact: Int, max: Int, drains: Boolean) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(anim)
        npc.world.spawn(npc.createProjectile(target, projectile, ProjectileType.MAGIC))
        val delay = MagicCombatStrategy.getHitDelay(npc.getCentreTile(), target.getCentreTile())
        val land = MagicCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(
            target = target,
            maxHit = max.toDouble(),
            landHit = land,
            delay = delay,
            hitType = HitType.MAGIC,
            onHit = {
                if (land) target.graphic(impact, height = 96)
                if (drains && land && target is Player && npc.world.random(3) == 0) target.alterPrayerPoints(-(1 + npc.world.random(2)))
            },
        )
    }
}
