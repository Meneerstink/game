package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR
import gg.rsmod.plugins.content.inter.attack.AttackTab
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PhotoStudioTests {
    @Test
    fun `seven actors fit and removal clears placement and frees a slot`() {
        val scene = PhotoStudio.Scene(client())
        val cast = List(8) { client() }
        cast.take(7).forEach { assertTrue(scene.add(it)) }
        assertFalse(scene.add(cast.last()))
        scene.placing = cast.first()

        PhotoStudio.remove(scene, cast.first())

        assertNull(scene.placing)
        verify(exactly = 1) { cast.first().handleLogout() }
        assertTrue(scene.add(cast.last()))
        assertEquals(7, scene.actors.size)
    }

    @Test
    fun `new actor retaliates by default and cannot save`() {
        val director = client()
        val actor = client()

        PhotoStudio.configureActor(actor, director)

        assertSame(director, PhotoStudio.ownerOf(actor))
        assertTrue(actor.attr[PHOTO_ACTOR_ATTR] == true)
        assertTrue(actor.attr[NEVER_SAVE_ATTR] == true)
        verify { actor.varps.setState(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 0) }
    }

    @Test
    fun `food uses displayed HP strictly below the threshold and respects delay`() {
        val actor = client()
        every { actor.skills.getMaxLevel(Skills.CONSTITUTION) } returns 99
        every { actor.getCurrentLifepoints() } returns 51
        assertFalse(PhotoStudio.shouldEat(actor))
        assertFalse(PhotoStudio.setEatBelow(actor, 100))
        assertTrue(PhotoStudio.setEatBelow(actor, 50))

        every { actor.getCurrentLifepoints() } returns 50
        assertFalse(PhotoStudio.shouldEat(actor))
        every { actor.getCurrentLifepoints() } returns 49
        assertTrue(PhotoStudio.shouldEat(actor))
        actor.timers[FOOD_DELAY] = 3
        assertFalse(PhotoStudio.shouldEat(actor))
        actor.timers.remove(FOOD_DELAY)
        assertTrue(PhotoStudio.setEatBelow(actor, 0))
        assertFalse(PhotoStudio.shouldEat(actor))
    }

    private fun client(): Client = mockk<Client>(relaxed = true).also { client ->
        every { client.attr } returns AttributeMap()
        every { client.timers } returns TimerMap()
        every { client.isOnline } returns true
        every { client.isAlive() } returns true
    }
}
