package gg.rsmod.game.service.game

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.util.ServerProperties
import io.mockk.mockk
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20261227-13/-14 (owner 2026-12-27): a weapon without a type in items.yml was fought with as bare hands. */
class WeaponTypeTests {
    private val world: World by lazy {
        val world = World(mockk<GameContext>(relaxed = true), mockk<DevContext>(relaxed = true))
        world.filestore = CacheLibrary(Paths.get("..", "data", "cache").toFile().toString())
        world.definitions.loadAll(world.filestore)
        ItemMetadataService().init(mockk(relaxed = true), world, ServerProperties().loadMap(mapOf("path" to Paths.get("..", "data", "cfg", "items.yml").toString())))
        world
    }

    private fun def(id: Int) = world.definitions.get(ItemDef::class.java, id)

    @Test
    fun `every staff of light is a bladed staff and the Armadyl battlestaff a staff`() {
        listOf(15486, 22207, 22209, 22211, 22213).forEach {
            assertEquals(26, def(it).weaponType, "$it")
            assertEquals(4, def(it).attackSpeed, "$it")
        }
        assertEquals(1, def(21777).weaponType)
        assertEquals(5, def(21777).attackSpeed)
        // The recoloured whips and vine whips are whips.
        (listOf(4151) + (15441..15444) + (21371..21375)).forEach { assertEquals(11, def(it).weaponType, "$it") }
    }

    @Test
    fun `no weapon that can be wielded fights as bare hands`() {
        val bare =
            (0 until world.definitions.getCount(ItemDef::class.java)).map { def(it) }
                .filter { it.equipSlot == 3 && it.weaponType == -1 && it.params.containsKey(686) && it.inventoryMenu.any { op -> op == "Wield" || op == "Wear" } }
                .map { "${it.id} ${it.name}" }
        // Easter and event toys with styles of their own, and thrown weapons without a projectile; none of them is handed out.
        assertEquals(emptyList(), bare.filterNot { it.substringBefore(' ').toInt() in setOf(15438, 15485, 21340, 21364, 21365, 21581) })
    }

    @Test
    fun `a type of our own stays`() {
        // OSRS imports and the sling have their own type in items.yml.
        assertEquals(24, def(19830).weaponType)
        assertEquals(12, def(15507).weaponType)
    }
}
