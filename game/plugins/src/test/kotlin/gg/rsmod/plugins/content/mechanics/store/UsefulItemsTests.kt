package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.game.tools.importer.SlayerBuyMenuCacheTool
import gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
import gg.rsmod.game.tools.importer.WornAppearanceRankTool
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.areas.varrock.FancyClothesStore
import gg.rsmod.plugins.content.combat.strategy.ranged.AvasDevices
import gg.rsmod.plugins.content.items.DiceBag
import gg.rsmod.plugins.content.items.SkillOutfits
import gg.rsmod.plugins.content.items.osrs.AvasAssembler
import gg.rsmod.plugins.content.items.store.StoreBoxConfig
import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.deadman.items.Sacks
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeInterface
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import gg.rsmod.plugins.content.mechanics.exchange.PlayerTradedOnly
import gg.rsmod.plugins.content.scrolls.TreasureTrailMeerkats
import gg.rsmod.plugins.content.scrolls.TreasureTrailStepCatalogue
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** HANDIG-0101 (owner 2027-01-01): the useful items and the exchange that leaves the chests' and Nigel's goods to the players. */
class UsefulItemsTests {
    private val world get() = BacklogBundleWorld.world

    private fun def(id: Int) = world.definitions.get(ItemDef::class.java, id)

    private fun count(
        player: Client,
        id: Int,
    ) = player.inventory.getItemCount(id)

    private val exchange by lazy { GrandExchangeService().apply { useDefinitions(world.definitions) } }

    @Test
    fun `the house leaves chests, Nigel and his own items to the players, who still trade them`() {
        val gone = PlayerTradedOnly.ALL.filter { world.definitions.getNullable(ItemDef::class.java, it)?.let(GrandExchangeInterface::exchangeable) == true }
        assertTrue(gone.size > 100, "only ${gone.size}")
        assertEquals(emptyList(), gone.filter { exchange.houseQuote(it) != null })
        for (id in listOf(Items.NIGHTMARE_STAFF, Items.STAFF_OF_BALANCE, Items.MAGUS_RING, Items.DRAGON_KITESHIELD, Items.GLOVES_OF_SILENCE,
            Items.AVAS_ALERTER, Items.MEERKATS_POUCH, Items.DICE_BAG, Items.GILDED_DRAGON_PICKAXE, Items.GILDED_BRONZE_PICKAXE)) {
            assertNull(exchange.houseQuote(id), def(id).name)
            assertTrue(GrandExchangeInterface.exchangeable(def(id)), "players trade the ${def(id).name}")
        }
        // His later answer of the same day: the Infinity set stays with the house.
        listOf(Items.INFINITY_HAT, Items.INFINITY_TOP, Items.INFINITY_BOTTOMS, Items.INFINITY_BOOTS, Items.INFINITY_GLOVES, Items.INFINITY_ROBES_SET)
            .forEach { assertNotNull(exchange.houseQuote(it), def(it).name) }
        File("build/handig-van-de-beurs.tsv").writeText(
            gone.sorted().joinToString("\n") { id ->
                val from = listOf("kist" to PlayerTradedOnly.CHESTS, "Nigel" to PlayerTradedOnly.NIGEL, "sterk" to PlayerTradedOnly.STRONG,
                    "handig" to PlayerTradedOnly.USEFUL, "set" to PlayerTradedOnly.SETS).filter { id in it.second }.joinToString("+") { it.first }
                "$id\t${def(id).name}\t$from\t${exchange.seedPrice(def(id))}"
            },
        )
    }

    @Test
    fun `the strong items are in the lists he chose and Infinity is in none`() {
        val lists = assertNotNull(StoreBoxConfig.load(File("../../data/cfg/store/boxes.yml"))).lists.mapValues { it.value.flatten() }
        listOf(Items.NIGHTMARE_STAFF, Items.STAFF_OF_BALANCE, Items.MAGUS_RING).forEach { assertTrue(it in lists.getValue("gear_25_45")) }
        assertTrue(Items.DRAGON_KITESHIELD in lists.getValue("gear_50_90"))
        assertTrue(lists.values.flatten().none { it in Items.INFINITY_TOP..Items.INFINITY_BOTTOMS })
    }

