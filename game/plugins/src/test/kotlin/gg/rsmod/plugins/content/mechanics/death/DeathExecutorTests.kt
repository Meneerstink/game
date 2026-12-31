package gg.rsmod.plugins.content.mechanics.death

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.GRAVESTONE_TICKS_ATTR
import gg.rsmod.game.model.attr.GRAVESTONE_TILE_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.DEATH_RECOVERY_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.GRAVESTONE_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.service.log.LoggerService
import gg.rsmod.plugins.api.ext.refreshBonuses
import gg.rsmod.plugins.content.mechanics.pvp.BEST_KILLSTREAK_ATTR
import gg.rsmod.plugins.content.mechanics.pvp.KillGrace
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Regression tests for [DeathExecutor]: exactly-once ground-loot generation
 * for Wilderness/PvP deaths, exactly-once (non-duplicating) execution when
 * called repeatedly for the same death, and the PvM gravestone (OSRS "Grave").
 *
 * Item slots are set directly (`container[slot] = item`) rather than through
 * `ItemContainer.add`, so fixture setup is independent of any particular
 * item's stackability. The real cache-backed [DefinitionSet] is only needed
 * because [DeathExecutor]'s PvM path itself calls `ItemContainer.add`, which
 * requires a loaded [ItemDef] to decide whether an item stacks.
 */
class DeathExecutorTests {
    /** COMBATENGAGE-FLAKY: multi comes from mocked multi.yml chunks here; a class that loaded the plugins (multiway_combat) leaves the real surface map in this JVM. */
    @kotlin.test.BeforeTest
    fun unloadMultiZones() = gg.rsmod.plugins.content.mechanics.multi.MultiCombatZones.unload()

