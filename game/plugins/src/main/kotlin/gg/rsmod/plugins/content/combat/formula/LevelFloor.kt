package gg.rsmod.plugins.content.combat.formula

/**
 * GEVECHT-MECHANICS-GEREEDSCHAP (07-12): floor of a level x prayer/drain multiplier as OSRS's whole-number maths gives it.
 * In doubles 100 * 1.15 = 114.99999999999999 (Mystic Might / Ultimate Strength / Incredible Reflexes / Steel Skin on a
 * boosted 100) and floor() lost a level; the 1e-9 margin cannot lift a real fraction (multipliers have 2-3 decimals).
 */
internal fun levelFloor(v: Double): Double = kotlin.math.floor(v + 1e-9)