    @Test
    fun `the store and Nigel sell what he put there and the Crystal of Echoes is nowhere`() {
        fun entry(item: Int) = StoreCatalogue.ENTRIES.single { it.purchaseItem == item }
        listOf(Sacks.SEED_BOX, DmmItems.ETERNAL_TELEPORT_CRYSTAL, DmmItems.BOOK_OF_THE_DEAD, 25485, 25486, *UsefulItems.GILDED_PICKAXES.map { it.first }.toTypedArray())
            .forEach { assertEquals(StoreCatalogue.Currency.LOYALTY, entry(it).currency, def(it).name) }
        listOf(Items.INFERNO_ADZE, Items.DICE_BAG).forEach { assertEquals(StoreCatalogue.Currency.DONATOR, entry(it).currency, def(it).name) }
        assertEquals(listOf(Items.SALVE_AMULET), entry(25485).requiredBaseItems)
        assertEquals(listOf(25485), entry(25486).requiredBaseItems)
        assertEquals(emptyList(), StoreCatalogue.violations(world.definitions))
        assertEquals("Ring of wealth (i5)", def(NigelWares.Gear.RING_OF_WEALTH_I.item).name)
        assertEquals("Escape crystal", def(NigelWares.Gear.ESCAPE_CRYSTAL.item).name)
        assertTrue(StoreCatalogue.ENTRIES.none { it.purchaseItem == DmmItems.CRYSTAL_OF_ECHOES } && DmmItems.CRYSTAL_OF_ECHOES !in PlayerTradedOnly.ALL)
    }

    @Test
    fun `the Slayer masters sell the Herb sack for 750 and the two new menus go in the two free places`() {
        val tool = SlayerRewardsInterfaceImportTool
        assertEquals(750, tool.BUY.single { it.item == Sacks.HERB_SACK }.points)
        assertTrue(tool.BUY.any { it.item == DmmItems.ASH_SANCTIFIER })
        assertTrue(tool.BUY.size <= tool.BUY_SLOTS)
        // On the cache of today (before the release) the tool writes two places, after it nothing; never anything else.
        val cache = { id: Int -> world.filestore.data(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES, tool.INTERFACE_ID, id) }
        val changes = SlayerBuyMenuCacheTool.mutations(cache)
        assertTrue(changes.size == 2 || changes.isEmpty(), "$changes")
        val before = { id: Int -> DeathsOfficeInterfaceImportTool.encode(tool.buyPicture((id - tool.BUY_FIRST) / 2, tool.BUY.getOrNull((id - tool.BUY_FIRST) / 2)?.takeIf { (id - tool.BUY_FIRST) / 2 < 4 })) }
        assertEquals(listOf(tool.BUY_FIRST + 8, tool.BUY_FIRST + 10), SlayerBuyMenuCacheTool.mutations(before).map { it.file })
    }

    @Test
    fun `the golden mining suit can be worn and gives 1 percent a piece and 6 for the set`() {
        val ranks = WornAppearanceRankTool.ranksFrom(world.filestore, Items.GOLDEN_MINING_GLOVES)
        (Items.GOLDEN_MINING_GLOVES..20792).forEach { assertEquals(ranks.getValue(it), def(it).appearanceId, def(it).name) }
        val player = BacklogBundleWorld.player()
        assertEquals(1.0, SkillOutfits.miningBonus(player, Skills.MINING))
        SkillOutfits.GOLDEN_MINING.map { it.first() }.forEachIndexed { i, id ->
            player.equipment[def(id).equipSlot] = Item(id)
            assertEquals(if (i == 4) 1.06 else 1.0 + 0.01 * (i + 1), SkillOutfits.miningBonus(player, Skills.MINING), 1e-9)
        }
        assertEquals(1.0, SkillOutfits.miningBonus(player, Skills.FISHING))
    }

    @Test
    fun `a set comes piece by piece, never twice, and stops when it is complete`() {
        for (set in listOf(SkillOutfits.ROGUE, SkillOutfits.GOLDEN_MINING)) {
            val player = BacklogBundleWorld.player()
            val got = (1..5).map { SkillOutfits.award(player, set, "Found.") }
            assertEquals(set.map { it.first() }.toSet(), got.toSet())
            assertNull(SkillOutfits.award(player, set, "Found."))
        }
    }

