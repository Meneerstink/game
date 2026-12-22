package gg.rsmod.plugins.content.areas.draynor

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals

/** AREA-1695-5465-1812: which altar markers the guild's map table shows for the item used on it. */
class RunecraftingGuildTests {
    private val marked = setOf(Items.AIR_TALISMAN, Items.WATER_TALISMAN, Items.EARTH_TALISMAN, Items.FIRE_TALISMAN, Items.CHAOS_TALISMAN)

    @Test
    fun `a talisman shows its own altar, the elemental four and the omni-talisman all`() {
        assertEquals(emptySet(), RunecraftingGuild.shown(null, marked))
        assertEquals(setOf(Items.CHAOS_TALISMAN), RunecraftingGuild.shown(Items.CHAOS_TALISMAN, marked))
        assertEquals(marked - Items.CHAOS_TALISMAN, RunecraftingGuild.shown(Items.ELEMENTAL_TALISMAN, marked))
        assertEquals(marked, RunecraftingGuild.shown(Items.OMNITALISMAN, marked))
        assertEquals(emptySet(), RunecraftingGuild.shown(Items.COINS_995, marked))
    }
}
