package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.meleeHit
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.Burns
import gg.rsmod.plugins.content.items.osrs.OsmumtensFang
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.items.osrs.OsrsSfx
import gg.rsmod.plugins.content.items.osrs.SoulreaperAxe
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses

/*
 * OSRS-ONTBREKEND-2012/01 (owner 20-12): the specials of the OSRS melee weapons of batch punt-01-melee. Energy, accuracy and damage:
 * OSRS Wiki special-attack table (reference/weapons/osrs_weapons.json); looks: the imported OSRS sequences/spotanims (punt01-fx);
 * handlers ported from the Near-Reality donor SpecialAttack.java (PENANCE, WILD_STAB, UNLEASH, HAMMER_BLOW, SARADOMINS_LIGHTNING).
 * Zamorakian hasta (Shove) and Crystal halberd (Sweep) share the 667 handlers in melee_specials; Vesta's blighted longsword shares
 * Feint in vestas_longsword. Not ported (stack mechanics, not a special bar): Sunlight spear Sol Slam.
 */

/* Saradomin's blessed sword - Saradomin's Blessed Lightning: 65 %, slash attack bonus against magic defence, +25 % damage, magic hit. */
SpecialAttacks.register(65, OsrsMeleeWeapons.SARADOMINS_BLESSED_SWORD, OsrsMeleeWeapons.SARAS_BLESSED_SWORD_FULL) {
    val victim = target
    player.animate(OsrsSeq.BLESSED_SARADOMIN_SWORD_SPECIAL_PLAYER)
    player.playSound(3853) // the Saradomin sword lightning (same synth as our Saradomin's Lightning)
    victim.graphic(Gfx.SARADOMIN_SWORD_SPECIAL_TARGET_EFFECT)
    val accuracy = MeleeCombatFormula.getAccuracyAgainst(player, victim, 1.0, StyleType.MAGIC_MELEE)
    val landHit = accuracy >= world.randomDouble()
    // Magic damage from the melee max hit: Protect from Melee does not apply, Protect from Magic does (x0.6 in PvP, as Voidwaker).
    val prayer = if (victim is Player && victim.isProtectedFrom(CombatClass.MAGIC) && !AncientCurses.deflects(victim, CombatClass.MAGIC)) 0.6 else 1.0
    val maxHit = kotlin.math.floor(kotlin.math.floor(MeleeCombatFormula.getMaxHitIgnoringMeleeProtection(player, victim) * 1.25) * prayer)
    GearTrace.event("ACCURACY_ROLL", player, victim) { "special=blessed_lightning accuracy=$accuracy landed=$landHit maxHit=$maxHit" }
    player.dealHit(target = victim, maxHit = maxHit, landHit = landHit, delay = 1, hitType = HitType.MAGIC)
}

/* Abyssal bludgeon - Penance: 50 %, +0.5 % damage per prayer point the attacker is missing; accuracy unchanged. */
SpecialAttacks.register(50, OsrsMeleeWeapons.ABYSSAL_BLUDGEON) {
    val victim = target
    player.animate(OsrsSeq.ABYSSAL_BLUDGEON_SPECIAL_ATTACK)
    player.playSound(2715) // QUICKSMASH (Near-Reality PENANCE sound)
    victim.graphic(OsrsGfx.ABYSSAL_MIASMA_SPOTANIM_BLUDGEON)
    val missing = (player.skills.getMaxLevel(Skills.PRAYER) - player.skills.getCurrentLevel(Skills.PRAYER)).coerceAtLeast(0)
    meleeHit(player, victim, damage = 1.0 + 0.005 * missing, traceSpecial = "penance")
}

