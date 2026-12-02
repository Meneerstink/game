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
 * COX-TESTGATEN 04 (kaart COX rij E17, nachtrun 02-12). OSRS Wiki Vasa Nistirio / Glowing crystal: "he can't be hurt while charging" his
 * special (and while waking), nor while he siphons a crystal; a crystal can only be hurt while it is the one being siphoned, is immune to
 * Ranged and takes a third from Magic.
 */
class VasaRoomTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")
    private val room = VasaRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.VASA_NISTIRIO, 0, 0, CoxDirection.NORTH, 0))
    private val vasa = Npc(1, Tile(3200, 3200), world)
    private val crystalA = Npc(2, Tile(3190, 3190), world)
    private val crystalB = Npc(2, Tile(3210, 3210), world)
    private val attacker = mockk<Player>(relaxed = true)

    init {
        field("vasa").set(room, vasa)
        @Suppress("UNCHECKED_CAST") val crystals = field("crystals").get(room) as Array<Npc?>
        crystals[0] = crystalA; crystals[1] = crystalB
        field("current").setInt(room, 0)
    }

    private fun field(name: String) = VasaRoom::class.java.getDeclaredField(name).apply { isAccessible = true }

    private fun state(name: String) {
        val f = field("state")
        @Suppress("UNCHECKED_CAST") f.set(room, (f.type as Class<Enum<*>>).enumConstants.first { it.name == name })
    }

    private fun dealt(npc: Npc, style: CombatClass): Int {
        val hit = Hit.Builder().addHit(60, 0).build()
        hit.source = attacker; hit.sourceCombatClass = style
        room.incoming(npc, hit)
        return hit.hitmarks.sumOf { it.damage }
    }

    @Test fun `vasa ignores damage while waking, charging his special or siphoning`() {
        for (s in listOf("WAKING", "SPECIAL", "SIPHONING")) { state(s); assertEquals(0, dealt(vasa, CombatClass.MELEE), s) }
        state("WALKING")
        assertEquals(60, dealt(vasa, CombatClass.MELEE))
        assertEquals(60, dealt(vasa, CombatClass.MAGIC))
    }

    @Test fun `only the siphoned crystal can be hurt, immune to ranged and a third from magic`() {
        state("SIPHONING")
        assertEquals(0, dealt(crystalA, CombatClass.RANGED))
        assertEquals(19, dealt(crystalA, CombatClass.MAGIC)) // 60 * 33 / 100
        assertEquals(60, dealt(crystalA, CombatClass.MELEE))
        assertEquals(0, dealt(crystalB, CombatClass.MELEE), "not the active crystal")
        state("WALKING")
        assertEquals(0, dealt(crystalA, CombatClass.MELEE), "no crystal is hurt while he walks")
    }
}
