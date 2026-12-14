package gg.rsmod.plugins.content.cmd.conformance

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GearCoverageTests {
    private val item = GearInventory.Row(23128, "Eclipse atlatl", 29000, "OSRS fixture", "test identity",
        "weapon", 3, "ranged/melee", "Moon sets", "BASE", null, "EQUIP_CANDIDATE", "LOADED_ACQUISITION_UNVERIFIED", null)

    @Test
    fun `filters select by ID, name, style, slot, family and variant together`() {
        assertTrue(GearSelection(listOf("id=23128", "family=moon_sets", "name=eclipse", "style=hybrid", "slot=3", "variant=base")).matches(item))
        assertFalse(GearSelection(listOf("id=23129")).matches(item))
        assertFalse(GearSelection(listOf("slot=ammo")).matches(item))
        assertFalse(GearSelection(listOf("style=magic")).matches(item))
        assertFailsWith<IllegalArgumentException> { GearSelection(listOf("resume=../elsewhere")) }
    }

    @Test
    fun `checkpoint rejects a changed fingerprint and retries an incomplete item`() {
        val root = Files.createTempDirectory("gear-coverage-test").toFile()
        try {
            val coverage = GearCoverage(root, listOf(item), "build-cache-A")
            val timeline = File(root, "timeline.txt").apply { writeText("t1 wear option\n") }
            val result = Conformance.Result("entry", "equip and slot", Conformance.Verdict.PASS, "3", "3")
            coverage.save(item, listOf(result), timeline, "test")
            assertTrue(GearCoverage(root, listOf(item), "build-cache-A").complete(item.id))
            assertFailsWith<IllegalArgumentException> { GearCoverage(root, listOf(item), "build-cache-B") }
            File(root, "items/${item.id}.tsv").appendText("partial\n")
            assertFalse(coverage.complete(item.id))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `unmeasured pass is exported as open`() {
        val root = Files.createTempDirectory("gear-coverage-test").toFile()
        try {
            val coverage = GearCoverage(root, listOf(item), "build-cache-A")
            val timeline = File(root, "timeline.txt").apply { writeText("t1 test marker\n") }
            val result = Conformance.Result("entry", "equip and slot", Conformance.Verdict.PASS, "3", "-")
            coverage.save(item, listOf(result), timeline, "test")
            coverage.export(root)
            val rows = File(root, "gear-coverage.tsv").readLines().drop(1).map { it.split('\t') }
            assertEquals("NOT_TESTED", rows.single { it[6] == "equip and slot" }[7])
            assertEquals("NOT_TESTED", rows.single { it[6] == "client output timing and hearing distance" }[7])
        } finally {
            root.deleteRecursively()
        }
    }
}