/* Dragon sword - Wild Stab: 40 %, +25 % accuracy and damage against stab defence; ignores Protect from Melee for this hit. */
SpecialAttacks.register(40, OsrsMeleeWeapons.DRAGON_SWORD) {
    val victim = target
    player.animate(OsrsSeq.HUMAN_DRAGON_SWORD_SPEC)
    player.graphic(OsrsGfx.DRAGON_SWORD_SPEC_SPOTANIM, 96)
    player.playSound(3552) // OLAF2_BRINESABRE_STAB (Near-Reality WILD_STAB sound)
    val accuracy = MeleeCombatFormula.getAccuracyAgainst(player, victim, 1.25, StyleType.STAB)
    val landHit = accuracy >= world.randomDouble()
    val maxHit = kotlin.math.floor(MeleeCombatFormula.getMaxHitIgnoringMeleeProtection(player, victim) * 1.25)
    GearTrace.event("ACCURACY_ROLL", player, victim) { "special=wild_stab accuracy=$accuracy landed=$landHit maxHit=$maxHit" }
    player.dealHit(target = victim, maxHit = maxHit, landHit = landHit, delay = 1, hitType = HitType.MELEE)
}

/*
 * Dragon hasta - Unleash: needs at least 5 % and uses ALL remaining energy; every 5 % used gives +5 % accuracy and +2.5 % damage
 * (stab defence). The register cost is the 5 % minimum; the rest is drained here.
 */
SpecialAttacks.register(5, *OsrsMeleeWeapons.DRAGON_HASTAS) {
    val victim = target
    val rest = AttackTab.getEnergy(player)
    AttackTab.setEnergy(player, 0)
    val steps = (5 + rest) / 5
    player.animate(OsrsSeq.HUMAN_DRAGON_SWORD_SPEC)
    player.graphic(OsrsGfx.DRAGON_SWORD_SPEC_SPOTANIM, 96)
    player.playSound(3552)
    val accuracy = MeleeCombatFormula.getAccuracyAgainst(player, victim, 1.0 + 0.05 * steps, StyleType.STAB)
    val landHit = accuracy >= world.randomDouble()
    val maxHit = MeleeCombatFormula.getMaxHit(player, victim, specialAttackMultiplier = 1.0 + 0.025 * steps)
    GearTrace.event("ACCURACY_ROLL", player, victim) { "special=unleash energy=${5 + rest} accuracy=$accuracy landed=$landHit maxHit=$maxHit" }
    player.dealHit(target = victim, maxHit = maxHit, landHit = landHit, delay = 1, hitType = HitType.MELEE)
}

/* Granite hammer - Hammer Blow: 60 %, +50 % accuracy; adds 5 damage to the hit, even when it would have dealt 0. */
SpecialAttacks.register(60, OsrsMeleeWeapons.GRANITE_HAMMER) {
    val victim = target
    player.animate(OsrsSeq.DRAGON_WARHAMMER_SA_PLAYER)
    player.graphic(OsrsGfx.GRANITE_HAMMER_SA_SPOTANIM)
    player.playSound(2520)
    val landHit = MeleeCombatFormula.getAccuracy(player, victim, specialAttackMultiplier = 1.5) >= world.randomDouble()
    val maxHit = if (landHit) MeleeCombatFormula.getMaxHit(player, victim) else 0.0
    player.dealHit(target = victim, maxHit = maxHit, landHit = true, delay = 1, hitType = HitType.MELEE, bonusDamage = 5)
}

