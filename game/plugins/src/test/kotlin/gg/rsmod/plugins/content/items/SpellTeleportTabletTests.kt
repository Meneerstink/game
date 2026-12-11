package gg.rsmod.plugins.content.items

import gg.rsmod.game.model.Area
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.content.magic.teleports.TeleportSpell
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * SPELER-20261205-19/09 ('zoek uit welke teleport tablets wij nog meer missen'): the OSRS Ancient (12775-12782) and Lunar (24949-24963)
 * teleport tablets, imported as 25726-25741 (OsrsItemImportTool "p48-spell-tabs", tx-20261206-142757). Each is a tradeable item and its
 * Break uses the documented OSRS destination. Most tablets share a landing area with the existing spell.
 */
class SpellTeleportTabletTests {
    private val tablets =
        mapOf(
            Items.ANNAKARL_TELEPORT_TABLET to ("Annakarl teleport" to "ANNAKARL"),
            Items.CARRALLANGER_TELEPORT_TABLET to ("Carrallanger teleport" to "CARRALLANGAR"),
            Items.DAREEYAK_TELEPORT_TABLET to ("Dareeyak teleport" to "DAREEYAK"),
            Items.GHORROCK_TELEPORT_TABLET to ("Ghorrock teleport" to "GHORROCK"),
            Items.KHARYRLL_TELEPORT_TABLET to ("Kharyrll teleport" to "KHARYRLL"),
            Items.LASSAR_TELEPORT_TABLET to ("Lassar teleport" to "LASSAR"),
            Items.PADDEWWA_TELEPORT_TABLET to ("Paddewwa teleport" to "PADDEWWA"),
            Items.SENNTISTEN_TELEPORT_TABLET to ("Senntisten teleport" to "SENNTISTEN"),
            Items.MOONCLAN_TELEPORT_TABLET to ("Moonclan teleport" to "MOONCLAN"),
            Items.OURANIA_TELEPORT_TABLET to ("Ourania teleport" to "OURANIA"),
            Items.WATERBIRTH_TELEPORT_TABLET to ("Waterbirth teleport" to "WATERBIRTH"),
            Items.BARBARIAN_TELEPORT_TABLET to ("Barbarian teleport" to "BARBARIAN"),
            Items.KHAZARD_TELEPORT_TABLET to ("Khazard teleport" to "KHAZARD"),
            Items.FISHING_GUILD_TELEPORT_TABLET to ("Fishing guild teleport" to "FISHING_GUILD"),
            Items.CATHERBY_TELEPORT_TABLET to ("Catherby teleport" to "CATHERBY"),
            Items.ICE_PLATEAU_TELEPORT_TABLET to ("Ice plateau teleport" to "ICE_PLATEAU"),
        )

    @Test
    fun `items yml has every Ancient and Lunar tablet as a tradeable item`() {
        val lines = File("../../data/cfg/items.yml").readLines()
        for ((id, v) in tablets) {
            val at = lines.indexOfFirst { it.trim() == "- id: $id" }
            assertTrue(at >= 0, "no items.yml row for $id (${v.first})")
            assertEquals(v.first, lines[at + 1].substringAfter("name:").trim().trim('"'))
            assertEquals("true", lines[at + 3].substringAfter("tradeable:").trim(), "${v.first} must be tradeable (GE)")
        }
    }

