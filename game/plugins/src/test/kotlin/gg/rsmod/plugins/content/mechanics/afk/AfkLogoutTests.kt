package gg.rsmod.plugins.content.mechanics.afk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SETTINGS-OSRS-ALLSETTINGS/18 (eigenaar 11-12 'afk uitlogtijd kunnen we bouwen'): OSRS "AFK logout timer" = 5..30 minutes, default 5,
 * at 100 game cycles a minute.
 */
class AfkLogoutTests {
    @Test
    fun `the OSRS options and default`() {
        assertEquals(listOf(5, 10, 15, 20, 25, 30), AfkLogout.OPTIONS)
        assertEquals(5, AfkLogout.DEFAULT_MINUTES)
    }

    @Test
    fun `five minutes is 500 cycles - one cycle short stays online`() {
        assertFalse(AfkLogout.idleTooLong(499, 5))
        assertTrue(AfkLogout.idleTooLong(500, 5))
        assertFalse(AfkLogout.idleTooLong(2999, 30))
        assertTrue(AfkLogout.idleTooLong(3000, 30))
    }

    @Test
    fun `a photo studio bot is never afk-logged out - FOTOTOOL3-1912`() {
        val bot = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        io.mockk.every { bot.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        assertFalse(AfkLogout.exempt(bot))
        bot.attr[gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR] = true
        assertTrue(AfkLogout.exempt(bot))
    }
}