/* Soulreaper axe - Behead: no energy; takes every Soul Stack for +12 % accuracy, +6 % max hit and a minimum hit of 6 % each (SoulreaperAxe). */
SpecialAttacks.register(0, OsrsMeleeWeapons.SOULREAPER_AXE) {
    val victim = target
    val stacks = SoulreaperAxe.takeStacks(player)
    if (stacks == 0) {
        player.message("You have no soul stacks to use.") // ADAPTED text
        specialFailed()
        return@register
    }
    player.animate(OsrsSeq.HUMAN_2H_AXE_ATTACK) // ADAPTED: the Behead sequence is not imported; the axe's own swing
    val minimum = kotlin.math.floor(MeleeCombatFormula.getMaxHit(player, victim) * SoulreaperAxe.BEHEAD_DAMAGE_PERCENT * stacks / 100.0).toInt()
    val maxHit = MeleeCombatFormula.getMaxHit(player, victim, specialAttackMultiplier = 1.0 + SoulreaperAxe.BEHEAD_DAMAGE_PERCENT * stacks / 100.0)
    val accuracy = MeleeCombatFormula.getAccuracy(player, victim, specialAttackMultiplier = 1.0 + SoulreaperAxe.BEHEAD_ACCURACY_PERCENT * stacks / 100.0)
    val landHit = accuracy >= world.randomDouble()
    GearTrace.event("ACCURACY_ROLL", player, victim) { "special=behead stacks=$stacks accuracy=$accuracy landed=$landHit minHit=$minimum maxHit=$maxHit" }
    player.dealHit(target = victim, minHit = OsmumtensFang.minHitArgument(minimum), maxHit = maxHit, landHit = landHit, delay = 1, hitType = HitType.MELEE)
}

/* Arkan blade - Flames of Ralos: 30 %, +50 % accuracy and damage against slash defence; a landed hit burns 10 damage over 40 ticks. */
SpecialAttacks.register(30, OsrsMeleeWeapons.ARKAN_BLADE) {
    val victim = target
    player.animate(OsrsSeq.VMQ4_ARKAN_BLADE_SPECIAL)
    player.graphic(OsrsGfx.VMQ4_ARKAN_BLADE_SPECIAL_SPOTANIM)
    player.playSound(OsrsSfx.BURNING_CLAWS_SWIPE) // ADAPTED: the Arkan sound is not imported; the burning claws swipe
    meleeHit(player, victim, accuracy = 1.5, damage = 1.5, defenceStyle = StyleType.SLASH, traceSpecial = "flames_of_ralos") {
        Burns.apply(victim, source = player)
    }
}

/*
 * Infernal tecpatl - Brand: 50 %, four hits in quick succession, +25 % accuracy and max hit. AUDIT-2612: each of the four had the whole
 * max hit (five times a normal attack); a hit of this weapon has half of it, so 62.5 % each. ADAPTED: the wiki only says "damage is split
 * depending on which hits pass accuracy", without the shares.
 */
SpecialAttacks.register(50, OsrsMeleeWeapons.INFERNAL_TECPATL) {
    val victim = target
    player.animate(OsrsSeq.HUMAN_INFERNAL_TECPATL_SPEC)
    player.playSound(OsrsSfx.MACUAHUITL_SPECIAL) // ADAPTED: Varlamore weapon special sound
    repeat(4) { i -> meleeHit(player, victim, accuracy = 1.25, damage = 0.625, delay = 1 + i / 2, traceSpecial = "brand") }
}

/*
 * Sunspear - Seeking Lunge: 50 %, a landed hit always deals 70 % of the max hit; if the target has less health than that, the hit
 * is rolled at exactly 70 % accuracy.
 */
SpecialAttacks.register(50, OsrsMeleeWeapons.SUNSPEAR) {
    val victim = target
    player.animate(OsrsSeq.HUMAN_WEAPONS_SUNSPEAR_SPEC)
    player.graphic(OsrsGfx.VFX_SUNSPEAR_SPECIAL)
    player.playSound(OsrsSfx.ATLATL_SPECIAL_IMPACT) // ADAPTED: Varlamore weapon special sound
    val fixed = kotlin.math.floor(MeleeCombatFormula.getMaxHit(player, victim) * 0.7)
    val accuracy = if (victim.getCurrentLifepoints() < fixed) MeleeCombatFormula.getAccuracy(player, victim, specialAttackMultiplier = 0.7)
        else MeleeCombatFormula.getAccuracy(player, victim)
    val landHit = accuracy >= world.randomDouble()
    player.dealHit(target = victim, minHit = fixed.coerceAtLeast(0.1), maxHit = fixed, landHit = landHit, delay = 1, hitType = HitType.MELEE)
}
