package gg.rsmod.plugins.content.combat.specialattack.weapons


import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.adjacentTargets
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.currentLevel
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.drain
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.drainUndrainedDefence
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.meleeHit
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.shoveDestination
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.sweepTargets
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers

/**
 * Bulk melee special-attack import (2026-09-10).
 *
 * Energy costs, accuracy/damage multipliers, animations and graphics are ported from the
 * 2009scape special handlers (Shatter, Rampage, Sweep, Shove, Powerstab, Sever, QuickSmash,
 * EnergyDrain, AncientMace, Weaken, Backstab, Impale) and the Matrix 718 PlayerCombat cases for
 * the post-2009 weapons (Korasi's sword, Barrelchest anchor, Abyssal vine whip, Brine sabre).
 * Effects follow the 2011 RuneScape Wiki descriptions.
 */

/* Dragon mace - Shatter: 25%, +25% accuracy, +50% damage. */
SpecialAttacks.register(25, Items.DRAGON_MACE) {
    val victim = target
    player.animate(1060)
    player.graphic(251, 96)
    player.playSound(Sfx.SHATTER)
    meleeHit(player, victim, accuracy = 1.25, damage = 1.5, defenceStyle = StyleType.CRUSH)
}

/* Dragon scimitar - Sever: 55%, +25% accuracy; a landed hit turns off the victim's protection prayers for 5 seconds. */
SpecialAttacks.register(55, Items.DRAGON_SCIMITAR, Items.DRAGON_SCIMITAR_OR) {
    val victim = target
    // Rev-667 Sever look: animation 12031 + graphic 2118 (Novite PlayerCombat case 4587); 1872/347 were pre-667 ids.
    player.animate(12031)
    player.graphic(2118) // the sequence carries its own vorbis frame sounds (cache), so no server cue
    meleeHit(player, victim, accuracy = 1.25, defenceStyle = StyleType.SLASH) {
        if (victim is Player) {
            Prayers.deactivate(victim, Prayer.PROTECT_FROM_MAGIC)
            Prayers.deactivate(victim, Prayer.PROTECT_FROM_MISSILES)
            Prayers.deactivate(victim, Prayer.PROTECT_FROM_MELEE)
            AncientCurses.deactivateCurse(victim, gg.rsmod.plugins.content.mechanics.prayer.AncientCurse.DEFLECT_MAGIC)
            AncientCurses.deactivateCurse(victim, gg.rsmod.plugins.content.mechanics.prayer.AncientCurse.DEFLECT_MISSILES)
            AncientCurses.deactivateCurse(victim, gg.rsmod.plugins.content.mechanics.prayer.AncientCurse.DEFLECT_MELEE)
            gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.deactivateProtection(victim)
            Prayers.disableOverheads(victim, 8)
            victim.message("You have been injured!")
        }
    }
}

/* Dragon halberd - Sweep: 30%, +10% damage; a second hit lands on large (size >= 2) targets, and adjacent targets in multi. */
SpecialAttacks.register(30, Items.DRAGON_HALBERD, gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.CRYSTAL_HALBERD) {
    val victim = target
    player.animate(1203)
    player.graphic(282, 96)
    player.playSound(Sfx.HALBERD_SWIPE)
    meleeHit(player, victim, damage = 1.1, delay = 1, defenceStyle = StyleType.SLASH)
    if (victim.getSize() >= 2) {
        meleeHit(player, victim, accuracy = 0.75, damage = 1.1, delay = 2, defenceStyle = StyleType.SLASH)
    } else {
        sweepTargets(player, victim).forEach { meleeHit(player, it, damage = 1.1, defenceStyle = StyleType.SLASH) }
    }
}

val shoveStunTicks = 5
val shoveBindImmunityStart = TimerKey(resetOnDeath = true)

on_timer(shoveBindImmunityStart) {
    // OSRS Wiki, Dragon spear: binds cannot land for five ticks after Shove's stun wears off.
    val immunity = gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER
    val existing = if (player.timers.has(immunity)) player.timers[immunity] else 0
    player.timers[immunity] = maxOf(existing, gg.rsmod.plugins.api.ext.FREEZE_IMMUNITY_TICKS)
}

