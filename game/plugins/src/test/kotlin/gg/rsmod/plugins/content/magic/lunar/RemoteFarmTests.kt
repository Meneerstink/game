package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.magic.N72Fixture
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import io.mockk.verify
import kotlin.test.*

class RemoteFarmTests {
    @Test fun `cast pays the runes and 79 XP once and opens the patch window`() {
        N72Fixture(Spellbook.LUNAR).use { f ->
            f.runes(SpellbookData.REMOTE_FARM, 2)
            assertTrue(RemoteFarm.cast(f.player))
            assertTrue(f.player.isInterfaceVisible(RemoteFarm.INTERFACE))
            SpellbookData.REMOTE_FARM.runes.forEach { assertEquals(it.amount, f.inventory.getItemCount(it.id)) }
            assertFalse(RemoteFarm.cast(f.player))
            verify(exactly = 1) { f.player.addXp(Skills.MAGIC, 79.0) }
        }
    }

    @Test fun `every patch of the game has exactly one row`() {
        assertEquals(Patch.values().toSet(), RemoteFarm.ROWS.values.toSet())
        assertEquals(Patch.values().size, RemoteFarm.ROWS.size)
        assertEquals(RemoteFarm.STATUS_COMPONENTS.size, RemoteFarm.STATUS_COMPONENTS.toSet().size)
        assertTrue(RemoteFarm.ROWS.keys.none { it in RemoteFarm.BINS })
        assertEquals("Karamja calquat", RemoteFarm.name(Patch.Calquat))
    }

    @Test fun `cure patch cures only a diseased patch`() {
        N72Fixture(Spellbook.LUNAR).use { f ->
            f.runes(SpellbookData.REMOTE_FARM)
            val patch = Patch.FaladorHerb
            val component = RemoteFarm.ROWS.entries.single { it.value == patch }.key
            val state = f.player.farmingManager().getPatchManager(patch).state
            f.varps.setState(patch.id, 3)
            state.plantSeed(Seed.Guam)
            state.growSeed() // a crop cannot fall ill in its first stage
            state.disease()
            RemoteFarm.cure(f.player, component)
            assertTrue(state.isDiseased, "no window, no cure")
            assertTrue(RemoteFarm.cast(f.player))
            RemoteFarm.cure(f.player, component)
            assertFalse(state.isDiseased)
            assertEquals("Is growing healthy.", RemoteFarm.status(state))
            val stage = state.growthStage
            RemoteFarm.cure(f.player, component)
            assertEquals(stage, state.growthStage, "a healthy patch is left alone")
        }
    }
}
