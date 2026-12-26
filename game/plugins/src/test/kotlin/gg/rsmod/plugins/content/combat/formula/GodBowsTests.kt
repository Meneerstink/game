package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.items.osrs.CrystalEquipment
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** GODBOWS-LATER (owner 26-12): as strong as the Bow of Faerdhinen with the full crystal set, max hit one lower, 80 Ranged. */
class GodBowsTests {
    private val godBows = listOf(Items.SARADOMIN_BOW, Items.GUTHIX_BOW, Items.ZAMORAK_BOW)
    private val crystal = listOf(EquipmentType.HEAD to Items.CRYSTAL_HELM, EquipmentType.CHEST to Items.CRYSTAL_BODY, EquipmentType.LEGS to Items.CRYSTAL_LEGS)

    @BeforeTest
    fun setUp() {
        mockkObject(CombatConfigs, Prayers)
        every { CombatConfigs.getAttackStyle(any()) } returns WeaponStyle.RAPID
        every { Prayers.isActive(any(), any()) } returns false
    }

    @AfterTest
    fun tearDown() = unmockkObject(CombatConfigs, Prayers)

    @Test
    fun `max hit is the Bow of Faerdhinen with the full set minus one, with and without crystal armour`() {
        val target = player(null, emptyList())
        listOf(80, 99, 112).forEach { level ->
            val bowfa = RangedCombatFormula.getMaxHit(player(Items.BOW_OF_FAERDHINEN, crystal, level), target, 1.0, 1.0)
            assertTrue(bowfa > 10)
            godBows.forEach { bow ->
                assertEquals(bowfa - 1, RangedCombatFormula.getMaxHit(player(bow, emptyList(), level), target, 1.0, 1.0), "$bow at $level, no armour")
                assertEquals(bowfa - 1, RangedCombatFormula.getMaxHit(player(bow, crystal, level), target, 1.0, 1.0), "$bow at $level, crystal armour adds nothing")
            }
        }
    }

    @Test
    fun `accuracy counts the full set once`() {
        val full = CrystalEquipment.applyAccuracy(player(Items.BOW_OF_FAERDHINEN, crystal), 10_000.0)
        assertEquals(13_000.0, full)
        godBows.forEach {
            assertEquals(full, CrystalEquipment.applyAccuracy(player(it, emptyList()), 10_000.0))
            assertEquals(full, CrystalEquipment.applyAccuracy(player(it, crystal), 10_000.0))
        }
    }

    @Test
    fun `the item stats are the Bow of Faerdhinen's, the level is 80 Ranged here and in the skill guide`() {
        val yml = File("../../data/cfg/items.yml").readText().replace("\r\n", "\n")
        fun field(id: Int, name: String) = Regex("$name: (.*)").find(yml.substringAfter("\n- id: $id\n").substringBefore("\n- id: "))!!.groupValues[1].trim()
        godBows.forEach { bow ->
            listOf("attack_ranged", "ranged_strength", "attack_speed", "equip_type", "weapon_type").forEach {
                assertEquals(field(Items.BOW_OF_FAERDHINEN, it), field(bow, it), "$bow $it")
            }
            assertEquals("[{'skill': 4, 'level': 80}]", field(bow, "skill_reqs"))
        }
        val guide = File("../src/main/resources/skillguide/osrs_exact.tsv").readLines().map { it.split('\t') }
        godBows.forEach { bow -> assertEquals(listOf("80"), guide.filter { it.getOrNull(4) == "$bow" }.map { it[3] }) }
    }

    private fun player(
        weapon: Int?,
        armour: List<Pair<EquipmentType, Int>>,
        level: Int = 99,
    ): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.prayerIcon } returns PrayerIcon.NONE.id
        val skills = SkillSet(maxSkills = 7)
        skills.setBaseLevel(Skills.RANGED, 99)
        skills.setCurrentLevel(Skills.RANGED, level)
        every { player.skills } returns skills
        val bonuses = IntArray(18)
        bonuses[BonusSlot.RANGED_STRENGTH_BONUS.id] = 106
        bonuses[BonusSlot.ATTACK_RANGED.id] = 128
        every { player.equipmentBonuses } returns bonuses
        val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        weapon?.let { equipment[EquipmentType.WEAPON.id] = Item(it) }
        armour.forEach { (slot, id) -> equipment[slot.id] = Item(id) }
        every { player.equipment } returns equipment
        every { player.attr } returns AttributeMap()
        return player
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()
    }
}