    @Test fun `a Wilderness PvP death destroys consumables instead of spawning them or storing them in recovery`() {
        val victim = newPlayer()
        every { victim.tile } returns Tile(3424, 10212, 2)
        val ids = listOf(gg.rsmod.plugins.api.cfg.Items.SHARK, gg.rsmod.plugins.api.cfg.Items.SUPER_RESTORE_4,
            gg.rsmod.plugins.api.cfg.Items.PHOENIX_NECKLACE)
        ids.forEachIndexed { slot, id -> victim.inventory[slot] = Item(id) }
        val result = DeathResolver.resolve(victim, null, true, ItemRiskValueProvider { 1_000_000L }, contextOverride = DeathContext.WILDERNESS_PVP)
        assertTrue(DeathExecutor.execute(victim.world, result))
        assertTrue(victim.inventory.isEmpty)
        assertTrue(victim.gravestone.isEmpty)
        assertTrue(victim.deathRecovery.isEmpty)
        assertTrue(spawnedItems.isEmpty(), "destroyed consumables never become ground loot")
    }
    @Test
    fun `PvP death spawns lost items as killer-owned ground loot exactly once`() {
        val victim = newPlayer()
        // The killer needs a real AttributeMap like the victim: a Wilderness PvP death runs
        // through Killstreaks.onWildernessKill, which reads the killer's killstreak and PK-point
        // attributes as Ints, and a relaxed mock hands back a plain Object there.
        val killer = newPlayer()
        // Seeded above the streak this kill produces so the leaderboard's best-streak branch,
        // which writes data/killstreak_leaderboard.txt, stays out of a unit test.
        killer.attr[BEST_KILLSTREAK_ATTR] = 5
        // Deadman (owner 2026-09-17): every kill produces a loot key by default; this test covers
        // the ground-loot path a killer gets after asking Skully to switch the keys off.
        killer.attr[gg.rsmod.plugins.content.mechanics.pvp.LootKeys.ENABLED] = false
        val world = mockk<World>(relaxed = true)
        every { world.getMultiCombatChunks() } returns emptySet()
        every { world.getMultiCombatRegions() } returns emptySet()

        victim.inventory[0] = Item(LOST_ITEM, 3)
        victim.inventory[1] = Item(KEPT_ITEM, 1)

        val itemRisk =
            DeathItemRiskResult(
                protectedItemCount = 1,
                protected = listOf(DeathSlotItem(DeathContainerSource.INVENTORY, 1, Item(KEPT_ITEM, 1))),
                lost = listOf(DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 3))),
            )
        val result = DeathResolutionResult(DeathContext.WILDERNESS_PVP, victim, killer, itemRisk)

        val executed = DeathExecutor.execute(world, result)

        assertTrue(executed)
        // N511 (D6): a no-risk kill (this fixture) is not a valid PK, but every single-combat kill earns the grace (OSRS).
        assertTrue(KillGrace.isProtected(killer), "a low-risk single-combat kill still starts kill grace")
        assertFalse(DeathExecutor.execute(world, result))
        // N246: the kept item moves up into the slot the lost stack left.
        assertEquals(KEPT_ITEM, victim.inventory[0]?.id, "kept item must remain, sorted to the top")
        assertNull(victim.inventory[1], "lost item's slot must be cleared")
        assertTrue(victim.deathRecovery.isEmpty, "PvP deaths must not use the recovery container")
        // Audit X-12: the ground loot appears exactly once; execute() runs after the death animation (PlayerDeathAction, Void
        // order since 2026-10-04), so it spawns at once instead of waiting another 5 ticks after the victim respawned.
        verify(exactly = 0) { world.queue(any()) }
        verify(exactly = 1) { world.spawn(any<GroundItem>()) }
    }

    @Test
    fun `PvP ground loot removes only the rounded-down fifth from each lost stack`() {
        val cases = listOf(1 to 0, 4 to 0, 5 to 1, 99 to 19, 100 to 20, Int.MAX_VALUE to 429_496_729)
        for ((amount, destroyed) in cases) {
            val victim = newPlayer()
            val killer = newPlayer()
            killer.attr[BEST_KILLSTREAK_ATTR] = 5
            killer.attr[LootKeys.ENABLED] = false
            val world = victim.world
            val coins = Item(KEPT_ITEM, amount)
            victim.inventory[0] = coins
            victim.inventory[1] = Item(LOST_ITEM)
            val lost = listOf(
                DeathSlotItem(DeathContainerSource.INVENTORY, 0, coins),
                DeathSlotItem(DeathContainerSource.INVENTORY, 1, Item(LOST_ITEM)),
            )
            val risk = DeathItemRiskResult(0, emptyList(), lost)
            val start = spawnedItems.size
            assertTrue(DeathExecutor.execute(world, DeathResolutionResult(DeathContext.WILDERNESS_PVP, victim, killer, risk)))
            assertTrue(victim.inventory.isEmpty)
            val drops = spawnedItems.drop(start)
            val received = drops.single { it.item == KEPT_ITEM }.amount
            assertEquals(amount - destroyed, received)
            assertEquals(amount.toLong(), received.toLong() + destroyed)
            assertEquals(1, drops.single { it.item == LOST_ITEM }.amount)
        }
    }

    @Test
    fun `a player loot key contains the reduced stack and the protected remainder stays with the victim`() {
        val victim = newPlayer()
        val killer = newPlayer()
        killer.attr[BEST_KILLSTREAK_ATTR] = 5
        val world = victim.world
        victim.inventory[0] = Item(KEPT_ITEM, 103)
        val protected = DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(KEPT_ITEM, 3))
        val lost = protected.copy(item = Item(KEPT_ITEM, 100))
        val risk = DeathItemRiskResult(1, listOf(protected), listOf(lost))
        assertTrue(DeathExecutor.execute(world, DeathResolutionResult(DeathContext.WILDERNESS_PVP, victim, killer, risk)))
        assertEquals(3, victim.inventory.getItemCount(KEPT_ITEM))
        assertEquals(80, LootKeys.slotItems(killer, 0).single { it.id == KEPT_ITEM }.amount)
        assertTrue(spawnedItems.isEmpty())
    }

    @Test
    fun `stacks out of a pouch or weapon lose the fifth but the coins paid for broken items stay whole`() {
        val items = gg.rsmod.plugins.api.cfg.Items
        val victim = newPlayer()
        val killer = newPlayer()
        killer.attr[BEST_KILLSTREAK_ATTR] = 5
        killer.attr[LootKeys.ENABLED] = false
        val extra = DeathExecutor.ExtraPvpLoot.of(
            lost = listOf(Item(items.BRONZE_ARROW, 50)),
            converted = listOf(Item(items.DEATH_RUNE, 1_000), Item(items.COINS_995, 270_000), Item(LOST_ITEM)),
            fees = listOf(Item(items.COINS_995, 100_000)),
        )
        val risk = DeathItemRiskResult(0, emptyList(), emptyList())
        assertTrue(DeathExecutor.execute(victim.world, DeathResolutionResult(DeathContext.WILDERNESS_PVP, victim, killer, risk), extraPvpLoot = { extra }))
        val received = spawnedItems.groupBy({ it.item }, { it.amount })
        assertEquals(mapOf(items.BRONZE_ARROW to listOf(40), items.DEATH_RUNE to listOf(800), items.COINS_995 to listOf(270_000, 100_000),
            LOST_ITEM to listOf(1)), received)
    }

    @Test
    fun `a monster death leaves the full lost stack in the gravestone`() {
        val victim = newPlayer()
        val coins = Item(KEPT_ITEM, 100)
        victim.inventory[0] = coins
        val lost = DeathSlotItem(DeathContainerSource.INVENTORY, 0, coins)
        assertTrue(DeathExecutor.execute(victim.world, pvmResult(victim, lost)))
        assertEquals(100, victim.gravestone.getItemCount(KEPT_ITEM))
        assertTrue(victim.inventory.isEmpty)
    }

    /**
     * PROJECT48 S65 Sigil of the Guardian Angel (owner 22-11, choice B), dupe breaktest: the most valuable item stays with the victim,
     * the rest is the killer's exactly once, the sigil is consumed once - nothing is created, nothing is kept twice.
     */
    @Test
    fun `the guardian angel keeps the most valuable item on a PvP death and is consumed once`() {
        val angel = gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.THE_GUARDIAN_ANGEL
        val victim = newPlayer()
        val killer = newPlayer()
        killer.attr[BEST_KILLSTREAK_ATTR] = 5
        killer.attr[gg.rsmod.plugins.content.mechanics.pvp.LootKeys.ENABLED] = false
        val world = mockk<World>(relaxed = true)
        every { world.getMultiCombatChunks() } returns emptySet()
        every { world.getMultiCombatRegions() } returns emptySet()
        victim.attr[gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.ATTUNED] = angel.number.toString()
        victim.inventory[0] = Item(angel.attunedId, 1)
        victim.inventory[1] = Item(LOST_ITEM, 1)
        victim.inventory[2] = Item(KEPT_ITEM, 1)
        val value = ItemRiskValueProvider { id -> if (id == KEPT_ITEM) 1_000_000L else 1L }

        // DOOD-HOUDEN-WENS/12+16 (owner 06-12): the death reads the keep first, then the carried sigil loses its attunement and is
        // lost as a plain sigil with the other items (death.plugin.kts).
        val keep = DeathRules.guardianAngelKeep(victim, DeathContext.WILDERNESS_PVP)
        assertEquals(1, keep)
        assertEquals(listOf(angel), gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.dropCarriedAttunements(victim))
        val result = DeathResolver.resolve(victim, killer, skulled = true, valueProvider = value, guardianKeep = keep)
        assertEquals(DeathContext.WILDERNESS_PVP, result.context)
        assertEquals(setOf(angel.unattunedId, LOST_ITEM), result.itemRisk.lost.map { it.item.id }.toSet(), "the cheaper item and the sigil are lost")
        assertTrue(DeathExecutor.execute(world, result))

        val left = victim.inventory.rawItems.filterNotNull().map { it.id }
        assertEquals(listOf(KEPT_ITEM), left, "the valuable item is kept, the sigil and the lost item left")
        assertFalse(gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.has(victim, angel), "the sigil is no longer attuned")
        verify(exactly = 2) { world.spawn(any<GroundItem>()) }
        // A second death call changes nothing (no second loot, no second keep).
        assertFalse(DeathExecutor.execute(world, result))
        assertFalse(gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.consume(victim, angel))
        verify(exactly = 2) { world.spawn(any<GroundItem>()) }
        // Without the sigil the same death keeps nothing.
        victim.inventory[victim.inventory.rawItems.indexOfFirst { it == null }] = Item(LOST_ITEM, 1)
        val again = DeathResolver.resolve(victim, killer, skulled = true, valueProvider = value)
        assertEquals(2, again.itemRisk.lost.size, "a PvP death without the Guardian Angel keeps nothing")
    }

    @Test
    fun `multi-combat kill never grants grace while still counting the PvP death`() {
        val victim = newPlayer()
        val killer = newPlayer()
        killer.attr[BEST_KILLSTREAK_ATTR] = 5
        val world = mockk<World>(relaxed = true)
        every { world.getMultiCombatChunks() } returns emptySet()
        every { world.getMultiCombatRegions() } returns setOf(victim.tile.regionId)
        val result = DeathResolutionResult(
            DeathContext.WILDERNESS_PVP,
            victim,
            killer,
            DeathItemRiskResult(protectedItemCount = 0, protected = emptyList(), lost = emptyList()),
        )

        assertTrue(DeathExecutor.execute(world, result))
        assertFalse(KillGrace.isProtected(killer))
        assertFalse(DeathExecutor.execute(world, result))
    }

    @Test
    fun `repeated execute for the same death does not spawn loot twice`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        victim.inventory[0] = Item(LOST_ITEM, 1)

        val itemRisk =
            DeathItemRiskResult(
                protectedItemCount = 0,
                protected = emptyList(),
                lost = listOf(DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 1))),
            )
        val result = DeathResolutionResult(DeathContext.WILDERNESS_PVP, victim, null, itemRisk)

        val first = DeathExecutor.execute(world, result)
        val second = DeathExecutor.execute(world, result)

        assertTrue(first)
        assertFalse(second, "a second execute() for the same death must be a no-op")
        // Audit X-12: ground loot appears once (spawned directly - execute() already runs after the death animation).
        verify(exactly = 1) { world.spawn(any<GroundItem>()) }
    }

    @Test
    fun `PvM death puts the lost items in a new gravestone where the player died`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        victim.inventory[0] = Item(LOST_ITEM, 1)
        val graveTile = Tile(3210, 3210, 0)

        val result = pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 1)))

        assertTrue(DeathExecutor.execute(world, result, graveTile = graveTile))
        assertNull(victim.inventory[0], "the lost item leaves the player")
        assertEquals(1, victim.gravestone.getItemCount(LOST_ITEM))
        assertTrue(victim.deathRecovery.isEmpty, "nothing goes straight to Death's Office")
        assertEquals(graveTile, Gravestone.tile(victim))
        assertEquals(DeathsDomainConfig.OSRS.graveDurationTicks, Gravestone.ticksLeft(victim), "OSRS: 15 minutes")
        assertTrue(spawnedItems.isEmpty())
    }

    @Test
    fun `a PvM death recovers ordinary loot but destroys the loot key contents and Deadman emblem`() {
        val victim = newPlayer()
        val key = gg.rsmod.plugins.content.mechanics.pvp.LootKeys
        val keyId = key.KEY_IDS.first()
        val emblemId = gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.emblemId(1)
        victim.attr[key.SLOTS] = mutableListOf(key.encode(listOf(Item(FILLER_ITEM))))
        val lost = listOf(keyId, emblemId, LOST_ITEM).mapIndexed { slot, id ->
            val item = Item(id)
            victim.inventory[slot] = item
            DeathSlotItem(DeathContainerSource.INVENTORY, slot, item)
        }

        assertTrue(DeathExecutor.execute(victim.world, pvmResult(victim, *lost.toTypedArray())))
        assertTrue(victim.inventory.isEmpty)
        assertTrue(key.slotItems(victim, 0).isEmpty())
        assertEquals(1, victim.gravestone.getItemCount(LOST_ITEM))
        assertEquals(0, victim.gravestone.getItemCount(keyId))
        assertEquals(0, victim.gravestone.getItemCount(emblemId))
        assertTrue(victim.deathRecovery.isEmpty)
        assertTrue(spawnedItems.isEmpty())
    }

    @Test
    fun `N246 - the kept items close up at the top of the inventory in their old order`() {
        // Owner 2026-10-23: after a death the kept items stood in their old slots with gaps between them.
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        victim.inventory[2] = Item(LOST_ITEM, 1)
        victim.inventory[5] = Item(KEPT_ITEM, 7)
        victim.inventory[9] = Item(LOST_ITEM, 1)
        victim.inventory[20] = Item(FILLER_ITEM, 1)

        val result =
            pvmResult(
                victim,
                DeathSlotItem(DeathContainerSource.INVENTORY, 2, Item(LOST_ITEM, 1)),
                DeathSlotItem(DeathContainerSource.INVENTORY, 9, Item(LOST_ITEM, 1)),
            )
        assertTrue(DeathExecutor.execute(world, result))

        assertEquals(KEPT_ITEM, victim.inventory[0]?.id)
        assertEquals(7, victim.inventory[0]?.amount)
        assertEquals(FILLER_ITEM, victim.inventory[1]?.id)
        assertTrue((2 until victim.inventory.capacity).all { victim.inventory[it] == null }, "no gaps, nothing below")
    }

    @Test
    fun `a PvM death that fits neither the gravestone nor the office drops the rest as the victim's own ground item`() {
        // Audit X-03 still holds: the lost stack never stays with the player; nothing is deleted.
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        for (slot in 0 until victim.gravestone.capacity) victim.gravestone[slot] = Item(FILLER_ITEM, 1)
        victim.attr[GRAVESTONE_TILE_ATTR] = Tile(3200, 3200, 0).as30BitInteger
        fillDeathRecovery(victim, slots = 0 until victim.deathRecovery.capacity, itemId = FILLER_ITEM)
        victim.inventory[0] = Item(LOST_ITEM, 5)

        assertTrue(DeathExecutor.execute(world, pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 5)))))
        assertNull(victim.inventory[0])
        assertEquals(0, victim.gravestone.getItemCount(LOST_ITEM))
        assertEquals(0, victim.deathRecovery.getItemCount(LOST_ITEM))
        assertEquals(1, spawnedItems.count { it.item == LOST_ITEM && it.amount == 5 }, "the overflow is dropped once")
    }

    @Test
    fun `what fits neither the full gravestone nor the full office lies outside the private room the player died in`() {
        // The room is cleared after the death, with everything on its floor: the rest has to lie where a gravestone would stand.
        val victim = newPlayer()
        every { victim.tile } returns Tile(6420, 40, 0)
        for (slot in 0 until victim.gravestone.capacity) victim.gravestone[slot] = Item(FILLER_ITEM, 1)
        victim.attr[GRAVESTONE_TILE_ATTR] = Tile(3200, 3200, 0).as30BitInteger
        fillDeathRecovery(victim, slots = 0 until victim.deathRecovery.capacity, itemId = FILLER_ITEM)
        victim.inventory[0] = Item(LOST_ITEM, 1)
        val outside = Tile(1351, 10251, 0)

        val result = pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 1)))
        assertTrue(DeathExecutor.execute(mockk(relaxed = true), result, graveTile = outside))
        assertEquals(outside, spawnedItems.single { it.item == LOST_ITEM }.tile)
    }

    @Test
    fun `SPELER-20261224-34 - the worn items a death lets you keep are in the inventory afterwards`() {
        // Owner 24-12: 'doodgaan bij zulrah liet items aan terwijl ze na de inventry moesten' - as in OSRS.
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        victim.inventory[3] = Item(LOST_ITEM, 1)
        victim.equipment[0] = Item(KEPT_ITEM, 1)
        victim.equipment[3] = Item(FILLER_ITEM, 1)
        // The mock world has no plugins: nothing refuses the un-equip (the real answer of an empty PluginRepository).
        val plugins = mockk<gg.rsmod.game.plugin.PluginRepository>(relaxed = true)
        every { plugins.canUnequipSlot(any(), any()) } returns true
        val victimWorld = victim.world
        every { victimWorld.plugins } returns plugins

        mockkStatic(PLAYER_EXT)
        try {
            every { victim.refreshBonuses() } just Runs
            assertTrue(DeathExecutor.execute(world, pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 3, Item(LOST_ITEM, 1)))))
        } finally {
            unmockkStatic(PLAYER_EXT)
        }

        assertNull(victim.equipment[0], "the kept helmet is no longer worn")
        assertNull(victim.equipment[3], "the kept weapon is no longer worn")
        assertEquals(setOf(KEPT_ITEM, FILLER_ITEM), victim.inventory.rawItems.filterNotNull().map { it.id }.toSet(), "both are in the inventory")
        assertEquals(2, victim.inventory.rawItems.count { it != null }, "nothing is created or lost by the move")
    }

    @Test
    fun `SPELER-20261224-34 - a death that takes nothing leaves the worn items worn`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        victim.equipment[0] = Item(KEPT_ITEM, 1)

        assertTrue(DeathExecutor.execute(world, pvmResult(victim)))

        assertEquals(KEPT_ITEM, victim.equipment[0]?.id)
        assertTrue(victim.inventory.rawItems.all { it == null })
    }

    @Test
    fun `PvM death overflow from equipment is removed and dropped too`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        for (slot in 0 until victim.gravestone.capacity) victim.gravestone[slot] = Item(FILLER_ITEM, 1)
        victim.attr[GRAVESTONE_TILE_ATTR] = Tile(3200, 3200, 0).as30BitInteger
        fillDeathRecovery(victim, slots = 0 until victim.deathRecovery.capacity, itemId = FILLER_ITEM)
        val original = Item(LOST_ITEM, 1)
        victim.equipment[0] = original

        // Audit X-03: the equipped item leaves the player, so the bonuses are refreshed; that needs a live
        // client (varcs, interface text), which this mock player does not have.
        mockkStatic(PLAYER_EXT)
        try {
            every { victim.refreshBonuses() } just Runs
            DeathExecutor.execute(world, pvmResult(victim, DeathSlotItem(DeathContainerSource.EQUIPMENT, 0, original)))
        } finally {
            unmockkStatic(PLAYER_EXT)
        }

        assertNull(victim.equipment[0])
        assertEquals(1, spawnedItems.count { it.item == LOST_ITEM && it.amount == 1 }, "the equipped overflow is dropped once")
    }

    @Test
    fun `owner 2026-09-26 - beast-of-burden cargo goes into the gravestone on a PvM death, never to Death's Office`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        victim.inventory[0] = Item(LOST_ITEM, 1)
        var calls = 0
        DeathExecutor.execute(
            world,
            pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 1))),
            extraPvmItems = {
                calls++
                listOf(Item(FILLER_ITEM, 3))
            },
        )
        assertEquals(1, calls, "the cargo is taken exactly once, before the gravestone is filled")
        assertEquals(3, victim.gravestone.getItemCount(FILLER_ITEM))
        assertEquals(1, victim.gravestone.getItemCount(LOST_ITEM))
        assertEquals(0, victim.deathRecovery.getItemCount(FILLER_ITEM))
    }
    @Test
    fun `repeated execute for a PvM death does not move the items twice`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        victim.inventory[0] = Item(LOST_ITEM, 1)
        val result = pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 1)))

        assertTrue(DeathExecutor.execute(world, result))
        assertFalse(DeathExecutor.execute(world, result), "a second execute() for the same death must be a no-op")
        assertEquals(1, victim.gravestone.getItemCount(LOST_ITEM))
        assertTrue(spawnedItems.isEmpty())
    }

    @Test
    fun `PvM death logs the gravestone`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        val logger = mockk<LoggerService>(relaxed = true)
        victim.inventory[0] = Item(LOST_ITEM, 5)

        assertTrue(DeathExecutor.execute(world, pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 5))), logger = logger))
        assertEquals(5, victim.gravestone.getItemCount(LOST_ITEM), "the full stack is in the gravestone")
        verify(exactly = 0) { world.spawn(any<GroundItem>()) }
        verify(exactly = 1) { logger.logDeathRecoveryCreated(victim, 1, any(), any()) }
    }

    @Test
    fun `a second PvM death adds to the existing gravestone at its old place and leaves the office alone`() {
        val victim = newPlayer()
        val world = mockk<World>(relaxed = true)
        val oldTile = Tile(3000, 3000, 0)
        victim.gravestone[0] = Item(FILLER_ITEM, 1)
        victim.attr[GRAVESTONE_TILE_ATTR] = oldTile.as30BitInteger
        victim.attr[GRAVESTONE_TICKS_ATTR] = 10
        victim.deathRecovery[0] = Item(KEPT_ITEM, 7)
        victim.inventory[0] = Item(LOST_ITEM, 1)

        val result = pvmResult(victim, DeathSlotItem(DeathContainerSource.INVENTORY, 0, Item(LOST_ITEM, 1)))
        assertTrue(DeathExecutor.execute(world, result, graveTile = Tile(3300, 3300, 0)))
        assertEquals(oldTile, Gravestone.tile(victim), "OSRS: new items go to the existing gravestone at its original location")
        assertEquals(1, victim.gravestone.getItemCount(FILLER_ITEM))
        assertEquals(1, victim.gravestone.getItemCount(LOST_ITEM))
        assertEquals(DeathsDomainConfig.OSRS.graveDurationTicks, Gravestone.ticksLeft(victim), "the timer is refreshed when the contents change")
        assertEquals(7, victim.deathRecovery.getItemCount(KEPT_ITEM), "Death keeps his items without a time limit")
        assertTrue(victim.attr[DeathExecutor.LAST_DEPOSIT]!!.addedToPrevious)
    }

    private fun pvmResult(
        victim: Player,
        vararg lost: DeathSlotItem,
    ) = DeathResolutionResult(DeathContext.PVM_SAFE, victim, null, DeathItemRiskResult(protectedItemCount = 0, protected = emptyList(), lost = lost.toList()))

    /** Every ground item spawned through a [newPlayer]'s world in the current test (JUnit: one instance per test). */
    private val spawnedItems = mutableListOf<GroundItem>()

    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.tile } returns Tile(3200, 3200, 0)
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { player.deathRecovery } returns ItemContainer(DEFINITIONS, DEATH_RECOVERY_KEY)
        every { player.gravestone } returns ItemContainer(DEFINITIONS, GRAVESTONE_KEY)
        // Audit D-09: the recovery fee values the lost items through the victim's world definitions. Ground items the
        // victim's world spawns are collected in [spawnedItems]: a mockk verify through victim.world would also count
        // every getWorld() call (spawn + fee lookup), so the drops are counted directly instead.
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        // The gravestone fee is priced by the Grand Exchange guide price; no exchange service in a unit test (seed prices).
        every { world.getService(gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService::class.java, any()) } returns null
        every { world.spawn(any<GroundItem>()) } answers { spawnedItems.add(firstArg()) }
        every { player.world } returns world
        return player
    }

    /**
     * Pre-fills [player]'s death-recovery container directly by slot (not via
     * `add`), simulating an unreclaimed prior death's recovery batch, so a
     * new death's capacity-viability check has to contend with a
     * near-full/full container. [itemId] is non-stackable, so each slot holds
     * its own independent stack regardless of how many slots are filled.
     */
    private fun fillDeathRecovery(
        player: Player,
        slots: IntRange,
        itemId: Int,
    ) {
        for (slot in slots) {
            player.deathRecovery[slot] = Item(itemId, 1)
        }
    }

    companion object {
        private const val PLAYER_EXT = "gg.rsmod.plugins.api.ext.PlayerExtKt"
        private const val LOST_ITEM = 4151
        private const val KEPT_ITEM = 995

        /** A distinct non-stackable item used only to occupy recovery slots as filler. */
        private const val FILLER_ITEM = 1277

        private val DEFINITIONS = DefinitionSet()
        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            // PvP deaths reach DeadmanEmblem/ValidPkKill, which persist state and an audit log: never into the plugins' data dir.
            gg.rsmod.plugins.content.mechanics.pvp.ValidPkKill.dataDir = java.nio.file.Files.createTempDirectory("death-test").toFile()
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            DEFINITIONS.loadAll(store)
            assertNotEquals(DEFINITIONS.getCount(ItemDef::class.java), 0)
        }
    }
}
