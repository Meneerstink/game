package gg.rsmod.plugins.content.npcs

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.message.impl.IfSetTextMessage
import gg.rsmod.game.message.impl.ResumePauseButtonMessage
import gg.rsmod.game.model.attr.INTERACTING_NPC_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.queue.QueueTaskSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NpcServiceLogoutTests {
    @Test
    fun `logout cancels Zahurs pending cleaning`() {
        checkLogout(
            // Zahur's menu has 4 entries since the decanting service (8c80165fd): interface 232 = 224 + 2 * 4.
            "skills.herblore.Zahur_plugin", Npcs.ZAHUR, Items.GRIMY_GUAM, 2,
            "Pay 200 coins?", "DES_EA6", menu = 232,
        )
    }

    @Test
    fun `logout cancels Templetons pending sale`() {
        checkLogout(
            "skills.agility.Simon_templeton_plugin", Npcs.SIMON_TEMPLETON, Items.IVORY_COMB, 3,
            "Sell for 50 coins?", "DES_EA8", menu = 230,
        )
    }

    private fun checkLogout(script: String, npcId: Int, item: Int, serviceButton: Int, confirmation: String, diary: String, menu: Int) {
        val world = BacklogBundleWorld.world
        BacklogBundleWorld.bind("gg.rsmod.plugins.content.$script")
        val player = BacklogBundleWorld.player()
        val npc = mockk<Npc>(relaxed = true)
        every { npc.id } returns npcId
        every { npc.getTransform(player) } returns npcId
        every { npc.getTransmogId() } returns -1
        player.attr[INTERACTING_NPC_ATTR] = WeakReference(npc)
        player.inventory.add(item)
        player.inventory.add(Items.COINS_995, 205)

        val queues = Pawn::class.java.getDeclaredField("queues").apply { isAccessible = true }.get(player) as QueueTaskSet
        val talkSlot = world.definitions.get(NpcDef::class.java, npcId).options.indexOfFirst { it.equals("Talk-to", ignoreCase = true) } + 1
        assertTrue(world.register(player))
        try {
            assertTrue(world.plugins.executeNpc(player, npcId, talkSlot))
            queues.cycle()
            val intro = player.interfaces.getInterfaceAt(752, 13)
            assertTrue(intro in 241..244, "NPC introduction is open")
            queues.submitReturnValue(ResumePauseButtonMessage(intro, 0, 0))
            queues.cycle()
            assertTrue(player.interfaces.isVisible(menu), "Service menu $menu is open")
            queues.submitReturnValue(ResumePauseButtonMessage(menu, serviceButton, serviceButton))
            queues.cycle()
            verify { player.gameSystem.write(match<IfSetTextMessage> { it.parent == 228 && it.text == confirmation }) }

            player.handleLogout()
            queues.submitReturnValue(ResumePauseButtonMessage(228, 2, 2))
            queues.cycle()
            assertFalse(player.interfaces.optionsOpen)
            assertEquals(0, queues.size)
            assertFalse(world.players.any { it === player })
            assertEquals(1, player.inventory.getItemCount(item))
            assertEquals(205, player.inventory.getItemCount(Items.COINS_995))
            assertEquals(2, player.inventory.occupiedSlotCount)
            assertFalse(Diaries.isDone(player, diary))
        } finally {
            queues.terminateTasks()
            if (world.players.any { it === player }) world.unregister(player)
        }
    }
}
