package gg.rsmod.plugins.content.npcs.bulk

import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.ext.NPC_STRENGTH_BONUS_INDEX
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Audit 30-12: the table that puts the OSRS Wiki values over our monster definitions. */
class OsrsNpcStatsTests {
    private val rows = OsrsNpcStats.load(File("../../data/cfg/npcs/osrs-stats.tsv"))

    private fun row(id: Int) = rows.single { it.id == id }.values

    @Test
    fun `every row is one npc with known fields`() {
        assertTrue(rows.size > 400)
        assertEquals(rows.size, rows.map { it.id }.toSet().size)
        rows.forEach { row ->
            assertTrue(row.values.isNotEmpty() && OsrsNpcStats.KEYS.containsAll(row.values.keys), row.toString())
            row.values["hitpoints"]?.let { assertTrue(it > 0, row.toString()) }
            row.values["speed"]?.let { assertTrue(it in 1..10, row.toString()) }
            row.values["respawn"]?.let { assertTrue(it in 5..500, row.toString()) }
        }
    }

    @Test
    fun `the monks of Zamorak and the Corporeal Beast have the numbers of OSRS`() {
        assertEquals(10, row(189)["hitpoints"])
        assertEquals(20, row(188)["hitpoints"])
        assertEquals(mapOf("stab" to 25, "slash" to 200, "crush" to 100, "magicDefence" to 150, "rangedDefence" to 230), row(8133))
    }

    @Test
    fun `the blows land with the style and the maximum of OSRS`() {
        val attacks = File("../../data/cfg/npcs/npc-attacks.json").readText()
        fun max(id: Int) = Regex(""""id":$id,"name".*?"max":(\d+)""").find(attacks)!!.groupValues[1].toInt()
        assertEquals(40, max(184)) // a level 26 pirate could only hit 0
        assertEquals(130, max(8324)) // Elite Black Knight: 13, was 4
        assertEquals(100, max(6285)) // Warped terrorbird: 10, was 3
        val def = OsrsNpcStats.apply(NpcCombatDef.DEFAULT, mapOf("style" to 2, "aggro" to 4, "slayerLevel" to 83, "slayerXp" to 16))
        assertEquals(StyleType.CRUSH, def.attackStyleType)
        assertEquals(4, def.aggressiveRadius)
        assertEquals(83, def.slayerReq)
        assertEquals(16.0, def.slayerXp)
        assertEquals(83, row(6231)["slayerLevel"])
    }

    @Test
    fun `only the named fields change`() {
        val def = NpcCombatDef.DEFAULT.copy(lifepoints = 400, stats = listOf(38, 38, 42, 40, 1), attackAnimation = 422)
        val out = OsrsNpcStats.apply(def, mapOf("hitpoints" to 10, "defence" to 12, "slash" to 7, "strengthBonus" to 5, "respawn" to 25))
        assertEquals(10, out.lifepoints) // hitpoints are 1:1 since NpcCombatDsl; the first version gave ten times as many
        assertEquals(listOf(38, 38, 12, 40, 1), out.stats)
        assertEquals(7, out.bonuses[BonusSlot.DEFENCE_SLASH.id])
        assertEquals(5, out.bonuses[NPC_STRENGTH_BONUS_INDEX])
        assertEquals(0, out.bonuses[BonusSlot.DEFENCE_STAB.id])
        assertEquals(422, out.attackAnimation)
        assertEquals(def, OsrsNpcStats.apply(def.copy(bonuses = emptyList()), emptyMap()).copy(bonuses = def.bonuses))
    }

    @Test
    fun `the old crystal bows shoot with their own strength`() {
        val items = File("../../data/cfg/items.yml").readText()
        fun strength(id: Int) = Regex("""(?s)- id: $id\r?\n.*?ranged_strength: (-?\d+)""").find(items)!!.groupValues[1].toInt()
        assertEquals(70, strength(4212))
        assertEquals((0..9).map { 70 - 2 * it }, (4214..4223).map(::strength))
    }

    private fun item(id: Int) = Regex("""(?s)- id: $id\r?\n(.*?)(?=\n- id: )""").find(File("../../data/cfg/items.yml").readText())!!.groupValues[1]

    @Test
    fun `reward lamps cannot be traded and gear asks for its level`() {
        // the Experience lamp and the Combat lamp of the quests were the only reward lamps that could be sold to another account
        for (lamp in listOf(15389, 15390, 18782, 21512)) assertTrue("tradeable: false" in item(lamp), "$lamp")
        for ((id, skill, level) in listOf(Triple(23811, 4, 60), Triple(10499, 4, 50), Triple(22740, 1, 70), Triple(25003, 16, 50))) {
            assertTrue(Regex("""- skill: $skill\r?\n\s+level: $level""").containsMatchIn(item(id)), "$id")
        }
    }
}
