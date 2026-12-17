package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.rangedShot
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks

/**
 * OSRS-IMPORT Heavy ballista - Concentrated Shot (OSRS Wiki "Heavy ballista", 2026-09-14): 65% special energy, 25%
 * increased accuracy and damage. Look: the imported OSRS sequences BALLISTA_SPECIAL_ATTACK (against players) /
 * BALLISTA_SPECIAL_ATTACK_PVN (against npcs), spotanim BALLISTA_SPECIAL and sound 2536 (Zenyte-lineage CONCENTRATED_SHOT_SOUND).
 */
// HERC-LIGHT-BALLISTA: Zenyte SpecialAttack.java:946 CONCENTRATED_SHOT = LIGHT_BALLISTA + HEAVY_BALLISTA + _OR; OSRS Wiki
// "Light ballista": Concentrated Shot, shared with the heavy ballista (65%, +25% accuracy and damage).
SpecialAttacks.register(65, Items.HEAVY_BALLISTA, Items.HEAVY_BALLISTA_OR, Items.LIGHT_BALLISTA) {
    player.animate(if (target is Npc) gg.rsmod.plugins.content.items.osrs.OsrsSeq.BALLISTA_SPECIAL_ATTACK_PVN else gg.rsmod.plugins.content.items.osrs.OsrsSeq.BALLISTA_SPECIAL_ATTACK)
    player.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.BALLISTA_SPECIAL) // OSRS BALLISTA_SPECIAL (fxpilot)
    player.playSound(Sfx.POWERSHOT)
    rangedShot(
        player,
        target,
        accuracy = 1.25,
        damage = 1.25,
        // OSRS Wiki "Hit delay": same ballista delay as the normal shot (BALLISTA-HITVERTRAGING).
        delay = gg.rsmod.plugins.content.combat.strategy.RangedCombatStrategy.getBallistaHitDelay(
            gg.rsmod.plugins.content.combat.Combat.tileDistance(player, target),
        ),
        traceShot = "concentrated-shot",
    )
}
