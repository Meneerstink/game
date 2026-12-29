package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** SPELER-20261229-1 (the 667 icons of eight boss pets) and SPELER-20261228-22 (the gap between leg and boot). */
class PetIconAndLegHemTests {
    @Test
    fun `a pose turns a limb about its joint and moves it`() {
        // Groups: 0 = the joint (label 1), 1 = turn label 2, 2 = move label 2. A smart byte is value + 64.
        val base = AnimCoverage.Base(intArrayOf(0, 2, 1), listOf(intArrayOf(1), intArrayOf(2), intArrayOf(2)))
        val quarterTurn = 16384 / 4 / 4 + 49152
        val frame = byteArrayOf(0, 0, 0, 3, 0, 4, 1, (quarterTurn ushr 8).toByte(), quarterTurn.toByte(), (64 + 5).toByte())
        val out = PetIcon667Tool.Pose(base, frame).applied(listOf(intArrayOf(10, 0, 0), intArrayOf(30, 0, 0)), intArrayOf(1, 2))
        assertContentEquals(intArrayOf(10, 0, 0), out[0])
        assertContentEquals(intArrayOf(15, -20, 0), out[1])
    }

    @Test
    fun `the icon keeps the item and takes the new model, camera and colours`() {
        val icon = PetIcon667Tool.Icon(1, 2, 3, -1, -1, 5000, 60, 1900, yof = -2)
        val old = byteArrayOf(1, 0x7F, 0x6D, 2, 'P'.code.toByte(), 'e'.code.toByte(), 't'.code.toByte(), 0, 4, 3, 0xE8.toByte(), 12, 0, 0, 0, 1, 16, 0)
        val new = PetIcon667Tool.item(old, icon, 9941, mapOf(16536 to 7322))
        assertEquals(setOf(1, 2, 12, 16, 4, 5, 6, 7, 8, 40), Look667Tool.itemSegments(new).map { it.first }.toSet())
        assertContentEquals(byteArrayOf(1, 0x26, 0xD5.toByte()), Look667Tool.itemSegments(new).first { it.first == 1 }.second)
        assertContentEquals(new, PetIcon667Tool.item(new, icon, 9941, mapOf(16536 to 7322)), "a second run changes nothing")
    }

    @Test
    fun `only the hem at the ankles goes down, and only once`() {
        val model = ModelData(4, 0, 0)
        model.vertexLabel = intArrayOf(32, 38, 32, 20)
        intArrayOf(-100, -102, -150, -100).copyInto(model.vertexY)
        assertTrue(LegHemTool.lengthen(model))
        assertEquals(listOf(-82, -84, -150, -100), model.vertexY.toList())
        assertFalse(LegHemTool.lengthen(model))
    }
}
