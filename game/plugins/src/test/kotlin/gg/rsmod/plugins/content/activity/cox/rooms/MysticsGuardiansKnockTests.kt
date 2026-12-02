package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.content.activity.cox.*
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * COX-TESTGATEN 08 rest (nachtrun 02-12; the pickaxe rule is in GuardiansRoomTests).
 * Guardians (tsps, kaart COX E21): stepping between them knocks you back behind the line for 0-15 per living guardian.
 * Wiki Skeletal Mystic: 'one that can reach its target who prays against Magic melees it; one that can't keeps casting'.
 */
class MysticsGuardiansKnockTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
        every { it.random(any<IntRange>()) } answers { firstArg<IntRange>().last }
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")

    @Suppress("UNCHECKED_CAST")
    private fun <T> list(room: Any, cls: Class<*>, name: String) = cls.getDeclaredField(name).apply { isAccessible = true }.get(room) as MutableList<T>

    @Test fun `stepping between the guardians knocks you back behind the line for up to 15 per living guardian`() {
        val room = spyk(GuardiansRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.GUARDIANS, 0, 0, CoxDirection.NORTH, 0)))
        val g1 = Npc(1, Tile(3200, 3200), world); val g2 = Npc(1, Tile(3204, 3200), world)
        list<Npc>(room, GuardiansRoom::class.java, "guardians").addAll(listOf(g1, g2))
        list<Tile>(room, GuardiansRoom::class.java, "blocked") += Tile(3202, 3201)
        list<Tile>(room, GuardiansRoom::class.java, "behind") += Tile(3202, 3197)
        every { room.alive(any()) } returns true
        every { room.damage(any(), any(), any(), any()) } returns Unit
        val p = mockk<Player>(relaxed = true).also { every { it.username } returns "Tester"; every { it.tile } returns Tile(3202, 3201) }
        every { room.raiders() } returns listOf(p)
        GuardiansRoom::class.java.getDeclaredMethod("knockBack", Player::class.java, Int::class.javaPrimitiveType).apply { isAccessible = true }.invoke(room, p, 0)
        verify { p.moveTo(Tile(3202, 3197)) }
        verify(exactly = 1) { room.damage(g1, p, match { it in 0..15 }, any()) }
        verify(exactly = 1) { room.damage(g2, p, match { it in 0..15 }, any()) }
    }

    private fun mysticSwing(protectMagic: Boolean, reach: Boolean): CombatClass? {
        val room = spyk(MysticsRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.DARK_ALTAR_ROOM, 0, 0, CoxDirection.NORTH, 0)))
        val m = Npc(1, Tile(3200, 3200), world)
        val p = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(3201, 3200); every { it.prayerIcon } returns if (protectMagic) 2 else -1 }
        every { room.meleeReach(m, any()) } returns reach
        every { room.osrs(m) } returns 7604
        var style: CombatClass? = null
        every { room.attack(m, p, any(), any(), any(), any(), any(), any()) } answers { style = arg(3); Unit }
        every { world.random(1) } returns 1 // never the 50/50 melee: only the prayer rule can pick melee
        MysticsRoom::class.java.getDeclaredMethod("swing", Npc::class.java, Player::class.java).apply { isAccessible = true }.invoke(room, m, p)
        return style
    }

    @Test fun `a mystic that reaches a magic-praying target melees it, one that cannot keeps casting`() {
        assertEquals(CombatClass.MELEE, mysticSwing(protectMagic = true, reach = true))
        assertEquals(CombatClass.MAGIC, mysticSwing(protectMagic = true, reach = false))
        assertEquals(CombatClass.MAGIC, mysticSwing(protectMagic = false, reach = true))
    }
}
