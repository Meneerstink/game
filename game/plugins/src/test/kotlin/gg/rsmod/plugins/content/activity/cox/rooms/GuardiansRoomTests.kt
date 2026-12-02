package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.activity.cox.*
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * COX-TESTGATEN 08 deel Guardians (kaart COX rij E21, nachtrun 02-12). OSRS Wiki Guardian (Chambers of Xeric): only pickaxes hurt them,
 * the damage multiplied by (50 + Mining level + the pickaxe's level, at most a dragon pickaxe's 61) / 150.
 */
class GuardiansRoomTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")
    private val room = GuardiansRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.GUARDIANS, 0, 0, CoxDirection.NORTH, 0))
    private val guardian = Npc(1, Tile(3200, 3200), world).also {
        @Suppress("UNCHECKED_CAST")
        (GuardiansRoom::class.java.getDeclaredField("guardians").apply { isAccessible = true }.get(room) as MutableList<Npc>) += it
    }

    private fun dealt(weapon: Int?, mining: Int, damage: Int = 30): Int {
        val p = mockk<Player>(relaxed = true)
        every { p.equipment[3] } returns weapon?.let { Item(it) }
        every { p.skills.getCurrentLevel(Skills.MINING) } returns mining
        val hit = Hit.Builder().addHit(damage, 0).build()
        hit.source = p; hit.sourceCombatClass = CombatClass.MELEE
        room.incoming(guardian, hit)
        return hit.hitmarks.sumOf { it.damage }
    }

    /** COX-TESTGATEN 19: the 3x3 of a Guardian stomp / Vasa boulder / Tekton spark includes the four diagonal corners, one floor only. */
    @Test fun `a 3x3 area of effect covers the diagonals and nothing beyond`() {
        val c = Tile(3200, 3200, 1)
        for (dx in -1..1) for (dz in -1..1) assertTrue(room.in3x3(c.transform(dx, dz), c), "($dx,$dz) is in the 3x3")
        listOf(2 to 0, 0 to 2, 2 to 2, -2 to 1).forEach { (dx, dz) -> assertFalse(room.in3x3(c.transform(dx, dz), c), "($dx,$dz) is outside") }
        assertFalse(room.in3x3(Tile(3201, 3201, 0), c), "another floor is never hit")
        // The old check (Euclidean rounded up) missed the corners: proof that it was a plus shape, not a 3x3.
        assertEquals(2, Tile(3201, 3201, 1).getDistance(c))
    }

    @Test fun `only a pickaxe hurts a guardian`() {
        assertEquals(0, dealt(Items.ABYSSAL_WHIP, 99))
        assertEquals(0, dealt(null, 99))
    }

    @Test fun `pickaxe damage scales with mining and the pickaxe level up to a dragon pickaxe`() {
        assertEquals(30 * (50 + 99 + 61) / 150, dealt(Items.DRAGON_PICKAXE, 99)) // 42
        assertEquals(30 * (50 + 99 + 41) / 150, dealt(Items.RUNE_PICKAXE, 99)) // 38
        assertEquals(30 * (50 + 1 + 1) / 150, dealt(Items.BRONZE_PICKAXE, 1)) // 10
    }
}
