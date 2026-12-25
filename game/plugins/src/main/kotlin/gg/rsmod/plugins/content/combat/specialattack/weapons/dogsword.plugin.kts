package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.soundToBystanders
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.items.osrs.Dogsword

/**
 * The dogsword (Deadman Mode) - "Power of the Gods": all five godsword specials in one hit (rules + sources in [Dogsword]).
 * Look = the dogsword's own OSRS special: gameval AnimationID THE_GODSWORD_SPECIAL_ATTACK 11893 = local seq 17953 (batch 'dogsword-fx',
 * tx-20261207-144746, DONATOR-WAPENS-CHECK/10; the god trails 3048-3052 = local spotanims 3526-3530 are imported too). Graphic: still the
 * Armadyl godsword special gfx 2113 until the trails are checked next to an OSRS video (ONZEKER which trails play and when).
 */
SpecialAttacks.register(Dogsword.SPECIAL_ENERGY, Dogsword.ITEM) {
    val attacker = player
    val victim = target
    player.animate(17953)
    // The imported seq carries no frame sound (seqinfo 17953: none), so the server plays the godsword special sound (gameval
    // GODWARS_GODSWORD_SPECIAL_ATTACK = 667 synth 3865, the frame sound of the AGS special 11989). SPELER-20261224-4 (owner "the
    // dogsword geen spec geluid"): this sent 11694, the Armadyl godsword's ITEM id - no such synth, so the special was silent.
    player.playSound(Dogsword.SPECIAL_SOUND)
    player.soundToBystanders(Dogsword.SPECIAL_SOUND)
    // OSRS Wiki video 'Echo slash.webm' (07-12): the wielder's swing leaves one big arc that turns cyan -> blue -> purple = the five
    // god trails LEAGUE_5_THE_GODSWORD_TRAIL_1..5 (3048-3052 = local 3526-3530), no Armadyl gold. A 667 player has four spot-anim
    // slots per tick, so trail 5 follows one tick later. Timing per trail ONZEKER (no donor; DONATOR-WAPENS-CHECK/10).
    Dogsword.TRAILS.take(4).forEach { player.graphic(it) }
    attacker.world.queue {
        // WORLDQUEUE-SPECIAL-TICK-REST: a world.queue started by the special runs its first wait on the special's own cycle (a wait of
        // 1 = the same tick), so wait(2) = one tick later.
        wait(2)
        attacker.graphic(Dogsword.TRAILS[4])
    }
    // SPELER-20261224-52: against a player the parts count for half (rules in [Dogsword]).
    val pvp = victim is Player
    val (bonusNumerator, bonusDenominator) = Dogsword.armadylBonus(pvp)
    val maxHit = MeleeCombatFormula.getGodswordSpecialMaxHit(player, victim, bonusNumerator, bonusDenominator)
    val landHit =
        MeleeCombatFormula.getAccuracyAgainst(
            player,
            victim,
            specialAttackMultiplier = Dogsword.accuracy(pvp),
            defenceStyle = gg.rsmod.game.model.combat.StyleType.SLASH,
        ) >= world.randomDouble()
    val pawnHit = player.dealHit(target = victim, maxHit = maxHit, landHit = landHit, delay = 1, hitType = HitType.MELEE)
    if (!landHit) return@register
    val damage = pawnHit.hit.hitmarks.sumOf { it.damage }
    val effect = Dogsword.effectDamage(pvp, damage)
    // Saradomin: heal + prayer for the wielder.
    player.setCurrentLifepoints((player.getCurrentLifepoints() + Dogsword.saradominHeal(effect)).coerceAtMost(player.getMaximumLifepoints()))
    player.setCurrentPrayerPoints((player.getCurrentPrayerPoints() + Dogsword.saradominPrayer(effect)).coerceAtMost(player.getMaximumPrayerPoints()))
    // Bandos: drain the damage from the target's stats.
    if (victim is Player) {
        val p = victim as Player
        val order = intArrayOf(Skills.DEFENCE, Skills.STRENGTH, Skills.PRAYER, Skills.ATTACK, Skills.MAGIC, Skills.RANGED)
        val before = order.map { if (it == Skills.PRAYER) p.getCurrentPrayerPoints() else p.skills.getCurrentLevel(it) }.toIntArray()
        val after = Dogsword.bandosDrain(before, effect)
        order.forEachIndexed { i, skill ->
            if (after[i] == before[i]) return@forEachIndexed
            if (skill == Skills.PRAYER) p.decreasePrayerPoints(before[i] - after[i]) else p.skills.setCurrentLevel(skill, after[i])
        }
    } else {
        val npc = victim as Npc
        val order = intArrayOf(NpcSkills.DEFENCE, NpcSkills.STRENGTH, NpcSkills.ATTACK, NpcSkills.MAGIC, NpcSkills.RANGED)
        val before = order.map { npc.stats.getCurrentLevel(it) }.toIntArray()
        val after = Dogsword.bandosDrain(before, effect)
        order.forEachIndexed { i, skill -> if (after[i] != before[i]) npc.stats.setCurrentLevel(skill, after[i]) }
    }
    // Zamorak: freeze when the hit lands.
    pawnHit.hit.addAction {
        if (!victim.isDead() && victim.freeze(Dogsword.freezeTicks(pvp), attacker) { if (victim is Player) victim.message("You have been frozen.") }) {
            victim.graphic(2104)
        }
    }
    // Ancient: the mark (PvP: 15 damage, heal up to 10) - the target glows red while marked (DONATOR-WAPENS-CHECK/13).
    gg.rsmod.plugins.content.items.osrs.AncientGodsword.markTint(victim)
    attacker.world.queue {
        wait(Dogsword.SACRIFICE_QUEUE_WAIT)
        if (victim.isDead() || attacker.isDead() || (victim is Player && !victim.isOnline) || !attacker.isOnline) return@queue
        if (victim.tile.height != attacker.tile.height || victim.tile.getDistance(attacker.tile) >= Dogsword.ESCAPE_DISTANCE) return@queue
        val before = victim.getCurrentLifepoints()
        val sacrifice = Dogsword.sacrificeDamage(victim is Player)
        // DONATOR-WAPENS-CHECK/12: OSRS shows red blood streams on the marked target at the sacrifice (video Echo slash ~4,8 s).
        victim.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.SPELL_BLOOD_SIPHON_IMPACT)
        victim.hit(damage = sacrifice, type = HitType.REGULAR_HIT, source = attacker)
        val heal = Dogsword.sacrificeHeal(victim.getMaximumLifepoints(), victim is Player, minOf(sacrifice, before))
        if (heal > 0) attacker.heal(heal)
    }
}