/* Dragon spear / Zamorakian spear - Shove: 25%, no damage; pushes the victim back one tile and stuns it for 3 seconds. */
SpecialAttacks.register(
    25,
    Items.DRAGON_SPEAR, Items.DRAGON_SPEAR_P, Items.DRAGON_SPEAR_KP, Items.DRAGON_SPEAR_P_5716, Items.DRAGON_SPEAR_P_5730,
    Items.ZAMORAKIAN_SPEAR, gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.ZAMORAKIAN_HASTA,
) {
    val victim = target
    if (victim.getSize() > 1) {
        player.message("That creature is too large to knock back!")
        specialFailed()
        return@register
    }
    if (!victim.canBeStunned()) {
        player.message(if (victim is Player) "That player is already stunned!" else "That creature is already stunned!")
        specialFailed()
        return@register
    }
    player.animate(1064)
    // Like Void's SpearShove, the cooldown follows the duration of this special, not the weapon speed.
    player.attr[gg.rsmod.plugins.content.combat.Combat.ATTACK_DELAY_OVERRIDE] = shoveStunTicks
    if (victim is Player) victim.timers[shoveBindImmunityStart] = shoveStunTicks
    // Graphic 253's sequence 2039 carries the Shove sound (cache: synth 5274, radius 20); the server cue doubled it.
    player.graphic(253, 96)
    val dest = shoveDestination(player.tile, victim.tile, world.collision)
    // OSRS Wiki "Dragon spear": "the brief stun causes all incoming damage to be stalled until it expires, after which all damage
    // taken is applied at once" (PvP run 2026-10-03, conform combat "stun").
    if (dest == null) {
        victim.stun(shoveStunTicks)
        victim.timers[gg.rsmod.game.model.timer.DAMAGE_STALL_TIMER] = shoveStunTicks
        return@register
    }
    victim.stun(shoveStunTicks) {
        victim.animate(424)
        victim.graphic(80, 96)
        if (victim is Player) victim.message("You have been stunned!")
    }
    victim.timers[gg.rsmod.game.model.timer.DAMAGE_STALL_TIMER] = shoveStunTicks
    victim.moveTo(dest.x, dest.z, dest.height)
}

/* Dragon 2h sword - Powerstab: 60%, hits the victim and every adjacent enemy in multi-way areas. */
SpecialAttacks.register(60, Items.DRAGON_2H_SWORD) {
    val victim = target
    player.animate(3157)
    player.graphic(1225)
    // No server cue: sequence 3157 carries its own sound (cache: vorbis 6035); the extra cue doubled the special.
    meleeHit(player, victim)
    adjacentTargets(player, victim, requireCasterMulti = true).forEach { other -> meleeHit(player, other) }
}

/*
 * Abyssal tentacle - Binding Tentacle (OSRS Wiki "Abyssal tentacle" + "Special attacks" table, re-read 2026-09-30): 50 % energy, attack
 * roll +25 %, no damage modifier. "Regardless of whether the hit is successful, the target will be frozen for 4.8 seconds (8 ticks), and
 * there will be approximately a 50% chance of applying poison, starting at 4 damage" (severity 20). Look and sound are the whip's
 * special: the wiki's sound line is "Abyssal whip special attack" = sound 2713 (Sfx.ENERGYDRAIN, owner: 2713), and RuneLite gameval has
 * no tentacle special sequence or spotanim, so the tentacle plays its whip attack sequence (SLAYER_ABYSSAL_WHIP_ATTACK 1658) with the
 * whip special spotanim SP_ATTACK_ABYSSAL_WHIP 341 on the target, exactly as our Energy Drain does.
 */
SpecialAttacks.register(50, Items.ABYSSAL_TENTACLE) {
    val victim = target
    player.animate(gg.rsmod.plugins.content.combat.CombatConfigs.getAttackAnimation(player))
    victim.graphic(341, 96)
    player.playSound(Sfx.ENERGYDRAIN)
    meleeHit(player, victim, accuracy = 1.25)
    // The special is an attack too: one charge, hit or miss (AbyssalTentacle).
    gg.rsmod.plugins.content.items.osrs.AbyssalTentacle.afterAttack(player)
    victim.freeze(8, player)
    // The special's own 1/2 poison roll, hit or miss (WeaponPoison skips its landed-hit roll for this special).
    if (world.random(gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.TENTACLE_SPECIAL_CHANCE - 1) == 0) {
        // QUEUE-PLAYER-SHADOW (28-11): inside world.queue { } a bare 'player' is QueueTask.player (ctx = World -> ClassCastException).
        val attacker = player
        world.queue {
            // WORLDQUEUE-SPECIAL-TICK-REST: a world.queue started by the special runs its first wait on the special's own cycle, so
            // wait(2) = one tick later, when the melee hit (delay 1) lands.
            wait(2)
            if (!victim.isDead() &&
                gg.rsmod.plugins.content.mechanics.poison.Poison.poisonSeverity(victim, gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.WEAPON_POISON)
            ) {
                gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.afterPoisonInflicted(attacker, victim, gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.WEAPON_POISON)
            }
        }
    }
}

