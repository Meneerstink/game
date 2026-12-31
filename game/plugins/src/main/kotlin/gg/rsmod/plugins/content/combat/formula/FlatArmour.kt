package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType

/**
 * OSRS Wiki "Flat armour": "modifies the damage a target receives from successful melee and ranged attacks, through subtracting the flat
 * armour value from the attack's final damage roll ... Negative flat armour values will increase the damage a target receives ... Attacks
 * that miss will still deal 0 damage"; magic, thralls, poison, recoil and the Voidwaker special ignore it.
 *
 * Values: the wiki's DPS calculator (weirdgloop/osrs-dps-calc cdn/json/monsters.json, `defensive.flat_armour`), read 31-12-2026, for the
 * monsters that exist here, by name. The Deadman breach monsters have their own value (BreachMonsters); the Pest Control portals stay 667.
 */
object FlatArmour {
    private val ARMOUR: Map<String, Int> =
        listOf(
            -3 to listOf("loar shade", "phrin shade", "riyl shade", "asyn shade", "fiyr shade", "urium shade", "shade"),
            -2 to listOf(
                "jungle spider", "otherworldly being", "gargoyle", "karil the tainted", "gorak", "locust rider", "frogeel", "lizardman brute",
                "fumus", "umbra", "cruor", "glacies",
            ),
            -1 to listOf("dusk", "sulphur lizard"),
            1 to listOf("wyrm", "skeleton thug", "skeleton heavy", "skeleton hero"),
            2 to listOf("drake", "giant rockslug", "shadow wyrm"),
            3 to listOf("guardian drake"),
            4 to listOf("runite golem"),
            7 to listOf("elite black knight"),
        ).flatMap { (armour, names) -> names.map { it to armour } }.toMap()

    fun of(name: String): Int = ARMOUR[name.trim().lowercase()] ?: 0

    fun damageTaken(
        attacker: Pawn,
        target: Npc,
        hitType: HitType,
        damage: Int,
        landed: Boolean,
    ): Int {
        if (!landed || attacker !is Player) return damage
        if (hitType != HitType.MELEE && hitType != HitType.CRIT_MELEE && hitType != HitType.RANGE && hitType != HitType.CRIT_RANGE) return damage
        if (gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.isBreachNpc(target)) return damage
        return afterArmour(damage, of(target.def.name))
    }

    fun afterArmour(damage: Int, armour: Int): Int = (damage - armour).coerceAtLeast(0)
}
