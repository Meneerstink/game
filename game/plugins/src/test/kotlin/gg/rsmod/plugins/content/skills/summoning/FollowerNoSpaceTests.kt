package gg.rsmod.plugins.content.skills.summoning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * SPELER-20261210-22 (owner: "me summoning monster staat stuck in een bank"): a big familiar or pet that has no free side next to
 * its owner fell back onto the owner's tile and stood half inside the bank booths. Every route that places a follower must refuse
 * first (Darkan Familiar.java:697 / PetManager.java:106) and must do so BEFORE the pouch or the pet item leaves the backpack.
 */
class FollowerNoSpaceTests {
    private val dir = "src/main/kotlin/gg/rsmod/plugins/content/skills/summoning"
    private val familiar = File("$dir/Familiar.kt").readText()
    private val pets = File("$dir/Pets.kt").readText()

    private fun fn(src: String, header: String): String {
        val start = src.indexOf(header)
        assertTrue("$header exists", start >= 0)
        val next = Regex("\n    (private |internal )?(suspend )?fun ").find(src, start + header.length)?.range?.first ?: src.length
        return src.substring(start, next)
    }

    private fun assertRefusesBefore(body: String, action: String) {
        val check = body.indexOf("noSpaceFor(")
        val act = body.indexOf(action)
        assertTrue("no-space check present", check >= 0)
        assertTrue("'$action' present", act >= 0)
        assertTrue("no-space check comes before '$action'", check < act)
    }

    @Test
    fun `summoning a familiar refuses before the pouch is used`() =
        assertRefusesBefore(fn(familiar, "fun summon("), "inventory.remove(data.pouch")

    @Test
    fun `calling a familiar refuses before it moves`() = assertRefusesBefore(fn(familiar, "fun call("), "teleportNpc(")

    @Test
    fun `dropping a pet refuses before the item leaves the backpack`() =
        assertRefusesBefore(fn(pets, "fun drop("), "inventory.remove(item")

    @Test
    fun `calling a pet refuses before it moves`() = assertRefusesBefore(fn(pets, "fun call("), "teleportNpc(")

    @Test
    fun `the messages are the donor's`() {
        assertEquals("There's not enough space for your familiar to appear.", Familiar.NO_SPACE_MESSAGE)
        assertEquals("There's no space to summon your pet.", Pets.NO_SPACE_MESSAGE)
    }
}