/* Granite maul - Quick Smash: OSRS rules (60 % / 50 % ornate handle, instant, homing) live in GraniteMaul / granite_maul.plugin.kts. */

/* Abyssal whip - Energy Drain: 50%, +25% accuracy; steals 10 run energy from a player victim. */
// The four 667 coloured whips (15441-15444) share Energy Drain; they had no special attack (combat run 2026-09-29).
SpecialAttacks.register(
    50, Items.ABYSSAL_WHIP, Items.FROZEN_ABYSSAL_WHIP, Items.VOLCANIC_ABYSSAL_WHIP,
    Items.ABYSSAL_WHIP_15441, Items.ABYSSAL_WHIP_15442, Items.ABYSSAL_WHIP_15443, Items.ABYSSAL_WHIP_15444,
) {
    val victim = target
    player.animate(OsrsSeq.SLAYER_ABYSSAL_WHIP_ATTACK)
    victim.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.SP_ATTACK_ABYSSAL_WHIP, 96)
    player.playSound(Sfx.ENERGYDRAIN)
    meleeHit(player, victim, accuracy = 1.25) {
        if (victim is Player) {
            val stolen = minOf(10.0, victim.runEnergy)
            victim.runEnergy -= stolen
            victim.sendRunEnergy(victim.runEnergy.toInt())
            player.runEnergy = minOf(100.0, player.runEnergy + stolen)
            player.sendRunEnergy(player.runEnergy.toInt())
        }
    }
}

/*
 * Abyssal vine whip - Vine Call (released 12 July 2011, RuneScape Wiki update history). Darkan's pre-EoC wiki: "uses 60% of the special
 * attack bar", "summons a vine that strikes the target 10 times (after the initial hit, which functions the same as the rest of the vine
 * hits - so 11 hits total)", each with "125% of the user's accuracy and 33% of their base strength"; in multicombat a maximum of three
 * are damaged by it; "Since you no longer wield a vine whip, the vine ignores your call." Novite 667 (PlayerCombat case 21371): the vine
 * hits once per tick (0.33 max-hit rolls). Until 2026-10-01 this was a Matrix-718 shape - one 120 % hit plus 5 x 10 flat damage every 2
 * ticks, an x10 life-point value (ROOT_CAUSES #72) that dealt 50 extra hitpoints.
 */
val VINE_HITS = 10
val VINE_ACCURACY = 1.25
val VINE_DAMAGE = 0.33
val VINE_MAX_TARGETS = 3
val VINE_CALL = gg.rsmod.game.model.attr.AttributeKey<Int>()

fun vineStrike(
    attacker: Player,
    victim: gg.rsmod.game.model.entity.Pawn,
) {
    meleeHit(attacker, victim, accuracy = VINE_ACCURACY, damage = VINE_DAMAGE)
    adjacentTargets(attacker, victim, requireCasterMulti = true).take(VINE_MAX_TARGETS - 1).forEach { other ->
        meleeHit(attacker, other, accuracy = VINE_ACCURACY, damage = VINE_DAMAGE)
    }
}

SpecialAttacks.register(60, Items.ABYSSAL_VINE_WHIP) {
    val attacker = player
    val victim = target
    player.animate(11971)
    player.graphic(2108)
    // N3: sequence 11971 and graphics 2108/2109 are silent; the whip-class special sound (OSRS Wiki: the tentacle's special plays the
    // Abyssal whip special sound), as the whip and tentacle specials above. ADAPTED: the 667 Vine call sound has no source.
    player.playSound(Sfx.ENERGYDRAIN)
    vineStrike(attacker, victim)
    victim.graphic(2109)
    // RuneScape Wiki (28 October 2011): "only one vine can be summoned at a time", the second special makes the first vine disappear.
    val vine = attacker.attr.getOrDefault(VINE_CALL, 0) + 1
    attacker.attr[VINE_CALL] = vine
    attacker.world.queue {
        // WORLDQUEUE-SPECIAL-TICK-REST: a world.queue started by the special runs its first wait on the special's own cycle: this wait
        // only uses up that cycle, so the ten vine hits follow one per tick after the initial hit (was: two hits on the special's tick).
        wait(1)
        repeat(VINE_HITS) {
            wait(1)
            if (victim.isDead() || attacker.isDead() || (victim is Player && !victim.isOnline) || !attacker.isOnline) return@queue
            if (attacker.attr[VINE_CALL] != vine) return@queue
            if (attacker.getEquipment(EquipmentType.WEAPON)?.id != Items.ABYSSAL_VINE_WHIP) {
                attacker.message("Since you no longer wield a vine whip, the vine ignores your call.")
                return@queue
            }
            // Every vine hit is an attack: the victim may have walked into a guarded zone or out of reach, or teleported - the call
            // then ends (the same gate as any attack: zones, Deadman bracket, guards, view distance).
            if (!gg.rsmod.plugins.content.combat.Combat.canEngage(attacker, victim)) return@queue
            vineStrike(attacker, victim)
        }
    }
}

