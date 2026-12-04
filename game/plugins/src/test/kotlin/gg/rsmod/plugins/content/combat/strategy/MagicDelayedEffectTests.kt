package gg.rsmod.plugins.content.combat.strategy

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.region.Chunk
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import io.mockk.every
import io.mockk.mockk
import kotlin.test.assertEquals
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** M0 interaction stability: effect-only magic callbacks must not mutate stale actors after impact delay. */
class MagicDelayedEffectTests {
    /** COMBATENGAGE-FLAKY: multi comes from mocked multi.yml chunks here; a class that loaded the plugins (multiway_combat) leaves the real surface map in this JVM. */
    @kotlin.test.BeforeTest
    fun unloadMultiZones() = gg.rsmod.plugins.content.mechanics.multi.MultiCombatZones.unload()

    @Test
    fun `burst barrage and target based splashes cross from single to multi with victim gates intact`() {
        val world = mockk<World>(relaxed = true)
        val caster = mockk<Player>(relaxed = true)
        every { caster.world } returns world
        every { caster.attr } returns AttributeMap()
        // Slayer level 1 = the default monster requirement (NpcCombatDef slayerReq 1); the slayerReq 99 case below must stay gated.
        every { caster.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.SLAYER) } returns 1
        every { caster.skills.getCurrentLevel(gg.rsmod.plugins.api.Skills.SLAYER) } returns 1 // SLAYER-99: the gate reads the current (boosted) level
        every { world.instanceAllocator.getMap(any()) } returns null
        every { caster.tile } returns Tile(2816, 5570)
        every { world.getMultiCombatChunks() } returns emptySet()
        every { world.getMultiCombatRegions() } returns emptySet()
        val chunk = mockk<Chunk>(relaxed = true)
        every { world.chunks.get(any<Tile>(), any()) } returns chunk
        fun victim(x: Int, z: Int): Npc {
            val npc = mockk<Npc>(relaxed = true)
            every { npc.tile } returns Tile(x, z)
            every { npc.world } returns world
            every { npc.attr } returns AttributeMap()
            every { npc.owner } returns null
            every { npc.isSpawned() } returns true
            every { npc.getCurrentLifepoints() } returns 100
            every { npc.def } returns NpcDef(1).also { it.options = arrayOf("Attack", null, null, null, null) }
            every { npc.combatDef } returns NpcCombatDef.DEFAULT.copy(lifepoints = 100)
            return npc
        }
        val primary = victim(2816, 5571)
        val secondary = victim(2817, 5571)
        val single = victim(2817, 5570)
        val owned = victim(2815, 5571)
        val owner = mockk<Player>(relaxed = true)
        every { owned.owner } returns owner
        owned.attr[Combat.OWNER_ONLY_TARGET_ATTR] = true
        every { world.plugins.canAttack(caster, any(), false) } returns true
        every { chunk.getEntities<Npc>(any<Tile>(), EntityType.NPC) } returns listOf(primary, secondary, single, owned)
        val support = SpecialAttackSupport
        assertEquals(listOf(secondary), support.adjacentTargets(caster, primary))
        assertTrue(support.adjacentTargets(caster, primary, requireCasterMulti = true).isEmpty())
        for (spell in listOf(CombatSpell.ICE_BURST,
            CombatSpell.ICE_BARRAGE)) {
            assertEquals(listOf(primary, secondary), MagicCombatStrategy.collectTargets(caster, primary, spell))
            assertEquals(listOf(single), MagicCombatStrategy.collectTargets(caster, single, spell))
        }
        every { world.plugins.canAttack(caster, secondary, false) } returns false
        assertTrue(support.adjacentTargets(caster, primary).isEmpty(), "team and encounter hooks still gate splashes")
        every { world.plugins.canAttack(caster, secondary, false) } returns true
        every { secondary.combatDef } returns NpcCombatDef.DEFAULT.copy(lifepoints = 100, slayerReq = 99)
        assertTrue(support.adjacentTargets(caster, primary).isEmpty(), "Slayer level still gates secondary victims")
        every { owned.owner } returns caster
        assertTrue(support.canSplash(caster, owned), "the owner may still hit their own owner-only target")

        // SIGILS-VOLLEDIG/05: multiple NPCs can occupy a tile. The radius stays 3x3 with Onslaught.
        val centre = Tile(2820, 5572)
        every { world.getMultiCombatRegions() } returns setOf(centre.regionId)
        val stack = List(12) { victim(centre.x + it % 3 - 1, centre.z + it / 3 % 3 - 1) }
        val outside = victim(centre.x + 2, centre.z)
        val byTile = (stack + outside).groupBy { it.tile }
        every { chunk.getEntities<Npc>(any<Tile>(), EntityType.NPC) } answers { byTile[firstArg<Tile>()].orEmpty() }
        val main = stack[4]
        for (spell in listOf(CombatSpell.ICE_BURST, CombatSpell.ICE_BARRAGE)) {
            caster.attr.remove(Sigils.ATTUNED)
            val normal = MagicCombatStrategy.collectTargets(caster, main, spell)
            assertEquals(9, normal.size)
            caster.attr[Sigils.ATTUNED] = Sigil.ONSLAUGHT.number.toString()
            val onslaught = MagicCombatStrategy.collectTargets(caster, main, spell)
            assertEquals(11, onslaught.size)
            assertEquals(main, onslaught.first())
            assertEquals(normal, onslaught.take(9))
            assertTrue(onslaught.all { it in stack })
            assertEquals(11, onslaught.toSet().size)
        }
    }

    @Test
    fun `effect-only callback rejects offline target and caster`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/combat/strategy/MagicCombatStrategy.kt").readText()
        val effectQueue = source.substringAfter("if (!spell.damaging)").substringBefore("val maxHit")

        assertTrue("target is Player && !target.isOnline" in effectQueue)
        assertTrue("pawn is Player && !pawn.isOnline" in effectQueue)
        assertTrue(effectQueue.indexOf("isOnline") < effectQueue.indexOf("applyEffect"))
    }
}

