package gg.rsmod.plugins.content.activity.chompy

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.quests.foundation.QuestChoices
import gg.rsmod.plugins.content.quests.foundation.bracket.BracketQuests
import gg.rsmod.plugins.content.quests.foundation.extra.BigChompyBirdHunting
import gg.rsmod.plugins.content.quests.foundation.extra.BigChompyBirdHunting.Sale
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** DIARIES-OSRS 29-32: chompy bird hunting and Big Chompy Bird Hunting, on the real cache definitions and containers. */
class ChompyHuntingTests {
    private class Account(stage: Int = BigChompyBirdHunting.completedValue) {
        val world = mockk<World>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        val task = mockk<QueueTask>(relaxed = true)
        val inventory = ItemContainer(DEFINITIONS, INVENTORY_KEY)
        val skills = SkillSet(25)

        init {
            val attributes = AttributeMap()
            attributes[QuestChoices.COHORT] = QuestChoices.ARMAGEDDON
            val varps = VarpSet((0..8000).toSet())
            val bank = ItemContainer(DEFINITIONS, BANK_KEY)
            val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
            every { world.definitions } returns DEFINITIONS
            every { world.random(any<IntRange>()) } answers { firstArg<IntRange>().first }
            every { player.world } returns world
            every { player.attr } returns attributes
            every { player.varps } returns varps
            every { player.skills } returns skills
            every { player.addXp(any(), any(), any(), any()) } answers {
                skills.setBaseXp(firstArg<Int>(), skills.getCurrentXp(firstArg<Int>()) + secondArg<Double>())
            }
            every { player.inventory } returns inventory
            every { player.bank } returns bank
            every { player.equipment } returns equipment
            every { player.tile } returns BigChompyBirdHunting.CLEARING
            every { task.ctx } returns player
            BracketQuests.setTestOpen(player, BigChompyBirdHunting.slot, true)
            BigChompyBirdHunting.setStage(player, stage)
        }

        fun count(item: Int) = inventory.getItemCount(item)
        fun give(vararg items: Pair<Int, Int>) = items.forEach { (id, n) -> assertTrue(inventory.add(id, n).hasSucceeded(), "$id") }
        fun xp(skill: Int) = skills.getCurrentXp(skill)
    }

    @Test fun `everything the hunt clicks on exists in the cache with that option`() {
        fun npc(id: Int, option: String) = assertTrue(DEFINITIONS.get(NpcDef::class.java, id).options.any { it.equals(option, true) }, "$id $option")
        npc(Npcs.RANTZ, "Talk-to"); npc(Npcs.FYCIE, "Talk"); npc(Npcs.BUGS, "Talk")
        npc(ChompyHunting.BIRD, "Attack"); npc(ChompyHunting.CORPSE, "Pluck")
        fun obj(id: Int, option: String) = assertTrue(DEFINITIONS.get(ObjectDef::class.java, id).options.any { it.equals(option, true) }, "$id $option")
        obj(Objs.LOCKED_OGRE_CHEST, "Unlock"); obj(Objs.UNLOCKED_OGRE_CHEST, "Search"); obj(Objs.CAVE_ENTRANCE_3379, "Enter")
        val toad = DEFINITIONS.get(ItemDef::class.java, Items.BLOATED_TOAD)
        listOf("release", "release all").forEach { o -> assertTrue(toad.inventoryMenu.any { it.equals(o, true) }, o) }
        ChompyHunting.HATS.forEach { assertEquals("Chompy bird hat", DEFINITIONS.get(ItemDef::class.java, it.item).name) }
    }

    @Test fun `the clearing is part of the ogre areas and home is not`() {
        assertTrue(ChompyHunting.inOgreArea(BigChompyBirdHunting.CLEARING))
        assertTrue(BigChompyBirdHunting.inClearing(BigChompyBirdHunting.CLEARING))
        assertFalse(BigChompyBirdHunting.inClearing(BigChompyBirdHunting.POST))
        assertFalse(ChompyHunting.inOgreArea(Tile(3094, 3493, 0)))
        assertFalse(ChompyHunting.inOgreArea(Tile(2636, 2966, 1)))
    }

    @Test fun `bellows are filled to three loads and a full one is left alone`() = runBlocking {
        val a = Account()
        a.give(Items.OGRE_BELLOWS to 1, Items.OGRE_BELLOWS_1 to 1, Items.OGRE_BELLOWS_3 to 1)
        ChompyHunting.fillBellows(a.task)
        assertEquals(3, a.count(Items.OGRE_BELLOWS_3))
        assertEquals(0, a.count(Items.OGRE_BELLOWS) + a.count(Items.OGRE_BELLOWS_1))
    }

