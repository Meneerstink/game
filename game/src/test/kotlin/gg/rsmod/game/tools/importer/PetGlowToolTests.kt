package gg.rsmod.game.tools.importer

import gg.rsmod.game.fs.def.NpcDef
import io.netty.buffer.Unpooled
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** PETGLOED-2912: the light under a pet is a floor graphic that lies over the ground (opcode 11), named by a param of the npc. */
class PetGlowToolTests {
    private fun decoded(bytes: ByteArray) = NpcDef(1).also { it.decode(Unpooled.wrappedBuffer(bytes)) }

    /** The params (opcode 249) as a set of definitions reads them; NpcDef skips them. */
    private fun light(bytes: ByteArray): Any? {
        val s = DonatorPetTool.segments(bytes).single { it.opcode == 249 }
        return decoded(bytes).readParams(Unpooled.wrappedBuffer(bytes, s.start + 1, s.end - s.start - 1)).get(PetGlowTool.PARAM)
    }

    /** Opcode 2 = the name, 102 = the headicon. */
    private val npc = byteArrayOf(2) + "Witch".toByteArray() + byteArrayOf(0, 102, 0, 32, 0)

    @Test
    fun `a pet gets its light once and keeps the rest`() {
        val lit = PetGlowTool.lit(npc, 3709)
        assertEquals(3709, light(lit))
        assertEquals("Witch", decoded(lit).name)
        assertEquals(32, decoded(lit).headIcon)
        assertArrayEquals(lit, PetGlowTool.lit(lit, 3709))
        assertEquals(3711, light(PetGlowTool.lit(lit, 3711)))
    }

    @Test
    fun `params of another kind are not thrown away`() {
        val own = byteArrayOf(249.toByte(), 1, 0, 0, 0, 14, 0, 0, 0, 5, 0)
        assertThrows(IllegalStateException::class.java) { PetGlowTool.lit(own, 3709) }
    }

    @Test
    fun `the graphic lies over the ground in its own colour`() {
        val bytes = PetGlowTool.graphic(0x1F4C, 116)
        assertArrayEquals(byteArrayOf(1, 0x3C, 0x6C, 4, 0, 116, 5, 0, 116, 11, 40, 1, 0, 0, 0x1F, 0x4C, 0), bytes)
    }

    @Test
    fun `four pets, two graphics each, no number twice`() {
        assertEquals(setOf("spooky_queen", "ghost_queen", "cold_blooded", "holy_smoke"), DonatorPetTool.ALL.filter { it.glow >= 0 }.map { it.key }.toSet())
        val ids = PetGlowTool.GLOWS.flatMap { listOf(it.first, it.first + 1) }
        assertEquals(ids.toSet().size, ids.size)
        assertEquals(3709..3714, ids.minOrNull()!!..ids.maxOrNull()!!)
    }
}
