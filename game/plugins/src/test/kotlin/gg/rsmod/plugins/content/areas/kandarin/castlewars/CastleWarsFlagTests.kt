package gg.rsmod.plugins.content.areas.kandarin.castlewars

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 30-12: taking the flag destroyed the worn weapon, and after one capture or drop the stand stayed empty for good. */
class CastleWarsFlagTests {
    private val world = mockk<World>(relaxed = true)
    private val worn = HashMap<Int, Item?>()
    private val flagTeam = CastleWarsTeam.SARADOMIN
    private val stand = DynamicObject(flagTeam.homeFlagObj, 10, 2, Tile(2429, 3074, 3))
    private val player = mockk<Player>(relaxed = true).also {
        val equipment = mockk<ItemContainer>(relaxed = true)
        every { equipment[any()] } answers { worn[firstArg()] }
        every { equipment[any()] = any() } answers { worn[firstArg()] = secondArg() }
        every { it.equipment } returns equipment
        every { it.attr } returns AttributeMap().also { a -> a[CW_TEAM] = CastleWarsTeam.ZAMORAK }
        every { it.world } returns world
        every { it.tile } returns Tile(2400, 3100)
    }
    private val spawned = mutableListOf<GameObject>().also { list -> every { world.spawn(any<GameObject>()) } answers { list += firstArg<GameObject>() } }

    @AfterTest fun clear() = CastleWarsRound.reset()

    private fun take() = CastleWarsHandler.homeFlagInteraction(world, player, stand, flagTeam)

    @Test fun `the flag does not take the place of a worn weapon or shield`() {
        for (slot in listOf(EquipmentType.WEAPON.id, EquipmentType.SHIELD.id)) {
            worn.clear()
            worn[slot] = Item(4151)
            take()
            assertEquals(4151, worn[slot]?.id)
            assertEquals(FlagStatus.SAFE, CastleWarsRound.flagStatus[flagTeam])
        }
    }

    @Test fun `after a capture the flag stands on its own stand again`() {
        take()
        assertEquals(flagTeam.flagWeaponId, worn[EquipmentType.WEAPON.id]?.id)
        assertEquals(flagTeam.emptyStandObj, spawned.last().id)
        CastleWarsHandler.scoreFlag(player, flagTeam)
        assertEquals(flagTeam.homeFlagObj, spawned.last().id)
        assertEquals(stand.tile, spawned.last().tile)
        assertEquals(FlagStatus.SAFE, CastleWarsRound.flagStatus[flagTeam])
    }

    @Test fun `a dropped flag comes home at the end of the game`() {
        take()
        CastleWarsHandler.dropFlag(player, flagTeam)
        val dropped = spawned.last()
        assertEquals(flagTeam.droppedFlagObj, dropped.id)
        CastleWarsRound.reset()
        verify { world.remove(dropped) }
        assertEquals(flagTeam.homeFlagObj, spawned.last().id)
        assertEquals(FlagStatus.SAFE, CastleWarsRound.flagStatus[flagTeam])
    }
}
