package gg.rsmod.plugins.content.combat.attack

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DONORS-HERCONTROLE-ALLES-1712 stap 6 (nachtrun 18-12, N1), systeemkaart BAZEN: npc-attacks.json naast de donors gelegd
 * (work/hercontrole/n1kaart/maxhitcmp.py tegen weirdgloop osrs-dps-calc monsters.json = OSRS Wiki, en Zenyte-NR godwars/npcs).
 */
class HercBossDonorValuesTests {
    private val rows: JsonNode = ObjectMapper().readTree(File("../../data/cfg/npcs/npc-attacks.json"))

    private fun hits(npc: Int, attack: String): List<Pair<Int, Int>> {
        val row = rows.first { it["id"].asInt() == npc }
        return row["attacks"].first { it["id"].asText() == attack }["hits"].map { it["min"].asInt() to it["max"].asInt() }
    }

    @Test
    fun `K'ril Tsutsaroth melee max hit is 47`() {
        // Zenyte-NR KrilTsutsaroth.java:131 getRandomMaxHit(this, 47, SLASH); OSRS Wiki infobox melee 47 (was 46).
        assertEquals(listOf(0 to 470), hits(6203, "melee"))
        assertEquals(listOf(0 to 470), hits(6203, "melee_poison"))
    }

    @Test
    fun `Kree'arra magic hits at least 10 when it lands`() {
        // Zenyte-NR KreeArra.java:123-126 (damage > 0 -> Utils.random(10, 21)), like Zilyana's magic which already had min 10.
        assertEquals(listOf(100 to 210), hits(6222, "magic"))
        assertEquals(listOf(100 to 210), hits(6222, "magic_teleport"))
        assertEquals(listOf(100 to 200), hits(6247, "magic"))
    }

    @Test
    fun `Falador Teleport gives 48 Magic xp`() {
        // Kaart TELEPORTS: Zenyte-NR SpellbookTeleport.java:56 FALADOR_TELEPORT 48 (OSRS Wiki 48; was 47).
        assertEquals(48.0, gg.rsmod.plugins.content.magic.teleports.TeleportSpell.FALADOR.xp)
    }
}
