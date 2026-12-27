package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.quests.foundation.bracket.HolyGrail
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HolyGrailTests {
    private val quest = HolyGrail

    private class Account(step: Int, progress: String?, tile: Tile = Tile(2742, 3236)) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            set(HolyGrail.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "holy_grail_progress"), progress)
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.equipment } returns equipment
            every { it.tile } returns tile
            every { it.world } returns world
        }
    }

    @Test
    fun `Entrana and Galahad lead to the whistles and the Titan`() {
        val priest = Account(1, "PRIEST")
        val galahad = Account(2, null)
        val whistle = Account(3, "WHISTLES")
        assertEquals(Npcs.HIGH_PRIEST, quest.helperStep(priest.player, 1)?.npc)
        assertNotNull(quest.extraDialogue(galahad.player, 2, Npcs.GALAHAD))
        assertEquals(quest.whistleTable, quest.helperStep(whistle.player, 3)?.location)
        val task = mockk<gg.rsmod.game.model.queue.QueueTask>(relaxed = true).also { every { it.ctx } returns whistle.player }
        kotlinx.coroutines.runBlocking { quest.blowWhistle(task) }
        verify { whistle.player.moveTo(Tile(2803, 4713)) }
        assertEquals(Npcs.BLACK_KNIGHT_TITAN, quest.helperStep(whistle.player, 3)?.npc)
        quest.titanDefeated(whistle.player)
        assertEquals(Npcs.FISHERMAN, quest.helperStep(whistle.player, 3)?.npc)
        assertFalse(quest.canUseFairyRing(whistle.player))
    }

    @Test
    fun `the Titan heals a lethal blow unless Excalibur is equipped at impact`() {
        val account = Account(3, "TITAN")
        val definition = mockk<NpcCombatDef>().also { every { it.lifepoints } returns 100 }
        val titan = mockk<Npc>(relaxed = true).also {
            every { it.combatDef } returns definition
            every { it.getCurrentLifepoints() } returns 10
        }
        fun hit(damage: Int) = Hit.Builder().hideHitbar().addHit(damage, HitType.MELEE.id).build().also {
            it.source = account.player
        }
        val nonLethal = hit(9)
        quest.modifyTitanHit(titan, nonLethal)
        assertEquals(9, nonLethal.hitmarks.single().damage)
        val wrongWeapon = hit(10)
        quest.modifyTitanHit(titan, wrongWeapon)
        assertEquals(0, wrongWeapon.hitmarks.single().damage)
        verify(exactly = 1) { titan.setCurrentLifepoints(100) }
        account.equipment[EquipmentType.WEAPON.id] = Item(Items.EXCALIBUR)
        val excalibur = hit(10)
        quest.modifyTitanHit(titan, excalibur)
        assertEquals(10, excalibur.hitmarks.single().damage)
        verify(exactly = 1) { titan.setCurrentLifepoints(100) }
    }

    @Test
    fun `old Grail and completed saves keep their hand-in and rewards`() {
        val account = Account(4, null)
        assertTrue(quest.canUseFairyRing(account.player))
        assertEquals(quest.grailTable, quest.helperStep(account.player, 4)?.location)
        account.inventory.add(Items.HOLY_GRAIL)
        assertEquals(Npcs.KING_ARTHUR, quest.helperStep(account.player, 4)?.npc)
        account.varps.setState(Varps.HOLY_GRAIL_PROGRESS, 10)
        assertEquals(5, quest.stage(account.player))
        assertTrue(quest.isFinished(account.player))
        assertEquals(2, quest.pointReward)
        assertEquals(listOf(Skills.PRAYER to 11_000.0, Skills.DEFENCE to 15_300.0), quest.reward.xp)
    }
}
