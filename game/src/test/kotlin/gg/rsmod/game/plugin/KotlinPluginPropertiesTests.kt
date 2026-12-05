package gg.rsmod.game.plugin

import gg.rsmod.game.Server
import gg.rsmod.game.model.World
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertNull

/**
 * STARTER-KIT-CONFIG (02-12): a plugin whose config file (plugins/configs/<name>.json) is missing never gets [KotlinPlugin.load_metadata]
 * with properties. Reading a property then threw (lateinit 'properties' never initialised) and crashed the login hook of
 * starter_kit.plugin.kts for every new account. Now it reads as "not set".
 */
class KotlinPluginPropertiesTests {
    private class Bare(r: PluginRepository, w: World, s: Server) : KotlinPlugin(r, w, s)

    @Test
    fun `a plugin without its config file reads every property as null instead of crashing`() {
        val world = mockk<World>(relaxed = true)
        val plugin = Bare(PluginRepository(world), world, mockk(relaxed = true))
        assertNull(plugin.getProperty<String>("inventory_item_0"))
        assertNull(plugin.getProperty<Int>("inventory_amount_0"))
    }
}
