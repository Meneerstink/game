package gg.rsmod.game.tools.importer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** BARROWS-PETS-2 (owner 2026-12-26): the pets' icons keep the textures of the npc - nothing may shift when meshes are merged. */
class TexturedMesh667Tests {
    /** Four vertices, three faces: planar space, untextured, box space (the kind with three offsets). */
    private fun mesh(shift: Int) =
        TexturedMesh667(
            version = 15,
            vertices = listOf(intArrayOf(shift, 0, 0), intArrayOf(shift + 300, -20, 5), intArrayOf(shift, -900, 63), intArrayOf(shift - 64, 64, -65)),
            faces = listOf(intArrayOf(0, 1, 2), intArrayOf(2, 1, 3), intArrayOf(3, 0, 2)),
            shading = byteArrayOf(0, 1, 0),
            priority = byteArrayOf(0, 5, 10),
            alpha = byteArrayOf(0, 100, -56),
            texture = intArrayOf(305, 0, 677),
            space = intArrayOf(2, 0, 1),
            colour = intArrayOf(10, 40000, 65535),
            spaces =
                listOf(
                    TexturedMesh667.Space(2, intArrayOf(65000, 0, 7), ByteArray(9) { (it * 30).toByte() }, 3, 1, byteArrayOf(1, -2, 3)),
                    TexturedMesh667.Space(0, intArrayOf(0, 1, 2)),
                ),
        )

    @Test
    fun `a textured mesh survives writing and reading`() {
        val mesh = mesh(0)
        assertTrue(TexturedMesh667.decode(mesh.encode()).sameAs(mesh))
    }

    @Test
    fun `a merge renumbers vertices and texture spaces of the later parts only`() {
        val merged = TexturedMesh667.decode(TexturedMesh667.merge(listOf(mesh(0), mesh(500)), opaque = false).encode())
        assertEquals(8, merged.vertices.size)
        assertArrayEquals(intArrayOf(0, 1, 2), merged.faces[0])
        assertArrayEquals(intArrayOf(4, 5, 6), merged.faces[3])
        // Box spaces of both parts first, then the planar ones: the client crashed on any other order (in game 2026-12-26, model 72554).
        assertEquals(listOf(2, 2, 0, 0), merged.spaces.map { it.type })
        assertArrayEquals(intArrayOf(3, 0, 1, 4, 0, 2), merged.space)
        assertArrayEquals(intArrayOf(305, 0, 677, 305, 0, 677), merged.texture)
        // A planar space points at vertices, a box space holds an axis: only the first moves along.
        assertArrayEquals(intArrayOf(4, 5, 6), merged.spaces[3].def)
        assertArrayEquals(intArrayOf(65000, 0, 7), merged.spaces[1].def)
        assertArrayEquals(byteArrayOf(0, 100, -56, 0, 100, -56), merged.alpha)
    }

    @Test
    fun `an opaque merge has no see-through faces`() {
        assertNull(TexturedMesh667.decode(TexturedMesh667.merge(listOf(mesh(0), mesh(500)), opaque = true).encode()).alpha)
    }
}
