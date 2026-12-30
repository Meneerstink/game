package gg.rsmod.plugins.content.mechanics.prayer

import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** AUDIT-3012: Retribution hit every npc beside the fallen player: shopkeepers, somebody else's monster, his own pet. */
class RetributionVictimsTests {
    private val world = mockk<World>(relaxed = true)
    private val fallen = player(Tile(3200, 3200))
    private val shopkeeper = npc(Tile(3201, 3200))
    private val dragon = npc(Tile(3195, 3197), size = 5)
    private val farAway = npc(Tile(3202, 3200))

    @BeforeTest
    fun start() {
        mockkObject(SpecialAttackSupport, AreaState)
        every { world.npcs } returns PawnList(arrayOfNulls<Npc>(8)).also { list -> listOf(shopkeeper, dragon, farAway).forEach { list.add(it) } }
        every { SpecialAttackSupport.canSplash(fallen, any()) } answers { secondArg<Any>() !== shopkeeper }
    }

    @AfterTest
    fun stop() = unmockkObject(SpecialAttackSupport, AreaState)

    private fun player(tile: Tile): Player = mockk<Player>(relaxed = true).also {
        every { it.world } returns world
        every { it.tile } returns tile
        every { it.getSize() } returns 1
        every { it.isOnline } returns true
        every { it.isDead() } returns false
    }

    private fun npc(tile: Tile, size: Int = 1): Npc = mockk<Npc>(relaxed = true).also {
        every { it.tile } returns tile
        every { it.getSize() } returns size
        every { it.isDead() } returns false
    }

    private fun players(vararg others: Player) {
        every { world.players } returns PawnList(arrayOfNulls<Player>(8)).also { list -> (listOf(fallen) + others).forEach { list.add(it) } }
    }

    @Test
    fun `in multi only who could be fought, a large monster with any side of his body`() {
        val foe = player(Tile(3199, 3201))
        val safe = player(Tile(3199, 3199))
        players(foe, safe)
        every { AreaState.canDeathEffectHit(fallen, foe) } returns true
        every { AreaState.canDeathEffectHit(fallen, safe) } returns false
        assertEquals(listOf(foe, dragon), Retribution.victims(fallen, multi = true, killer = null))
    }

    @Test
    fun `in single only the killer, when he stands beside him`() {
        players()
        assertEquals(listOf(dragon), Retribution.victims(fallen, multi = false, killer = dragon))
        assertEquals(emptyList(), Retribution.victims(fallen, multi = false, killer = farAway))
        assertEquals(emptyList(), Retribution.victims(fallen, multi = false, killer = null))
    }
}
