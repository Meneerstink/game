package gg.rsmod.plugins.content.areas.deathsoffice

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.*
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.death.*
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.*

/**
 * DOOD-HOUDEN-WENS/10+14+15 (owner 06-12): a gravestone that runs out drops its tradeable items on its own tile for everyone; an
 * untradeable item goes to Death's Office; the time a player was logged out counts. Dupe breaktest: every stack leaves exactly once.
 */
class GraveExpireTests {
    private val graveTile = Tile(3113, 9841)

    @Test
    fun `an expired gravestone drops tradeables for everyone at its tile and sends untradeables to Death's Office`() {
        val (p, spawned) = player()
        val untradeable = untradeableId()
        p.gravestone[0] = Item(Items.ABYSSAL_WHIP)
        p.gravestone[1] = Item(Items.COINS_995, 12_345)
        p.gravestone[2] = Item(untradeable)
        assertTrue(Gravestone.expire(p))
        assertFalse(Gravestone.exists(p))
        assertTrue(p.gravestone.isEmpty, "every stack left the gravestone")
        assertEquals(setOf(Items.ABYSSAL_WHIP to 1, Items.COINS_995 to 12_345), spawned.map { it.item to it.amount }.toSet())
        spawned.forEach {
            assertEquals(graveTile, it.tile, "at the gravestone tile")
            assertTrue(it.isPublic(), "public: everyone can take it")
        }
        assertEquals(1, p.deathRecovery.getItemCount(untradeable), "untradeable to Death's Office, once")
        assertEquals(0, spawned.count { it.item == untradeable })
    }

    @Test
    fun `the online timer runs while idle and the expiry happens once`() {
        val (p, spawned) = player()
        p.gravestone[0] = Item(Items.ABYSSAL_WHIP)
        p.attr[GRAVESTONE_TICKS_ATTR] = 2
        assertFalse(Gravestone.tick(p, active = true))
        assertTrue(Gravestone.tick(p, active = true))
        assertFalse(Gravestone.tick(p, active = true), "a gone gravestone does nothing")
        assertEquals(1, spawned.size)
    }

    @Test
    fun `logged-out time counts - partly, and past the end`() {
        val (p, spawned) = player()
        p.gravestone[0] = Item(Items.ABYSSAL_WHIP)
        p.attr[GRAVESTONE_TICKS_ATTR] = 1500
        assertFalse(Gravestone.catchUpOffline(p, 60_000L))
        assertEquals(1400, Gravestone.ticksLeft(p), "one minute = 100 ticks")
        assertTrue(spawned.isEmpty())
        assertTrue(Gravestone.catchUpOffline(p, 15 * 60_000L))
        assertFalse(Gravestone.exists(p))
        assertEquals(listOf(Items.ABYSSAL_WHIP), spawned.map { it.item })
        assertFalse(Gravestone.catchUpOffline(p, 15 * 60_000L), "nothing left to drop")
        assertEquals(1, spawned.size)
    }

    @Test
    fun `dupe check - with Death's Office full the untradeable falls as the owner's own ground item, never in both places`() {
        val (p, spawned) = player()
        val untradeable = untradeableId()
        for (slot in 0 until p.deathRecovery.capacity) p.deathRecovery[slot] = Item(Items.ABYSSAL_WHIP)
        p.gravestone[0] = Item(untradeable)
        p.gravestone[1] = Item(Items.COINS_995, 500)
        assertTrue(Gravestone.expire(p))
        assertTrue(p.gravestone.isEmpty)
        assertEquals(0, p.deathRecovery.getItemCount(untradeable), "office full: not stored")
        val own = spawned.filter { it.item == untradeable }
        assertEquals(1, own.size, "exactly one ground stack of the untradeable")
        assertFalse(own.single().isPublic(), "the untradeable stays the owner's own ground item")
        assertEquals(1, spawned.count { it.item == Items.COINS_995 && it.amount == 500 }, "coins once, public")
        assertEquals(2, spawned.size, "nothing else appeared")
    }

    private fun untradeableId(): Int =
        (20_000 until 30_000).first {
            val def = DEFINITIONS.getNullable(ItemDef::class.java, it)
            def != null && !def.tradeable && !def.noted && def.name.isNotBlank() && def.name != "null"
        }

    private fun player(): Pair<Player, MutableList<GroundItem>> {
        val p = mockk<Player>(relaxed = true)
        val world = mockk<World>(relaxed = true)
        val spawned = mutableListOf<GroundItem>()
        val ground = slot<GroundItem>()
        every { world.definitions } returns DEFINITIONS
        every { world.spawn(capture(ground)) } answers { spawned += ground.captured }
        every { p.world } returns world
        every { p.tile } returns Tile(3200, 3200)
        every { p.attr } returns AttributeMap()
        every { p.deathRecovery } returns ItemContainer(DEFINITIONS, DEATH_RECOVERY_KEY)
        every { p.gravestone } returns ItemContainer(DEFINITIONS, GRAVESTONE_KEY)
        every { p.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { p.bank } returns ItemContainer(DEFINITIONS, BANK_KEY)
        p.attr[GRAVESTONE_TILE_ATTR] = graveTile.as30BitInteger
        p.attr[GRAVESTONE_TICKS_ATTR] = 1500
        return p to spawned
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toString()))
            // The server sets tradeable from data/cfg/items.yml (ItemMetadataService), not from the cache.
            var id = -1
            java.io.File("../../data/cfg/items.yml").forEachLine { line ->
                if (line.startsWith("- id: ")) {
                    id = line.removePrefix("- id: ").trim().toIntOrNull() ?: -1
                } else if (line.startsWith("  tradeable: ") && id >= 0) {
                    DEFINITIONS.getNullable(ItemDef::class.java, id)?.tradeable = line.endsWith("true")
                }
            }
        }
    }
}
