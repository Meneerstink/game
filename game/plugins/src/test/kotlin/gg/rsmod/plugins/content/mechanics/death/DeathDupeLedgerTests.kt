package gg.rsmod.plugins.content.mechanics.death

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.DEATH_RECOVERY_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.GRAVESTONE_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.refreshBonuses
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import gg.rsmod.plugins.content.mechanics.pvp.BEST_KILLSTREAK_ATTR
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DOOD-HOUDEN-WENS A3 (nachtrun 06-12, owner: 'alleen live als ALLE dood- en dupe-tests groen'): the dupe ledger of a death over BOTH
 * players. Every item the victim carried, counted per id before the death, is afterwards found exactly once: with the victim
 * (inventory, equipment, bank), in his gravestone or Death's Office, or on the ground (the killer's loot / the grave's tile). Nothing
 * is created, nothing is kept twice, and a second execute of the same death changes nothing. Only the fifth of a PvP stack vanishes. Runs through the real resolver (the
 * owner's keep rules: pets, trinkets, kits, the Deadman's skull always kept; sigils lost) and the real executor.
 */
class DeathDupeLedgerTests {
    private val spawned = mutableListOf<GroundItem>()

    private fun carried(victim: Player) {
        victim.inventory[0] = Item(Items.ABYSSAL_WHIP)
        victim.inventory[1] = Item(Items.COINS_995, 50_000)
        victim.inventory[2] = Item(gg.rsmod.plugins.content.skills.summoning.Pets.baseItem("Beef")!!)
        victim.inventory[3] = Item(24236) // burden trinket
        victim.inventory[4] = Item(gg.rsmod.plugins.content.items.osrs.OrnamentKitRules.KITS.first())
        victim.inventory[5] = Item(Items.DEADMANS_SKULL)
        victim.inventory[6] = Item(Sigil.CONSISTENCY.unattunedId)
        victim.inventory[7] = Item(Items.DRAGON_DAGGER)
        victim.inventory[8] = Item(Items.RUNE_PLATEBODY)
        victim.inventory[9] = Item(Items.SHARK, 1)
        victim.equipment[3] = Item(Items.DRAGON_SCIMITAR)
        victim.bank[0] = Item(Items.ABYSSAL_WHIP)
    }

    /** Every place the victim's items can be after the death, counted per item id (ground = all spawned stacks). */
    private fun ledger(victim: Player, killer: Player?): Map<Int, Long> {
        val total = HashMap<Int, Long>()
        fun count(items: Iterable<Item?>) = items.filterNotNull().forEach { total.merge(it.id, it.amount.toLong(), Long::plus) }
        count(victim.inventory.rawItems.asList())
        count(victim.equipment.rawItems.asList())
        count(victim.bank.rawItems.asList())
        count(victim.gravestone.rawItems.asList())
        count(victim.deathRecovery.rawItems.asList())
        if (killer != null) {
            count(killer.inventory.rawItems.asList())
            count(killer.bank.rawItems.asList())
        }
        spawned.forEach { total.merge(it.item, it.amount.toLong(), Long::plus) }
        return total
    }