/* Ancient mace - Favour of the War God: 100%; the damage dealt goes from the prayer points of the target to yours. */
SpecialAttacks.register(100, Items.ANCIENT_MACE) {
    val victim = target
    player.animate(6147)
    player.graphic(1052)
    player.playSound(Sfx.GOBLIN_MACE)
    // OSRS Wiki "Ancient mace": "hits through Protect from Melee"; the style of the player "rolled against an enemy's crush defence"
    // (Mod Ash, 9 April 2017); no accuracy or damage bonus.
    val landHit = MeleeCombatFormula.getAccuracyAgainst(player, victim, 1.0, StyleType.CRUSH) >= world.randomDouble()
    val hit = player.dealHit(target = victim, maxHit = MeleeCombatFormula.getMaxHitIgnoringMeleeProtection(player, victim), landHit = landHit, delay = 1, hitType = HitType.MELEE)
    val dealt = hit.hit.hitmarks.sumOf { it.damage }
    if (landHit && dealt > 0) {
        hit.hit.addAction {
            player.restorePrayer(dealt, capValue = dealt)
            if (victim is Player) victim.decreasePrayerPoints(dealt)
        }
    }
}

/*
 * Weaken (Darklight, Arclight, Arclight (inactive), Emberlight): 50%; accuracy against stab defence; drains Attack, Strength and Defence
 * by 5% (10% for demons, 15% with Emberlight) of the base level + 1 (OSRS Wiki item pages, 2026-09-17; rules in items/osrs/Demonbane.kt).
 * Demons are the DEMON species attribute, the same one the demonbane passive uses. Look: DARK_SPEC_PLAYER / DARK_SPEC_SPOT (2890 / 483, the
 * same sequence in 667 and OSRS) for Darklight and Arclight; Emberlight plays the imported HUMAN_WEAPON_EMBERLIGHT_01_SPEC / VFX_EMBERLIGHT_SPEC_02.
 */
SpecialAttacks.register(gg.rsmod.plugins.content.items.osrs.Weaken.ENERGY, Items.DARKLIGHT, Items.ARCLIGHT, Items.ARCLIGHT_INACTIVE, Items.EMBERLIGHT) {
    val victim = target
    val weaponId = player.getEquipment(EquipmentType.WEAPON)?.id ?: Items.DARKLIGHT
    if (weaponId == Items.EMBERLIGHT) {
        player.animate(gg.rsmod.plugins.content.items.osrs.OsrsSeq.HUMAN_WEAPON_EMBERLIGHT_01_SPEC)
        player.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.EMBERLIGHT_SPEC)
    } else {
        player.animate(2890)
        player.graphic(483)
    }
    player.playSound(Sfx.DARKLIGHT_WEAKEN)
    meleeHit(player, victim, defenceStyle = gg.rsmod.game.model.combat.StyleType.STAB) {
        val demon = gg.rsmod.plugins.content.items.osrs.Demonbane.isDemon(victim)
        listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE).forEach { skill ->
            val base = gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.baseLevel(victim, skill)
            drain(victim, skill, gg.rsmod.plugins.content.items.osrs.Weaken.drainAmount(base, weaponId, demon))
        }
    }
}

/* Barrelchest anchor - Sunder: 50%, +10% damage; lowers the victim's Defence/Attack/Ranged/Magic by 10% of the damage. */
SpecialAttacks.register(50, Items.BARRELCHEST_ANCHOR) {
    val victim = target
    player.animate(5870)
    player.graphic(1027)
    player.playSound(Sfx.ANCHOR_SUNDER) // N3: Jagex anchor_sunder 3481 (Darkan SpecialAttacks.kt:558, Void sunder_special)
    // "doubles the player's accuracy, increases max damage by 10%".
    meleeHit(player, victim, accuracy = 2.0, damage = 1.1) { dealt ->
        // OSRS Wiki "Barrelchest anchor", Mod Ash (28 October 2014): "Drains one stat by 10% of damage - if Defence is already on 1, it
        // drains Attack, etc." It used to drain all four at once.
        val skill = listOf(Skills.DEFENCE, Skills.ATTACK, Skills.RANGED, Skills.MAGIC).firstOrNull { currentLevel(victim, it) > 1 }
        if (skill != null) drain(victim, skill, (dealt / 10).coerceAtMost(currentLevel(victim, skill) - 1))
    }
}

