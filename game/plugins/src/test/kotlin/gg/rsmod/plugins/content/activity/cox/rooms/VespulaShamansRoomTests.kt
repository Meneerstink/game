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
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * COX-TESTGATEN 05 + 07 (deel, nachtrun 02-12). OSRS Wiki Vespula: while flying she can't be hit with Melee (a halberd reaches her),
 * landed (7532) she is immune to Ranged and Magic. Wiki Lizardman shaman / Shayzien armour (5): each piece of the top-tier set takes a fifth
 * off the purple spit, the full set blocks it.
 */
class VespulaShamansRoomTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")

    @Test fun `flying vespula ignores melee, landed vespula ignores ranged and magic`() {
        val room = VespulaRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.VESPULA, 0, 0, CoxDirection.NORTH, 0))
        val v = Npc(1, Tile(3200, 3200), world)
        fun f(name: String) = VespulaRoom::class.java.getDeclaredField(name).apply { isAccessible = true }
        f("vespula").set(room, v)
        val p = mockk<Player>(relaxed = true)
        every { p.equipment[3] } returns null
        fun dealt(style: CombatClass): Int {
            val hit = Hit.Builder().addHit(40, 0).build()
            hit.source = p; hit.sourceCombatClass = style
            room.incoming(v, hit)
            return hit.hitmarks.sumOf { it.damage }
        }
        assertEquals(0, dealt(CombatClass.MELEE), "flying: melee does nothing without a halberd")
        f("form").setInt(room, 7532)
        assertEquals(0, dealt(CombatClass.RANGED), "landed: no ranged")
        assertEquals(0, dealt(CombatClass.MAGIC), "landed: no magic")
    }

    @Test fun `each shayzien (5) piece takes a fifth off the purple spit and the full set blocks it`() {
        val room = ShamansRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.LIZARDMEN_SHAMAN, 0, 0, CoxDirection.NORTH, 0))
        val share = ShamansRoom::class.java.getDeclaredMethod("shayzienShare", Player::class.java).apply { isAccessible = true }
        for (n in 0..5) {
            val p = mockk<Player>(relaxed = true)
            val worn = ShamansRoom.SHAYZIEN.take(n).map { CoxIds.item(it) ?: it }.toSet()
            every { p.equipment.contains(any<Int>()) } answers { firstArg<Int>() in worn }
            assertEquals(if (n == 5) 0 else 100 - n * 20, share.invoke(room, p), "$n pieces")
        }
    }
}
