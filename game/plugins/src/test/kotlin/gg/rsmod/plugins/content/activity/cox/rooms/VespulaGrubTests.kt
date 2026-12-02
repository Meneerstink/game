package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.content.activity.cox.*
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * COX-TESTGATEN 05 rest (nachtrun 02-12). Wiki Vespula / Lux grub: a fed medivaemia blossom refills a grub's meter ('It doesn't look like
 * it needs feeding.' when full), without a blossom 'You need some medivaemia roots to feed the grubs.'; Vespula can't die while the portal
 * stands and lands at 1 hp (stays down ~20 s = 33 ticks, tsps).
 */
class VespulaGrubTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")
    private val room = VespulaRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.VESPULA, 0, 0, CoxDirection.NORTH, 0))
    private fun f(name: String) = VespulaRoom::class.java.getDeclaredField(name).apply { isAccessible = true }

    private fun grub(hp: Int): Npc = Npc(1, Tile(3200, 3200), world).also {
        it.setCurrentLifepoints(hp)
        @Suppress("UNCHECKED_CAST") (f("grubs").get(room) as MutableList<Npc>) += it
    }

    @Test fun `a blossom refills a hungry grub by 25 up to 125 and is used up`() {
        val blossom = CoxIds.item(20892) ?: error("blossom 20892 not in cfg/cox/ids.tsv")
        val inv = mockk<gg.rsmod.game.model.container.ItemContainer>(relaxed = true)
        val p = mockk<Player>(relaxed = true).also { every { it.inventory } returns inv }
        every { inv.contains(blossom) } returns true
        val g = grub(60)
        room.feed(p, g)
        assertEquals(85, g.getCurrentLifepoints())
        verify(exactly = 1) { inv.remove(blossom, 1) }
        val g2 = grub(110)
        room.feed(p, g2)
        assertEquals(125, g2.getCurrentLifepoints(), "never above the full meter")
    }

    @Test fun `a full grub or no blossom gives the OSRS message and changes nothing`() {
        val blossom = CoxIds.item(20892) ?: error("blossom 20892 not in cfg/cox/ids.tsv")
        val inv = mockk<gg.rsmod.game.model.container.ItemContainer>(relaxed = true)
        val p = mockk<Player>(relaxed = true).also { every { it.inventory } returns inv }
        every { inv.contains(blossom) } returns true
        val full = grub(125)
        room.feed(p, full)
        verify { p.write(match<gg.rsmod.game.message.impl.MessageGameMessage> { it.message == "It doesn't look like it needs feeding." }) }
        every { inv.contains(blossom) } returns false
        val hungry = grub(50)
        room.feed(p, hungry)
        verify { p.write(match<gg.rsmod.game.message.impl.MessageGameMessage> { it.message == "You need some medivaemia roots to feed the grubs." }) }
        assertEquals(50, hungry.getCurrentLifepoints())
        verify(exactly = 0) { inv.remove(blossom, any()) }
    }

    @Test fun `vespula cannot die while the portal stands and lands at 1 hp`() {
        val v = Npc(1, Tile(3210, 3210), world).also { it.setCurrentLifepoints(50) }
        f("vespula").set(room, v)
        val inv = mockk<gg.rsmod.game.model.container.ItemContainer>(relaxed = true)
        val p = mockk<Player>(relaxed = true).also { every { it.inventory } returns inv }
        every { p.equipment[3] } returns null
        val hit = Hit.Builder().addHit(80, 0).build()
        hit.source = p; hit.sourceCombatClass = CombatClass.MAGIC
        room.incoming(v, hit)
        assertEquals(49, hit.hitmarks.sumOf { it.damage }, "the killing blow leaves her on 1 hp")
        assertEquals(7532, f("form").getInt(room), "she lands")
    }
}
