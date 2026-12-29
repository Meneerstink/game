package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * DONATOR-DINGEN 01-03 (owner 2026-12-10: "alle barrows brothers daarvan een pet maken ... zelfde systeem als de huidige osrs
 * pets ... dus ook trinket erop", plus a goblin and a sheep): the eight pets DonatorPetTool made are ordinary 667 pets - they
 * follow, are picked up, have their Upgraded (trinket) form as npc and as item, a voice and their conversations.
 */
class DonatorPetsTests {
    companion object {
        private val DIR = Paths.get("..", "..", "data", "cfg", "pets").toFile()

        val NAMES = listOf("Blighted Ahrim", "1 HP Dharok", "Vampire Guthan", "Karil the Silent", "Tank Torag", "Verac the Merciless", "Pet goblin", "Pet sheep")

        @BeforeClass
        @JvmStatic
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
            Pets.installUpgrades(Pets.parseUpgrades(File(DIR, "pet_upgrades.tsv").readLines()))
            PetVoices.load(File(DIR, "pet_voices.tsv"))
        }

        @AfterClass
        @JvmStatic
        fun reset() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
        }
    }

    @Test
    fun `the eight donator pets are pets with an item, a follower and both Upgraded copies`() {
        val defs = SummoningTestCache.definitions
        for (name in NAMES) {
            val v = assertNotNull(Pets.variants.firstOrNull { it.classic && it.name == name }, "$name is not in pets_667.tsv")
            val item = defs.get(ItemDef::class.java, v.item)
            val npc = defs.get(NpcDef::class.java, v.npc)
            assertEquals(name, item.name)
            assertEquals(name, npc.name)
            assertTrue(npc.combatLevel <= 0, "$name shows combat level ${npc.combatLevel}")
            val ops = npc.options.filterNotNull().filter { it.isNotBlank() }
            assertTrue("Pick-up" in ops && ops.none { it.equals("Shear", ignoreCase = true) }, "$name ops $ops")
            // BARROWS-PETS-2: the brothers fight and can be fought back; the Goblin and the Sheep cannot.
            assertEquals(BarrowsPets.Brother.of(v.npc) != null, ops.any { it.equals("Attack", ignoreCase = true) }, "$name ops $ops")
            // Talk-to opens a dialogue with the pet's head: only a pet that has a chat head offers it.
            assertEquals(npc.chatheadModels?.isNotEmpty() == true, "Talk-to" in ops, "$name ops $ops, chat head ${npc.chatheadModels?.toList()}")

            val upNpc = assertNotNull(Pets.upgradedNpc(v.npc), "$name has no Upgraded npc")
            val up = defs.get(NpcDef::class.java, upNpc)
            assertEquals(BurdenTrinkets.upgradedName(name), up.name)
            assertTrue("Store" in up.options.filterNotNull() && "Pick-up" in up.options.filterNotNull(), "Upgraded $name ops ${up.options.toList()}")
            val upItem = assertNotNull(Pets.upgradedItems.firstOrNull { Pets.baseItemOf(it) == v.item }, "$name has no Upgraded item")
            assertEquals(BurdenTrinkets.upgradedName(name), defs.get(ItemDef::class.java, upItem).name)

            assertNotNull(PetVoices.idleVoiceOf(v.npc), "$name has no voice")
            // BARROWS-PETS-2512: the brothers have their own conversations (BarrowsPetTalk).
            val brother = BarrowsPets.Brother.of(v.npc)
            if (brother == null) assertTrue(ClassicPetTalk.chatsFor(v.npc)?.size in 2..3, "$name has no conversations")
            else assertTrue(BarrowsPetTalk.SCRIPTS.getValue(brother).chats.size >= 6, "$name has no conversations")
        }
    }
}
