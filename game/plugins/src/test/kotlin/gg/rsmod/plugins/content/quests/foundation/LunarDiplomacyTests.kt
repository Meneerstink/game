package gg.rsmod.plugins.content.quests.foundation

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.quests.foundation.bracket.LunarDream
import gg.rsmod.plugins.content.quests.foundation.bracket.LunarTalk
import gg.rsmod.plugins.content.quests.foundation.bracket.LunarWorld
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LunarDiplomacyTests {
    private class Account(stage: Int, tile: Tile = Tile(2620, 3687, 0)) {
        // Every varbit gets a varp of its own: only the values matter here.
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(NpcDef::class.java, any()) } answers { NpcDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()).apply { varp = secondArg(); startBit = 0; endBit = 15 } }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
        private val bank = ItemContainer(definitions, BANK_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        private val varps = VarpSet((0..20_000).toSet())
        private val attributes = AttributeMap()
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.equipment } returns equipment
            every { it.bank } returns bank
            every { it.containers } returns hashMapOf(INVENTORY_KEY to inventory, EQUIPMENT_KEY to equipment, BANK_KEY to bank)
            every { it.tile } returns tile
            every { it.world } returns world
        }

        init {
            player.setVarbit(LunarDiplomacy.questId, stage)
        }

        val stage get() = player.getVarbit(LunarDiplomacy.questId)
    }

    private val json by lazy { JsonParser().parse(File("../../data/cfg/quests/transcripts/lunar_diplomacy.json").readText()).asJsonObject }
    private val variants by lazy { json.getAsJsonObject("variants") }

    private val stages = LunarDiplomacy.Part.values().map { it.from } + LunarTalk.COMPLETE

    private val speakers =
        LunarTalk.LOKARS + LunarTalk.BENTLEYS + LunarTalk.CREW_NAMES.keys +
            listOf(Npcs.BRUNDT_THE_CHIEFTAIN, Npcs.BIRDSEYE_JACK, Npcs.ONEIROMANCER, Npcs.BABA_YAGA, Npcs.PAULINE_POLARIS, Npcs.METEORA, Npcs.SELENE, Npcs.RIMAE_SIRSALIS)

    private val loads =
        listOf(
            emptyList(), listOf(Items.SEAL_OF_PASSAGE), listOf(Items.SEAL_OF_PASSAGE, Items.EMERALD_LENS), listOf(Items.EMERALD_LANTERN_9065),
            listOf(Items.EMPTY_VIAL), listOf(Items.WAKING_SLEEP_VIAL), listOf(Items.LUNAR_STAFF), listOf(Items.SUQAH_HIDE), listOf(Items.A_SPECIAL_TIARA),
            LunarTalk.PIECES.map { it.item }, listOf(Items.KINDLING), listOf(Items.SOAKED_KINDLING),
        )

    @Test
    fun `whoever is asked at whatever point says an existing transcript`() {
        val tiles = listOf(Tile(2620, 3687, 0), Tile(2222, 3796, 2), Tile(2130, 3899, 2), Tile(2151, 3868, 0))
        val wrong = mutableSetOf<String>()
        // One account per load and tile, put back to the stage each time: a mocked player per case is tens of thousands of mocks.
        for (load in loads) for (tile in tiles) {
            val account = Account(LunarTalk.STARTED, tile)
            load.forEach { account.inventory.add(it) }
            for (stage in stages) for (npc in speakers) {
                account.player.attr.clear()
                account.player.setVarbit(LunarDiplomacy.questId, stage)
                // Twice: a first talk sets its own flag and the second one picks another transcript.
                repeat(2) {
                    LunarTalk.variant(account.player, npc)?.let { if (!variants.has(it)) wrong += "stage $stage npc $npc: $it" }
                }
            }
        }
        assertEquals(emptySet(), wrong)
    }

    @Test
    fun `every branch a transcript calls exists`() {
        val branches = json.getAsJsonObject("branches")
        val missing = mutableSetOf<String>()
        fun walk(element: JsonElement) {
            when {
                element.isJsonArray -> element.asJsonArray.forEach(::walk)
                element.isJsonObject -> {
                    element.asJsonObject["branch"]?.takeIf { it.isJsonPrimitive }?.asString?.let { if (!branches.has(it)) missing += it }
                    element.asJsonObject.entrySet().forEach { walk(it.value) }
                }
            }
        }
        walk(json)
        assertEquals(emptySet(), missing)
    }

    @Test
    fun `transcripts named in the code exist`() {
        // Whole names only; names built from parts are covered by the test above and by the bot's route.
        val names =
            listOf(
                "pirates-cove-using-the-emerald-lantern-on-the-ship-s-scenery-if-the-scenery-has-a-symbol",
                "obtaining-the-lunar-clothing-digging-up-the-lunar-ring",
                "visiting-the-dream-world-using-soaked-kindling-on-the-brazier",
                "visiting-the-dream-world-trying-to-unequip-lunar-items-while-in-the-dream-world",
                "visiting-the-dream-world-using-the-correct-emote",
                "visiting-the-dream-world-using-the-wrong-emote",
                "visiting-the-dream-world-reading-my-life",
                LunarTalk.LOST_ITEMS,
            )
        assertEquals(emptyList(), names.filterNot(variants::has))
    }

    @Test
    fun `accounts from the short version continue at the matching point`() {
        val points = listOf(LunarTalk.STARTED, LunarTalk.STARTED, LunarTalk.SEAL, LunarTalk.LUNAR_ISLE, LunarTalk.TOWN, LunarTalk.TOWN, LunarTalk.DEFEATED)
        points.forEachIndexed { index, point ->
            val account = Account(index + 1)
            LunarDiplomacy.convertOldStage(account.player)
            assertEquals(point, account.stage)
        }
        for (stage in listOf(0) + stages) {
            val account = Account(stage)
            LunarDiplomacy.convertOldStage(account.player)
            assertEquals(stage, account.stage)
        }
    }

    @Test
    fun `the journal has a line for every point and its steps only go up`() {
        val steps = stages.map { LunarDiplomacy.stepNumber(it) }
        assertEquals(steps.sorted(), steps)
        assertEquals((1..LunarDiplomacy.steps.size + 1).toList(), steps.distinct())
        for (stage in stages.dropLast(1)) {
            assertNotNull(LunarDiplomacy.part(Account(stage).player))
            assertTrue(LunarDiplomacy.getObjective(Account(stage).player, stage).objectives.isNotEmpty())
        }
    }

    @Test
    fun `the quest never goes back`() {
        val account = Account(LunarTalk.TOWN)
        LunarDiplomacy.moveOn(account.player, LunarTalk.SEAL)
        assertEquals(LunarTalk.TOWN, account.stage)
        LunarDiplomacy.moveOn(account.player, LunarTalk.POTION_TASK)
        assertEquals(LunarTalk.POTION_TASK, account.stage)
    }

    @Test
    fun `the potion is made from either herb first`() {
        for (first in listOf(Items.CLEAN_GUAM, Items.CLEAN_MARRENTILL)) {
            val second = if (first == Items.CLEAN_GUAM) Items.CLEAN_MARRENTILL else Items.CLEAN_GUAM
            val account = Account(LunarTalk.VIAL_GIVEN)
            listOf(first, second, Items.VIAL_OF_WATER_9086, Items.GROUND_TOOTH).forEach { account.inventory.add(it) }
            LunarWorld.mix(account.player, first, Items.VIAL_OF_WATER_9086)
            LunarWorld.mix(account.player, second, if (first == Items.CLEAN_GUAM) Items.GUAM_VIAL else Items.MARR_VIAL)
            LunarWorld.addTooth(account.player)
            assertEquals(listOf(Items.WAKING_SLEEP_VIAL), account.inventory.rawItems.filterNotNull().map { it.id })
        }
    }

    @Test
    fun `the staff passes the four altars in order`() {
        val steps = LunarWorld.STAFF_STEPS
        assertEquals(listOf("Air", "Fire", "Water", "Earth"), steps.map { it.first })
        assertEquals(Items.DRAMEN_STAFF, steps.first().second)
        assertEquals(Items.LUNAR_STAFF, steps.last().third)
        steps.zipWithNext().forEach { (now, next) -> assertEquals(now.third, next.second) }
    }

    @Test
    fun `a suqah has the tiara only for who was asked for it and has none`() {
        val account = Account(LunarTalk.STAFF_GIVEN)
        assertFalse(LunarWorld.tiaraFalls(account.player))
        LunarTalk.flag(account.player, "meteora", true)
        assertTrue(LunarWorld.tiaraFalls(account.player))
        account.inventory.add(Items.A_SPECIAL_TIARA)
        assertFalse(LunarWorld.tiaraFalls(account.player))
        val later = Account(LunarTalk.KINDLING_GIVEN).also { LunarTalk.flag(it.player, "meteora", true) }
        assertFalse(LunarWorld.tiaraFalls(later.player))
    }

    /** In the cache the symbol varbits 2432-2435 are the bits of dice 2399 and 2400: five rubbed-out symbols read as 10 there. */
    @Test
    fun `the ship's symbols do not disturb the dice`() {
        val account = Account(LunarTalk.DREAM)
        listOf(2399 to 10, 2400 to 10, 2401 to 1, 2402 to 6, 2403 to 0, 2404 to 3).forEach { (die, value) -> account.player.setVarbit(die, value) }
        LunarDream.cleanDice(account.player)
        assertEquals(listOf(0, 0, 1, 0, 0, 0), (2399..2404).map { account.player.getVarbit(it) })
        for ((stage, kept) in listOf(LunarTalk.SYMBOLS_DONE to false, LunarTalk.DREAM to true, LunarTalk.FIGHT to true, LunarTalk.DEFEATED to false)) {
            account.player.setVarbit(LunarDiplomacy.questId, stage)
            LunarWorld.SYMBOLS.values.forEach { account.player.setVarbit(it.varbit, 1) }
            LunarWorld.sync(account.player)
            assertEquals(kept, LunarWorld.SYMBOLS.values.all { account.player.getVarbit(it.varbit) == 1 }, "stage $stage")
        }
    }

    @Test
    fun `the astral altar opens with the quest`() {
        assertFalse(LunarWorld.mayUseAltar(Account(LunarTalk.DEFEATED).player))
        assertTrue(LunarWorld.mayUseAltar(Account(LunarTalk.COMPLETE).player))
    }

    @Test
    fun `the clothes and the staff open the ceremony`() {
        val account = Account(LunarTalk.KINDLING_GIVEN)
        LunarTalk.PIECES.forEachIndexed { slot, piece -> account.equipment[slot] = gg.rsmod.game.model.item.Item(piece.item) }
        assertFalse(LunarTalk.wearsCeremonial(account.player))
        account.equipment[LunarTalk.PIECES.size] = gg.rsmod.game.model.item.Item(Items.LUNAR_STAFF)
        assertTrue(LunarTalk.wearsCeremonial(account.player))
        assertFalse(LunarDream.inDream(account.player))
    }
}
