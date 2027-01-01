package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra
import io.mockk.every
import io.mockk.mockk
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 30-12: the shield only asked whether a player had hit, so a battle pet, familiar or thrall went straight through it. */
class HydraShieldTests {
    private val player = mockk<Player>(relaxed = true)
    private val session = AlchemicalHydra.Session(player, mockk(relaxed = true)).also {
        it.hydra = mockk(relaxed = true)
        every { it.hydra.getCurrentLifepoints() } returns 1100
        every { it.hydra.getMaximumLifepoints() } returns 1100
    }

    private fun damage(source: Pawn?): Int {
        val hit = Hit.Builder().addHit(40, 0).build().also { it.source = source }
        AlchemicalHydra.onHit(session, hit)
        return hit.hitmarks.single().damage
    }

    @Test fun `the shield takes three quarters of the player's hit and of his pet's`() {
        val pet = mockk<Npc>(relaxed = true)
        every { pet.attr } returns AttributeMap().also { it[DAMAGE_CREDIT_ATTR] = WeakReference(player) }
        assertEquals(10, damage(player))
        assertEquals(10, damage(pet))
        session.shielded = false
        assertEquals(40, damage(pet))
    }

    @Test fun `a hydra that came back knows its own room again`() {
        val other = AlchemicalHydra.Session(player, mockk(relaxed = true)).also { it.hydra = mockk(relaxed = true) }
        assertEquals(session, AlchemicalHydra.remembered(session.hydra, listOf(other, session)))
        session.finished = true
        assertEquals(null, AlchemicalHydra.remembered(session.hydra, listOf(other, session)), "a room that is gone")
    }
}
