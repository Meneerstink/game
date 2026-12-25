package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.armor.DegradeTable
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Fist of Guthix after the RuneScape Wiki page (2026-12-25) and the donor darkanrs. */
class FistOfGuthixTests {
    private val defs get() = BacklogBundleWorld.world.definitions

    private fun nameOf(id: Int) = defs.get(ItemDef::class.java, id).name

    // ---- numbers ----

    @Test
    fun `the closer to the Fist the more charges, and the stone grows with them`() {
        assertEquals(28, FogArena.chargeRate(FogArena.CENTRE_TILES.first()))
        assertEquals(listOf(28, 21, 15, 10, 6, 3), listOf(0, 6, 12, 20, 30, 40).map { FogArena.chargeRate(FogArena.ORIGIN.transform(48 + it, 48)) })
        assertEquals(FistOfGuthix.STONES, listOf(0, 1000, 2999, 3000, 5000).map { FogMatch.stoneFor(it) })
        FistOfGuthix.STONES.forEach { assertEquals("Stone of power", nameOf(it)) }
    }

    @Test
    fun `the stone never drains a skill below half`() {
        assertEquals(96, FogMatch.drainedLevel(99, 99, rate = 28))
        assertEquals(98, FogMatch.drainedLevel(99, 99, rate = 3))
        assertEquals(49, FogMatch.drainedLevel(50, 99, rate = 28))
        assertEquals(40, FogMatch.drainedLevel(40, 99, rate = 28), "a level already under half stays")
    }

    @Test
    fun `whoever stays gets 500 or 150 charges on top`() {
        assertEquals(500, FogMatch.compensation(0, wasHunted = false, isHuntedNow = false))
        assertEquals(1150, FogMatch.compensation(1000, wasHunted = true, isHuntedNow = true))
        assertEquals(1000, FogMatch.compensation(1000, wasHunted = true, isHuntedNow = false))
        assertEquals(FogMatch.CHARGE_CAP, FogMatch.compensation(4990, wasHunted = true, isHuntedNow = true))
    }

    @Test
    fun `tokens and rating follow the wiki`() {
        assertEquals(1 + 10 + 9, FogResults.tokens(won = true, score = 5000, totalLevel = 2300))
        assertEquals(listOf(0, 1, 2, 3, 3), listOf(0, 600, 1600, 3100, 5000).map { FogResults.tokens(won = false, score = it, totalLevel = 2300) })
        assertEquals(11, FogResults.ratingChange(won = true, score = 1500, opponent = 900))
        assertEquals(-20, FogResults.ratingChange(won = false, score = 0, opponent = 5000))
        assertNull(FogResults.gloveOdds(149))
        assertEquals(listOf(200, 100, 25), listOf(150, 250, 900).map { FogResults.gloveOdds(it) })
    }

    @Test
    fun `four players start the minute, sixteen shorten it`() {
        assertEquals(0, FogQueue.nextCountdown(0, waiting = 3))
        assertEquals(100, FogQueue.nextCountdown(0, waiting = 4))
        assertEquals(59, FogQueue.nextCountdown(60, waiting = 5))
        assertEquals(0, FogQueue.nextCountdown(60, waiting = 3), "somebody left")
        assertEquals(25, FogQueue.nextCountdown(60, waiting = 16))
        assertEquals(100, FogQueue.nextCountdown(1, waiting = 5), "the odd one out waits a new minute")
    }

    @Test
    fun `elemental and catalytic runes pay for every rune`() {
        val fireBlast = mapOf(Items.FIRE_RUNE to 5, Items.AIR_RUNE to 4, Items.DEATH_RUNE to 1)
        assertEquals(mapOf(12850 to 9, 12851 to 1), FistOfGuthix.runeCost(fireBlast, { false }, 1000, 300))
        assertEquals(mapOf(12850 to 5, 12851 to 1), FistOfGuthix.runeCost(fireBlast, { it == Items.AIR_RUNE }, 1000, 300), "a staff of air still helps")
        assertNull(FistOfGuthix.runeCost(fireBlast, { false }, 8, 300))
        assertNull(FistOfGuthix.runeCost(fireBlast, { false }, 1000, 0))
    }