    private fun run(context: DeathContext, skulled: Boolean) {
        spawned.clear()
        val victim = newPlayer()
        val killer = if (context == DeathContext.WILDERNESS_PVP) newPlayer() else null
        killer?.attr?.set(BEST_KILLSTREAK_ATTR, 5)
        killer?.attr?.set(gg.rsmod.plugins.content.mechanics.pvp.LootKeys.ENABLED, false)
        carried(victim)
        val before = ledger(victim, killer)
        val value = ItemRiskValueProvider { id -> DEFINITIONS.getNullable(ItemDef::class.java, id)?.cost?.toLong() ?: 1L }
        val result = DeathResolver.resolve(victim, killer, skulled = skulled, valueProvider = value, contextOverride = context, guardianKeep = 0)
        // The equipped item leaves the player, so the bonuses are refreshed: that needs a live client (DeathExecutorTests X-03).
        io.mockk.mockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")
        try {
            every { victim.refreshBonuses() } returns Unit
            assertTrue(DeathExecutor.execute(victim.world, result), "$context: the death runs")
        } finally {
            io.mockk.unmockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")
        }
        // Wilderness PvP destroys consumables (OSRS: food is not dropped for the killer) - the only allowed loss.
        val destroyed = if (context == DeathContext.WILDERNESS_PVP) setOf(Items.SHARK) else emptySet()
        val after = ledger(victim, killer)
        for ((id, amount) in before) {
            val now = after[id] ?: 0L
            if (id in destroyed) {
                assertTrue(now <= amount, "$context: item $id never grows ($amount -> $now)")
            } else {
                // PVP-STAPELS-80-3012 (owner 30-12): one fifth of a stack lost to a player is gone, rounded down; one of a thing stays one.
                val lost = amount - victim.inventory.getItemCount(id)
                val gone = if (context == DeathContext.WILDERNESS_PVP && id == Items.COINS_995) lost * 20 / 100 else 0L
                if (gone > 0) assertEquals(10_000L, gone, "the 50,000 coins of a skulled victim are all lost")
                assertEquals(amount - gone, now, "$context skulled=$skulled: item $id exactly once after the death (ledger both players)")
            }
        }
        assertTrue(after.keys.all { it in before.keys || it == Items.COINS_995 }, "$context: no new items appear: ${after.keys - before.keys}")
        // DOOD-HOUDEN-WENS: the always-kept kinds stay with the victim himself.
        val withVictim = victim.inventory.rawItems.filterNotNull().map { it.id }.toSet()
        assertTrue(withVictim.containsAll(listOf(24236, Items.DEADMANS_SKULL)), "$context: trinket + skull stay with the victim: $withVictim")
        // A second execute of the same death changes nothing (no second loot, no second keep).
        val snapshot = ledger(victim, killer)
        assertFalse(DeathExecutor.execute(victim.world, result))
        assertEquals(snapshot, ledger(victim, killer), "$context: a repeated execute changes nothing")
    }

    @Test
    fun `monster death unskulled - every item exactly once`() = run(DeathContext.PVM_SAFE, skulled = false)

    @Test
    fun `monster death skulled - every item exactly once`() = run(DeathContext.PVM_SAFE, skulled = true)

    @Test
    fun `PvP death - every item exactly once over victim, killer and the ground`() = run(DeathContext.WILDERNESS_PVP, skulled = true)

    @Test
    fun `an attuned sigil carried into a death leaves once as a plain sigil`() {
        spawned.clear()
        val victim = newPlayer()
        victim.attr[Sigils.ATTUNED] = Sigil.CONSISTENCY.number.toString()
        victim.inventory[0] = Item(Sigil.CONSISTENCY.attunedId)
        assertEquals(listOf(Sigil.CONSISTENCY), Sigils.dropCarriedAttunements(victim))
        assertEquals(Sigil.CONSISTENCY.unattunedId, victim.inventory[0]?.id, "the same slot, now the plain sigil")
        assertEquals(1, victim.inventory.rawItems.count { it != null })
        assertTrue(Sigils.dropCarriedAttunements(victim).isEmpty(), "a second call changes nothing")
    }

    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.tile } returns Tile(3200, 3200, 0)
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { player.bank } returns ItemContainer(DEFINITIONS, BANK_KEY)
        every { player.deathRecovery } returns ItemContainer(DEFINITIONS, DEATH_RECOVERY_KEY)
        every { player.gravestone } returns ItemContainer(DEFINITIONS, GRAVESTONE_KEY)
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        every { world.getService(gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService::class.java, any()) } returns null
        every { world.getMultiCombatChunks() } returns emptySet()
        every { world.getMultiCombatRegions() } returns emptySet()
        every { world.spawn(any<GroundItem>()) } answers { spawned.add(firstArg()) }
        every { player.world } returns world
        return player
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun load() {
            gg.rsmod.plugins.content.mechanics.pvp.ValidPkKill.dataDir = java.nio.file.Files.createTempDirectory("death-dupe").toFile()
            DEFINITIONS.loadAll(CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toString()))
            // The server sets tradeable from data/cfg/items.yml (ItemMetadataService), not from the cache.
            var id = -1
            File("../../data/cfg/items.yml").forEachLine { line ->
                if (line.startsWith("- id: ")) {
                    id = line.removePrefix("- id: ").trim().toIntOrNull() ?: -1
                } else if (line.startsWith("  tradeable: ") && id >= 0) {
                    DEFINITIONS.getNullable(ItemDef::class.java, id)?.tradeable = line.endsWith("true")
                }
            }
            val dir = Paths.get("..", "..", "data", "cfg", "pets").toFile()
            gg.rsmod.plugins.content.skills.summoning.Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"), File(dir, "pets_667.tsv"))
        }
    }
}
