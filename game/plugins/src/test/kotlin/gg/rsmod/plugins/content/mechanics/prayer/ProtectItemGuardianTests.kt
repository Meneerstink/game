package gg.rsmod.plugins.content.mechanics.prayer

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DOOD-HOUDEN-WENS/06 (owner 06-12 klikvraag b7607d0c): with the Sigil of the Guardian Angel attuned Protect Item can be switched on in
 * all three books; without it every route still refuses (N503 D1), and losing the sigil switches it off.
 */
class ProtectItemGuardianTests {
    private fun player(guardian: Boolean): Player {
        val player = mockk<Player>(relaxed = true)
        val definitions = mockk<DefinitionSet>()
        every { definitions.get(VarbitDef::class.java, any()) } returns VarbitDef(0)
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns definitions
        every { player.world } returns world
        every { player.attr } returns AttributeMap().apply { if (guardian) this[Sigils.ATTUNED] = Sigil.THE_GUARDIAN_ANGEL.number.toString() }
        every { player.varps } returns VarpSet((0..8000).toSet())
        every { player.varcs } returns MutableList(2000) { 0 }
        every { player.skills } returns SkillSet(7).apply { setBaseLevel(Skills.PRAYER, 99) }
        every { player.isDead() } returns false
        every { player.lock.canUsePrayer() } returns true
        return player
    }

    @Test
    fun `only an attuned Guardian Angel allows Protect Item`() {
        assertFalse(ProtectItemDisabled.allowed(player(guardian = false)))
        assertTrue(ProtectItemDisabled.allowed(player(guardian = true)))
    }

    @Test
    fun `the normal book switches Protect Item on with the Guardian Angel and never without`() {
        val without = player(guardian = false)
        Prayers.activate(without, Prayer.PROTECT_ITEM)
        assertFalse(Prayers.isActive(without, Prayer.PROTECT_ITEM))

        val with = player(guardian = true)
        Prayers.activate(with, Prayer.PROTECT_ITEM)
        assertTrue(Prayers.isActive(with, Prayer.PROTECT_ITEM))
        // The sigil is gone (unattuned, consumed by a death): sync switches it off at once.
        with.attr.remove(Sigils.ATTUNED)
        ProtectItemDisabled.sync(with)
        assertFalse(Prayers.isActive(with, Prayer.PROTECT_ITEM))
    }

    @Test
    fun `every activation route of the three books asks the Guardian Angel first`() {
        val dir = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/prayer")
        val prayers = File(dir, "Prayers.kt").readText()
        assertTrue(prayers.split("prayer == Prayer.PROTECT_ITEM && !ProtectItemDisabled.allowed(p)").size - 1 >= 3, "normal book: toggle, toggleNow, activate")
        assertTrue("!ProtectItemDisabled.allowed(player)" in File(dir, "AncientCurses.kt").readText(), "curses book")
        val ruinous = File(dir, "RuinousPowers.kt").readText()
        assertTrue(ruinous.split("RuinousPrayer.PROTECT_ITEM && !ProtectItemDisabled.allowed(player)").size - 1 >= 2, "Ruinous Powers: refusal + activate")
    }
}
