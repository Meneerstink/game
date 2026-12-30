package gg.rsmod.plugins.content.combat.specialattack

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.deadman.Dmm2Boot
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpecialAttackTooltipsTests {
    @Test
    fun `every equippable special weapon with an OSRS counterpart has a tooltip`() {
        val source = File("src/main/kotlin")
        val registration = Regex("SpecialAttacks\\.register(?:Instant)?\\(")
        val registrations = source.walkTopDown().filter { it.name.endsWith(".plugin.kts") }
            .filter { registration.containsMatchIn(it.readText()) }.toList()
        assertTrue(registrations.isNotEmpty(), "Special attack plugins were not found")
        registrations.forEach { script ->
            val name = script.name.removeSuffix(".plugin.kts").replaceFirstChar { it.uppercaseChar() }
            val pkg = script.parentFile.relativeTo(source).invariantSeparatorsPath.replace('/', '.')
            BacklogBundleWorld.bind("$pkg.${name}_plugin")
        }
        Dmm2Boot.install(File("../../data/cfg/dmm2"))

        val specials = BacklogBundleWorld.world.definitions.getAll(ItemDef::class.java).values.filterIsInstance<ItemDef>()
            .filter { it.equipSlot == 3 && !it.noted && it.placeholderTemplate <= 0 && SpecialAttacks.hasSpecialAttack(it.id) }
        assertTrue(specials.size >= 147, "Missing special attack registrations")

        val native667 = setOf(14684, 15241, 19780, 19784, 21371)
        val missing = specials.filter { SpecialAttackTooltips.description(it.id).isNullOrBlank() }
        assertEquals(native667, missing.map { it.id }.toSet(), missing.joinToString { "${it.id} ${it.name}" })
        // Owner bug 2026-12-29 (Sunlight spear): a weapon that shows the special bar (item param 687) but has no special does nothing on a click.
        val worn = BacklogBundleWorld.world.definitions.getAll(ItemDef::class.java).values.filterIsInstance<ItemDef>()
            .filter { it.equipSlot == 3 && !it.noted && it.placeholderTemplate <= 0 }
        val dead = worn.filter { it.params.get(687) == 1 && !SpecialAttacks.hasSpecialAttack(it.id) && it.id !in RemovedItems.CORRUPT_IDS }
        val hidden = specials.filter { it.params.get(687) != 1 }
        assertEquals("" to "", dead.joinToString { "${it.id} ${it.name}" } to hidden.joinToString { "${it.id} ${it.name}" }, "bar without a special / special without a bar")
        assertTrue(SpecialAttackTooltips.description(23137)?.startsWith("Break Shackles:") == true)
        native667.forEach { assertEquals("Select to perform a special attack.", SpecialAttackTooltips.hoverText(it)) }
    }
}
