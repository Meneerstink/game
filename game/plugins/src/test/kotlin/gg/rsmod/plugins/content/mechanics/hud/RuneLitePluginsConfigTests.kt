package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * RUNELITE-PLUGINS-12 (owner 04-12 'standaard zoals RuneLite'): the RuneLite plugins added to the 78 Plugins list are stored with
 * the account, on/off by default as RuneLite's enabledByDefault, with RuneLite's defaults and ranges.
 */
class RuneLitePluginsConfigTests {
    private fun player(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        return player
    }

    @Test
    fun `on or off by default as RuneLite`() {
        val player = player()
        for (plugin in listOf("antidrag", "tileindicators", "menuentryswapper", "statusbars")) {
            assert(plugin in ClientHudConfig.PLUGINS) { plugin }
            assertEquals("false", ClientHudConfig.get(player, "$plugin.enabled"), plugin)
        }
        for (plugin in listOf("groundmarkers", "xptracker", "itemcharges", "bosstimers", "wildylines", "barrowsdoors", "coxtimers", "npcindicators", "npcunaggroarea", "slayer")) {
            assert(plugin in ClientHudConfig.PLUGINS) { plugin }
            assertEquals("true", ClientHudConfig.get(player, "$plugin.enabled"), plugin)
        }
    }

    @Test
    fun `defaults and ranges match the RuneLite configs`() {
        val player = player()
        assertEquals("30", ClientHudConfig.get(player, "antidrag.dragDelay"))
        assertEquals("true", ClientHudConfig.get(player, "antidrag.onShiftOnly"))
        assertEquals("true", ClientHudConfig.get(player, "tileindicators.highlightDestinationTile"))
        assertEquals("ffffff00", ClientHudConfig.get(player, "groundmarkers.markerColor"))
        // RUNELITE-PLUGINS-12/06: ItemChargeConfig - potion doses off, teleport charges on, warnings at 1 (red) and 2 (yellow).
        assertEquals("false", ClientHudConfig.get(player, "itemcharges.showPotionDoseCount"))
        assertEquals("true", ClientHudConfig.get(player, "itemcharges.showTeleportCharges"))
        assertEquals("1", ClientHudConfig.get(player, "itemcharges.veryLowWarning"))
        assertEquals("2", ClientHudConfig.get(player, "itemcharges.lowWarning"))
        assertEquals("ffff0000", ClientHudConfig.get(player, "itemcharges.veryLowWarningColor"))
        assertEquals("50", ClientHudConfig.get(player, "groundmarkers.fillOpacity"))
        assertEquals("true", ClientHudConfig.get(player, "menuentryswapper.swapBanker"))
        assertEquals("false", ClientHudConfig.get(player, "menuentryswapper.swapBones"))
        assertEquals("CLIMB", ClientHudConfig.get(player, "menuentryswapper.swapStairsLeftClick"))
        assertEquals("HITPOINTS", ClientHudConfig.get(player, "statusbars.leftBarMode"))
        assertEquals("PRAYER", ClientHudConfig.get(player, "statusbars.rightBarMode"))
        assertEquals("XP_GAINED", ClientHudConfig.get(player, "xptracker.xpPanelLabel1"))
        assertEquals("ACTIONS_LEFT", ClientHudConfig.get(player, "xptracker.xpPanelLabel4"))
        assert(ClientHudConfig.set(player, "groundmarkers.fillOpacity", "255"))
        assert(!ClientHudConfig.set(player, "groundmarkers.fillOpacity", "256"))
        assert(!ClientHudConfig.set(player, "statusbars.barWidth", "41"))
        assert(ClientHudConfig.set(player, "menuentryswapper.shopBuy", "BUY_10"))
        assert(!ClientHudConfig.set(player, "menuentryswapper.shopBuy", "BUY_100"))
        assert(ClientHudConfig.set(player, "statusbars.rightBarMode", "SPECIAL_ATTACK"))
    }
}