    // ---- shop and items ----

    @Test
    fun `every shop row sells the item its window shows, at the price printed there`() {
        val stages = listOf("100", "80", "60", "40", "20")
        FogReward.values().forEach { reward ->
            assertFalse(nameOf(reward.item).contains("null"), "$reward")
            if (reward.stages.size > 1) {
                assertEquals(stages, reward.stages.map { nameOf(it).substringAfterLast(' ') }, "$reward")
                assertTrue(nameOf(reward.empty).endsWith(" 0"), "$reward ${nameOf(reward.empty)}")
                assertEquals(6 * 6000, reward.stages.sumOf { DegradeTable.rowFor(it)!!.charges }, "$reward lasts six hours")
                assertEquals(reward.empty, DegradeTable.rowFor(reward.stages.last())!!.next)
            } else if (!reward.single) {
                assertTrue(nameOf(reward.empty).startsWith("Worn-out"), "$reward ${nameOf(reward.empty)}")
            }
        }
        assertEquals(FogReward.values().size, FogReward.values().map { it.button }.toSet().size)
        assertEquals(listOf("Battle-mage gloves", "Trickster gloves", "Vanguard gloves"), listOf(21465, 21470, 21475).map { nameOf(it) })
    }

    @Test
    fun `cache options and names of the cave`() {
        fun option(id: Int) = defs.get(ObjectDef::class.java, id).options[0]
        assertEquals(
            listOf("Enter", "Exit", "Go-through", "Look-at", "Take-stone", "Pass", "Enter", "Exit-through", "Exit-through"),
            listOf(20608, 30203, 30224, 30205, 30143, 30141, 30146, 30144, 30145).map { option(it) },
        )
        assertEquals(listOf("Fiara", "Reggie", "Getorix", "Pontimer", "Alran", "Banker"), (7600..7605).map { defs.get(NpcDef::class.java, it).name })
        assertEquals("Heal", defs.get(ItemDef::class.java, FistOfGuthix.BANDAGES).inventoryMenu[0])
        assertEquals("Teleport", defs.get(ItemDef::class.java, FistOfGuthix.TELE_ORB).inventoryMenu[0])
    }

    @Test
    fun `only worn gear, tokens and coins may come along`() {
        val player = BacklogBundleWorld.player()
        listOf(Items.SHARK, 2434, Items.FIRE_RUNE, Items.TINDERBOX_590, Items.LOGS).forEach { assertTrue(FistOfGuthix.isForbidden(player, Item(it)), nameOf(it)) }
        listOf(Items.ABYSSAL_WHIP, Items.RUNE_ARROW, FistOfGuthix.TOKEN, Items.COINS_995).forEach { assertFalse(FistOfGuthix.isForbidden(player, Item(it)), nameOf(it)) }
        assertTrue(FistOfGuthix.isForbidden(player, Item(defs.get(ItemDef::class.java, Items.ABYSSAL_WHIP).noteLinkId)), "a noted whip")
    }

    // ---- gloves and robes ----

    @Test
    fun `gloves double runecrafting, use themselves up and crumble`() {
        val player = BacklogBundleWorld.player()
        player.equipment[EquipmentType.GLOVES.id] = Item(FogGlove.AIR.item)
        val before = player.skills.getCurrentXp(Skills.RUNECRAFTING)
        FogGloves.runecrafted(player, Items.WATER_RUNE, 6.0, 28)
        assertEquals(before, player.skills.getCurrentXp(Skills.RUNECRAFTING), "the wrong rune gives nothing")
        FogGloves.runecrafted(player, Items.AIR_RUNE, 5.0, 28)
        assertTrue(player.skills.getCurrentXp(Skills.RUNECRAFTING) >= before + 140)
        assertEquals(972, FogGloves.usesLeft(player.equipment[EquipmentType.GLOVES.id]!!))
        player.equipment[EquipmentType.GLOVES.id]!!.attr[ItemAttribute.CHARGES] = 10
        FogGloves.runecrafted(player, Items.AIR_RUNE, 5.0, 28)
        assertNull(player.equipment[EquipmentType.GLOVES.id])
    }

