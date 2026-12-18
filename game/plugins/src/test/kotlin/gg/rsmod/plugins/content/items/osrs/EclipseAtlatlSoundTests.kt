package gg.rsmod.plugins.content.items.osrs

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ECLIPSE-SPECIAL-GELUID: donor scimgg coreAudioRules.ts:63 ECLIPSE_ATLATL_ATTACK = 2699 on every attack, the special included. */
class EclipseAtlatlSoundTests {
    @Test
    fun `atlatl attack sound is the captured OSRS id`() {
        assertEquals(2699, MoonSets.ATLATL_ATTACK_SOUND)
    }

    @Test
    fun `normal attack and Eclipse special both send it`() {
        val ranged = File("src/main/kotlin/gg/rsmod/plugins/content/combat/strategy/RangedCombatStrategy.kt").readText()
        assertTrue("if (atlatl) shot(gg.rsmod.plugins.content.items.osrs.MoonSets.ATLATL_ATTACK_SOUND)" in ranged)
        assertTrue("!atlatl && pawn.hasWeaponType(WeaponType.BOW)" in ranged, "no shortbow cue on top of 2699")
        val special = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/moon_specials.plugin.kts").readText()
        assertTrue("player.playSound(MoonSets.ATLATL_ATTACK_SOUND)" in special)
    }
}