    @Test fun `one load makes one toad, three toads at most`() = runBlocking {
        val a = Account()
        val toad = mockk<Npc>(relaxed = true)
        every { toad.attr } answers { AttributeMap() }
        a.give(Items.OGRE_BELLOWS_3 to 1)
        ChompyHunting.inflate(a.task, toad, Items.OGRE_BELLOWS_3)
        assertEquals(1, a.count(Items.OGRE_BELLOWS_2))
        ChompyHunting.inflate(a.task, toad, Items.OGRE_BELLOWS_2)
        ChompyHunting.inflate(a.task, toad, Items.OGRE_BELLOWS_1)
        assertEquals(1, a.count(Items.OGRE_BELLOWS))
        assertEquals(3, a.count(Items.BLOATED_TOAD))
        a.inventory[0] = Item(Items.OGRE_BELLOWS_3)
        ChompyHunting.inflate(a.task, toad, Items.OGRE_BELLOWS_3)
        assertEquals(3, a.count(Items.BLOATED_TOAD))
        assertEquals(1, a.count(Items.OGRE_BELLOWS_3))
    }

    @Test fun `the same toad cannot be blown up twice`() = runBlocking {
        val a = Account()
        val attributes = AttributeMap()
        val toad = mockk<Npc>(relaxed = true)
        every { toad.attr } returns attributes
        a.give(Items.OGRE_BELLOWS_3 to 1)
        ChompyHunting.inflate(a.task, toad, Items.OGRE_BELLOWS_3)
        ChompyHunting.inflate(a.task, toad, Items.OGRE_BELLOWS_2)
        assertEquals(1, a.count(Items.BLOATED_TOAD))
        assertEquals(1, a.count(Items.OGRE_BELLOWS_2))
    }

    @Test fun `bait is refused outside the ogre areas, before the quest asks for it and away from Rantz's clearing`() {
        fun refused(a: Account) {
            a.give(Items.BLOATED_TOAD to 1)
            assertFalse(ChompyHunting.place(a.player))
            assertEquals(1, a.count(Items.BLOATED_TOAD))
        }
        refused(Account().also { every { it.player.tile } returns Tile(3094, 3493, 0) })
        refused(Account(stage = BigChompyBirdHunting.FATSY_TOAD))
        refused(Account(stage = BigChompyBirdHunting.PLACE_TOAD).also { every { it.player.tile } returns Tile(2600, 2965, 0) })
    }

    @Test fun `only the owner of the toad with an ogre bow may shoot the bird`() {
        val a = Account()
        val other = Account()
        val attributes = AttributeMap()
        val bird = mockk<Npc>(relaxed = true)
        every { bird.id } returns ChompyHunting.BIRD
        every { bird.attr } returns attributes
        ChompyHunting.own(bird, a.player)
        assertNotNull(ChompyHunting.refusal(other.player, bird))
        assertNotNull(ChompyHunting.refusal(a.player, bird))
        a.player.equipment[EquipmentType.WEAPON.id] = Item(Items.OGRE_BOW)
        assertNull(ChompyHunting.refusal(a.player, bird))
        assertFalse(ChompyHunting.mayAttack(bird, bird), "a familiar does not shoot it either")
    }

    @Test fun `two birds by the claimed diary tier (OSRS Wiki Western Provinces Diary)`() {
        assertEquals(listOf(0.0, 0.25, 0.5, 0.5, 1.0), (0..4).map(ChompyHunting::pairChance))
    }

    @Test fun `the chick is only rolled with the elite diary claimed`() {
        val a = Account()
        Diaries.setClaimed(a.player, Diaries.Diary.WESTERN, 3)
        ChompyHunting.rollPet(a.player)
        verify(exactly = 0) { a.world.random(ChompyHunting.PET_RATE - 1) }
        Diaries.setClaimed(a.player, Diaries.Diary.WESTERN, 4)
        every { a.world.random(ChompyHunting.PET_RATE - 1) } returns 1
        ChompyHunting.rollPet(a.player)
        verify(exactly = 1) { a.world.random(ChompyHunting.PET_RATE - 1) }
    }

    @Test fun `hats follow the kills, one of each until it is lost, and feed the diary`() {
        val a = Account()
        assertTrue(ChompyHunting.claimable(a.player).isEmpty())
        repeat(125) { ChompyHunting.countKill(a.player) }
        assertEquals("Marksman", ChompyHunting.rank(125)?.title)
        val hats = ChompyHunting.claimable(a.player)
        assertEquals(ChompyHunting.HATS.take(6), hats)
        assertTrue(ChompyHunting.claim(a.player, hats.last()))
        assertFalse(ChompyHunting.claim(a.player, hats.last()), "he already has it")
        assertTrue(Diaries.isDone(a.player, "WES_EA6"))
        assertTrue(Diaries.isDone(a.player, "WES_ME8"))
        assertFalse(Diaries.isDone(a.player, "WES_HA9"))
        a.inventory.removeAll()
        assertTrue(ChompyHunting.claim(a.player, hats.last()), "a lost hat comes back")
        assertFalse(ChompyHunting.claim(a.player, ChompyHunting.HATS.last()))
    }

