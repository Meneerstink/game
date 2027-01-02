package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool
import gg.rsmod.game.tools.importer.NpcOptionsTool
import gg.rsmod.game.tools.importer.PetForms667
import gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
import gg.rsmod.game.tools.importer.UsefulItemsCacheTool
import gg.rsmod.game.tools.importer.WornAppearanceRankTool
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.areas.varrock.FancyClothesStore
import gg.rsmod.plugins.content.areas.varrock.Gertrude
import gg.rsmod.plugins.content.combat.strategy.ranged.AvasDevices
import gg.rsmod.plugins.content.drops.DropTableFactory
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
import gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows
import gg.rsmod.plugins.content.scrolls.TreasureTrailMeerkats
import gg.rsmod.plugins.content.scrolls.TreasureTrailStepCatalogue
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import com.fasterxml.jackson.databind.ObjectMapper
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
        // On the cache of today (before the release) the tool writes the two menus and two new places, after it nothing.
        val bytes = DeathsOfficeInterfaceImportTool::encode
        val fonts = LootKeyInterfaceImportTool.fonts(world.filestore)
        val cache = { id: Int -> world.filestore.data(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES, tool.INTERFACE_ID, id) }
        val changes = UsefulItemsCacheTool.shopMutations(fonts, cache)
        assertTrue(changes.size == 6 || changes.isEmpty(), "${changes.map { it.label }}")
        val all = (0 until tool.BUY_SLOTS).flatMap { listOf(tool.buyPicture(it, tool.BUY.getOrNull(it)), tool.buyPrice(it, fonts)) }.associate { it.id to bytes(it) }
        assertEquals(emptyList(), UsefulItemsCacheTool.shopMutations(fonts) { all[it] })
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
        BacklogBundleWorld.bind("gg.rsmod.plugins.content.areas.varrock.Gertrude_plugin")
        BacklogBundleWorld.bind("gg.rsmod.plugins.content.items.Runecrafter_hat_plugin")
    }

    // ---- part 2

    private fun loadPets() {
        val dir = "../../data/cfg/pets"
        Pets.load(File("$dir/pets.tsv"), File("$dir/pet_tiers.tsv"), File("$dir/pets_667.tsv"))
    }

    @Test
    fun `the second group is in the boxes he named and off the house`() {
        val config = assertNotNull(StoreBoxConfig.load(File("../../data/cfg/store/boxes.yml")))
        fun listsOf(box: String) = config.boxes.values.single { it.name == box }.prizes.mapNotNull { it.list }.flatMap { config.lists.getValue(it).flatten() }.toSet()
        val corrupted = listOf(24958, 24960, 24962, 24964, 24967, 24970, 24976, 24978)
        corrupted.forEach { assertTrue(def(it).name.startsWith("Corrupted", true), def(it).name) }
        val want =
            mapOf(
                "Deadman Key" to listOf(22333, 22359, 22368, 23021, 23938, 22757, 25494, 22743, 15486, 22911, Items.ZANIKS_CROSSBOW, Items.KORASIS_SWORD_19784),
                "Deadman's Fortune Key" to listOf(22333, 22359, 22960),
                "Dead Rich Crate" to listOf(22960, 22423, Items.DIVINE_SPIRIT_SHIELD) + (Items.BATTLEMAGE_HELM..Items.VANGUARD_BOOTS),
                "Death Crate" to corrupted,
            )
        want.forEach { (box, items) -> items.forEach { assertTrue(it in listsOf(box), "${def(it).name} in $box") } }
        val earned = listOf(Items.DIVINE_SIGIL, Items.HEXCREST, Items.FOCUS_SIGHT, Items.DRAGONBANE_ARROW, Items.ABYSSALBANE_BOLT, Items.CLOCKWORK_CAT, 21768) + Barrows.AKRISAE
        (want.values.flatten() + earned).forEach { assertNull(exchange.houseQuote(it), def(it).name) }
        // "Zo laten": the house keeps dealing in these.
        listOf("Teacher wand", "Dragon platebody", "Soulflame horn", "Light ballista", "Ancient mace").forEach { name ->
            val id = (0 until 27_000).first { world.definitions.getNullable(ItemDef::class.java, it)?.let { d -> d.name == name && GrandExchangeInterface.exchangeable(d) } == true }
            assertNotNull(exchange.houseQuote(id), name)
        }
    }

    @Test
    fun `store, Nigel and the Slayer masters sell the second group`() {
        fun entry(item: Int) = StoreCatalogue.ENTRIES.single { it.purchaseItem == item }
        listOf(Items.SARADOMIN_OWL_12505, Items.ZAMORAK_HAWK_12508, Items.GUTHIX_RAPTOR_12511, Items.RUNE_GUARDIAN_15626, Items.COOKING_GAUNTLETS,
            Items.GOLDSMITH_GAUNTLETS, Items.BARRELCHEST_ANCHOR, Items.COLOSSAL_BLADE, 26078)
            .forEach { assertEquals(StoreCatalogue.Currency.DONATOR, entry(it).currency, def(it).name) }
        listOf(Items.RAVEN, Items.VULTURE_12499).forEach { assertEquals(StoreCatalogue.Currency.LOYALTY, entry(it).currency, def(it).name) }
        NigelWares.Gear.values().dropWhile { it != NigelWares.Gear.RING_OF_WEALTH_I }.drop(1).forEach { assertEquals(it.named, def(it.item).name) }
        assertEquals(listOf("Hexcrest", "Focus sight"), SlayerRewardsInterfaceImportTool.BUY.takeLast(2).map { def(it.item).name })
    }

    @Test
    fun `a bought pet changes through all its forms and stays one pet`() {
        loadPets()
        val rounds = PetForms667.load(File("../../data/cfg/pets/rs667_pets.tsv"))
        rounds.forEach { forms ->
            val pet = assertNotNull(Pets.variantOfItem(forms.first().item), "${forms.first()}").pet
            assertEquals(forms.map { it.item }, Pets.variantsOf(pet).map { it.item }, pet)
        }
        fun forms(item: Int) = Pets.variantsOf(Pets.variantOfItem(item)!!.pet).size
        assertEquals(listOf(3, 3, 3, 14, 12, 12), listOf(12505, 12508, 12511, 15626, 12485, 12499).map(::forms))
        // Every young or grown pet of the store that has another age changes; what the store sells is the first of its round.
        val sold = StoreCatalogue.ENTRIES.map { it.purchaseItem }.filter { Pets.variantOfItem(it)?.classic == true && it != Items.BABY_ICEFIEND }
        assertEquals(emptyList(), sold.filter { item -> rounds.none { it.first().item == item } }.map { def(it).name })
        assertEquals("Baby dragon (12470)", Pets.variantOfItem(12469)!!.pet)
        assertEquals(1, forms(Items.PET_KITTEN))
    }

    @Test
    fun `the cache tool gives every form Metamorphosis and nothing else`() {
        val npcs = UsefulItemsCacheTool.petNpcs(PetForms667.load(File("../../data/cfg/pets/rs667_pets.tsv")), File("../../data/cfg/pets/pet_upgrades.tsv"))
        assertTrue(npcs.size > 150, "${npcs.size}")
        val cache = { id: Int -> world.filestore.data(NpcOptionsTool.INDEX_NPC, id ushr 7, id and 0x7F) }
        val changes = UsefulItemsCacheTool.petMutations(npcs, cache)
        assertTrue(changes.size == npcs.size || changes.isEmpty(), "${changes.size} of ${npcs.size}")
        val after = changes.associate { (it.groupId shl 7) + it.fileId to it.newBytes }
        assertEquals(emptyList(), UsefulItemsCacheTool.petMutations(npcs) { after[it] ?: cache(it) })
    }

    @Test
    fun `Gertrude sells one kitten in the colour he picks`() {
        loadPets()
        assertEquals(6, Gertrude.KITTENS.map { it.second }.filter { def(it).name == "Pet kitten" }.toSet().size)
        val player = BacklogBundleWorld.player()
        assertEquals(Gertrude.Result.NO_COINS, Gertrude.buy(player, Items.PET_KITTEN_1557))
        player.inventory.add(Items.COINS_995, 300)
        assertEquals(Gertrude.Result.OK, Gertrude.buy(player, Items.PET_KITTEN_1557))
        assertNotNull(Pets.whereOwned(player, Pets.variantOfItem(Items.PET_KITTEN_1557)!!.pet))
        assertEquals(Gertrude.Result.OWNED, Gertrude.buy(player, Items.PET_KITTEN_1558))
        assertEquals(200, count(player, Items.COINS_995))
    }

    @Test
    fun `the monsters drop their own little pet and the wyverns the shield at the proposed chance`() {
        val rows = ObjectMapper().readTree(File("../../data/cfg/npcs/drop-tables.json"))
        fun slots(npc: Int, item: Int) = rows.single { it["id"].asInt() == npc }["tertiary"].single { it["item"].asInt() == item }["slots"].asInt()
        val pets = mapOf(Npcs.COCKATRICE to "Minitrice", Npcs.BASILISK to "Baby basilisk", Npcs.BASILISK_1617 to "Baby basilisk", Npcs.KURASK to "Baby kurask", Npcs.KURASK_1609 to "Baby kurask")
        pets.forEach { (npc, pet) ->
            val item = (Items.ABYSSAL_MINION..Items.BABY_KURASK).single { def(it).name == pet }
            assertEquals(UsefulItems.SLAYER_PET_SLOTS, slots(npc, item), pet)
        }
        (Npcs.SKELETAL_WYVERN..Npcs.SKELETAL_WYVERN_3071).forEach { assertEquals(UsefulItems.ANCIENT_WYVERN_SHIELD_SLOTS, slots(it, Items.ANCIENT_WYVERN_SHIELD_UNCHARGED)) }
        // The Abyssal demon and the Crawling hand have a table of their own in their script.
        BacklogBundleWorld.bind("gg.rsmod.plugins.content.npcs.definitions.demons.Abyssal_demon_level_124_plugin")
        BacklogBundleWorld.bind("gg.rsmod.plugins.content.npcs.definitions.other.Crawling_hand_level_8_plugin")
        val player = BacklogBundleWorld.player()
        mapOf(Npcs.ABYSSAL_DEMON to Items.ABYSSAL_MINION, Npcs.CRAWLING_HAND to Items.CREEPING_HAND).forEach { (npc, pet) ->
            assertTrue((1..40_000).any { DropTableFactory.getDrop(player, npc, rate = 1.0)?.any { it.id == pet } == true }, def(pet).name)
        }
        (Items.ABYSSAL_MINION..Items.BABY_KURASK_14660).forEach { assertNull(exchange.houseQuote(it), def(it).name) }
    }

    @Test
    fun `the runecrafter outfit has four pieces in three colours and comes piece by piece`() {
        assertEquals(12, SkillOutfits.RUNECRAFTER.size)
        assertEquals(listOf("hat", "robe", "skirt", "gloves").map { "Runecrafter $it" }, SkillOutfits.RUNECRAFTER.take(4).map { def(it.first()).name })
        assertTrue(SkillOutfits.RUNECRAFTER.flatten().all { def(it).name.startsWith("Runecrafter") && def(it).equipSlot >= 0 })
        val player = BacklogBundleWorld.player()
        assertEquals(12, (1..12).mapNotNull { SkillOutfits.award(player, SkillOutfits.RUNECRAFTER, "Found.") }.toSet().size)
        assertNull(SkillOutfits.award(player, SkillOutfits.RUNECRAFTER, "Found."))
    }
}
