package gg.rsmod.plugins.content.mechanics.deadman.sigils

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class SigilGuideTests {
    @Test
    fun `player guide matches the live and removed sigil catalogues`() {
        val guide = File("../../docs/guides/SIGILS.md").readText()
        val working = guide.substringAfter("## Active sigils in the game").substringBefore("## Effect details")
        val removed = guide.substringAfter("## Removed sigils")
        val rows = working.lineSequence().filter { it.startsWith("| Sigil of ") }.toList()

        val expected = Sigil.available.map { sigil ->
            val kind = sigil.kind.name.lowercase().replaceFirstChar { it.uppercase() }
            val use = if (sigil.activatable) "Activate" else "Passive"
            val timing =
                if (sigil.activatable) {
                    "${sigil.windowSeconds} s (${SigilBalance.ticks(sigil.windowSeconds)} ticks) duration, " +
                        "${sigil.cooldownSeconds} s (${SigilBalance.ticks(sigil.cooldownSeconds)} ticks) cooldown"
                } else {
                    "—"
                }
            "| ${sigil.label} | ${sigil.unattunedId} | ${sigil.attunedId} | ${sigil.tier} | $kind | $use | $timing | ${SigilTexts.of(sigil)} |"
        }

        assertEquals(expected, rows)
        assertEquals(
            Sigil.values().filterNot { it.enabled }.map { "- ${it.label}" },
            removed.lineSequence().filter { it.startsWith("- ") }.toList(),
        )
    }
}
