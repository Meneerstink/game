package gg.rsmod.plugins.content.combat.attack

import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.combat.strategy.magic.StatDrainRule
import kotlin.math.abs
import kotlin.math.max

/**
 * Generic npc attack conditions (NpcAttacks.condition), ported from Void's `npcCondition` registrations.
 * Each condition decides whether a data-driven attack section may be chosen (Void `Attack.valid`).
 *
 * Boss-specific conditions live with their boss (God Wars, Chaos Elemental). Not ported yet: Ghast pouch/food, TzHaar healers,
 * frost dragon and tormented demon style state; attacks using them are never selected until they are.
 */

fun Player.wornName(slot: EquipmentType): String = getEquipment(slot)?.getDef(world.definitions)?.name?.lowercase() ?: ""

/** Void `Equipment.isEarmuffs/isNosePeg/isFaceMask`: the item or any (full) slayer helmet. */
fun Player.wearsSlayerHat(item: String): Boolean {
    return gg.rsmod.plugins.content.skills.slayer.SlayerEquipment.headProtection(this, item)
}

// Void CockroachSoldier.kt
NpcAttacks.condition("ranged_only") { npc, target ->
    target is Player && max(abs(npc.tile.x - target.tile.x), abs(npc.tile.z - target.tile.z)) > 2
}

// Void Banshee.kt
NpcAttacks.condition("earmuffs") { _, target -> target !is Player || (target.wearsSlayerHat("earmuffs") || target.wornName(EquipmentType.HEAD) == "masked earmuffs") }
NpcAttacks.condition("no_earmuffs") { _, target -> target is Player && !(target.wearsSlayerHat("earmuffs") || target.wornName(EquipmentType.HEAD) == "masked earmuffs") }

// Void AberrantSpectre.kt. A familiar needs no slayer equipment: in all these pairs it takes the ordinary attack, or the monster would not hit it at all.
NpcAttacks.condition("nose_peg") { _, target -> target !is Player || target.wearsSlayerHat("nose peg") }
NpcAttacks.condition("no_nose_peg") { _, target -> target is Player && !target.wearsSlayerHat("nose peg") }

// Void DustDevil.kt
NpcAttacks.condition("face_mask") { _, target -> target !is Player || target.wearsSlayerHat("face mask") }
NpcAttacks.condition("no_face_mask") { _, target -> target is Player && !target.wearsSlayerHat("face mask") }

// Void Cockatrice.kt
NpcAttacks.condition("mirror_shield") { _, target -> target !is Player || gg.rsmod.plugins.content.skills.slayer.SlayerEquipment.mirror(target) }
NpcAttacks.condition("no_mirror_shield") { _, target -> target is Player && !gg.rsmod.plugins.content.skills.slayer.SlayerEquipment.mirror(target) }
NpcAttacks.condition("insulated") { _, target -> target !is Player || gg.rsmod.plugins.content.skills.slayer.SlayerEquipment.insulated(target) }
NpcAttacks.condition("not_insulated") { _, target -> target is Player && !gg.rsmod.plugins.content.skills.slayer.SlayerEquipment.insulated(target) }

// Void FeverSpider.kt
NpcAttacks.condition("slayer_gloves") { _, target -> target !is Player || target.wornName(EquipmentType.GLOVES) == "slayer gloves" }
NpcAttacks.condition("no_slayer_gloves") { _, target -> target is Player && target.wornName(EquipmentType.GLOVES) != "slayer gloves" }

// Void MosLeHarmlessCave.kt
NpcAttacks.condition("witchwood_icon") { _, target -> target is Player && target.wornName(EquipmentType.AMULET) == "witchwood icon" }
NpcAttacks.condition("no_witchwood_icon") { _, target -> target is Player && target.wornName(EquipmentType.AMULET) != "witchwood icon" }

// Void Suqah.kt / Aquanite.kt
NpcAttacks.condition("no_protect_melee") { _, target -> !target.isProtectedFrom(CombatClass.MELEE) }
NpcAttacks.condition("no_protect_magic") { _, target -> !target.isProtectedFrom(CombatClass.MAGIC) }
NpcAttacks.condition("no_protect_range") { _, target -> !target.isProtectedFrom(CombatClass.RANGED) }
NpcAttacks.condition("target_protect_magic") { _, target -> target is Player && target.isProtectedFrom(CombatClass.MAGIC) }

