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
import gg.rsmod.plugins.content.quests.foundation.bracket.ExilesTalk
import gg.rsmod.plugins.content.quests.foundation.bracket.ExilesWorld
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikExiles
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FremennikExilesTests {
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
            player.attr[FremennikExiles.stepKey] = stage
        }

        fun has(vararg items: Int) = items.forEach { inventory.add(it) }
    }

    private val json by lazy { JsonParser().parse(File("../../data/cfg/quests/transcripts/fremennik_exiles.json").readText()).asJsonObject }
    private val variants by lazy { json.getAsJsonObject("variants") }
    private val stages = FremennikExiles.Part.values().map { it.from } + listOf(ExilesTalk.BRIEFED, ExilesTalk.KEGS_REQUESTED, ExilesTalk.KEGS_DRUNK, ExilesTalk.DOOR_TOLD, ExilesTalk.PRISON)

    @Test
    fun `whoever is asked at whatever point says an existing transcript`() {
        val npcs =
            ExilesTalk.TOWNSPEOPLE +
                listOf(
                    Npcs.BRUNDT_THE_CHIEFTAIN, Npcs.FREYGERD, Npcs.REESO, Npcs.BARDUR, Npcs.BABA_YAGA, Npcs.PEER_THE_SEER, Npcs.JARVALD, Npcs.JARVALD_2437, Npcs.JARVALD_2438,
                    Npcs.SAILOR, Npcs.SAILOR_1385, Npcs.ASKELADDEN, Npcs.THORODIN, Npcs.MARIA_GUNNARS, Npcs.MORD_GUNNARS,
                )
        val wrong = mutableSetOf<String>()
        for (load in listOf(emptyList(), listOf(ExilesTalk.LETTER), listOf(ExilesTalk.VS_SHIELD), listOf(Items.KEG_OF_BEER, Items.KEG_OF_BEER))) {
            for (tile in listOf(ExilesWorld.LONGHALL, ExilesWorld.EXILE_POST, ExilesWorld.SHORE_POST)) {
                val account = Account(0, tile)
                load.forEach { account.has(it) }
                for (stage in stages) for (npc in npcs) {
                    account.player.attr.clear()
                    account.player.attr[FremennikExiles.stepKey] = stage
                    ExilesTalk.variant(account.player, npc)?.let { if (!variants.has(it)) wrong += "stage $stage npc $npc: $it" }
                }
            }
        }
        assertEquals(emptySet(), wrong)
    }

    @Test
    fun `the geyser tells an existing transcript whatever the player carries`() {
        val wrong = mutableSetOf<String>()
        for (items in listOf(emptyList(), listOf(Items.PET_ROCK), listOf(Items.FISHING_ROD), listOf(Items.PET_ROCK, Items.FISHING_ROD), listOf(ExilesTalk.POLISHING_ROCK))) {
            for (flags in listOf(emptyList(), listOf(ExilesTalk.Flag.ROCK_TRIED), listOf(ExilesTalk.Flag.PEER_FORGOT), listOf(ExilesTalk.Flag.ROCK_IN_GEYSER))) {
                val account = Account(ExilesTalk.COMPONENTS)
                items.forEach { account.has(it) }
                flags.forEach { ExilesTalk.flag(account.player, it, true) }
                val talk = ExilesWorld.geyserTalk(account.player)
                if (talk == null || !variants.has(talk)) wrong += "$items $flags: $talk"
            }
        }
        assertEquals(emptySet(), wrong)
        assertNull(ExilesWorld.geyserTalk(Account(ExilesTalk.EXILED).player))
    }

    @Test
    fun `transcripts named in the code exist`() {
        val names =
            listOf("box", "box-inspecting-the-gland", "rockslide", "rockslide-inspecting-the-fang", "sand-pit", "sand-pit-after-killing-the-basilisk-youngling", "sand-pit-search-the-sandpit-again-after-killing-the-basilisk-youngling")
                .map { "investigating-the-disturbance-searching-outside-the-house-$it" } +
                listOf("polishing-rock-small-geyser", "lunar-glass-enchanting-the-molten-glass-i", "v-sigil-anvil", "v-sigil-fossegrimen", "making-the-shield-using-the-items-on-each-other", "making-the-shield-brundt-with-v-s-shield-and-two-kegs-of-beer")
                    .map { "making-v-s-shield-$it" } +
                listOf(ExilesTalk.PRISON_TALK, ExilesTalk.DOOR_UNLOCKED, ExilesTalk.JORMUNGAND_WAKES, ExilesTalk.JORMUNGAND_FALLS)
        assertEquals(emptyList(), names.filterNot { variants.has(it) })
    }

    @Test
    fun `an account of the short quest is converted once`() {
        val account = Account(6)
        FremennikExiles.convertOldStage(account.player)
        assertEquals(ExilesTalk.MARKET, account.player.attr[FremennikExiles.stepKey])
        account.player.attr[FremennikExiles.stepKey] = ExilesTalk.STARTED
        FremennikExiles.convertOldStage(account.player)
        assertEquals(ExilesTalk.STARTED, account.player.attr[FremennikExiles.stepKey])
    }

    @Test
    fun `the lock counts right and misplaced runes once each`() {
        assertEquals(4 to 0, ExilesWorld.hints(listOf(1, 2, 3, 4), listOf(1, 2, 3, 4)))
        assertEquals(0 to 4, ExilesWorld.hints(listOf(4, 3, 2, 1), listOf(1, 2, 3, 4)))
        assertEquals(1 to 0, ExilesWorld.hints(listOf(1, 1, 1, 1), listOf(1, 2, 3, 4)))
        assertEquals(2 to 2, ExilesWorld.hints(listOf(1, 1, 2, 0), listOf(1, 2, 1, 0)))
        assertEquals(1 to 1, ExilesWorld.hints(listOf(1, 1, 2, 3), listOf(1, 2, 0, 0)))
    }

    @Test
    fun `every part belongs to a step`() {
        assertTrue(FremennikExiles.Part.values().all { it.step in 1..FremennikExiles.steps.size })
        assertEquals(FremennikExiles.steps.size + 1, FremennikExiles.stepNumber(ExilesTalk.COMPLETE))
    }
}
