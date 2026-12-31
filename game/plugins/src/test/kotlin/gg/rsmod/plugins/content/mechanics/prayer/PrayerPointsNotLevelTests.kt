package gg.rsmod.plugins.content.mechanics.prayer

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * TESTPLAN-3012 254: the prayer POINTS are their own counter (varp 2382, [gg.rsmod.game.model.entity.Player.getCurrentPrayerPoints]);
 * the current level of the Prayer skill does not follow it. Twenty places drained or restored that level, so nothing happened for the
 * player: Bloom was free, the Olm spheres and the abyssal portal took no prayer, the dragonbone necklace gave none, the Zamorak bridge
 * drained nothing and quick prayers went on with 0 points.
 */
class PrayerPointsNotLevelTests {
    @Test
    fun `no content changes the Prayer level where it means the prayer points`() {
        val root = File("src/main/kotlin/gg/rsmod/plugins/content")
        val change = Regex("""(?:alter|set|decrement|increment)CurrentLevel\((?:gg\.rsmod\.plugins\.api\.)?Skills\.PRAYER""")
        val wrong = root.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "kts") }
            .filterNot { "cmd" in it.relativeTo(root).path.split(File.separatorChar) || it.name == "Prayers.kt" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if (change.containsMatchIn(l)) "${f.name}:${i + 1}" else null } }.toList()
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun `a monster attack that drains prayer takes prayer points`() {
        val drain = File("src/main/kotlin/gg/rsmod/plugins/content/combat/attack/NpcAttacks.kt").readText().substringAfter("private fun drain(").substringBefore("private val NPC_LOWERED_FROM")
        assertTrue("if (skill == Skills.PRAYER) target.getCurrentPrayerPoints() else target.skills.getMaxLevel(skill)" in drain)
        assertTrue("target.alterPrayerPoints(-amount)" in drain)
    }

    @Test
    fun `Elvarg's own fight script drains the prayer points, a hook on her attack table row is never reached`() {
        val elvarg = File("src/main/kotlin/gg/rsmod/plugins/content/quests/foundation/QuestBosses.kt").readText().substringAfter("object Elvarg")
        assertTrue("target.alterPrayerPoints(-(target.getCurrentPrayerPoints() / 10))" in elvarg.substringBefore("val SCRIPTS"))
    }
}