    @Test fun `a full pack takes no hat`() {
        val a = Account()
        a.player.attr[ChompyHunting.KILLS] = 30
        a.give(Items.BRONZE_SWORD to 28)
        assertFalse(ChompyHunting.claim(a.player, ChompyHunting.HATS.first()))
        assertFalse(Diaries.isDone(a.player, "WES_EA6"))
    }

    @Test fun `a dead bird is plucked once, by its killer`() = runBlocking {
        val a = Account()
        var spawned = true
        val attributes = AttributeMap()
        val corpse = mockk<Npc>(relaxed = true)
        every { corpse.attr } returns attributes
        every { corpse.isSpawned() } answers { spawned }
        every { corpse.tile } returns BigChompyBirdHunting.CLEARING
        every { a.world.remove(corpse) } answers { spawned = false }
        ChompyHunting.pluck(a.task, corpse)
        assertEquals(0.0, a.xp(Skills.HUNTER))
        assertTrue(spawned, "not his bird")
    }

    @Test fun `wolf bones become tips and arrows go six at a time with their experience`() = runBlocking {
        val a = Account(stage = BigChompyBirdHunting.ARROWS)
        every { a.world.random(2..6) } returns 4
        a.give(Items.CHISEL to 1, Items.WOLF_BONES to 2, Items.FLIGHTED_OGRE_ARROW to 20)
        ChompyHunting.carveTips(a.task, 5)
        assertEquals(8, a.count(Items.WOLFBONE_ARROWTIPS))
        assertEquals(0, a.count(Items.WOLF_BONES))
        assertEquals(20.0, a.xp(Skills.CRAFTING))
        ChompyHunting.makeArrows(a.task, 1)
        assertEquals(6, a.count(Items.OGRE_ARROW))
        ChompyHunting.makeArrows(a.task, 10)
        assertEquals(8, a.count(Items.OGRE_ARROW))
        assertEquals(12, a.count(Items.FLIGHTED_OGRE_ARROW))
        assertEquals(28.0, a.xp(Skills.FLETCHING))
    }

    @Test fun `arrows need the quest and level 5`() {
        val a = Account(stage = 0)
        assertNotNull(ChompyHunting.fletchRefusal(a.player))
        BigChompyBirdHunting.setStage(a.player, BigChompyBirdHunting.ARROWS)
        assertNotNull(ChompyHunting.fletchRefusal(a.player))
        a.skills.setBaseLevel(Skills.FLETCHING, 5)
        assertNull(ChompyHunting.fletchRefusal(a.player))
    }

    @Test fun `Bugs and Fycie sell once, only for the coins and with room for it`() {
        val a = Account(stage = BigChompyBirdHunting.ARROWS)
        val tools = listOf(Item(Items.CHISEL), Item(Items.KNIFE))
        a.give(Items.COINS_995 to 9)
        assertEquals(Sale.NO_COINS, BigChompyBirdHunting.buy(a.player, 10, tools, 1))
        a.give(Items.COINS_995 to 21, Items.BRONZE_SWORD to 26)
        assertEquals(Sale.NO_SPACE, BigChompyBirdHunting.buy(a.player, 10, tools, 1))
        assertEquals(30, a.count(Items.COINS_995))
        a.inventory.remove(Items.BRONZE_SWORD, 26)
        assertEquals(Sale.DONE, BigChompyBirdHunting.buy(a.player, 10, tools, 1))
        assertEquals(listOf(20, 1, 1), listOf(Items.COINS_995, Items.CHISEL, Items.KNIFE).map(a::count))
        assertFalse(BigChompyBirdHunting.buy(a.player, 10, tools, 1) == Sale.DONE)
        assertEquals(20, a.count(Items.COINS_995))
    }

    @Test fun `the meal needs the raw chompy and all three ingredients`() = runBlocking {
        val a = Account(stage = BigChompyBirdHunting.COOK)
        val foods = BigChompyBirdHunting.foods(a.player)
        a.give(Items.RAW_CHOMPY to 1, foods[0] to 1, foods[1] to 1)
        BigChompyBirdHunting.cook(a.task)
        assertEquals(1, a.count(Items.RAW_CHOMPY))
        assertEquals(0, a.count(Items.SEASONED_CHOMPY))
        a.give(foods[2] to 1)
        BigChompyBirdHunting.cook(a.task)
        assertEquals(1, a.count(Items.SEASONED_CHOMPY))
        assertEquals(0, a.count(Items.RAW_CHOMPY) + foods.sumOf(a::count))
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass @JvmStatic fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toString()))
        }
    }
}
