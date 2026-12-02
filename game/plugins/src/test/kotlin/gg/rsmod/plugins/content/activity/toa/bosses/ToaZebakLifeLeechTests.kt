package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.LifeLeech
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * TOA-TESTGATEN 05 (kaart TOA rij E37, nachtrun 02-12). OSRS Wiki Zebak: "He is notably immune to all life leech effects." The switch
 * LifeLeech.immune is true only for a registered npc, and every attacker-side heal that is a share of the damage dealt (blood fury,
 * blood spells, Sanguinesti/powered staves, onyx bolts (e), Soul Split, Guthan's) asks it before healing.
 */
class ToaZebakLifeLeechTests {
    private fun npc(id: Int): Npc = mockk(relaxed = true) { every { this@mockk.id } returns id }

    @Test fun `a registered npc is immune, others and players are not`() {
        LifeLeech.registerImmune(990_001)
        assertTrue(LifeLeech.immune(npc(990_001)))
        assertFalse(LifeLeech.immune(npc(990_002)))
        assertFalse(LifeLeech.immune(mockk<Player>(relaxed = true)))
        assertFalse(LifeLeech.immune(null))
    }

    @Test fun `zebak registers itself as immune at load`() {
        val plugin = src("activity/toa/bosses/toa_bosses.plugin.kts")
        assertTrue(Regex("""ToaBossNpcs\.local\(ToaBossNpcs\.ZEBAK\)\?\.let \{ gg\.rsmod\.plugins\.content\.combat\.LifeLeech\.registerImmune""").containsMatchIn(plugin))
    }

    @Test fun `every life leech heal asks the immunity switch first`() {
        mapOf(
            "combat/PawnExt.kt" to listOf("BloodFury.onMeleeHit", "GuthanLifesteal.onDamageDealt"),
            "combat/strategy/MagicCombatStrategy.kt" to listOf("heal > 0"),
            "combat/strategy/PoweredStaffCombatStrategy.kt" to listOf("PoweredStaves.leechHeal"),
            "combat/strategy/ranged/ammo/EnchantedBolts.kt" to listOf("Effect.LIFE_LEECH ->"),
            "mechanics/prayer/AncientCurses.kt" to listOf("soulSplitFifths(attacker"),
        ).forEach { (file, markers) ->
            val lines = src(file).lines()
            markers.forEach { m ->
                val line = lines.firstOrNull { m in it && "LifeLeech.immune" in it }
                assertTrue(line != null, "$file: the heal '$m' is not guarded by LifeLeech.immune on the same line")
            }
        }
    }

    private fun src(rel: String): String {
        val roots = listOf("src/main/kotlin/gg/rsmod/plugins/content", "game/plugins/src/main/kotlin/gg/rsmod/plugins/content")
        return roots.map { File(it, rel) }.first { it.isFile }.readText()
    }
}
