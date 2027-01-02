package gg.rsmod.plugins.content.npcs

import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * SPELER-20270102-36, the monsters that exist only in 667. RuneScape Wiki, versions of January and February 2012: the Skoblins attack by
 * themselves, the warped animals and the corpses do not ("Despite their examine text, they are not aggressive at all").
 */
class LumbridgeCatacombsAggressionTests {
    private fun aggressive(ids: Set<Int>): Map<Int, Boolean> =
        ObjectMapper().readTree(File("../../data/cfg/npcs/combat-defs.json")).filter { it["id"].asInt() in ids }
            .associate { it["id"].asInt() to it["aggressive"].asBoolean() }

    @Test
    fun `the Skoblins and the Vyrewatch guard attack by themselves`() {
        val ids = setOf(9611, 14100)
        assertEquals(ids.associateWith { true }, aggressive(ids))
    }

    @Test
    fun `the warped animals and the corpses of the Lumbridge Catacombs wait until they are attacked`() {
        val ids = (7913..7920).toSet() + 7922 + (7923..7928) + (9607..9609) + (9612..9621)
        assertEquals(ids.associateWith { false }, aggressive(ids))
    }
}
