package gg.rsmod.plugins.content.items.charges

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** OSRS Wiki "Black mask", "Broodoo shield (combat)/(disease)/(poison)" and "Blackjack" (31-12-2026). */
class WornCombatEffectsTests {
    private val world = mockk<World>(relaxed = true)

    @BeforeTest
    fun setUp() {
        mockkObject(MagicCombatFormula)
        every { MagicCombatFormula.getUnprotectedAccuracy(any(), any(), any()) } returns 1.0
        every { world.random(9) } returns 0
        every { world.randomDouble() } returns 0.5
    }

    @AfterTest
    fun tearDown() = unmockkObject(MagicCombatFormula)

    @Test
    fun `every charge is one item id further and the empty form ends it`() {
        var mask: Int? = Items.BLACK_MASK_10
        repeat(10) { mask = WornCombatEffects.oneLess(mask!!) }
        assertEquals(Items.BLACK_MASK, mask)
        assertNull(WornCombatEffects.oneLess(Items.BLACK_MASK))
        for ((full, empty) in listOf(
            Items.BROODOO_SHIELD_10 to Items.BROODOO_SHIELD,
            Items.BROODOO_SHIELD_10_6237 to Items.BROODOO_SHIELD_6257,
            Items.BROODOO_SHIELD_10_6259 to Items.BROODOO_SHIELD_6279,
        )) {
            var shield: Int? = full
            repeat(10) { shield = WornCombatEffects.oneLess(shield!!) }
            assertEquals(empty, shield)
            assertNull(WornCombatEffects.oneLess(empty))
        }
        assertNull(WornCombatEffects.oneLess(Items.BLACK_MASK_10_NOTED))
    }

    @Test
    fun `a charged black mask lowers Defence by 2 and 7 percent once and pays one charge`() {
        val player = player(EquipmentType.HEAD, Items.BLACK_MASK_10)
        val npc = npc(hp = 100)
        WornCombatEffects.onAttacked(npc, player, damage = 0)
        assertEquals(100 - 9, npc.stats.getCurrentLevel(NpcSkills.DEFENCE))
        assertEquals(Items.BLACK_MASK_9, player.equipment[EquipmentType.HEAD.id]?.id)
        WornCombatEffects.onAttacked(npc, player, damage = 5)
        assertEquals(91, npc.stats.getCurrentLevel(NpcSkills.DEFENCE), "already lowered")
        assertEquals(Items.BLACK_MASK_9, player.equipment[EquipmentType.HEAD.id]?.id)
    }

    @Test
    fun `nothing happens below half Hitpoints, too far away, on a failed magic roll or without charges`() {
        fun untouched(npc: Npc, item: Int = Items.BLACK_MASK_10) {
            val player = player(EquipmentType.HEAD, item)
            WornCombatEffects.onAttacked(npc, player, damage = 5)
            assertEquals(100, npc.stats.getCurrentLevel(NpcSkills.DEFENCE))
            assertEquals(item, player.equipment[EquipmentType.HEAD.id]?.id)
        }
        untouched(npc(hp = 49))
        untouched(npc(hp = 100, tile = Tile(3211, 3700)))
        untouched(npc(hp = 100), Items.BLACK_MASK)
        every { MagicCombatFormula.getUnprotectedAccuracy(any(), any(), any()) } returns 0.4
        untouched(npc(hp = 100))
    }

    @Test
    fun `each broodoo shield lowers its own stat by 1 and 5 percent when the wearer is hurt`() {
        for ((item, skill) in listOf(
            Items.BROODOO_SHIELD_10 to NpcSkills.DEFENCE,
            Items.BROODOO_SHIELD_10_6237 to NpcSkills.STRENGTH,
            Items.BROODOO_SHIELD_10_6259 to NpcSkills.ATTACK,
        )) {
            val player = player(EquipmentType.SHIELD, item)
            val npc = npc(hp = 50, tile = Tile(3230, 3700))
            WornCombatEffects.onAttacked(npc, player, damage = 0)
            assertEquals(100, npc.stats.getCurrentLevel(skill), "no damage, no drain")
            WornCombatEffects.onAttacked(npc, player, damage = 3)
            assertEquals(94, npc.stats.getCurrentLevel(skill))
            assertEquals(1, (0..2).count { npc.stats.getCurrentLevel(it) != 100 })
            assertEquals(item + 2, player.equipment[EquipmentType.SHIELD.id]?.id)
        }
    }

    @Test
    fun `a blackjack delays the next attack by 1, 2 or 3 ticks and stuns stack`() {
        every { world.random(20) } returns 11 // the damage roll
        every { world.random(80) } returns 10 // the Hitpoints roll
        for ((item, ticks) in listOf(Items.OAKBLACKJACK to 1, Items.WILLOW_BLACKJACK_D to 2, Items.MAPLE_BLACKJACK_O to 3)) {
            val player = player(EquipmentType.WEAPON, item)
            val npc = npc(hp = 80)
            npc.timers[ATTACK_DELAY] = 2
            repeat(2) { WornCombatEffects.onMeleeHit(player, npc, 20, HitType.MELEE) }
            assertEquals(2 + 2 * ticks, npc.timers[ATTACK_DELAY])
        }
        every { world.random(80) } returns 11 // an equal roll is no stun
        val npc = npc(hp = 80)
        WornCombatEffects.onMeleeHit(player(EquipmentType.WEAPON, Items.MAPLE_BLACKJACK), npc, 20, HitType.MELEE)
        WornCombatEffects.onMeleeHit(player(EquipmentType.WEAPON, Items.MAPLE_BLACKJACK), npc, 0, HitType.MELEE)
        assertFalse(npc.timers.has(ATTACK_DELAY))
    }

    private fun player(slot: EquipmentType, item: Int): Player {
        val worn = ItemContainer(SummoningTestCache.definitions, EQUIPMENT_KEY)
        worn[slot.id] = Item(item)
        return mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.equipment } returns worn
            every { it.tile } returns Tile(3200, 3700)
            every { it.isDead() } returns false
        }
    }

    private fun npc(hp: Int, tile: Tile = Tile(3205, 3700)): Npc {
        val stats = Npc.Stats(5)
        for (skill in 0 until 5) {
            stats.setMaxLevel(skill, 100)
            stats.setCurrentLevel(skill, 100)
        }
        val timers = TimerMap()
        return mockk<Npc>(relaxed = true).also {
            every { it.stats } returns stats
            every { it.timers } returns timers
            every { it.tile } returns tile
            every { it.isDead() } returns false
            every { it.getCurrentLifepoints() } returns hp
            every { it.getMaximumLifepoints() } returns 100
        }
    }
}
