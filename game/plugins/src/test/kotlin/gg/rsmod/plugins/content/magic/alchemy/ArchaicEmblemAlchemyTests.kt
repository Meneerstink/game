package gg.rsmod.plugins.content.magic.alchemy

import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.attr.INTERACTING_ITEM
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.magic.N72Fixture
import gg.rsmod.plugins.content.magic.RunePouch
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds
import io.mockk.verify
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArchaicEmblemAlchemyTests {
    @Test
    fun `high and low alchemy refuse every emblem tier before consuming runes or charging a cast`() {
        for ((spell, component) in listOf(SpellbookData.LOW_ALCHEMY to 38, SpellbookData.HIGH_ALCHEMY to 59)) {
            N72Fixture().use { f ->
                f.f.load("magic.alchemy.Alchemy_plugin")
                f.inventory[1] = Item(Items.NATURE_RUNE, 15)
                f.inventory[2] = RunePouch.withContents(Item(Items.RUNE_POUCH), listOf(Item(Items.FIRE_RUNE, 20)))
                f.f.equipment[3] = Item(Items.STAFF_OF_FIRE)
                for (tier in 1..10) {
                    val id = if (tier == 5) BreachIds.ARCHAIC_EMBLEM_TIER_5 else 1000 + tier
                    f.f.def(id).apply {
                        if (tier != 5) name = "Archaic emblem (tier $tier)"
                        tradeable = true
                    }
                    val emblem = Item(id)
                    f.inventory[0] = emblem
                    f.f.attrs[INTERACTING_ITEM] = WeakReference(emblem)
                    val before = f.inventory.toMap()
                    assertTrue(f.f.repo.executeSpellOnItem(f.player, (192 shl 16) or component))
                    f.tick()
                    assertEquals(before, f.inventory.toMap())
                    assertEquals(20, RunePouch.contents(f.inventory[2]!!).single().amount)
                }
                verify(exactly = 10) {
                    f.player.write(match<MessageGameMessage> { it.message == Alchemy.EMBLEM_REFUSAL_MESSAGE })
                }
                verify(exactly = 0) { f.player.addXp(any(), any<Double>()) }
            }
        }
    }

    @Test
    fun `a banked emblem does not prevent alchemy of an inventory item`() {
        N72Fixture().use { f ->
            f.f.load("magic.alchemy.Alchemy_plugin")
            val coins = Item(Items.COINS_995, 10)
            f.inventory[0] = coins
            f.f.attrs[INTERACTING_ITEM] = WeakReference(coins)
            f.f.bank[0] = Item(BreachIds.ARCHAIC_EMBLEM_TIER_5)
            f.runes(SpellbookData.HIGH_ALCHEMY)

            assertTrue(f.f.repo.executeSpellOnItem(f.player, (192 shl 16) or 59))
            f.tick()
            assertEquals(BreachIds.ARCHAIC_EMBLEM_TIER_5, f.f.bank[0]?.id)
            verify(exactly = 0) {
                f.player.write(match<MessageGameMessage> { it.message == Alchemy.EMBLEM_REFUSAL_MESSAGE })
            }
        }
    }
}
