package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.LookAnims
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** UITERLIJK-667 (owner 28-12-2026): the imported monsters and items wear their rev-667 look and keep everything else. */
class Look667ToolTests {
    private val tables = File("../data/cfg/look667")
    private fun rows(name: String) = File(tables, name).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test
    fun `an npc takes the model of the other and keeps its name, size, level and options`() {
        // 1 = models, 2 = name, 12 = size, 30 = option, 95 = combat level, 97 = scale, 0 = end.
        val osrs = bytes(1, 1, 0, 9, 2, 'A'.code, 0, 12, 3, 30, 'X'.code, 0, 95, 0, 120, 0)
        val look = bytes(1, 1, 0, 5, 2, 'B'.code, 0, 12, 1, 95, 0, 7, 0)
        val out = NpcLookCopyTool.segments(Look667Tool.npcLook(osrs, look, 200 to 210, listOf(1 to 2))).toMap()
        assertContentEquals(bytes(1, 1, 0, 5), out.getValue(1))
        assertContentEquals(bytes(2, 'A'.code, 0), out.getValue(2))
        assertContentEquals(bytes(12, 3), out.getValue(12))
        assertContentEquals(bytes(95, 0, 120), out.getValue(95))
        assertContentEquals(bytes(97, 0, 200), out.getValue(97))
        assertContentEquals(bytes(40, 1, 0, 1, 0, 2), out.getValue(40))
    }

    @Test
    fun `a death that plays longer gets its time, a shorter one is hidden when it ends`() {
        fun anim(vararg lengths: Int) = mockk<AnimDef>().also {
            every { it.frameLength } returns lengths.sum()
            every { it.playedFrameLength } returns lengths.sum()
            every { it.loopOffset } returns -1
        }
        val long = anim(60, 60)
        assertEquals(LookAnims.deathTicks(2, long).first, LookAnims.deathTicks(2, long).second)
        assertTrue(LookAnims.deathTicks(2, long).first >= 3)
        val (total, inSight) = LookAnims.deathTicks(6, anim(30, 30))
        assertEquals(6, total)
        assertEquals(2, inSight)
    }

    @Test
    fun `every shown movement and every look exists in the cache and the names did not change`() {
        val cache = CacheLibrary(File("../data/cache").path)
        try {
            val defs = DefinitionSet().also { it.load(cache, AnimDef::class.java); it.load(cache, NpcDef::class.java) }
            rows("anims.tsv").forEach { (npc, osrs, shown, remark) ->
                assertTrue(defs.get(AnimDef::class.java, shown.toInt()).frameLength > 0, "$npc $osrs -> $shown $remark")
            }
            rows("npcs.tsv").forEach { (npc, name, source) ->
                // Owner 2026-12-30: every upgraded pet shows as "Upgr. <name>"; the list keeps the name of the import.
                assertEquals(name.replace("Upgraded ", "Upgr. "), defs.get(NpcDef::class.java, npc.toInt()).name)
                assertContentEquals(defs.get(NpcDef::class.java, source.toInt()).models, defs.get(NpcDef::class.java, npc.toInt()).models, "$npc $name")
            }
            rows("newnpcs.tsv").forEach { (copy, original, name) ->
                val a = defs.get(NpcDef::class.java, original.toInt())
                val b = defs.get(NpcDef::class.java, copy.toInt())
                assertEquals(listOf<Any?>(a.name, a.combatLevel, a.size, a.options.toList()), listOf<Any?>(b.name, b.combatLevel, b.size, b.options.toList()), name)
            }
        } finally {
            cache.close()
        }
    }
}
