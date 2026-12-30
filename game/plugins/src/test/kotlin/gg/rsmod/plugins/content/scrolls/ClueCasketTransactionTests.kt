package gg.rsmod.plugins.content.scrolls

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.message.impl.MusicEffectMessage
import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.World
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.areas.watson.MimicCaskets
import gg.rsmod.plugins.content.areas.watson.MimicChallenge
import gg.rsmod.plugins.content.areas.watson.MimicRecovery
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.inter.bank.BankTabs
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import io.mockk.*
import kotlin.random.Random
import kotlin.test.*

class ClueCasketTransactionTests {
    private val definitions = mockk<DefinitionSet>()
    private val world = mockk<World>(relaxed = true)
    private val player = mockk<Player>(relaxed = true)
    private val tier = ClueScrollTier.EASY

    @BeforeTest fun setup() {
        every { definitions.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
        every { definitions.getNullable(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
        every { world.definitions } returns definitions
        every { world.getService(gg.rsmod.game.service.log.LoggerService::class.java, searchSubclasses = true) } returns null
        every { player.world } returns world
        every { player.tile } returns Tile(3200, 3200)
        every { player.attr } returns AttributeMap()
        every { player.inventory } returns ItemContainer(definitions, 28, ContainerStackType.NORMAL)
        every { player.bank } returns ItemContainer(definitions, 100, ContainerStackType.STACK)
        every { player.gravestone } returns ItemContainer(definitions, 100, ContainerStackType.NORMAL)
        every { player.deathRecovery } returns ItemContainer(definitions, 100, ContainerStackType.NORMAL)
        mockkObject(CollectionLog)
        every { CollectionLog.record(any(), any(), any()) } returns emptyList()
    }

    @AfterTest fun cleanup() { unmockkObject(CollectionLog) }

    @Test fun `real award consumes exactly one stacked casket and stale double click cannot spend again`() {
        val source = Item(tier.casketId, 2)
        player.inventory[0] = source
        val plan = ClueCasketRewards.Plan(tier, 2, listOf(Item(995, 3), Item(995, 4)))
        val award = assertNotNull(ClueCasketRewards.award(player, 0, source, plan))
        assertEquals(1, award.count)
        assertEquals(1, player.inventory.getItemCount(tier.casketId))
        assertEquals(7, player.inventory.getItemCount(995))
        assertNull(ClueCasketRewards.award(player, 0, source, plan))
        assertEquals(1, ClueCompletions.get(player, tier))
        verify(exactly = 1) { CollectionLog.record(player, tier.key, listOf(995 to 3, 995 to 4)) }
    }

    @Test fun `full inventory keeps every reward either inside or on private ground`() {
        val source = Item(tier.casketId)
        player.inventory[0] = source
        (1..27).forEach { player.inventory[it] = Item(1000 + it) }
        val drops = mutableListOf<GroundItem>()
        every { world.spawn(capture(drops)) } just Runs
        val result = assertNotNull(ClueCasketRewards.award(player, 0, source,
            ClueCasketRewards.Plan(tier, 2, listOf(Item(2000), Item(2001)))))
        assertEquals(0, player.inventory.getItemCount(tier.casketId))
        assertEquals(1, player.inventory.getItemCount(2000))
        assertEquals(listOf(2001), result.overflow.map { it.id })
        assertEquals(1, drops.size)
        assertEquals(1, ClueCompletions.get(player, tier))
    }

    @Test fun `wrong tier missing definition and stale source all retain the casket and count`() {
        val source = Item(tier.casketId)
        player.inventory[0] = source
        val plan = ClueCasketRewards.Plan(tier, 2, listOf(Item(995)))
        assertNull(ClueCasketRewards.award(player, 0, Item(source), plan))
        assertNull(ClueCasketRewards.award(player, 0, source, plan.copy(tier = ClueScrollTier.HARD)))
        every { definitions.getNullable(ItemDef::class.java, 995) } returns null
        assertNull(ClueCasketRewards.award(player, 0, source, plan))
        assertSame(source, player.inventory[0])
        assertEquals(0, ClueCompletions.get(player, tier))
    }

    @Test fun `unmapped reward elsewhere in a table prevents spending even when it was not selected`() {
        var lookups = 0
        val plan = ClueCasketRewards.plan(tier, Random(7), local = { lookups++; null })
        assertNull(plan)
        assertTrue(lookups > 1)
        assertEquals(0, ClueCompletions.get(player, tier))
    }

    @Test fun `Mimic IRS blocks duplicate clues and counts towards box capacity after serialization`() {
        val original = Item(tier.scrollId).putAttr(gg.rsmod.game.model.item.ItemAttribute.CLUE_STEP_KEY, 123)
        MimicRecovery.store(player, listOf(original))
        assertTrue(ClueOwnership.owns(player, tier))
        assertFalse(ClueOwnership.mayReceive(player, tier.scrollId))
        assertEquals(1, ClueContainers.count(player, tier))
        assertEquals(123, MimicRecovery.items(player).single().getAttr(gg.rsmod.game.model.item.ItemAttribute.CLUE_STEP_KEY))
        MimicRecovery.clear(player)
        assertFalse(ClueOwnership.owns(player, tier))
    }

    @Test fun `Mimic warning follows inventory possession so juggling remains possible`() {
        val mimic = MimicChallenge.create(ClueItems.local(23184)!!, ClueScrollTier.ELITE)
        MimicRecovery.store(player, listOf(mimic))
        assertFalse(MimicCaskets.held(player))
        MimicRecovery.clear(player)
        player.gravestone[0] = mimic
        assertFalse(MimicCaskets.held(player))
        player.gravestone[0] = null
        player.inventory[0] = mimic
        assertTrue(MimicCaskets.held(player))
        player.inventory[0] = null
        assertFalse(MimicCaskets.held(player))
    }

    @Test fun `test grant gives only one attributed Mimic and preserves an existing reward casket`() {
        val sourceTier = ClueScrollTier.MASTER
        val regular = Item(sourceTier.casketId)
        player.inventory[0] = regular

        assertEquals(MimicCaskets.TestGrant.GRANTED, MimicCaskets.grantForTest(player, sourceTier, encounterReady = true))
        assertEquals(MimicCaskets.TestGrant.ALREADY_HELD, MimicCaskets.grantForTest(player, sourceTier, encounterReady = true))
        assertSame(regular, player.inventory[0])
        assertEquals(1, player.inventory.getItemCount(sourceTier.casketId))
        val mimic = assertNotNull(player.inventory.filterNotNull().singleOrNull { MimicChallenge.tier(it) != null })
        assertEquals(sourceTier, MimicChallenge.tier(mimic))
        assertNull(player.attr[MimicCaskets.RECEIVED])
    }

    @Test fun `unavailable or full test grant adds neither a Mimic nor a reward casket`() {
        val sourceTier = ClueScrollTier.ELITE
        assertEquals(MimicCaskets.TestGrant.UNAVAILABLE, MimicCaskets.grantForTest(player, sourceTier, encounterReady = false))
        assertTrue(player.inventory.all { it == null })

        val original = List(player.inventory.capacity) { Item(1000 + it) }
        original.forEachIndexed { index, item -> player.inventory[index] = item }
        assertEquals(MimicCaskets.TestGrant.NO_SPACE, MimicCaskets.grantForTest(player, sourceTier, encounterReady = true))
        assertEquals(original, player.inventory.filterNotNull())
    }

    @Test fun `login removes all retired cases and preserves the other items and bank tabs`() {
        val caseIds = (25454..25464).toList()
        assertEquals(caseIds.toSet(), ClueContainers.retiredCaseIds)
        val equipment = ItemContainer(definitions, 14, ContainerStackType.NORMAL)
        every { player.equipment } returns equipment
        every { player.containers } returns hashMapOf()
        mockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")
        val varbits = mutableMapOf(BankTabs.BANK_TAB_ROOT_VARBIT + 1 to 2, BankTabs.BANK_TAB_ROOT_VARBIT + 2 to 2)
        every { player.getVarbit(any()) } answers { varbits[secondArg<Int>()] ?: 0 }
        every { player.setVarbit(any(), any()) } answers { varbits[secondArg<Int>()] = thirdArg<Int>() }
        val clue = Item(tier.scrollId).putAttr(gg.rsmod.game.model.item.ItemAttribute.CLUE_STEP_KEY, 321)
        val box = Item(requireNotNull(ClueItems.local(24362)), 8)
        val coins = Item(995, 35)
        val casket = Item(tier.casketId)
        player.inventory[0] = clue
        player.inventory[1] = Item(caseIds.first())
        player.inventory[2] = coins
        player.bank[0] = box
        player.bank[1] = Item(caseIds[1], 3)
        player.bank[2] = Item(caseIds[2])
        player.bank[3] = casket
        caseIds.drop(3).forEachIndexed { index, id -> player.deathRecovery[index] = Item(id) }
        MimicRecovery.store(player, listOf(Item(caseIds.last()), Item(clue)))
        player.attr[MimicRecovery.PAID] = true
        try {
            repeat(2) { ClueContainers.removeRetiredCases(player) }
            assertSame(clue, player.inventory[0])
            assertNull(player.inventory[1])
            assertSame(coins, player.inventory[2])
            assertEquals(listOf(box, casket), player.bank.filterNotNull())
            assertEquals(1, BankTabs.getTabSize(player, 1))
            assertEquals(1, BankTabs.getTabSize(player, 2))
            assertTrue(player.deathRecovery.all { it == null })
            assertEquals(clue.attr, MimicRecovery.items(player).single().attr)
            assertEquals(true, player.attr[MimicRecovery.PAID])
            verify(exactly = 0) { CollectionLog.record(any(), any(), any()) }
        } finally { unmockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt") }
    }

    @Test fun `the old flags do not affect capacity and Fortune Farmer still adds two`() {
        player.attr[AttributeKey<Boolean>(persistenceKey = "clue_case_mimic")] = true
        mockkObject(Sigils)
        try {
            every { Sigils.effective(player, Sigil.THE_FORTUNE_FARMER) } returns false
            ClueScrollTier.values().forEach { assertEquals(5, ClueContainers.capacity(player, it)) }
            every { Sigils.effective(player, Sigil.THE_FORTUNE_FARMER) } returns true
            ClueScrollTier.values().forEach { assertEquals(7, ClueContainers.capacity(player, it)) }
        } finally { unmockkObject(Sigils) }
    }

    @Test fun `one drop batch cannot exceed scroll box capacity`() {
        mockkObject(ClueItems)
        try {
            every { ClueItems.local(24362) } returns 20001
            player.inventory[0] = Item(tier.scrollId)
            player.bank.add(20001, 3)
            val items = ClueAcquisition.transform(player, listOf(Item(tier.scrollId), Item(tier.scrollId), Item(995, 10)))
            assertEquals(listOf(20001, 995), items.map { it.id })
            assertEquals(10, items.last().amount)
        } finally { unmockkObject(ClueItems) }
    }

    @Test fun `a guaranteed Mimic is Always in the viewer and the other loot shows the chance of the caskets after it`() {
        val master = ClueScrollTier.MASTER
        mockkObject(ClueItems, ClueCasketLocation, gg.rsmod.plugins.content.skills.summoning.Pets)
        try {
            every { ClueItems.local(any()) } answers { firstArg() }
            every { ClueCasketLocation.permitted(player, master) } returns true
            every { ClueCasketLocation.catalogue(player) } returns ClueRewardCatalogue.current
            every { gg.rsmod.plugins.content.skills.summoning.Pets.owns(player, "Bloodhound") } returns false
            player.attr[gg.rsmod.plugins.content.areas.watson.StrangeCasket.MIMIC_CHALLENGES] = true
            repeat(9) { ClueCompletions.opened(player, master) }
            // While the encounter is not ready the real opening/viewer must retain the ordinary reward odds.
            mockkObject(gg.rsmod.plugins.content.areas.watson.MimicEncounter)
            every { gg.rsmod.plugins.content.areas.watson.MimicEncounter.ready(world) } returns false
            val ordinary = ClueRewardView.view(player, master).lines
            assertTrue(ordinary.none { it.key == "clue:mimic" })
            assertTrue(ordinary.filter { it.key.startsWith("clue:") }.any { it.your > 0.0 })
            every { gg.rsmod.plugins.content.areas.watson.MimicEncounter.ready(world) } returns true
            val lines = ClueRewardView.view(player, master).lines
            assertEquals(1.0, lines.single { it.key == "clue:mimic" }.your)
            // SPELER-20261229-7: with the Mimic next every other chance of the 78 casket was "-".
            for (before in ordinary.filter { it.key.startsWith("clue:") }) {
                assertEquals(before.your * 14 / 15, lines.single { it.key == before.key }.your, 1e-12, before.key)
            }
            // The separate post-fight source includes the once-per-casket Bloodhound roll.
            val postFight = gg.rsmod.plugins.content.areas.watson.MimicRewardView.view(player, master)
            assertEquals(1.0 / 1000, postFight.lines.single { it.item == 19730 }.your)
            assertTrue(postFight.lines.none { it.key == "clue:mimic" })
            assertEquals(listOf("mimic:plank"), postFight.always.map { it.key })
            assertTrue((ordinary + postFight.lines).none { it.item in (30906..30926 step 2) })
        } finally { unmockkObject(ClueItems, ClueCasketLocation, gg.rsmod.plugins.content.skills.summoning.Pets, gg.rsmod.plugins.content.areas.watson.MimicEncounter) }
    }

    @Test fun `player dropped clue retains its identity and lasts an hour while stale confirmation cannot drop another scroll`() {
        val handler = gg.rsmod.game.message.handler.OpHeld5Handler
        val previous = handler.configureFloor
        val spawned = mutableListOf<GroundItem>()
        every { world.spawn(capture(spawned)) } just Runs
        try {
            handler.configureFloor = { ClueGroundItems.configure(it, playerDrop = true) }
            val scroll = Item(tier.scrollId).putAttr(gg.rsmod.game.model.item.ItemAttribute.CLUE_STEP_KEY, 321)
            val replacement = Item(scroll)
            player.inventory[0] = replacement
            handler.drop(player, world, scroll, 0)
            assertSame(replacement, player.inventory[0])
            assertTrue(spawned.isEmpty())
            handler.drop(player, world, replacement, 0)
            assertNull(player.inventory[0])
            assertEquals(6000, spawned.single().despawnCycles)
            assertEquals(321, spawned.single().asItem().getAttr(gg.rsmod.game.model.item.ItemAttribute.CLUE_STEP_KEY))
            val npcDrop = GroundItem(Item(tier.scrollId), player.tile, player)
            assertNull(ClueGroundItems.configure(npcDrop).despawnCycles)
            val explicitDeath = GroundItem(Item(tier.scrollId), player.tile, player).also { it.despawnCycles = 200 }
            assertEquals(200, ClueGroundItems.configure(explicitDeath, playerDrop = true).despawnCycles)
        } finally { handler.configureFloor = previous }
    }

    @Test fun `NPC viewer does not cache one account clue capacity for a second account`() {
        val viewer = gg.rsmod.plugins.content.quests.tab.DropSources
        val npc = gg.rsmod.game.fs.def.NpcDef(1).also { it.name = "Man"; it.combatLevel = 2 }
        every { definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, 1) } returns npc
        val second = mockk<Player>(relaxed = true)
        every { second.world } returns world
        every { second.tile } returns Tile(3200, 3200)
        every { second.attr } returns AttributeMap()
        every { second.inventory } returns ItemContainer(definitions, 28, ContainerStackType.NORMAL)
        every { second.bank } returns ItemContainer(definitions, 100, ContainerStackType.STACK)
        every { second.gravestone } returns ItemContainer(definitions, 100, ContainerStackType.NORMAL)
        every { second.deathRecovery } returns ItemContainer(definitions, 100, ContainerStackType.NORMAL)
        mockkObject(ClueItems)
        try {
            every { ClueItems.local(24362) } returns 20001
            player.bank.add(20001, 5)
            viewer.reset()
            val source = gg.rsmod.plugins.content.quests.tab.DropSources.Source("npc:1", "Man", 1, intArrayOf(1), 2,
                gg.rsmod.plugins.content.quests.tab.DropSources.Group.MONSTERS,
                gg.rsmod.plugins.content.quests.tab.DropSources.Kind.NPC, 1)
            assertEquals(0.0, viewer.view(player, source, 1.0).lines.single { it.item == 20001 }.your)
            val line = viewer.view(second, source, 1.0).lines.single { it.item == 20001 }
            assertEquals(1.0 / 128, line.your)
            assertEquals(1.0 / 128, line.normal)
        } finally { viewer.reset(); unmockkObject(ClueItems) }
    }

    @Test fun `impling roll and jar viewer agree on tier chance and capacity`() {
        mockkObject(ClueItems)
        try {
            every { ClueItems.local(24362) } returns 20001
            val npc = gg.rsmod.plugins.api.cfg.Npcs.GOURMET_IMPLING
            val impling = gg.rsmod.plugins.content.skills.hunter.ImplingData.byNpc(npc)!!
            val hit = object : Random() { override fun nextBits(bitCount: Int) = 0 }
            assertEquals(20001, ClueImplings.roll(player, npc, hit)?.id)
            var line = ClueImplingView.view(player, impling).lines.single { it.item == 20001 }
            assertEquals(1.0 / 25, line.your)
            assertEquals(1.0 / 25, line.normal)
            player.bank.add(20001, 5)
            assertNull(ClueImplings.roll(player, npc, hit))
            line = ClueImplingView.view(player, impling).lines.single { it.item == 20001 }
            assertEquals(0.0, line.your)
            assertEquals(1.0 / 25, line.normal)
        } finally { unmockkObject(ClueItems) }
    }

    @Test fun `missing unselected cache definition blocks planning before any RNG or casket mutation`() {
        mockkObject(ClueItems, ClueCasketLocation)
        try {
            val medium = ClueScrollTier.MEDIUM
            every { ClueItems.local(any()) } answers { firstArg<Int>() }
            every { ClueCasketLocation.permitted(player, medium) } returns true
            every { ClueCasketLocation.catalogue(player) } returns ClueRewardCatalogue.current
            every { definitions.getNullable(ItemDef::class.java, 2577) } returns null
            val source = Item(medium.casketId)
            player.inventory[0] = source
            val forbiddenRandom = object : Random() {
                override fun nextBits(bitCount: Int): Int = error("RNG reached before complete asset validation")
            }
            assertNull(ClueCasketRewards.planForPlayer(player, medium, forbiddenRandom))
            assertSame(source, player.inventory[0])
            assertEquals(0, ClueCompletions.get(player, medium))
        } finally { unmockkObject(ClueItems, ClueCasketLocation) }
    }

    @Test fun `real master mega rare roll broadcasts gold to both accounts and opens with one sourced jingle`() {
        val master = ClueScrollTier.MASTER
        val catalogue = ClueRewardCatalogue.current
        val outcomes = catalogue.outcomes.getValue(master)
        val index = outcomes.indexOfFirst { event -> event.rows.any { it.osrsId == 20011 } }
        assertTrue(index >= 0)
        val midpoint = outcomes.take(index).sumOf { it.probability } + outcomes[index].probability / 2
        val random = object : Random() {
            override fun nextBits(bitCount: Int) = 0
            override fun nextDouble() = midpoint
            override fun nextInt(from: Int, until: Int) = from
        }
        val plan = assertNotNull(ClueCasketRewards.plan(master, random, rolls = 5, local = { it }))
        assertEquals(setOf(20011), plan.megaRare)
        val witness = mockk<Player>(relaxed = true)
        every { witness.attr } returns AttributeMap()
        every { world.players } returns PawnList(arrayOf(player, null, witness))
        every { player.username } returns "clue_tester"
        every { definitions.get(ItemDef::class.java, 20011) } returns ItemDef(20011).also { it.name = "3rd age axe" }
        val ownerPackets = mutableListOf<Message>()
        val witnessPackets = mutableListOf<Message>()
        every { player.write(*anyVararg<Message>()) } answers { ownerPackets.addAll(firstArg<Array<Message>>()); Unit }
        every { witness.write(*anyVararg<Message>()) } answers { witnessPackets.addAll(firstArg<Array<Message>>()); Unit }
        val source = Item(master.casketId)
        player.inventory[0] = source

        assertNotNull(ClueCasketRewards.award(player, 0, source, plan))
        assertNull(ClueCasketRewards.award(player, 0, source, plan))
        assertEquals(5, player.inventory.getItemCount(20011))
        assertEquals(1, ClueCompletions.get(player, master))
        val expected = "<col=ffd700>Clue Tester has received 3rd age axe from a Reward casket (78)!</col>"
        assertEquals(listOf(expected), ownerPackets.filterIsInstance<MessageGameMessage>().map { it.message }.filter { it.startsWith("<col=ffd700>") })
        assertEquals(listOf(expected), witnessPackets.filterIsInstance<MessageGameMessage>().map { it.message })
        assertEquals(listOf(MusicEffectMessage(193)), ownerPackets.filterIsInstance<MusicEffectMessage>())
        assertTrue(witnessPackets.none { it is MusicEffectMessage })
        verify(exactly = 1) { CollectionLog.record(player, master.key, plan.rewards.map { it.id to it.amount }) }
    }

    @Test fun `ordinary 78 reward has no golden announcement and rejected award has no opening effects`() {
        val master = ClueScrollTier.MASTER
        val witness = mockk<Player>(relaxed = true)
        every { witness.attr } returns AttributeMap()
        every { world.players } returns PawnList(arrayOf(player, witness))
        val packets = mutableListOf<Message>()
        every { player.write(*anyVararg<Message>()) } answers { packets.addAll(firstArg<Array<Message>>()); Unit }
        val source = Item(master.casketId)
        player.inventory[0] = source
        val plan = ClueCasketRewards.Plan(master, 5, listOf(Item(995, 100)))
        every { definitions.getNullable(ItemDef::class.java, 995) } returns null
        assertNull(ClueCasketRewards.award(player, 0, source, plan))
        assertSame(source, player.inventory[0])
        assertTrue(packets.isEmpty())
        assertEquals(0, ClueCompletions.get(player, master))

        every { definitions.getNullable(ItemDef::class.java, 995) } returns ItemDef(995)
        assertNotNull(ClueCasketRewards.award(player, 0, source, plan))
        assertEquals(listOf(MusicEffectMessage(193)), packets.filterIsInstance<MusicEffectMessage>())
        assertTrue(packets.filterIsInstance<MessageGameMessage>().none { it.message.startsWith("<col=ffd700>") })
        verify(exactly = 0) { witness.write(*anyVararg<Message>()) }
    }
}
