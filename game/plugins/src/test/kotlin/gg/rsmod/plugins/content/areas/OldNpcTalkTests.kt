package gg.rsmod.plugins.content.areas

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.AncientArtifacts
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Audit 30-12: old conversations and shops that did not do what they say (OSRS Wiki and its transcripts). */
class OldNpcTalkTests {
    private fun source(path: String) = File("src/main/kotlin/gg/rsmod/plugins/content/$path").readText().replace("\r\n", "\n")

    @Test
    fun `every team cape is for sale at exactly one merchant`() {
        val sold = Regex("Items\\.TEAM(\\d+)_CAPE to").findAll(source("areas/wilderness/wilderness_cape_merchants.plugin.kts")).map { it.groupValues[1].toInt() }.toList()
        assertEquals((1..50).toList(), sold.sorted())
    }

    @Test
    fun `room in the inventory is counted, not the size of the inventory`() {
        val wrong = Regex("inventory\\.capacity < \\d")
        val files = File("src/main/kotlin/gg/rsmod/plugins/content/areas").walkTopDown().filter { it.isFile && wrong.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList(), files) // the Wise Old Man took 99,000 coins and gave no Quest Point cape
    }

    @Test
    fun `refusing King Roald does not start the quest`() {
        val talk = source("areas/varrock/king_roald.plugin.kts").substringAfter("suspend fun kingRoaldDialogue(").substringBefore("\n}\n")
        assertTrue(talk.indexOf("return") in 0 until talk.indexOf("startQuest"))
    }

    @Test
    fun `every question to Thurgo has an answer`() {
        val thurgo = source("areas/asgarnia/thurgo.plugin.kts")
        val asked = Regex("getDialogue\\(this, player, option = \"([^\"]+)\"\\)").findAll(thurgo).map { it.groupValues[1] }.toSet()
        val answers = thurgo.substringAfter("suspend fun getDialogue(").lines().filter { it.trimEnd().endsWith("-> {") }.joinToString()
        assertTrue(asked.size >= 4)
        asked.forEach { assertTrue("\"$it\"" in answers, "Thurgo says nothing to: $it") }
    }

    @Test
    fun `a teleport by an npc is no way out of a fight`() {
        assertTrue("requestNpcTeleport(player)" in source("areas/wilderness/mage_of_zamorak.plugin.kts"))
        assertTrue("requestNpcTeleport(player)" in source("areas/lumbridge/shamus.plugin.kts"))
        assertTrue("requestNpcTeleport(player)" in File("src/main/kotlin/gg/rsmod/plugins/api/ext/PlayerExt.kt").readText().substringAfter("fun essenceTeleport("))
    }

    @Test
    fun `reaching the canoe early does not cancel the work`() {
        assertTrue("return@lockingQueue" !in source("mechanics/canoes/canoes.plugin.kts"))
    }

    @Test
    fun `the restless ghost pays once`() {
        val skull = source("areas/lumbridge/ghost_coffin.plugin.kts").substringAfter("item = Items.MUDDY_SKULL) {").substringBefore("theRestLessGhost.finishQuest(player)")
        assertTrue("finishedQuest(theRestLessGhost)" in skull && "!in 3..4" in skull && "remove(Items.MUDDY_SKULL).hasSucceeded()" in skull)
    }

    @Test
    fun `a full inventory does not lose the coins in the castle`() {
        assertTrue(Regex("add\\(Item\\(Items\\.COINS_995, 25\\)\\)\\.hasSucceeded\\(\\)\\) \\{\\s*player\\.setVarbit").containsMatchIn(source("areas/lumbridge/pile_of_coins.plugin.kts")))
    }

    @Test
    fun `a name on the group board carries no client tags`() {
        assertEquals("img=1Bandos", gg.rsmod.plugins.content.mechanics.lfg.Lfg.label(" <img=1>Bandos|"))
        assertEquals(40, gg.rsmod.plugins.content.mechanics.lfg.Lfg.label("x".repeat(200)).length)
    }

    @Test
    fun `Shamus only moves Lost City on once`() {
        assertTrue("== LostCity.FOUND_SHAMUS) it.player.advanceToNextStage(LostCity)" in source("areas/lumbridge/shamus.plugin.kts"))
    }

    @Test
    fun `an artefact whose coins do not fit is kept`() {
        val definitions: DefinitionSet =
            mockk<DefinitionSet>(relaxed = true).also { defs ->
                every { defs.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).apply { stacks = secondArg<Int>() == Items.COINS_995 } }
            }
        val bag = ItemContainer(definitions, 28, ContainerStackType.NORMAL)
        bag[0] = Item(Items.ANCIENT_STATUETTE)
        bag[1] = Item(Items.RUBY_CHALICE)
        assertEquals(5_250_000, AncientArtifacts.sellAll(bag))
        assertEquals(5_250_000, bag.getItemCount(Items.COINS_995))
        assertEquals(1, bag.occupiedSlotCount)

        bag.removeAll()
        bag[0] = Item(Items.COINS_995, Int.MAX_VALUE - 1_000_000)
        bag[1] = Item(Items.ANCIENT_STATUETTE)
        bag[2] = Item(Items.RUBY_CHALICE)
        assertEquals(250_000, AncientArtifacts.sellAll(bag))
        assertEquals(Items.ANCIENT_STATUETTE, bag[1]!!.id)
    }

    @Test
    fun `the pottery oven offers pottery and no unfinished potions`() {
        val carried = listOf(Items.GUAM_POTION_UNF, Items.POT_UNFIRED, Items.POT_UNFIRED, Items.EMPTY_POT, Items.CRACKED_FISHING_URN_UNF, Items.CLAY_RING_UNFIRED)
        assertEquals(
            listOf(Items.POT_UNFIRED, Items.CRACKED_FISHING_URN_UNF, Items.CLAY_RING_UNFIRED),
            gg.rsmod.plugins.content.skills.crafting.pottery.PotteryData.ovenPieces(carried),
        )
    }

    @Test
    fun `the last charge of a combat bracelet leaves the empty bracelet`() {
        assertEquals(Items.COMBAT_BRACELET, Items.COMBAT_BRACELET_1 + 2)
        assertTrue("in Items.COMBAT_BRACELET_4..Items.COMBAT_BRACELET_1 -> original + 2" in source("items/jewellery/combat_bracelet.plugin.kts"))
    }
}
