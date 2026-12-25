package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.areas.digsite.Panning
import gg.rsmod.plugins.content.quests.foundation.bracket.DigSiteTalk
import gg.rsmod.plugins.content.quests.foundation.bracket.TheDigSite
import gg.rsmod.plugins.content.quests.foundation.bracket.TheDigSite.Dig
import gg.rsmod.plugins.content.quests.foundation.bracket.TheDigSite.Student
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** QUESTS-VOLLEDIG/11: The Dig Site on the real map and with the real things (donors Darkan and 2009scape, OSRS Quest Helper). */
class DigSiteTests {
    private val quest = TheDigSite

    private class Account(step: Int, at: Tile = Tile(3364, 3342, 0)) {
        private val definitions = mockk<DefinitionSet>(relaxed = true).also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()).also { def -> def.varp = 3000 + def.id % 500; def.startBit = 0; def.endBit = 7 } }
        }
        val bag = ItemContainer(definitions, INVENTORY_KEY)
        private val bank = ItemContainer(definitions, BANK_KEY)
        val worn = ItemContainer(definitions, EQUIPMENT_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            // A new account: an old one has every quest completed.
            set(NEW_ACCOUNT_ATTR, true)
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            if (step > 0) set(TheDigSite.stepKey, step)
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.tile } returns at
            every { it.inventory } returns bag
            every { it.bank } returns bank
            every { it.equipment } returns worn
            every { it.containers } returns linkedMapOf(INVENTORY_KEY to bag, BANK_KEY to bank, EQUIPMENT_KEY to worn)
            every { it.varps } returns varps
            every { it.attr } returns attributes
            every { it.skills } returns SkillSet(25)
        }

        fun has(vararg items: Int) = apply { items.forEach { bag.add(it) } }
    }

    // ------------------------------------------------------------------------------------------------ the real map

    private val collision get() = RealMapWorld.world.collision

    @Test
    fun `both shafts can be walked from the rope to what the player needs there`() {
        val altar = Landing.pocket(collision, quest.ALTAR_CAVE, limit = 5_000)
        assertTrue(quest.BRICKS in altar, "the bricks")
        assertTrue(quest.RUN_TO in altar, "the place to run to")
        assertTrue(Tile(3366, 9831, 0) in altar && Tile(3370, 9828, 0) in altar, "the arcenia roots")
        val doug = Landing.pocket(collision, quest.DOUGS_CAVE, limit = 5_000)
        assertTrue(doug.any { it.isWithinRadius(Tile(3351, 9820, 0), 1) }, "Doug")
    }

    @Test
    fun `after the explosion the altar can be reached and the rope leads back up`() {
        val cave = Landing.pocket(collision, quest.AFTER_EXPLOSION, limit = 5_000)
        assertTrue(cave.any { it.isWithinRadius(Tile(3373, 9746, 0), 1) }, "the stone tablet")
        assertTrue(cave.any { it.isWithinRadius(Tile(3369, 9762, 0), 1) }, "the rope")
        assertFalse(cave.any { it.z > 9792 })
        for (top in listOf(quest.WEST_WINCH, quest.NORTH_EAST_WINCH, quest.CHEST, quest.BARREL)) assertTrue(Landing.pocket(collision, top, limit = 200).size > 100, "$top")
    }

    @Test
    fun `the quest's objects stand where the helper sends the player`() {
        val world = RealMapWorld.world
        val expected =
            mapOf(
                Tile(3357, 3372, 0) to Objs.BUSH_2358, Tile(3354, 3332, 0) to Objs.CUPBOARD_17302, Tile(3355, 3337, 0) to Objs.CUPBOARD_35222, Tile(3366, 3334, 0) to Objs.BOOKCASE_35224,
                Tile(3352, 3417, 0) to Objs.WINCH_2350, Tile(3370, 3428, 0) to Objs.WINCH_2351, Tile(3374, 3378, 0) to Objs.CHEST_2361, Tile(3364, 3378, 0) to 2359,
                Tile(3378, 9824, 0) to Objs.BRICK_2362, Tile(3369, 9826, 0) to Objs.ROPE_2353, Tile(3352, 9816, 0) to Objs.ROPE_2352, Tile(3373, 9746, 0) to 17369,
            )
        val wrong = expected.filter { (tile, id) -> world.collision.isClipped(tile); world.getObject(tile, ObjectType.INTERACTABLE)?.id != id }
        assertTrue(wrong.isEmpty(), "$wrong")
        val barrel = world.definitions.get(ObjectDef::class.java, 2359)
        assertEquals(listOf(quest.BARREL_VARBIT, Objs.BARREL_17296, Objs.BARREL_17297), listOf(barrel.varbit, barrel.transforms!![0], barrel.transforms!![1]))
        val tablet = world.definitions.get(ObjectDef::class.java, 17369)
        assertEquals(listOf(quest.TABLET_VARBIT, Objs.STONE_TABLET_17367), listOf(tablet.varbit, tablet.transforms!![0]))
        // The two varbits are not in the varp the quest list colours by.
        for (varbit in listOf(quest.BARREL_VARBIT, quest.TABLET_VARBIT)) assertNotEquals(Varps.THE_DIG_SITE_PROGRESS, world.definitions.get(VarbitDef::class.java, varbit).varp)
    }

    @Test
    fun `every patch of soil on the map belongs to a dig and the talisman dig to level 3`() {
        val world = RealMapWorld.world
        val count = HashMap<Dig, Int>()
        world.collision.isClipped(Tile(3370, 3400, 0))
        for (x in 3340..3385) for (z in 3392..3445) {
            val soil = world.getObject(Tile(x, z, 0), ObjectType.FLOOR_DECORATION) ?: continue
            if (soil.id in Objs.SOIL..Objs.SOIL_2378) count.merge(quest.digAt(soil.tile), 1, Int::plus)
        }
        assertTrue(Dig.values().all { (count[it] ?: 0) > 10 }, "$count")
        assertEquals(Dig.LEVEL_3, quest.digAt(Tile(3374, 3438, 0)))
        assertEquals(Dig.PRIVATE, quest.digAt(Tile(3369, 3427, 0)))
    }

    // ------------------------------------------------------------------------------------------------ digging

    @Test
    fun `each dig asks for its exam and its tools`() {
        assertNotNull(quest.digRefusal(Account(quest.RETURN).player, Dig.TRAINING, Items.TROWEL))
        assertNull(quest.digRefusal(Account(quest.EXAM_1).player, Dig.TRAINING, Items.TROWEL))
        assertNotNull(quest.digRefusal(Account(quest.EXAM_1).player, Dig.LEVEL_1, Items.TROWEL))
        val a = Account(quest.EXAM_2)
        assertNotNull(quest.digRefusal(a.player, Dig.LEVEL_1, Items.TROWEL), "no gloves and boots")
        a.worn[EquipmentType.GLOVES.id] = Item(Items.LEATHER_GLOVES)
        a.worn[EquipmentType.BOOTS.id] = Item(Items.LEATHER_BOOTS)
        assertNull(quest.digRefusal(a.player, Dig.LEVEL_1, Items.TROWEL))
        assertNotNull(quest.digRefusal(Account(quest.EXAM_3).player, Dig.LEVEL_2, Items.TROWEL))
        assertNull(quest.digRefusal(Account(quest.EXAM_3).player, Dig.LEVEL_2, Items.ROCK_PICK))
        assertNotNull(quest.digRefusal(Account(quest.TALISMAN).player, Dig.LEVEL_3, Items.TROWEL))
        assertNull(quest.digRefusal(Account(quest.TALISMAN).has(Items.SPECIMEN_JAR, Items.SPECIMEN_BRUSH).player, Dig.LEVEL_3, Items.TROWEL))
        assertNotNull(quest.digRefusal(Account(quest.TABLET).player, Dig.PRIVATE, Items.TROWEL))
    }

    @Test
    fun `every roll gives one find and the talisman lies in level 3 only`() {
        for (finds in Dig.values().map { it.finds }.filter { it.isNotEmpty() } + listOf(quest.SPECIMEN_TRAY)) {
            val total = finds.sumOf { it.weight }
            val counted = (0 until total).groupingBy { quest.find(finds, it) }.eachCount()
            assertEquals(finds.associateWith { it.weight }, counted)
        }
        assertEquals(listOf(Dig.LEVEL_3), Dig.values().filter { dig -> dig.finds.any { it.item == Items.ANCIENT_TALISMAN } })
    }

    // ------------------------------------------------------------------------------------------------ the exams

    @Test
    fun `the right answer is on the screen only after its student told it`() {
        for ((exam, questions) in DigSiteTalk.EXAMS) {
            assertEquals(Student.values().toSet(), questions.map { it.student }.toSet(), "exam $exam")
            for (question in questions) {
                assertTrue(question.options[question.right] in DigSiteTalk.answers(question, known = true))
                val guess = DigSiteTalk.answers(question, known = false)
                assertFalse(question.options[question.right] in guess)
                assertEquals(question.options.size, guess.toSet().size)
            }
        }
    }

    @Test
    fun `answers are remembered for each student and each exam`() {
        val a = Account(quest.EXAM_1)
        quest.ask(a.player, Student.ORANGE)
        quest.learn(a.player, Student.PURPLE, 2)
        assertEquals(listOf(Student.ORANGE), Student.values().filter { quest.asked(a.player, it) })
        val known = (1..3).flatMap { exam -> Student.values().filter { quest.learned(a.player, it, exam) }.map { it to exam } }
        assertEquals(listOf(Student.PURPLE to 2), known)
        assertFalse(quest.hasRope(a.player, west = true) || quest.opalAsked(a.player))
    }

    @Test
    fun `the lost things turn up only for the student who still waits`() {
        assertFalse(quest.searchBush(Account(quest.RETURN).player))
        val a = Account(quest.EXAM_1)
        assertTrue(quest.searchBush(a.player))
        assertFalse(quest.searchBush(a.player), "one teddy")
        a.bag.remove(Items.TEDDY)
        quest.learn(a.player, Student.PURPLE, 1)
        assertFalse(quest.searchBush(a.player))
        assertTrue(quest.wantsLost(a.player, Student.ORANGE))
        assertEquals(Items.SPECIAL_CUP, Panning.reward(17, cupAllowed = true))
        assertNull(Panning.reward(17, cupAllowed = false))
        assertTrue(Items.CUP_OF_TEA in Panning.TEA, "the tea of the Varrock stall")
    }

    // ------------------------------------------------------------------------------------------------ the shafts and the explosive

    @Test
    fun `the winches need the permission, then a rope, and lead to the cave of the moment`() {
        val early = Account(quest.INVITATION).has(Items.ROPE)
        assertFalse(quest.tieRope(early.player, west = true))
        assertNull(quest.shaft(early.player, west = true))
        val a = Account(quest.SHAFT).has(Items.ROPE)
        assertNull(quest.shaft(a.player, west = true))
        assertTrue(quest.tieRope(a.player, west = true))
        assertEquals(0, a.bag.getItemCount(Items.ROPE))
        assertFalse(quest.tieRope(a.has(Items.ROPE).player, west = true), "one rope a winch")
        assertEquals(quest.ALTAR_CAVE, quest.shaft(a.player, west = true))
        assertNull(quest.shaft(a.player, west = false))
        val later = Account(quest.TABLET).player
        assertEquals(Tile(3369, 9763, 0), quest.shaft(later, west = true))
        assertEquals(Tile(3352, 9754, 0), quest.shaft(later, west = false))
    }

    @Test
    fun `the explosive from the chest to the bricks`() {
        val a = Account(quest.EXPLOSIVE)
        assertFalse(quest.openChest(a.player), "locked")
        a.has(Items.CHEST_KEY_709)
        assertTrue(quest.openChest(a.player))
        assertEquals(0, a.bag.getItemCount(Items.CHEST_KEY_709))
        assertTrue(quest.openChest(a.player), "stays unlocked")
        assertTrue(quest.searchChest(a.player))
        assertFalse(quest.searchChest(a.player), "one powder")
        a.has(Items.VIAL)
        assertFalse(quest.fillVial(a.player), "the lid is on")
        assertTrue(quest.openBarrel(a.player))
        assertTrue(quest.fillVial(a.player))
        assertEquals(1, a.bag.getItemCount(Items.UNIDENTIFIED_LIQUID))

        val b = Account(quest.EXPLOSIVE).has(Items.AMMONIUM_NITRATE, Items.NITROGLYCERIN, Items.GROUND_CHARCOAL, Items.ARCENIA_ROOT)
        assertFalse(quest.mix(b.player, quest.MIXES[0]), "10 Herblore")
        b.player.skills.setBaseLevel(Skills.HERBLORE, 10)
        quest.MIXES.forEach { assertTrue(quest.mix(b.player, it)) }
        assertEquals(1, b.bag.getItemCount(Items.CHEMICAL_COMPOUND))
        assertEquals(27, b.bag.freeSlotCount)
        assertFalse(quest.pourCompound(Account(quest.IGNITE).has(Items.CHEMICAL_COMPOUND).player))
    }

    @Test
    fun `the tablet can be taken once, and again when lost`() {
        quest.takeTablet(Account(quest.IGNITE).also { assertEquals(0, it.bag.getItemCount(Items.STONE_TABLET)) }.player)
        val a = Account(quest.TABLET)
        quest.takeTablet(a.player)
        quest.takeTablet(a.player)
        assertEquals(1, a.bag.getItemCount(Items.STONE_TABLET))
        a.bag.remove(Items.STONE_TABLET)
        quest.takeTablet(a.player)
        assertEquals(1, a.bag.getItemCount(Items.STONE_TABLET))
    }

    // ------------------------------------------------------------------------------------------------ the Quest Helper

    @Test
    fun `the helper has an answer on every step and never a dead end`() {
        for (stage in 1..quest.steps.size) {
            for (at in listOf(Tile(3364, 3342, 0), quest.ALTAR_CAVE, quest.DOUGS_CAVE)) {
                val step = assertNotNull(quest.helperStep(Account(stage, at).player, stage), "stage $stage")
                assertNotNull(step.location, "stage $stage at $at")
            }
        }
    }

    @Test
    fun `the helper follows the first exam`() {
        val a = Account(quest.EXAM_1)
        assertEquals(-1, quest.helperStep(a.player, quest.EXAM_1)!!.npc, "the bush")
        assertTrue(quest.searchBush(a.player))
        assertEquals(Npcs.STUDENT_617, quest.helperStep(a.player, quest.EXAM_1)!!.npc)
        Student.values().forEach { quest.learn(a.player, it, 1) }
        assertEquals(Npcs.EXAMINER, quest.helperStep(a.player, quest.EXAM_1)!!.npc)
    }

    @Test
    fun `every examiner and every workman counts`() {
        for (examiner in quest.EXAMINERS) assertTrue(quest.matchesNpc(quest.startNpc, examiner))
        for (workman in quest.WORKMEN) assertTrue(quest.matchesNpc(quest.steps[quest.INVITATION - 1].npc, workman))
        assertFalse(quest.matchesNpc(Npcs.EXAMINER, Npcs.DIGSITE_WORKMAN))
        assertNull(quest.extraDialogue(Account(quest.EXAM_1).player, quest.EXAM_1, Npcs.EXAMINER_4566))
        assertNotNull(quest.extraDialogue(Account(quest.EXAM_1).player, quest.EXAM_1, Npcs.STUDENT))
    }
}
