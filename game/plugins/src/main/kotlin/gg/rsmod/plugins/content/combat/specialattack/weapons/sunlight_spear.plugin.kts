package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.game.model.entity.TileGraphic
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.getPrayerBonus
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.soundToBystanders
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.items.osrs.OsrsSfx
import gg.rsmod.plugins.content.items.osrs.SunlightSpear

on_timer(SunlightSpear.DECAY_TIMER) { SunlightSpear.decay(player) }

/* Sunlight spear - Sol Slam (rules and sources in SunlightSpear). Fires from the special bar, costs stacks and no special attack energy. */
SpecialAttacks.registerInstant(0, OsrsMeleeWeapons.SUNLIGHT_SPEAR) { p ->
    if (!SunlightSpear.spend(p)) return@registerInstant false
    p.animate(OsrsSeq.LEAGUE_5_SPEAR_SHIELD_SPECIAL, priority = true)
    p.graphic(OsrsGfx.LEAGUE_5_SHIELDSLAM_SPECIAL)
    // The dust: eight rays of three tiles, each tile a little later (TSPS PR 7043: client cycles 30, 40, 50).
    OsrsGfx.SHIELDSLAM_DUST.forEach { (gfx, step) ->
        for (i in 1..SunlightSpear.REACH) {
            world.spawn(TileGraphic(tile = p.tile.transform(step.first * i, step.second * i), id = gfx, height = 0, delay = 20 + 10 * i))
        }
    }
    val prayer = p.getPrayerBonus()
    SunlightSpear.targets(p).forEach { victim ->
        val max = SunlightSpear.maxHit(MeleeCombatFormula.getMaxHitIgnoringMeleeProtection(p, victim).toInt(), prayer)
        p.dealHit(target = victim, maxHit = max.toDouble(), landHit = true, delay = 1, hitType = HitType.REGULAR_HIT)
    }
    p.queue {
        wait(1)
        p.playSound(OsrsSfx.SOL_SLAM)
        p.soundToBystanders(OsrsSfx.SOL_SLAM)
    }
    true
}
