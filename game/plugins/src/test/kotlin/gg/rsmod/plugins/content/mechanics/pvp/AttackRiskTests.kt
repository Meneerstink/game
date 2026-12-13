package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.GameContext
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChest
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestIds
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.lang.ref.WeakReference

/** DMM-OSRS-GELIJK/49 and /50: PvP risk, retaliation and the Deadman's Chest. */
class AttackRiskTests {
    private val wild = Tile(3140, 3640, 0)
    private val definitions = DefinitionSet()

    @Test
    fun `below 100k an unprovoked attack is refused, from 100k on it is allowed`() {
        val attacker = player()
        val target = player()
        assertEquals(AttackRisk.REFUSAL, AttackRisk.refusal(attacker, target) { 99_999L })
        assertNull(AttackRisk.refusal(attacker, target) { 100_000L })
    }

    @Test
    fun `retaliation needs the same amount at risk and carries the same refusal`() {
        val naked = player()
        val aggressor = player()
        PvpSkull.markAggression(attacker = aggressor, victim = naked)
        assertEquals(AttackRisk.REFUSAL, AttackRisk.refusal(naked, aggressor) { 99_999L })
        assertNull(AttackRisk.refusal(naked, aggressor) { 100_000L })
    }

    @Test
    fun `removing coins during a fight stops the next attack`() {
        val attacker = player()
        val target = player()
        PvpSkull.markAggression(attacker = attacker, victim = target)
        val coins = gg.rsmod.plugins.api.cfg.Items.COINS_995
        val coinDefinition = ItemDef(coins).also { it.tradeable = true }
        val worldDefinitions = mockk<DefinitionSet>()
        every { worldDefinitions.get(ItemDef::class.java, coins) } returns coinDefinition
        every { worldDefinitions.getNullable(ItemDef::class.java, coins) } returns coinDefinition
        every { attacker.world.definitions } returns worldDefinitions
        attacker.inventory[0] = Item(coins, 100_000)
        assertNull(AttackRisk.refusal(attacker, target))
        attacker.inventory[0] = Item(coins, 99_999)
        assertEquals(AttackRisk.REFUSAL, AttackRisk.refusal(attacker, target))
    }

    @Test
    fun `either side on the existing chest boundary raises the threshold until the chest is looted`() {
        val state = DeadmanChest.State(wild, timed = true, expiresAt = 100)
        val chest = DeadmanChestWorld.Chest(wild, timed = true, name = "Test chest", state = state, obj = mockk())
        val boundary = player(Tile(wild.x + 2, wild.z + 1, 0))
        val outside = player(Tile(wild.x + 3, wild.z + 1, 0))
        val definition = mockk<ObjectDef>()
        every { definition.width } returns 2
        every { definition.length } returns 1
        for (player in listOf(boundary, outside)) {
            val worldDefinitions = mockk<DefinitionSet>()
            every { worldDefinitions.getNullable(ObjectDef::class.java, DeadmanChestIds.closedLoc) } returns definition
            every { player.world.definitions } returns worldDefinitions
        }
        DeadmanChestWorld.chests.add(chest)
        try {
            assertEquals(AttackRisk.CHEST_REFUSAL, AttackRisk.refusal(boundary, outside) { 499_999L })
            assertEquals(AttackRisk.CHEST_REFUSAL, AttackRisk.refusal(outside, boundary) { 499_999L })
            assertNull(AttackRisk.refusal(outside, boundary) { 500_000L })
            assertNull(AttackRisk.refusal(outside, player(Tile(wild.x + 3, wild.z + 2, 0))) { 100_000L })
            assertTrue(state.tryLoot("teamtest1"))
            assertNull(AttackRisk.refusal(boundary, outside) { 100_000L })
        } finally {
            DeadmanChestWorld.chests.remove(chest)
        }
    }

    @Test
    fun `a familiar uses its owner's risk and ordinary monsters are exempt`() {
        val owner = player()
        val target = player()
        val familiar = mockk<Npc>(relaxed = true)
        val monster = mockk<Npc>(relaxed = true)
        val attrs = AttributeMap()
        attrs[DAMAGE_CREDIT_ATTR] = WeakReference(owner)
        every { familiar.attr } returns attrs
        every { familiar.tile } returns wild
        every { monster.attr } returns AttributeMap()
        assertEquals(AttackRisk.REFUSAL, AttackRisk.refusal(familiar, target) { 99_999L })
        assertNull(AttackRisk.refusal(familiar, target) { 100_000L })
        assertNull(AttackRisk.refusal(monster, target) { error("monsters do not risk items") })
        assertNull(AttackRisk.refusal(owner, monster) { error("monsters do not require a risk check") })
    }

    @Test
    fun `where another rule already forbids the attack that rule keeps its own message`() {
        val lumbridge = Tile(3222, 3218, 0)
        assertTrue(GuardedZones.contains(lumbridge))
        assertNull(AttackRisk.refusal(player(lumbridge), player(lumbridge)) { 0L })
        assertNull(AttackRisk.refusal(player(), player(level = 40)) { 0L })
    }

    private fun player(tile: Tile = wild, level: Int = 100): Player {
        val gameContext = mockk<GameContext>(relaxed = true)
        every { gameContext.home } returns wild
        val world = mockk<World>(relaxed = true)
        every { world.gameContext } returns gameContext
        every { world.definitions } returns definitions
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.tile } returns tile
        every { player.entityType } returns EntityType.PLAYER
        every { player.isOnline } returns true
        every { player.invisible } returns false
        every { player.lock } returns LockState.NONE
        every { player.combatLevel } returns level
        every { player.inventory } returns ItemContainer(definitions, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(definitions, EQUIPMENT_KEY)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        return player
    }
}
