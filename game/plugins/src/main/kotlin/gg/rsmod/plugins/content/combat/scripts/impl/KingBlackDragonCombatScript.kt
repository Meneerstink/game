package gg.rsmod.plugins.content.combat.scripts.impl

import gg.rsmod.game.model.Graphic
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ChatMessageType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.DragonfireFormula
import gg.rsmod.plugins.content.combat.formula.DragonfireTable
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy

/**
 * @author:
 * - Eikenb00m <https://github.com/eikenb00m>
 * - Harley <https://github.com/HarleyGilpin>
 *
 * @description: King Black Dragon combat script.
 *
 * @date: 11/1/2023
 */

object KingBlackDragonCombatScript : CombatScript() {
    override val ids = intArrayOf(Npcs.KING_BLACK_DRAGON)

    /**
     * List of affected skills
     */
    private val skills = intArrayOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.RANGED, Skills.MAGIC)

    /**
     * WILDY-BAZEN-1512/03: the poison, freeze and shock side effects of the coloured breaths land 1 in 3, not on every breath.
     * Donors: OpenRune-Server content/bosses/kbd/KingBlackDragon.kt:39/49/62 (chance = 1, outOf = 3; odds(1, 3)) and
     * Kronos-184 miscpvm/dragons/KingBlackDragon.java:47/52/57 (Random.rollDie(3, 1)). The OSRS Wiki quotes a protection
     * dependent chance from Mod Ash, but no source gives the exact numbers per protection.
     */
    internal const val SPECIAL_EFFECT_OUT_OF = 3

    internal fun specialEffectLands(roll: Int): Boolean = roll == 0

    // World.random(n) is inclusive (0..n), so 0..2 gives the 1 in 3 roll.
    private fun rollSpecialEffect(world: World): Boolean = specialEffectLands(world.random(SPECIAL_EFFECT_OUT_OF - 1))

    /**
     * Method to handle all special combat attacks & etc.
     */
    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        val world = it.npc.world

        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            val distance = npc.getFrontFacingTile(target).getDistance(target.tile)
            // If the target is within 4 tiles, attempt to move into melee range
            if (distance < 2 && npc.moveToAttackRange(it, target, distance = 1, projectile = false)) {
                sendAttack(npc, target, pickAttack(world.random(attackWeightTotal(inMelee = true) - 1), inMelee = true))
            } else if (npc.moveToAttackRange(it, target, distance = 9, projectile = true)) {
                // If not in melee range, proceed with ranged attack
                sendAttack(npc, target, pickAttack(world.random(attackWeightTotal(inMelee = false) - 1), inMelee = false))
            }

            npc.postAttackLogic(target)
            it.wait(4)
            target = npc.getCombatTarget() ?: break
        }

        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    /**
     * KBD-AANVAL-OVERGESLAGEN-1812: attack choice taken over from OpenRune/friendscape content/bosses/kbd/KingBlackDragon.kt:74-80
     * (weightedSelectorRandom): melee 3 (only within melee range), dragonfire 3, poison breath 1, freeze breath 1, shock breath 1.
     * The old roll used World.random(6) (0..6 inclusive) against cases 0..5, so 1 in 7 attacks was skipped, and melee was 1 in 4.
     */
    internal enum class KbdAttack(val weight: Int) { MELEE(3), DRAGONFIRE(3), POISON(1), FREEZE(1), SHOCK(1) }

    private fun attacks(inMelee: Boolean): List<KbdAttack> =
        KbdAttack.values().filter { inMelee || it != KbdAttack.MELEE }

    internal fun attackWeightTotal(inMelee: Boolean): Int = attacks(inMelee).sumOf { it.weight }

    /** [roll] in 0 until [attackWeightTotal]; every roll maps to an attack. */
    internal fun pickAttack(roll: Int, inMelee: Boolean): KbdAttack {
        var left = roll
        for (attack in attacks(inMelee)) {
            if (left < attack.weight) return attack
            left -= attack.weight
        }
        return KbdAttack.DRAGONFIRE
    }

    private fun sendAttack(
        npc: Npc,
        target: Pawn,
        attack: KbdAttack,
    ) {
        when (attack) {
            KbdAttack.MELEE -> sendMeleeAttack(npc, target)
            KbdAttack.DRAGONFIRE -> sendRedFireAttack(npc, target)
            KbdAttack.FREEZE -> sendWhiteFireAttack(npc, target)
            KbdAttack.SHOCK -> sendBlueFireAttack(npc, target)
            KbdAttack.POISON -> sendPoisonAttack(npc, target)
        }
    }

    private fun sendMeleeAttack(
        npc: Npc,
        target: Pawn,
    ) {
        npc.prepareAttack(CombatClass.MELEE, StyleType.STAB, WeaponStyle.AGGRESSIVE)
        npc.animate(npc.combatDef.attackAnimation)
        if (target is Player) target.playSound(Sfx.DRAGON_ATTACK)
        npc.dealHit(target = target, formula = MeleeCombatFormula, delay = 1, type = HitType.MELEE)
    }

    private fun sendRedFireAttack(
        npc: Npc,
        target: Pawn,
    ) {
        val RED_FIRE = npc.createProjectile(target, Gfx.RED_DRAGONFIRE_PROJ, type = ProjectileType.FIERY_BREATH)
        val RED_FIRE_HIT_GFX = Graphic(Gfx.RESET, 110, RED_FIRE.lifespan)
        val hitDelay = MagicCombatStrategy.getHitDelay(npc.getFrontFacingTile(target), target.getCentreTile())
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(Anims.KBD_SPECIAL_ATTACK, priority = true)
        target.world.spawn(RED_FIRE)
        target.graphic(RED_FIRE_HIT_GFX)
        if (target is Player) target.playSound(Sfx.DRAGONSLAYER_DRAGONBREATH, delay = 2)
        npc.dealHit(target = target, formula = DragonfireFormula(DragonfireTable.Type.KING_BLACK_DRAGON_FIERY), delay = hitDelay)
    }

    private fun sendBlueFireAttack(
        npc: Npc,
        target: Pawn,
    ) {
        val BLUE_FIRE = npc.createProjectile(target, Gfx.BLUE_DRAGONFIRE_PROJ, type = ProjectileType.FIERY_BREATH)
        val BLUE_FIRE_HIT_GFX = Graphic(Gfx.RESET, 110, BLUE_FIRE.lifespan)
        val hitDelay = MagicCombatStrategy.getHitDelay(npc.getFrontFacingTile(target), target.getCentreTile())
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(id = Anims.KBD_SPECIAL_ATTACK, priority = true)
        target.world.spawn(BLUE_FIRE)
        target.graphic(BLUE_FIRE_HIT_GFX)
        if (target is Player) {
            val player = target
            target.playSound(Sfx.DRAGONSLAYER_DRAGONBREATH, delay = 2)
            npc.dealHit(target = target, formula = DragonfireFormula(DragonfireTable.Type.KING_BLACK_DRAGON_SPECIAL), delay = hitDelay)
            if (rollSpecialEffect(npc.world)) {
                skills.forEach {
                    val drain = 2
                    player.skills.decrementCurrentLevel(it, drain, capped = false)
                }
                player.message("You are Shocked!", ChatMessageType.GAME_MESSAGE)
            }
            npc.postAttackLogic(target)
        }
    }

    private fun sendWhiteFireAttack(
        npc: Npc,
        target: Pawn,
    ) {
        val WHITE_FIRE = npc.createProjectile(target, Gfx.WHITE_DRAGONFIRE_PROJ, type = ProjectileType.FIERY_BREATH)
        val WHITE_FIRE_HIT_GFX = Graphic(Gfx.RESET, 110, WHITE_FIRE.lifespan)
        val hitDelay = MagicCombatStrategy.getHitDelay(npc.getFrontFacingTile(target), target.getCentreTile())
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(Anims.KBD_SPECIAL_ATTACK, priority = true)
        target.world.spawn(WHITE_FIRE)
        target.graphic(WHITE_FIRE_HIT_GFX)
        npc.dealHit(
            target = target,
            formula = DragonfireFormula(DragonfireTable.Type.KING_BLACK_DRAGON_SPECIAL),
            delay = hitDelay,
        ) {
            if (rollSpecialEffect(npc.world)) {
                target.freeze(cycles = 6) {
                    if (target is Player) {
                        target.message("You have been frozen.")
                    }
                }
            }
        }
    }

    private fun sendPoisonAttack(
        npc: Npc,
        target: Pawn,
    ) {
        val GREEN_FIRE = npc.createProjectile(target, Gfx.GREEN_DRAGONFIRE_PROJ, type = ProjectileType.FIERY_BREATH)
        val GREEN_FIRE_HIT_GFX = Graphic(Gfx.RESET, 110, GREEN_FIRE.lifespan)
        val hitDelay = MagicCombatStrategy.getHitDelay(npc.getFrontFacingTile(target), target.getCentreTile())
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(Anims.KBD_SPECIAL_ATTACK, priority = true)
        target.world.spawn(GREEN_FIRE)
        target.graphic(GREEN_FIRE_HIT_GFX)
        if (target is Player) target.playSound(Sfx.DRAGONSLAYER_DRAGONBREATH, delay = 2)
        npc.dealHit(
            target = target,
            formula = DragonfireFormula(DragonfireTable.Type.KING_BLACK_DRAGON_SPECIAL),
            delay = hitDelay,
            type = HitType.REGULAR_HIT,
        )
        if (rollSpecialEffect(npc.world)) {
            target.poison(8)
        }
    }
}
