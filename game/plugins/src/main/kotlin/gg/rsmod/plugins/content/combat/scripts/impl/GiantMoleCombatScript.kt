package gg.rsmod.plugins.content.combat.scripts.impl

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula

/**
 * Giant Mole (npc 3340).
 *
 * Ported from the 2009scape GiantMoleNPC handler (same-era ids): dig animation 3314 + gfx 572,
 * surface animation 3315 + gfx 573, dust gfx 571 on the players nearby, and the twelve burrow
 * destinations inside the Falador mole lair. When she burrows: [onHit]. The donor lets her
 * burrow away to another part of the lair, kicking dust into
 * the eyes of nearby players; melee max hit 21.
 */
object GiantMoleCombatScript : CombatScript() {
    override val ids = intArrayOf(Npcs.GIANT_MOLE)

    private const val MAX_HIT = 21.0

    private val DIG_LOCATIONS =
        listOf(
            Tile(1760, 5183, 0), Tile(1736, 5223, 0), Tile(1777, 5235, 0), Tile(1739, 5150, 0), Tile(1769, 5148, 0),
            Tile(1750, 5195, 0), Tile(1778, 5207, 0), Tile(1772, 5199, 0), Tile(1774, 5173, 0), Tile(1760, 5162, 0),
            Tile(1753, 5151, 0), Tile(1739, 5152, 0),
        )

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        val world = npc.world

        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            if (npc.moveToAttackRange(it, target, distance = 1, projectile = false)) {
                // RCV-005: the attack itself is Void giant_mole.combat.toml (anim, sound, hit) via the shared model;
                // this script keeps only the burrowing mechanic. Fallback only if the table is missing.
                if (!gg.rsmod.plugins.content.combat.attack.NpcAttacks.attackWith(npc, target, "melee")) {
                    npc.prepareAttack(CombatClass.MELEE, StyleType.CRUSH, WeaponStyle.AGGRESSIVE)
                    npc.animate(npc.combatDef.attackAnimation)
                    val landHit = MeleeCombatFormula.getAccuracy(npc, target) >= world.randomDouble()
                    npc.dealHit(target = target, maxHit = MAX_HIT, landHit = landHit, delay = 1, hitType = HitType.MELEE)
                }
            }
            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }

        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    /**
     * OSRS Wiki "Giant Mole": "While between 50% and 5% of her health, every attack from the player has a 25% chance of causing her to burrow",
     * also a hit of 0, not a splash or poison. Called for each such hit, after its damage.
     */
    fun onHit(
        mole: Npc,
        roll: () -> Boolean = { mole.world.random(BURROW_CHANCE - 1) == 0 },
    ) {
        if (mole.id !in ids || mole.isDead() || !mole.lock.canMove()) return
        if (!burrowsAt(mole.getCurrentLifepoints(), mole.getMaximumLifepoints()) || !roll()) return
        mole.queue { dig(this) }
    }

    const val BURROW_CHANCE = 4

    fun burrowsAt(
        lifepoints: Int,
        maximum: Int,
    ): Boolean = lifepoints * 2 <= maximum && lifepoints * 20 >= maximum

    private suspend fun dig(it: QueueTask) {
        val npc = it.npc
        val world = npc.world
        npc.resetFacePawn()
        npc.removeCombatTarget()
        npc.lock = gg.rsmod.game.model.LockState.FULL_WITH_DAMAGE_IMMUNITY
        npc.animate(3314)
        npc.graphic(572)
        CorporealBeastCombatScript.nearbyPlayers(npc, radius = 3).forEach { p: Player ->
            p.graphic(571)
            p.message("The giant mole kicks dirt into your eyes as it burrows away.")
        }
        it.wait(3)
        val dest = DIG_LOCATIONS.filter { it.getDistance(npc.tile) > 8 }.randomOrNull() ?: DIG_LOCATIONS.random()
        npc.moveTo(dest.x, dest.z, dest.height)
        npc.animate(3315)
        npc.graphic(573)
        it.wait(2)
        npc.unlock()
    }
}
