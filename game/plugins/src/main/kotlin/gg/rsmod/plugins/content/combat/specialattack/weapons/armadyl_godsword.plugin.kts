package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks

/**
 * The Judgement spends 50% energy on one hit. It doubles the accuracy roll against slash defence
 * and applies the 1.25 multiplier after the standard godsword special's rounded 1.1 multiplier.
 *
 * Special look (owner report 2026-09-14 "godswords have no special animations"): animation 11989 and graphic 2113 from the
 * Novite 667 donor (`PlayerCombat` case 11694), graphic confirmed by the Void donor (`the_judgement_special` = 2113); sound
 * 3865 from the Void donor (`godwars_godsword_special_attack`). LIVE/AV PENDING.
 */
SpecialAttacks.register(50, Items.ARMADYL_GODSWORD, Items.ARMADYL_GODSWORD_OR) {
    // The (or) godsword plays the OSRS ornate special (gameval AGS_SPECIAL_ORNATE_PLAYER, imported); the 667 godsword keeps its 667 special.
    player.animate(if (player.getEquipment(EquipmentType.WEAPON)?.id == Items.ARMADYL_GODSWORD_OR) gg.rsmod.plugins.content.items.osrs.OsrsSeq.AGS_SPECIAL_ORNATE_PLAYER else 11989)
    player.graphic(2113)
    // The 667 special sequence carries synth 3865 as a frame sound; only the silent imported ornate sequence needs the server cue.
    if (player.getEquipment(EquipmentType.WEAPON)?.id == Items.ARMADYL_GODSWORD_OR) player.playSound(3865)
    // Audit C-03: OSRS "The Judgement" is +37.5 % damage (1.1 x 1.25) and doubled accuracy, rolled against slash (C-04).
    val maxHit = MeleeCombatFormula.getGodswordSpecialMaxHit(player, target, 5, 4)
    val accuracy = MeleeCombatFormula.getAccuracyAgainst(player, target, specialAttackMultiplier = 2.0, defenceStyle = StyleType.SLASH)
    val roll = world.randomDouble()
    val landHit = accuracy >= roll
    GearTrace.event("ACCURACY_ROLL", player, target) {
        "special=judgement strike=1 accuracy=$accuracy roll=$roll landed=$landHit maxHit=$maxHit defence=slash"
    }
    player.dealHit(
        target = target,
        maxHit = maxHit,
        landHit = landHit,
        delay = 1,
        hitType = HitType.MELEE,
    )
}
