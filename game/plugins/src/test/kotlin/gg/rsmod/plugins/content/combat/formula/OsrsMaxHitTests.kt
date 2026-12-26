package gg.rsmod.plugins.content.combat.formula

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.LAST_KNOWN_WEAPON_TYPE
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.combat.WeaponCombatData
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * SPELER-20261225-20 (owner 26-12: "tegelijkertijd de max hit van elke osrs geimporteerde wapen checken"): the plain max hit of every
 * weapon that has an OSRS counterpart, per attack type and stance, next to the OSRS Wiki DPS calculator (weirdgloop osrs-dps-calc;
 * resource osrs-max-hits.tsv, made with work/run-2612/dps): 99 in everything, no prayer, no other gear, rune arrows / runite bolts,
 * against a target without weaknesses.
 */
class OsrsMaxHitTests {
    private class Weapon(val type: Int, val strength: Int, val ranged: Int)

    @Test
    fun `every weapon with an OSRS counterpart hits as hard as in OSRS`() {
        val yml = File("../../data/cfg/items.yml").readText().replace("\r\n", "\n")
        val weapons =
            yml.split("\n- id: ").drop(1).associate { block ->
                fun int(name: String) = Regex("\\n    $name: (-?\\d+)").find(block)?.groupValues?.get(1)?.toInt() ?: 0
                block.substringBefore('\n').trim().toInt() to Weapon(int("weapon_type"), int("melee_strength"), int("ranged_strength"))
            }
        val wrong = ArrayList<String>()
        var checked = 0
        javaClass.getResourceAsStream("/osrs-max-hits.tsv")!!.bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
            val (id, name, type, stance, expected) = line.split('\t')
            // 0 = the calculator refuses the test ammunition (rune arrows on a shortbow, ...): nothing to compare.
            if (type == "magic" || expected == "0" || id.toInt() in NOT_COMPARABLE) return@forEach
            val weapon = weapons[id.toInt()] ?: return@forEach
            val stanceHere = STANCES[stance] ?: return@forEach
            val typeHere = StyleType.valueOf(type.uppercase())
            val data = WeaponType.values().firstOrNull { it.id == weapon.type }?.let { wt -> WeaponCombatData.values().find { wt in it.type } }
            val style = data?.style?.firstOrNull { it.weaponStyle == stanceHere && it.styleType == typeHere }
            if (style == null) {
                wrong += "STYLE\t$id\t$name\t$type\t$stance\tno such style on weapon type ${weapon.type}"
                return@forEach
            }
            val player = player(id.toInt(), weapon, style.combatStyle.id)
            val ours =
                runCatching {
                    (if (typeHere == StyleType.RANGED) RangedCombatFormula else MeleeCombatFormula).getMaxHit(player, target, 1.0, 1.0).toInt().toString()
                }.getOrElse { "error ${it.javaClass.simpleName} ${it.message?.take(80)} at ${it.stackTrace.take(4).joinToString { t -> t.fileName + ":" + t.lineNumber }}" }
            checked++
            val shown =
                when (id.toInt()) {
                    in TWO_HITS -> ours.toIntOrNull()?.times(2)?.toString() ?: ours // the calculator adds both arrows / both throws
                    in FANG -> ours.toDoubleOrNull()?.let { gg.rsmod.plugins.content.items.osrs.OsmumtensFang.damageRange(it, special = false).second.toInt().toString() } ?: ours
                    else -> ours
                }
            if (shown != expected) wrong += "MAX\t$id\t$name\t$type\t$stance\tours $shown\tosrs $expected"
        }
        wrong.forEach { println("MAXHIT|$it") }
        println("MAXHIT|checked $checked wrong ${wrong.size}")
        assertTrue(checked > 1000, "only $checked checked")
        assertTrue(wrong.isEmpty(), "${wrong.size} of $checked differ:\n" + wrong.take(40).joinToString("\n"))
    }

    private fun player(
        id: Int,
        weapon: Weapon,
        style: Int,
    ): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.entityType } returns EntityType.PLAYER
        every { player.prayerIcon } returns PrayerIcon.NONE.id
        val skills = SkillSet(maxSkills = 25)
        (0 until 25).forEach { skills.setBaseLevel(it, 99) }
        every { player.skills } returns skills
        val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        equipment[EquipmentType.WEAPON.id] = Item(id)
        val ammo = when (weapon.type) { WeaponType.BOW.id -> Items.RUNE_ARROW to 49; WeaponType.CROSSBOW.id -> Items.RUNITE_BOLTS to 115; else -> null }
        val ownAmmo = gg.rsmod.plugins.content.items.osrs.CrystalEquipment.isCrystalBow(id) || id in gg.rsmod.plugins.content.items.osrs.RevenantBows.ALL || id in OWN_AMMO
        ammo?.takeUnless { ownAmmo }?.let { equipment[EquipmentType.AMMO.id] = Item(it.first, 100) }
        every { player.equipment } returns equipment
        val bonuses = IntArray(18)
        bonuses[BonusSlot.STRENGTH_BONUS.id] = weapon.strength
        bonuses[BonusSlot.RANGED_STRENGTH_BONUS.id] = weapon.ranged + (ammo?.second?.takeUnless { ownAmmo } ?: 0)
        every { player.equipmentBonuses } returns bonuses
        val attr = AttributeMap()
        attr[LAST_KNOWN_WEAPON_TYPE] = weapon.type
        every { player.attr } returns attr
        val varps = VarpSet((0..4000).toSet())
        varps.setState(Varps.ATTACK_STYLE, style)
        every { player.varps } returns varps
        return player
    }

    companion object {
        /** Bows that shoot without arrows but are not the usable version (inactive Bow of Faerdhinen, starter bow, Deadman dark bow in the calculator, Deadman Bow of Faerdhinen whose base is only known at runtime). */
        private val OWN_AMMO = setOf(22734, 24955, 24983, 25001)

        /** Dark bows and the Tonalztics of Ralos hit twice. */
        private val TWO_HITS = setOf(11235, 23801, 23802, 23803, 23804, 23032)
        private val FANG = setOf(22670, 24661)

        /**
         * Deliberately not compared: Soulreaper axe (the calculator counts five soul stacks), broken Barrows weapons, broken ancient
         * sceptres and empty blowpipes (cannot be used here), Twisted bow (the goblin's magic level rounds one hitpoint apart), and weapons
         * whose 667 style set has no OSRS equivalent (butterfly net, salamander Scorch label, Amy's saw, banners, 3rd age longsword,
         * tecpatl, monkey talisman).
         */
        private val NOT_COMPARABLE =
            setOf(26070, 4866, 4890, 4914, 4938, 4962, 4986, 22986, 22987, 22988, 22989, 22624, 23036, 23040, 23043, 23046, 22326,
                10010, 10146, 10147, 10148, 10149, 25702, 25755, 25756, 23614, 26075, 4023)

        private val STANCES =
            mapOf(
                "Accurate" to WeaponStyle.ACCURATE, "Aggressive" to WeaponStyle.AGGRESSIVE, "Defensive" to WeaponStyle.DEFENSIVE,
                "Controlled" to WeaponStyle.CONTROLLED, "Rapid" to WeaponStyle.RAPID, "Longrange" to WeaponStyle.LONG_RANGE,
            )

        private val DEFINITIONS =
            DefinitionSet().apply {
                CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toFile().toString()).let { load(it, ItemDef::class.java); load(it, VarbitDef::class.java); it.close() }
            }
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns DEFINITIONS }
        private val target =
            mockk<Npc>(relaxed = true).also {
                every { it.prayerIcon } returns PrayerIcon.NONE.id
                every { it.species } returns emptySet()
                every { it.combatDef } returns NpcCombatDef.DEFAULT.copy(species = emptySet(), slayerAssignment = null)
                every { it.attr } returns AttributeMap()
                every { it.stats } returns Npc.Stats(5)
                every { it.equipmentBonuses } returns IntArray(18)
                every { it.world } returns world
                every { it.entityType } returns EntityType.NPC
                every { it.getSize() } returns 1
            }
    }
}