// OSRS Wiki "Mithril dragon" (Mod Ash): in melee range 60% melee and 40% magic, else ranged or magic; 20% of either is dragonfire.
NpcAttacks.condition("beyond_melee") { npc, target ->
    !gg.rsmod.game.model.path.MeleeReach.bordersWithoutWall(npc.world.collision, npc.tile, npc.getSize(), npc.getSize(), target.tile, target.getSize(), target.getSize())
}

// OSRS Wiki "Kree'arra": "if no one is targeting Kree'arra, he will fly up to players to use Melee attacks as well".
NpcAttacks.condition("untargeted") { npc, _ ->
    var targeted = false
    npc.world.players.forEach { if (it.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get() === npc) targeted = true }
    !targeted
}

// OSRS Wiki "Elvarg": "Every dragonfire attack will deduct 10% of the Player's remaining Prayer points, rounded down."
NpcAttacks.onImpact("elvarg", "dragonfire") { _, target ->
    if (target is Player) {
        val points = target.skills.getCurrentLevel(Skills.PRAYER)
        if (points >= 10) target.skills.setCurrentLevel(Skills.PRAYER, points - points / 10)
    }
    true
}

// OSRS Wiki "Cave horror": the howl "always deals damage equal to 10% of the player's base Hitpoints level, rounded down", "completely
// nullified by having Protect from Melee activated". "Fever spider": "damaged for 12.5% of their Hitpoints level" without slayer gloves.
// "Cockatrice": the gaze "can be negated by Protect from Melee". The rows carry these as offense "damage".
NpcAttacks.onHitRoll("cave_horror") { _, target, roll -> if (roll.offense == "damage") setTypelessHit(target, roll, 10, blockedByMelee = true) }
NpcAttacks.onHitRoll("fever_spider") { _, target, roll -> if (roll.offense == "damage") setTypelessHit(target, roll, 8, blockedByMelee = false) }
NpcAttacks.onHitRoll("cockatrice") { _, target, roll -> if (roll.offense == "damage" && target.isProtectedFrom(CombatClass.MELEE)) roll.landHit = false }

/** One [part]th of the target's own Hitpoints level, at least 1. */
fun setTypelessHit(
    target: Pawn,
    roll: NpcAttacks.HitRoll,
    part: Int,
    blockedByMelee: Boolean,
) {
    roll.maxHit = (target.getMaximumLifepoints() / part).coerceAtLeast(1).toDouble()
    if (blockedByMelee && target.isProtectedFrom(CombatClass.MELEE)) roll.landHit = false
}

// Void Wizards.kt: Spell.canDrain, on the rule shared with player casts (Ahrim, dark wizards, chaos druids, skeleton mages)
// OSRS Wiki Confuse: "can only be cast if an opponent's stats haven't already been lowered" - also not while an earlier npc drain
// still holds the stat under the level it had (a boosted player never drops under his base level; NpcAttacks.stillLowered).
fun npcMayCurse(
    target: Pawn,
    spell: CombatSpell,
): Boolean {
    val skill = (spell.effect as? gg.rsmod.plugins.content.combat.strategy.magic.SpellEffect.StatDrain)?.skill ?: return false
    return StatDrainRule.canDrain(target, spell) && !NpcAttacks.stillLowered(target, skill)
}

NpcAttacks.condition("not_confused") { _, target -> npcMayCurse(target, CombatSpell.CONFUSE) }
NpcAttacks.condition("not_weakened") { _, target -> npcMayCurse(target, CombatSpell.WEAKEN) }
NpcAttacks.condition("not_cursed") { _, target -> npcMayCurse(target, CombatSpell.CURSE) }
NpcAttacks.condition("not_vulnerable") { _, target -> npcMayCurse(target, CombatSpell.VULNERABILITY) }
NpcAttacks.condition("not_frozen") { _, target -> !target.timers.has(FROZEN_TIMER) && !target.timers.has(FREEZE_IMMUNITY_TIMER) }

// Void Catablepon.kt: target Strength above 3 + 92% of its level
NpcAttacks.condition("catablepon") { _, target ->
    target is Player && target.skills.getCurrentLevel(Skills.STRENGTH) > 3 + (target.skills.getMaxLevel(Skills.STRENGTH) * 0.92)
}
