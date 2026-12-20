package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SPELER-20261220-7: the POH Varrock Portal's Toggle (OSRS Wiki 'Varrock Portal') and its Enter following the same choice. */
class PohPortalsTests {
    @Test
    fun `toggle needs the medium Varrock diary`() {
        val p = BacklogBundleWorld.player()
        p.tile = Tile(3213, 3428)
        PohPortals.toggleVarrock(p)
        assertTrue(p.attr[DiaryItems.VARROCK_GE] != true, "no diary = no toggle")
    }

    @Test
    fun `portal enter and toggle are wired`() {
        val house = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh/player_house.plugin.kts").readText()
        assertTrue("on_obj_option(obj = PlayerHouse.VARROCK_PORTAL, option = 2)" in house)
        assertTrue("DiaryItems.varrockToGe(player)) PohPortals.GE_AREA" in house)
        val spells = File("src/main/kotlin/gg/rsmod/plugins/content/magic/teleports/teleport_spells.plugin.kts").readText()
        assertTrue("Area(3161, 3474, 3168, 3481)" in spells, "GE_AREA is the spell's own Grand Exchange landing")
        assertEquals(gg.rsmod.game.model.Area(3161, 3474, 3168, 3481).toString(), PohPortals.GE_AREA.toString())
    }
}