    @Test
    fun `gloves of silence cost two furs and 600 coins, all or nothing`() {
        val player = BacklogBundleWorld.player()
        player.inventory.add(Items.DARK_KEBBIT_FUR, 1)
        player.inventory.add(Items.COINS_995, 600)
        assertEquals(FancyClothesStore.Result.NO_FUR, FancyClothesStore.makeGloves(player))
        player.inventory.add(Items.DARK_KEBBIT_FUR, 1)
        player.inventory.remove(Items.COINS_995, 1)
        assertEquals(FancyClothesStore.Result.NO_COINS, FancyClothesStore.makeGloves(player))
        assertEquals(2, count(player, Items.DARK_KEBBIT_FUR))
        player.inventory.add(Items.COINS_995, 1)
        assertEquals(FancyClothesStore.Result.OK, FancyClothesStore.makeGloves(player))
        assertEquals(listOf(0, 0, 1), listOf(Items.DARK_KEBBIT_FUR, Items.COINS_995, Items.GLOVES_OF_SILENCE).map { count(player, it) })
    }

    @Test
    fun `the dice bag becomes a die and a bag again, and every die rolls its own numbers`() {
        val player = BacklogBundleWorld.player()
        player.inventory[3] = Item(Items.DICE_BAG)
        DiceBag.DICE.forEach { die ->
            assertEquals(die.named, def(die.item).name)
            assertTrue(DiceBag.swap(player, 3, player.inventory[3]!!.id, die.item))
            assertEquals(1, player.inventory.occupiedSlotCount)
            val seen = (1..4_000).map { die.roll(world) }
            assertTrue(seen.all { it in die.dice..die.dice * die.sides }, die.named)
            if (die.sides <= 20) assertEquals((die.dice..die.dice * die.sides).toSet(), seen.toSet(), die.named)
        }
        assertFalse(DiceBag.swap(player, 3, Items.DICE_BAG, 15086), "the bag is not there now")
        assertTrue(DiceBag.swap(player, 3, player.inventory[3]!!.id, Items.DICE_BAG))
        assertTrue(DiceBag.start(player))
        assertFalse(DiceBag.start(player), "one roll at a time")
    }

    @Test
    fun `the alerter picks up arrows like the accumulator`() {
        val alerter = BacklogBundleWorld.player().apply { equipment[EquipmentType.CAPE.id] = Item(Items.AVAS_ALERTER) }
        val accumulator = BacklogBundleWorld.player().apply { equipment[EquipmentType.CAPE.id] = Item(Items.AVAS_ACCUMULATOR) }
        (0..99).forEach { assertEquals(AvasDevices.outcome(accumulator, it), AvasDevices.outcome(alerter, it), "roll $it") }
        assertEquals(AvasAssembler.attracted(0, Items.AVAS_ACCUMULATOR), AvasAssembler.attracted(0, Items.AVAS_ALERTER))
        assertEquals(50, def(Items.AVAS_ALERTER).skillReqs?.get(Skills.RANGED.toByte())?.toInt())
    }

    @Test
    fun `the meerkats exist and only dig for spade clues close by`() {
        assertEquals("Meerkats", world.definitions.get(NpcDef::class.java, Npcs.MEERKATS).name)
        val steps = TreasureTrailStepCatalogue.current.rows
        val dig = steps.first { it.action == TreasureTrailStepCatalogue.Action.DIG && !it.tornPart && it.points.size == 1 }
        val spot = dig.points.single()
        assertTrue(TreasureTrailMeerkats.inRange(dig, spot.transform(12, -12)))
        assertFalse(TreasureTrailMeerkats.inRange(dig, spot.transform(13, 0)))
        val talk = steps.first { it.action == TreasureTrailStepCatalogue.Action.TALK && it.points.isNotEmpty() }
        assertFalse(TreasureTrailMeerkats.inRange(talk, talk.points.first()))
    }

    /** The scripts of the new handlers bind once: a second handler for the same option would stop the server at boot. */
    @Test
    fun `the new scripts load`() {
        BacklogBundleWorld.bind("gg.rsmod.plugins.content.items.Dice_bag_plugin")
        BacklogBundleWorld.bind("gg.rsmod.plugins.content.areas.varrock.Fancy_clothes_store_plugin")
    }
}
