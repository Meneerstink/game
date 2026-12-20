package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.game.model.Graphic
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.items.osrs.PoweredStaves

/*
 * OSRS-ONTBREKEND-2012/03 Eye of Ayak - special "Soul Rend" (rules in PoweredStaves.SOUL_REND_*; OSRS Wiki "Eye of Ayak"): 50 % energy,
 * double accuracy, 30 % higher max hit, 5-tick attack, and a hit that deals damage lowers the target's magic defence by that damage
 * until it dies or despawns. Look: HUMAN_EYE_OF_AYAK_SPECIAL with VFX_AYAK_PLAYER_SPECIAL_SPOTANIM on the player and
 * VFX_AYAK_IMPACT_SPECIAL_SPOTANIM on the target (batch ayak-fx). ADAPTED: the page names no special projectile, the normal one flies.
 * One charge is used, like the built-in spell. Powered staves never target players here (PoweredStaffCombatStrategy.canAttack).
 */
SpecialAttacks.register(PoweredStaves.SOUL_REND_ENERGY, OsrsRaidUpgrades.EYE_OF_AYAK) {
    val victim: Pawn = target
    val weapon = player.getEquipment(EquipmentType.WEAPON)?.takeIf { it.id == OsrsRaidUpgrades.EYE_OF_AYAK }
    if (weapon == null || PoweredStaves.charges(weapon) <= 0) {
        player.message(PoweredStaves.NO_CHARGES_MESSAGE)
        specialFailed()
        return@register
    }
    player.stopMovement()
    player.animate(OsrsSeq.HUMAN_EYE_OF_AYAK_SPECIAL)
    player.graphic(Graphic(OsrsGfx.AYAK_PLAYER_SPECIAL, 0))
    val projectile = player.createProjectile(victim, gfx = OsrsGfx.AYAK_NORMAL_PROJECTILE, type = ProjectileType.MAGIC)
    world.spawn(projectile)
    val hitDelay = MagicCombatStrategy.getHitDelay(player.getCentreTile(), victim.getCentreTile())
    val landHit = MagicCombatFormula.getAccuracy(player, victim, PoweredStaves.SOUL_REND_ACCURACY) >= world.randomDouble()
    val maxHit = kotlin.math.floor(MagicCombatFormula.getMaxHit(player, victim) * PoweredStaves.SOUL_REND_MAX_HIT)
    if (landHit) victim.graphic(Graphic(OsrsGfx.AYAK_IMPACT_SPECIAL, 0, projectile.lifespan)) else victim.graphic(Graphic(85, 96, projectile.lifespan))
    val pawnHit = player.dealHit(target = victim, maxHit = maxHit, landHit = landHit, delay = hitDelay, hitType = HitType.MAGIC)
    pawnHit.hit.addAction {
        val damage = pawnHit.hit.hitmarks.sumOf { it.damage }
        if (damage > 0 && victim is Npc) victim.attr[PoweredStaves.SOUL_REND_DRAIN] = (victim.attr[PoweredStaves.SOUL_REND_DRAIN] ?: 0) + damage
    }
    // The built-in spell's experience (2 Magic + 1.33 Hitpoints per damage), as for a normal cast.
    val damage = pawnHit.hit.hitmarks.sumOf { it.damage }
    if (damage > 0) gg.rsmod.plugins.content.combat.strategy.PoweredStaffCombatStrategy.addCombatXp(player, victim, damage)
    if (!gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.savesRunes(player)) {
        player.equipment[EquipmentType.WEAPON.id] = PoweredStaves.withCharges(weapon, PoweredStaves.charges(weapon) - 1)
    }
    player.attr[PoweredStaves.SOUL_REND_CAST] = true
}

// The uncharged eye's Dismantle gives OSRS 10,000 demon tears - there is no Doom of Mokhaiotl here (PoweredStaves.Staff.AYAK).
on_item_option(item = OsrsRaidUpgrades.EYE_OF_AYAK_UNCHARGED, option = "Dismantle") {
    player.message(PoweredStaves.AYAK_DISMANTLE_MESSAGE)
}
