package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.NpcLeash
import gg.rsmod.plugins.content.combat.getCombatTarget
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** BOSSES-BARROWS-GWD 29: the bodyguards follow the player who last damaged their general. */
class GodWarsBodyguardsTargetTests {
    private val world = mockk<World>(relaxed = true)
    private val first = mockk<Player>(relaxed = true)
    private val second = mockk<Player>(relaxed = true)
    private val targets = HashMap<Npc, Pawn>()

    @BeforeTest fun setup() {
        mockkObject(Combat, NpcLeash)
        mockkStatic("gg.rsmod.plugins.content.combat.PawnExtKt")
        every { Combat.canEngage(any(), any()) } returns true
        every { NpcLeash.mayPursue(any(), any(), any()) } returns true
    }

    @AfterTest fun cleanup() = unmockkAll()

    private fun npc(npcId: Int, height: Int = 2): Npc =
        mockk<Npc>(relaxed = true).also { n ->
            every { n.id } returns npcId
            every { n.world } returns world
            every { n.tile } returns Tile(2870, 5358, height)
            every { n.lock.canAttack() } returns true
            every { n.getCombatTarget() } answers { targets[n] }
            every { n.attack(any(), any()) } answers { targets[n] = firstArg() }
        }

    private fun chamber(general: Int): Pair<Npc, List<Npc>> {
        val guards = GodWarsBodyguards.BY_GENERAL.getValue(general).map { npc(it.id) }
        guards.forEach { targets[it] = first }
        val all = guards + npc(Npcs.GENERAL_GRAARDOR + 100000)
        val list = mockk<PawnList<Npc>>()
        every { list.firstOrNull(any()) } answers { val p = firstArg<(Npc) -> Boolean>(); all.firstOrNull(p) }
        every { world.npcs } returns list
        return npc(general) to guards
    }

    @Test fun `all three guards of every general turn to whoever damaged him last`() {
        GodWarsBodyguards.BY_GENERAL.keys.forEach { id ->
            val (general, guards) = chamber(id)
            GodWarsBodyguards.onGeneralDamaged(general, second, 12)
            assertTrue(guards.all { targets[it] === second }, "general $id")
            GodWarsBodyguards.onGeneralDamaged(general, second, 5)
            guards.forEach { verify(exactly = 1) { it.attack(any(), any()) } } // same attacker: the fight is not restarted
            GodWarsBodyguards.onGeneralDamaged(general, first, 1)
            assertTrue(guards.all { targets[it] === first }, "general $id back")
        }
    }

    @Test fun `a zero hit, a familiar and another npc's damage change nothing`() {
        val (general, guards) = chamber(Npcs.GENERAL_GRAARDOR)
        GodWarsBodyguards.onGeneralDamaged(general, second, 0)
        GodWarsBodyguards.onGeneralDamaged(general, mockk<Npc>(relaxed = true), 20)
        GodWarsBodyguards.onGeneralDamaged(guards.first(), second, 20)
        guards.forEach { verify(exactly = 0) { it.attack(any(), any()) } }
    }

    @Test fun `a guard that may not fight or reach that player keeps its target`() {
        val (general, guards) = chamber(Npcs.GENERAL_GRAARDOR)
        every { NpcLeash.mayPursue(guards[0], second, any()) } returns false
        every { Combat.canEngage(guards[1], second) } returns false
        GodWarsBodyguards.onGeneralDamaged(general, second, 9)
        assertTrue(targets[guards[0]] === first && targets[guards[1]] === first && targets[guards[2]] === second)
    }

    @Test fun `every landed hit reports to the guards`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/combat/PawnExt.kt").readText()
        assertTrue(src.contains("GodWarsBodyguards.onGeneralDamaged(target, pawn, dealt)"))
    }
}