    @Test
    fun `herb gloves turn half of the other herbs into their own`() {
        val player = BacklogBundleWorld.player()
        player.equipment[EquipmentType.GLOVES.id] = Item(FogGlove.KWUARM.item)
        val drop = listOf(Item(Items.GRIMY_GUAM, 1), Item(Items.COINS_995, 50))
        assertEquals(listOf(Items.GRIMY_KWUARM, Items.COINS_995), FogGloves.herbs(player, drop) { true }.map { it.id })
        assertEquals(99, FogGloves.usesLeft(player.equipment[EquipmentType.GLOVES.id]!!))
        assertEquals(listOf(Items.GRIMY_GUAM, Items.COINS_995), FogGloves.herbs(player, drop) { false }.map { it.id })
        assertEquals(99, FogGloves.usesLeft(player.equipment[EquipmentType.GLOVES.id]!!), "no kwuarm, no use")
    }

    @Test
    fun `a robe set only works complete and charged`() {
        val battle = FogRobes.RobeSet.BATTLE
        assertTrue(battle.isWorn(12866, 12873, 12880))
        assertTrue(battle.isWorn(12870, 12875, 12881), "worn stages still count")
        assertFalse(battle.isWorn(12871, 12873, 12880), "an empty hood does not")
        assertFalse(battle.isWorn(12866, 12873, null))
    }

    // ---- a whole match ----

    private fun entrant(name: String): Player =
        BacklogBundleWorld.player().also {
            it.username = name
            it.tile = FogArena.WAITING_PASSAGE
            FistOfGuthix.giveSupplies(it)
        }

    private fun matchOfTwo(): Triple<FogMatch, Player, Player> {
        val a = entrant("Hunter one")
        val b = entrant("Hunter two")
        val match = FogMatch(a, b)
        match.begin()
        return Triple(match, a, b)
    }

    private fun FogMatch.ticks(count: Int) = repeat(count) { tick() }

    @Test
    fun `two rounds, the roles swap, the best charge wins and nothing of the game stays behind`() {
        val (match, a, b) = matchOfTwo()
        assertTrue(FistOfGuthix.areOpponents(a, b))
        assertFalse(match.roundActive)
        assertEquals("The round hasn't started.", FistOfGuthix.attackRefusal(a, b, CombatClass.MELEE))
        match.ticks(5)
        assertTrue(match.roundActive)
        val hunted = if (match.isHunted(a)) a else b
        val hunter = match.other(hunted)
        assertNull(FistOfGuthix.attackRefusal(hunter, hunted, CombatClass.MAGIC))
        assertEquals("The hunted can't use combat magic.", FistOfGuthix.attackRefusal(hunted, hunter, CombatClass.MAGIC))
        assertNull(FistOfGuthix.attackRefusal(hunted, hunter, CombatClass.MELEE))

        match.takeStone(hunter)
        assertFalse(hunter.inventory.contains(FistOfGuthix.STONES[0]))
        match.takeStone(hunted)
        assertTrue(hunted.inventory.contains(FistOfGuthix.STONES[0]))
        hunted.inventory.remove(FistOfGuthix.STONES[0])
        hunted.equipment[EquipmentType.WEAPON.id] = Item(FistOfGuthix.STONES[0])
        assertEquals("You can't fight while holding the stone.", FistOfGuthix.attackRefusal(hunted, hunter, CombatClass.MELEE))
        hunted.tile = FogArena.CENTRE_TILES.first()
        match.ticks(25)
        assertEquals(5 * 28, match.side(hunted).score, "a pulse every five ticks")
        match.side(hunted).score = 1000
        match.died(hunted)
        assertFalse(match.roundActive)
        assertTrue(FistOfGuthix.STONES.none { hunted.inventory.contains(it) || hunted.equipment.contains(it) })

        match.ticks(5)
        assertTrue(match.roundActive)
        assertTrue(match.isHunted(hunter), "the roles swapped")
        match.ticks(FogMatch.ROUND_TICKS)
        assertEquals(FogMatch.Phase.FINISHED, match.phase)
        match.ticks(5)
        assertTrue(match.over)
        listOf(a, b).forEach { player ->
            assertNull(FistOfGuthix.matchOf(player))
            assertTrue(FistOfGuthix.MATCH_ITEMS.none { player.inventory.contains(it) })
            assertTrue(FogArena.inLobby(player.tile))
            assertFalse(player.hiddenFromOthers)
        }
        assertEquals(1, FogResults.wins(hunted))
        assertEquals(12, FogResults.rating(hunted))
        assertTrue(hunted.inventory.getItemCount(FistOfGuthix.TOKEN) >= 3)
        assertEquals(0, hunter.inventory.getItemCount(FistOfGuthix.TOKEN))
        assertEquals(0, FogResults.rating(hunter))
    }

