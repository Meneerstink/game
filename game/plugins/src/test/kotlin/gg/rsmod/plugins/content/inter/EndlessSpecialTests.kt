package gg.rsmod.plugins.content.inter

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.bits.INFINITE_VARS_STORAGE
import gg.rsmod.game.model.bits.InfiniteVarsType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.inter.attack.AttackTab
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Owner 1-1-2027: the Item Tool's "Endless special" keeps the special attack bar full until it is switched off. */
class EndlessSpecialTests {
    @BeforeTest
    fun setUp() = mockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")

    @AfterTest
    fun tearDown() = unmockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")

    @Test
    fun `a special costs energy, and nothing while the switch is on`() {
        val varps = HashMap<Int, Int>()
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.getVarp(any()) } answers { varps[secondArg<Int>()] ?: 0 }
        every { player.setVarp(any(), any()) } answers { varps[secondArg<Int>()] = thirdArg() }
        AttackTab.setEnergy(player, 100)
        AttackTab.spendSpecial(player, 50)
        assertEquals(50, AttackTab.getEnergy(player))
        INFINITE_VARS_STORAGE.set(player, InfiniteVarsType.SPEC, 1)
        AttackTab.spendSpecial(player, 50)
        assertEquals(100, AttackTab.getEnergy(player))
        AttackTab.setEnergy(player, 0)
        assertEquals(100, AttackTab.getEnergy(player))
        INFINITE_VARS_STORAGE.set(player, InfiniteVarsType.SPEC, 0)
        AttackTab.spendSpecial(player, 25)
        assertEquals(75, AttackTab.getEnergy(player))
    }
}
