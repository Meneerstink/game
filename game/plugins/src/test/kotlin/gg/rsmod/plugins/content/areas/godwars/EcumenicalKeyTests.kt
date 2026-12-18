package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.plugins.api.cfg.Items
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * AANVUL-GWD-NEX-MA-1512/10: Ecumenical key (Zenyte GodwarsBossDoorObject.pay, EcumenicalKeyFloorItemPlugin,
 * EcunemincalKeyShardItemAction, NexDropTable.kt:142).
 */
class EcumenicalKeyTests {
    @Test
    fun `door uses the kill count first and the key only when the kills are short`() {
        assertEquals(true, EcumenicalKey.payWithKills(killCount = 40, hasKey = true, required = 40))
        assertEquals(true, EcumenicalKey.payWithKills(killCount = 55, hasKey = false, required = 40))
        assertEquals(false, EcumenicalKey.payWithKills(killCount = 39, hasKey = true, required = 40))
        assertEquals(false, EcumenicalKey.payWithKills(killCount = 0, hasKey = true, required = 40))
        assertNull(EcumenicalKey.payWithKills(killCount = 39, hasKey = false, required = 40))
    }

    @Test
    fun `holding limit is 3, 4 after the medium and 5 after the hard Wilderness Diary`() {
        assertEquals(3, EcumenicalKey.maxHeld(0))
        assertEquals(3, EcumenicalKey.maxHeld(1))
        assertEquals(4, EcumenicalKey.maxHeld(2))
        assertEquals(5, EcumenicalKey.maxHeld(3))
        assertEquals(5, EcumenicalKey.maxHeld(4))
        assertEquals("You can only own up to 3 ecumenical keys at any given time.", EcumenicalKey.msgTooMany(3))
    }

    @Test
    fun `imported ids, 50 shards per key and the Zenyte door text`() {
        assertEquals(25848, Items.ECUMENICAL_KEY)
        assertEquals(25849, Items.ECUMENICAL_KEY_SHARD)
        assertEquals(50, EcumenicalKey.SHARDS_PER_KEY)
        assertEquals("The door devours the ecumenical key.", EcumenicalKey.MSG_DEVOURS_KEY)
        val yml = File("../../data/cfg/items.yml").readText()
        assertTrue("- id: 25848\n  name: \"Ecumenical key\"" in yml.replace("\r\n", "\n"))
        assertTrue("- id: 25849\n  name: \"Ecumenical key shard\"" in yml.replace("\r\n", "\n"))
    }

    @Test
    fun `boss doors and the private chamber pay through the key rule, Nex drops shards from the nothing tail`() {
        val door = File("src/main/kotlin/gg/rsmod/plugins/content/areas/godwars/godwars_dungeon.plugin.kts").readText()
        assertEquals(2, Regex("EcumenicalKey\\.canEnter\\(player, god, GodWarsPrivateChambers\\.ESSENCE\\)").findAll(door).count())
        assertTrue("EcumenicalKey.pay(player, god, GodWarsPrivateChambers.ESSENCE)" in door)
        val chamber = File("src/main/kotlin/gg/rsmod/plugins/content/areas/godwars/GodWarsPrivateChambers.kt").readText()
        assertTrue("EcumenicalKey.canEnter(player, god, ESSENCE)" in chamber && "EcumenicalKey.pay(player, god, ESSENCE)" in chamber)
        val nex = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/godwars/nex.plugin.kts").readText()
        assertTrue("EcumenicalKey.SHARD, quantityRange = 6..39, slots = 300)" in nex)
        assertTrue("nothing(185)" in nex)
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/areas/godwars/ecumenical_key.plugin.kts").readText()
        assertTrue("set_ground_item_condition(EcumenicalKey.KEY)" in plugin)
        assertTrue("on_item_option(item = EcumenicalKey.SHARD, option = \"Combine\")" in plugin)
    }
}