    @Test
    fun `Break on tablets with an existing matching landing area uses the spell destination`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/teletabs/teleport_tab.plugin.kts").readText()
        val consts = File("src/main/kotlin/gg/rsmod/plugins/api/cfg/Items.kt").readText()
        val separateLandings = setOf(Items.ANNAKARL_TELEPORT_TABLET, Items.CARRALLANGER_TELEPORT_TABLET, Items.ICE_PLATEAU_TELEPORT_TABLET)
        for ((id, v) in tablets) {
            if (id in separateLandings) continue
            val name = Regex("""const val (\w+) = $id\b""").find(consts)?.groupValues?.get(1)
            assertTrue(name != null, "no Items constant for $id")
            assertTrue(
                Regex("""Items\.$name to TeleportSpell\.${v.second}\.endArea""").containsMatchIn(src),
                "teleport_tab.plugin.kts must map Items.$name to TeleportSpell.${v.second}.endArea",
            )
            assertTrue(TeleportSpell.valueOf(v.second).endArea != null)
        }
    }

    @Test
    fun `every Wilderness tablet lands near its OSRS map pin on the surface`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/teletabs/teleport_tab.plugin.kts").readText()
        val destinations = mapOf(
            "ANNAKARL_TELEPORT_TABLET" to (Tile(3288, 3886) to 46),
            "CARRALLANGER_TELEPORT_TABLET" to (Tile(3158, 3666) to 19),
            "DAREEYAK_TELEPORT_TABLET" to (Tile(2968, 3696) to 23),
            "GHORROCK_TELEPORT_TABLET" to (Tile(2974, 3873) to 45),
            "ICE_PLATEAU_TELEPORT_TABLET" to (Tile(2975, 3938) to 53),
            "CEMETERY_TELEPORT_TABLET" to (Tile(2980, 3763) to 31),
            "WILDERNESS_CRABS_TELEPORT" to (Tile(3352, 3782) to 33),
        )
        for ((item, destination) in destinations) {
            val (pin, level) = destination
            val landing = src.lineSequence().single { "Items.$item to " in it }.substringAfter(" to ").trimEnd(',')
            val area = if (landing.startsWith("TeleportSpell.")) {
                TeleportSpell.valueOf(landing.substringAfter('.').substringBefore('.')).endArea!!
            } else {
                val (x1, z1, x2, z2) = landing.removePrefix("Area(").removeSuffix(")").split(", ").map(String::toInt)
                Area(x1, z1, x2, z2)
            }
            assertTrue(area.contains(pin), "$item landing area must include $pin")
            assertEquals(0, area.bottomLeft.height, "$item landing must be on the surface")
            assertEquals(level, pin.getWildernessLevel(), item)
        }
    }

    @Test
    fun `the Ancient tablets need Desert Treasure like the Ancient spellbook`() {
        // SPELER-20261205-19/12, OSRS Wiki 'Annakarl teleport (tablet)': requirement "Desert Treasure I completed".
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/teletabs/teleport_tab.plugin.kts").readText()
        val set = src.substringAfter("private val ANCIENT_TABLETS = setOf(").substringBefore(")")
        for ((id, v) in tablets) {
            val name = Regex("""const val (\w+) = $id\b""").find(File("src/main/kotlin/gg/rsmod/plugins/api/cfg/Items.kt").readText())!!.groupValues[1]
            val ancient = v.second in setOf("ANNAKARL", "CARRALLANGAR", "DAREEYAK", "GHORROCK", "KHARYRLL", "LASSAR", "PADDEWWA", "SENNTISTEN")
            kotlin.test.assertEquals(ancient, "Items.$name" in set, "$name in ANCIENT_TABLETS")
        }
        val gate = src.substringAfter("on_item_option(item = item, option = \"break\") {").substringBefore("player.teleport(")
        assertTrue("item in ANCIENT_TABLETS && !gg.rsmod.plugins.content.magic.Spellbooks.hasAccess(player, gg.rsmod.plugins.api.Spellbook.ANCIENT)" in gate)
        assertTrue("return@on_item_option" in gate, "no tablet is used without the unlock")
    }

    @Test
    fun `SPELER-20261205-19-11 Configure switches the Wilderness warning and Break asks first only into the Wilderness`() {
        // OSRS Wiki 'Annakarl teleport (tablet)' (7 October 2020): Break warns before a Wilderness teleport, Configure toggles it.
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/teletabs/teleport_tab.plugin.kts").readText()
        assertTrue("private val CONFIGURABLE = ANCIENT_TABLETS + Items.ICE_PLATEAU_TELEPORT_TABLET" in src)
        assertTrue("Items.WILDERNESS_CRABS_TELEPORT" in src.substringAfter("private val CONFIGURABLE =").substringBefore("\n"))
        assertTrue(Regex("""on_item_option\(item = tab, option = "configure"\) \{ player\.toggleWildernessWarning\(tab\) \}""").containsMatchIn(src))
        assertTrue("persistenceKey = \"teletab_wild_warn_off_\$tab\"" in src, "the switch is saved per tablet")
        val brk = src.substringAfter("on_item_option(item = item, option = \"break\") {").substringBefore("CONFIGURABLE.filter")
        assertTrue("item in CONFIGURABLE && wild && player.wildernessWarningOn(item)" in brk)
        assertTrue(brk.indexOf("options(") < brk.indexOf("== 1) {"), "teleport only after 'Teleport into the Wilderness.'")
        // Which tablet lands in the Wilderness (OSRS: Annakarl 46, Carrallangar 19, Dareeyak 23, Ghorrock 45, Ice plateau 53).
        val wild = setOf("ANNAKARL", "CARRALLANGAR", "DAREEYAK", "GHORROCK", "ICE_PLATEAU")
        for (s in listOf("ANNAKARL", "CARRALLANGAR", "DAREEYAK", "GHORROCK", "KHARYRLL", "LASSAR", "PADDEWWA", "SENNTISTEN", "ICE_PLATEAU")) {
            val area = gg.rsmod.plugins.content.magic.teleports.TeleportSpell.valueOf(s).endArea!!
            val level = area.bottomLeft.getWildernessLevel()
            kotlin.test.assertEquals(s in wild, level > 0, "$s landing in the Wilderness (level $level)")
        }
    }

    @Test
    fun `SPELER-20261205-19-10 every Arceuus tablet has a Break landing, Salve and Fenkenstrain need Priest in Peril, Cemetery warns`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/teletabs/teleport_tab.plugin.kts").readText()
        val arceuus =
            mapOf(
                "DRAYNOR_MANOR_TELEPORT_TABLET" to 25742, "MIND_ALTAR_TELEPORT_TABLET" to 25743, "SALVE_GRAVEYARD_TELEPORT_TABLET" to 25744,
                "FENKENSTRAINS_CASTLE_TELEPORT_TABLET" to 25745, "WEST_ARDOUGNE_TELEPORT_TABLET" to 25746,
                "HARMONY_ISLAND_TELEPORT_TABLET" to 25747, "CEMETERY_TELEPORT_TABLET" to 25748,
            )
        val consts = File("src/main/kotlin/gg/rsmod/plugins/api/cfg/Items.kt").readText()
        val yml = File("../../data/cfg/items.yml").readLines()
        for ((name, id) in arceuus) {
            assertTrue("const val $name = $id" in consts, "Items.$name = $id")
            assertTrue(Regex("""Items\.$name to Area\(""").containsMatchIn(src), "Break landing for $name")
            val at = yml.indexOfFirst { it.trim() == "- id: $id" }
            assertTrue(at >= 0 && yml[at + 3].trim() == "tradeable: true", "$name tradeable in items.yml")
        }
        val pip = src.substringAfter("private val PRIEST_IN_PERIL_TABLETS = setOf(").substringBefore(")")
        assertEquals(setOf("Items.SALVE_GRAVEYARD_TELEPORT_TABLET", "Items.FENKENSTRAINS_CASTLE_TELEPORT_TABLET"), pip.split(",").map { it.trim() }.toSet())
        val brk = src.substringAfter("on_item_option(item = item, option = \"break\") {").substringBefore("player.teleport(")
        assertTrue("item in PRIEST_IN_PERIL_TABLETS && !player.finishedQuest(gg.rsmod.plugins.content.quests.impl.PriestInPeril)" in brk)
        assertTrue("You need to complete Priest in Peril to use this tablet." in brk)
        // SPELER-20261205-19/13: Moonclan needs Lunar Diplomacy (= the Lunar spellbook unlock).
        assertTrue("item == Items.MOONCLAN_TELEPORT_TABLET && !gg.rsmod.plugins.content.magic.Spellbooks.hasAccess(player, gg.rsmod.plugins.api.Spellbook.LUNAR)" in brk)
        assertTrue("Items.CEMETERY_TELEPORT_TABLET" in src.substringAfter("private val CONFIGURABLE =").substringBefore("\n"))
        // The other six land outside the Wilderness.
        for ((x, z) in listOf(3111 to 3326, 2976 to 3519, 3439 to 3487, 3549 to 3528, 2524 to 3306, 3801 to 2857)) {
            assertEquals(0, gg.rsmod.game.model.Tile(x, z).getWildernessLevel(), "($x, $z) must not be Wilderness")
        }
    }

    @Test
    fun `GE-HANDEL-AUDIT-0612-02 every tablet has its OSRS item in the GE id map (OSRS calls them 'X teleport (tablet)')`() {
        val map = File("../../data/cfg/ge/osrs-item-id-map.json").readText()
        val osrs = listOf(12775, 12776, 12777, 12778, 12779, 12780, 12781, 12782, 24949, 24951, 24953, 24955, 24957, 24959, 24961, 24963)
        for ((i, id) in (25726..25741).withIndex()) {
            assertTrue(Regex(""""$id":\s*${osrs[i]}\b""").containsMatchIn(map), "$id -> OSRS ${osrs[i]} missing in osrs-item-id-map.json")
        }
        assertTrue(Regex(""""25725":\s*19629\b""").containsMatchIn(map), "Barrows teleport 25725 -> OSRS 19629")
    }
}
