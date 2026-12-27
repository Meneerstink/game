package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.social.ChatCrown
import gg.rsmod.game.service.store.PurchaseLedger
import gg.rsmod.game.service.store.PurchaseLedger.Status
import gg.rsmod.game.service.store.StoreProducts.PackItem
import gg.rsmod.game.service.store.StoreProducts.Product
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.skills.summoning.PetAccess
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import gg.rsmod.plugins.content.skills.summoning.UniquePet
import io.mockk.every
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** TIERS-2612 (owner 2026-12-26): what someone buys on the website is in the game: the tier with its crown, the pack in the inventory. */
class StoreDeliveryTests {
    companion object {
        private val DIR = File("../../data/cfg/pets")

        @BeforeClass
        @JvmStatic
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
            Pets.installItemUpgrades(Pets.parseUpgrades(File(DIR, "pet_item_upgrades.tsv").readLines()))
        }

        @AfterClass
        @JvmStatic
        fun reset() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
        }
    }

    private val ledger = PurchaseLedger(null)
    private val products =
        listOf(
            Product("member", "78 Member", member = true),
            Product("legendary", "78 Legendary", legendaryMonths = 1),
            Product("starter", "Starter Pack", tokens = 500, once = true),
            Product("pack", "Test pack", items = listOf(PackItem(Items.ABYSSAL_WHIP, 2), PackItem(Items.COINS_995, 1000))),
            Product("durial", "Durial321", pets = listOf("Durial321")),
            Product("petpack", "Pet pack", tokens = 100, pets = listOf("Durial321", "Backstabber")),
            Product("typo", "Nobody", pets = listOf("Durial322")),
        ).associateBy { it.id }

    private fun player(): Player {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns SummoningTestCache.definitions
        val inventory = ItemContainer(SummoningTestCache.definitions, INVENTORY_KEY)
        val bank = ItemContainer(SummoningTestCache.definitions, BANK_KEY)
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        every { player.varcs } returns MutableList(2000) { 0 }
        every { player.inventory } returns inventory
        every { player.bank } returns bank
        every { player.containers } returns linkedMapOf(INVENTORY_KEY to inventory, BANK_KEY to bank)
        every { player.username } returns "Big Bob"
        return player
    }

    private fun buy(
        player: Player,
        product: String,
        id: String = "cs_$product",
    ): Int {
        ledger.record(id, "big_bob", product, "pi_$id")
        return StoreDelivery.deliver(player, ledger) { products[it] }
    }

    private fun tokens(player: Player) = player.attr[StoreCatalogue.Currency.DONATOR.attr] ?: 0

    @Test
    fun `a bought tier is there at once with its crown, and only once`() {
        val p = player()
        assertEquals(1, buy(p, "member"))
        assertEquals(ChatCrown.MEMBER, Membership.crown(p))
        assertEquals(1, buy(p, "legendary"))
        assertEquals(ChatCrown.LEGENDARY, Membership.crown(p))
        assertEquals(900, tokens(p))
        assertEquals(0, StoreDelivery.deliver(p, ledger) { products[it] }, "the next login gives nothing again")
        assertEquals(900, tokens(p))
    }

    @Test
    fun `a pack comes into the inventory, and waits as long as there is no room`() {
        val p = player()
        assertEquals(1, buy(p, "pack"))
        assertEquals(2, p.inventory.getItemCount(Items.ABYSSAL_WHIP))
        assertEquals(1000, p.inventory.getItemCount(Items.COINS_995))

        for (slot in 0 until p.inventory.capacity) p.inventory[slot] = Item(Items.ABYSSAL_WHIP, 1)
        p.bank.slotLimit = 0
        assertEquals(0, buy(p, "pack", "cs_2"))
        assertEquals(Status.PENDING, ledger.order("cs_2")!!.status)
        p.bank.slotLimit = 516
        assertEquals(1, StoreDelivery.deliver(p, ledger) { products[it] })
        assertEquals(1000, p.bank.getItemCount(Items.COINS_995), "a full inventory: into the bank")
        assertEquals(2, p.bank.getItemCount(Items.ABYSSAL_WHIP))
    }

    @Test
    fun `Member and the Starter Pack twice give nothing the second time and are marked for a refund`() {
        val p = player()
        buy(p, "member")
        assertEquals(0, buy(p, "member", "cs_again"))
        assertEquals(Status.ALREADY_OWNED, ledger.order("cs_again")!!.status)
        buy(p, "starter")
        assertEquals(0, buy(p, "starter", "cs_starter2"))
        assertEquals(500, tokens(p))

        val given = player().also { Membership.giveStarterPack(it) }
        assertEquals(0, buy(given, "starter", "cs_starter3"), "staff gave it to him already")
        assertEquals(500, tokens(given))
    }

    @Test
    fun `money back takes the tier and the tokens away again`() {
        val p = player()
        buy(p, "legendary")
        buy(p, "starter")
        ledger.reverse("pi_cs_legendary")
        ledger.reverse("pi_cs_starter")
        StoreDelivery.deliver(p, ledger) { products[it] }
        assertEquals(ChatCrown.NONE, Membership.crown(p))
        assertEquals(0, tokens(p), "the 500 of the pack and the 900 of the month are gone")
        assertTrue(ledger.waiting("big bob").isEmpty())
    }

    @Test
    fun `an order for a product that does not exist any more keeps waiting`() {
        val p = player()
        assertEquals(0, buy(p, "gone"))
        assertEquals(Status.PENDING, ledger.order("cs_gone")!!.status)
    }

    // PETS-9-2712: a fighting pet from the website. Closed pets ("DICHT") stay in the backpack of whoever is no admin, so nothing has to follow here.
    private val durial by lazy { UniquePet.DURIAL321.variant!! }

    @Test
    fun `a bought pet is his for good, twice is marked for a refund`() {
        PetAccess.install(emptyMap())
        val p = player()
        assertEquals(1, buy(p, "durial"))
        assertEquals(1, p.inventory.getItemCount(durial.item))
        assertTrue(durial.pet in Pets.ownedOnce(p), "Perdu knows him")
        assertEquals(0, buy(p, "durial", "cs_twice"))
        assertEquals(Status.ALREADY_OWNED, ledger.order("cs_twice")!!.status)
        p.inventory.remove(durial.item)
        assertEquals(listOf(durial.pet), Pets.lost(p), "lost: free again from Perdu")
        assertEquals(0, buy(p, "durial", "cs_lost"), "he still has him, at Perdu")
    }

    @Test
    fun `a pack with a pet he has still gives the rest, a pet nobody knows waits for staff`() {
        PetAccess.install(emptyMap())
        val p = player()
        buy(p, "durial")
        assertEquals(1, buy(p, "petpack"))
        assertEquals(1, p.inventory.getItemCount(durial.item), "one of each pet")
        assertEquals(1, p.inventory.getItemCount(UniquePet.STRANGER.variant!!.item))
        assertEquals(100, tokens(p))
        assertEquals(0, buy(p, "typo"))
        assertEquals(Status.PENDING, ledger.order("cs_typo")!!.status)
    }

    @Test
    fun `money back takes the pet away, Perdu does not give him again`() {
        PetAccess.install(emptyMap())
        val p = player()
        buy(p, "durial")
        ledger.reverse("pi_cs_durial")
        StoreDelivery.deliver(p, ledger) { products[it] }
        assertEquals(0, p.inventory.getItemCount(durial.item))
        assertTrue(Pets.ownedOnce(p).isEmpty() && Pets.lost(p).isEmpty())
        assertEquals(1, buy(p, "durial", "cs_new"), "bought again: he comes again")
    }
}