/* Bone dagger - Backstab: 75%; guaranteed if you did not deal the target's last damage. */
SpecialAttacks.register(75, Items.BONE_DAGGER, Items.BONE_DAGGER_P, Items.BONE_DAGGER_P_8876, Items.BONE_DAGGER_P_8878) {
    val victim = target
    player.animate(4198)
    player.graphic(704)
    player.playSound(Sfx.DTTD_BONE_DAGGER_STAB)
    val unaware = victim.damageMap.lastDamager() !== player
    meleeHit(player, victim, forceLand = unaware, defenceStyle = StyleType.STAB) { dealt ->
        drainUndrainedDefence(victim, dealt)
    }
}

/* Rune claws - Impale: 25%, +10% accuracy and damage. */
SpecialAttacks.register(25, Items.RUNE_CLAWS) {
    val victim = target
    player.animate(923)
    player.graphic(274, 96)
    player.playSound(Sfx.IMPALE)
    meleeHit(player, victim, accuracy = 1.1, damage = 1.1)
}

/** Korasi's Disrupt sound: the 667 cache names it nothing; Darkan plays 3853 (Void calls it godwars_saradomin_magic_impact). */
val KORASI_DISRUPT_SOUND = 3853

/*
 * Korasi's sword - Disrupt (RuneScape Wiki, 24 and 29 October 2011): 60%, magic-based, "not only automatically hits (even through
 * protection prayers", in single combat "anywhere between 50% and 150% of the wielder's maximum melee hit". In multi-way combat "the 50%
 * damage minimum is dropped" and it hits "up to three targets in a chain reaction": the second takes half of the first hit, the third a
 * quarter, "at 1 it is rounded up". It used to roll accuracy, and hit every neighbour for the full damage.
 */
SpecialAttacks.register(60, Items.KORASIS_SWORD_19780, Items.KORASIS_SWORD_19784) {
    val victim = target
    player.animate(14788)
    player.graphic(1729)
    player.playSound(KORASI_DISRUPT_SOUND) // N3: Darkan SpecialAttacks.kt:491 soundEffect(target, 3853)
    val maxHit = MeleeCombatFormula.getMaxHitIgnoringMeleeProtection(player, victim)
    val multi = player.tile.isMulti(world) && victim.tile.isMulti(world)
    val hit = player.dealHit(target = victim, minHit = if (multi) 0.1 else maxHit * 0.5, maxHit = maxHit * 1.5, landHit = true, delay = 1, hitType = HitType.MAGIC)
    var chained = hit.hit.hitmarks.sumOf { it.damage }
    adjacentTargets(player, victim, requireCasterMulti = true).take(2).forEach { other ->
        chained = if (chained == 1) 1 else chained / 2
        if (chained > 0) player.dealHit(target = other, minHit = chained - 0.1, maxHit = chained.toDouble(), landHit = true, delay = 1, hitType = HitType.MAGIC)
    }
}

/*
 * Brine sabre - Liquify (OSRS Wiki "Brine sabre"): 75%, double accuracy (no extra damage); on a hit boosts Attack, Strength and Defence
 * by 25% of the damage. "The special attack only works underwater": region 11924 is the seabed of the Mogre Camp.
 */
SpecialAttacks.register(75, Items.BRINE_SABRE) {
    if (player.tile.regionId != 11924) {
        player.message("This special attack can only be used underwater.")
        specialFailed()
        return@register
    }
    val victim = target
    player.animate(6118)
    player.graphic(1048)
    player.playSound(Sfx.BRAIN_SPECIAL_BRINE_SABER) // N3: Jagex brain_special_brine_saber 3473 (Void liquify_special)
    meleeHit(player, victim, accuracy = 2.0) { dealt ->
        val boost = dealt / 4
        if (boost > 0) {
            listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE).forEach { skill ->
                player.skills.alterCurrentLevel(skill, boost, capValue = boost)
            }
        }
    }
}

/* Staff of light: OSRS Power of Death, registered with the staff of the dead family in items/osrs/staff_of_the_dead.plugin.kts. */
