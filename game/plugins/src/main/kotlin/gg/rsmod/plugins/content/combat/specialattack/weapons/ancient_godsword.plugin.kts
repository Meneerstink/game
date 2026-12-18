package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.items.osrs.AncientGodsword

/**
 * OSRS-IMPORT Ancient godsword - Blood Sacrifice (rules and sources in [AncientGodsword]). Look: the imported OSRS sequence
 * NGS_SPECIAL_PLAYER and spotanim NGS_SPECIAL_SPOTANIM. The imported OSRS godsword special sound plays on the swing;
 * owner 2026-11-01 (N235): no separate sound on the delayed sacrifice hit.
 * The sacrifice hit uses the server's typeless hitsplat.
 */
SpecialAttacks.register(AncientGodsword.SPECIAL_ENERGY, Items.ANCIENT_GODSWORD) {
    val attacker = player
    val victim = target
    player.animate(gg.rsmod.plugins.content.items.osrs.OsrsSeq.NGS_SPECIAL_PLAYER)
    player.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.NGS_SPECIAL)
    // Owner 2026-09-18 ("still silent ... the second hit"). Jagex sound config names (gameval table, Alter-rework sound.rscm):
    // the swing plays OSRS 3869 godwars_godsword_special_attack, now imported as local 10271 - the earlier live test used 667 id
    // 3869, which is a different sound because OSRS and 667 synth ids diverge above ~3800. Which OSRS special uses 3869 is
    // not stated: ADAPTED.
    player.playSound(gg.rsmod.plugins.content.items.osrs.OsrsSfx.GODWARS_GODSWORD_SPECIAL_ATTACK)
    val maxHit = MeleeCombatFormula.getGodswordSpecialMaxHit(player, victim)
    // Godsword specials roll against the target's slash defence (wiki DPS calculator `defenceStyle = 'slash'`).
    val accuracy = MeleeCombatFormula.getAccuracyAgainst(
        player,
        victim,
        specialAttackMultiplier = AncientGodsword.SPECIAL_ACCURACY,
        defenceStyle = StyleType.SLASH,
    )
    val roll = world.randomDouble()
    val landHit = accuracy >= roll
    val gearAction = GearTrace.current()
    GearTrace.event("ACCURACY_ROLL", attacker, victim) {
        "special=blood-sacrifice strike=1 accuracy=$accuracy roll=$roll landed=$landHit maxHit=$maxHit defence=slash"
    }
    player.dealHit(target = victim, maxHit = maxHit, landHit = landHit, delay = 1, hitType = HitType.MELEE)
    if (!landHit) return@register
    AncientGodsword.markTint(victim)
    GearTrace.event(gearAction, "SACRIFICE_MARK", attacker, victim) {
        "ticks=${AncientGodsword.MARK_TICKS} escapeDistance=${AncientGodsword.ESCAPE_DISTANCE}"
    }
    attacker.world.queue {
        wait(AncientGodsword.SACRIFICE_QUEUE_WAIT)
        if (victim.isDead() || attacker.isDead() || (victim is Player && !victim.isOnline) || !attacker.isOnline) {
            GearTrace.event(gearAction, "SACRIFICE_CANCEL", attacker, victim) { "reason=inactive" }
            return@queue
        }
        if (victim.tile.height != attacker.tile.height || victim.tile.getDistance(attacker.tile) >= AncientGodsword.ESCAPE_DISTANCE) {
            GearTrace.event(gearAction, "SACRIFICE_CANCEL", attacker, victim) {
                "reason=out-of-range distance=${victim.tile.getDistance(attacker.tile)}"
            }
            return@queue
        }
        val before = victim.getCurrentLifepoints()
        // DONATOR-WAPENS-CHECK/12: the OSRS blood streams on the marked target at the sacrifice (SPELL_BLOOD_SIPHON_IMPACT 2003).
        val hit = GearTrace.within(gearAction) {
            victim.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.SPELL_BLOOD_SIPHON_IMPACT)
            // source = attacker: kill credit (damage map, breach record) - a sacrifice kill was a death without a killer before.
            victim.hit(damage = AncientGodsword.SACRIFICE_DAMAGE, type = HitType.REGULAR_HIT, source = attacker)
        }
        val dealt = minOf(AncientGodsword.SACRIFICE_DAMAGE, before)
        val heal = AncientGodsword.heal(victim.getMaximumLifepoints(), victim is Player, dealt)
        val attackerHp = attacker.getCurrentLifepoints()
        if (heal > 0) attacker.heal(heal)
        GearTrace.event(gearAction, "SACRIFICE_RESOLVE", attacker, victim) {
            "damage=${hit.hitmarks.first().damage} targetHp=$before targetMaxHp=${victim.getMaximumLifepoints()} " +
                "heal=$heal healed=${attacker.getCurrentLifepoints() - attackerHp}"
        }
    }
}