    @Test
    fun `who leaves loses, the other one gets 500 charges and the win`() {
        val (match, a, b) = matchOfTwo()
        match.ticks(5)
        val hunted = if (match.isHunted(a)) a else b
        val hunter = match.other(hunted)
        match.forfeit(hunted)
        assertNull(FistOfGuthix.matchOf(hunted))
        assertTrue(FogArena.inLobby(hunted.tile))
        assertEquals(500, match.side(hunter).score)
        match.ticks(6)
        assertTrue(match.over)
        assertEquals(1, FogResults.wins(hunter))
        assertEquals(0, FogResults.wins(hunted))
        match.forfeit(hunted)
        assertEquals(0, hunted.inventory.getItemCount(FistOfGuthix.TOKEN))
    }

    @Test
    fun `carried out of the arena counts as leaving, and he stays where he is`() {
        val (match, a, b) = matchOfTwo()
        match.ticks(5)
        a.tile = gg.rsmod.game.model.Tile(3222, 3218)
        match.tick()
        assertNull(FistOfGuthix.matchOf(a))
        assertEquals(3222, a.tile.x)
        assertNotNull(FistOfGuthix.matchOf(b))
        assertTrue(FistOfGuthix.MATCH_ITEMS.none { a.inventory.contains(it) })
    }

    @Test
    fun `nobody else can touch the players and the match skulls nobody`() {
        val (match, a, b) = matchOfTwo()
        match.ticks(5)
        val outsider = BacklogBundleWorld.player()
        assertTrue(AreaState.canPlayersFight(a, b), "whatever their levels and protection")
        assertTrue(PvpSkull.isConsensualMatch(a, b))
        assertFalse(AreaState.canPlayersFight(outsider, a))
        assertFalse(AreaState.canPlayersFight(a, outsider))
        assertEquals("That player is playing Fist of Guthix.", FistOfGuthix.attackRefusal(outsider, a, CombatClass.RANGED))
        assertEquals("You can only fight your own opponent.", FistOfGuthix.attackRefusal(a, outsider, CombatClass.RANGED))
        listOf(RestrictedAction.EAT, RestrictedAction.DRINK, RestrictedAction.TELEPORT, RestrictedAction.AID).forEach {
            assertNotNull(FistOfGuthix.activityRefusal(a, it), "$it")
            assertNull(FistOfGuthix.activityRefusal(outsider, it), "$it")
        }
        assertNull(FistOfGuthix.activityRefusal(a, RestrictedAction.PRAYER))
        assertNull(FistOfGuthix.activityRefusal(a, RestrictedAction.SUMMON), "followers may come everywhere (owner 2026-12-25)")
    }
}
