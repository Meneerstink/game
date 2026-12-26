package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.social.ChatCrown
import gg.rsmod.game.model.social.SocialHooks
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.mechanics.vote.VoteCasket
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets
import gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** TIERS-2612 (owner 2026-12-26): 78 Member for good, 78 Legendary per month with 900 tokens a month, the Starter Pack once. */
class MembershipTests {
    companion object {
        private val DIR = Paths.get("..", "..", "data", "cfg", "pets").toFile()

        @BeforeClass
        @JvmStatic
        fun load() = Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))

        @AfterClass
        @JvmStatic
        fun reset() = Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
    }

    @After
    fun realClock() {
        Membership.clock = Clock.systemUTC()
    }

    private fun on(day: String) {
        Membership.clock = Clock.fixed(Instant.parse("${day}T12:00:00Z"), ZoneOffset.UTC)
    }

    private fun player(): Player {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns SummoningTestCache.definitions
        val inventory = ItemContainer(SummoningTestCache.definitions, INVENTORY_KEY)
        val bank = ItemContainer(SummoningTestCache.definitions, BANK_KEY)
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        every { player.inventory } returns inventory
        every { player.bank } returns bank
        every { player.containers } returns linkedMapOf(INVENTORY_KEY to inventory, BANK_KEY to bank)
        return player
    }

    private fun tokens(player: Player) = player.attr[StoreCatalogue.Currency.DONATOR.attr] ?: 0

    @Test
    fun `Legendary ends on its day and pays 900 tokens for every month, no more`() {
        val p = player()
        on("2027-01-31")
        assertFalse(Membership.legendary(p))
        assertTrue(Membership.giveLegendary(p, 3))
        assertEquals("2027-04-30", Membership.endDate(p))
        assertEquals(900, tokens(p), "the first month at once")
        assertEquals(0, Membership.payTokens(p), "a second login the same day gives nothing")
        on("2027-03-01")
        Membership.payTokens(p)
        assertEquals(1800, tokens(p))
        on("2027-04-29")
        Membership.payTokens(p)
        assertEquals(2700, tokens(p))
        assertTrue(Membership.legendary(p) && Membership.member(p), "Legendary holds everything of a Member")
        on("2027-05-01")
        Membership.payTokens(p)
        assertEquals(2700, tokens(p), "three months paid is three times 900")
        assertFalse(Membership.legendary(p))
        assertFalse(Membership.member(p))
    }

    @Test
    fun `renewing early adds behind the time left, a player away for months gets all his tokens`() {
        val p = player()
        on("2027-01-10")
        Membership.giveLegendary(p, 1)
        on("2027-01-20")
        Membership.giveLegendary(p, 1)
        assertEquals("2027-03-10", Membership.endDate(p))
        assertEquals(900, tokens(p), "the second month's tokens come when that month starts")
        on("2027-06-01")
        Membership.payTokens(p)
        assertEquals(1800, tokens(p))
        Membership.giveLegendary(p, 1)
        assertEquals("2027-07-01", Membership.endDate(p), "a lapsed one starts again today")
        assertEquals(2700, tokens(p))
        assertFalse(Membership.giveLegendary(p, 0))
        assertFalse(Membership.giveLegendary(p, 13))
    }

    @Test
    fun `Member and the Starter Pack are given once`() {
        val p = player()
        assertTrue(Membership.giveMember(p))
        assertFalse(Membership.giveMember(p))
        assertTrue(Membership.member(p))
        assertFalse(Membership.legendary(p))
        assertTrue(Membership.giveStarterPack(p))
        assertFalse(Membership.giveStarterPack(p))
        assertEquals(500, tokens(p))
    }

    @Test
    fun `both tiers get the goblin, the sheep and all five trinkets, only Legendary the Barrows pets`() {
        val nobody = player()
        assertFalse(Membership.hasClaims(nobody))
        assertTrue(BarrowsPets.claimable(nobody).isEmpty())
        val member = player().also { Membership.giveMember(it) }
        val legendary = player().also { Membership.giveLegendary(it, 1) }
        for (p in listOf(member, legendary)) {
            assertEquals(listOf(26280, 26282), Membership.petsToClaim(p).map { assertNotNull(Pets.baseItem(it)) })
            assertEquals(BurdenTrinkets.Tier.values().toList(), Membership.trinketsToClaim(p))
        }
        assertTrue(BarrowsPets.claimable(member).isEmpty(), "the Barrows pets are Legendary")
        assertEquals(6, BarrowsPets.claimable(legendary).size)
    }

    @Test
    fun `a trinket he already has is not given again`() {
        val p = player().also { Membership.giveMember(it) }
        p.bank.add(BurdenTrinkets.Tier.KALPHITE.item, 1)
        assertEquals(BurdenTrinkets.Tier.values().toList() - BurdenTrinkets.Tier.KALPHITE, Membership.trinketsToClaim(p))
        BurdenTrinkets.recordOwned(p)
        p.bank.remove(BurdenTrinkets.Tier.KALPHITE.item, 1)
        assertFalse(BurdenTrinkets.Tier.KALPHITE in Membership.trinketsToClaim(p), "a lost one is Perdu's free return")
    }

    @Test
    fun `a Legendary look comes off after the last day, an ordinary look stays`() {
        val p = player()
        var worn = Appearance(LegendaryLooks.looksFor(0, false), Appearance.DEFAULT.colors.copyOf(), Gender.MALE)
        every { p.appearance } answers { worn }
        every { p.appearance = any() } answers { worn = firstArg() }
        on("2027-01-10")
        Membership.giveLegendary(p, 1)
        Membership.onLogin(p)
        assertNotNull(LegendaryLooks.lookOf(worn.looks, false), "still Legendary")
        on("2027-02-11")
        Membership.onLogin(p)
        assertTrue(worn.looks.contentEquals(Appearance.DEFAULT.looks))
        val own = worn
        Membership.onLogin(p)
        assertTrue(own === worn)
        assertFalse(CharacterCreatorRules.rights(p).legendary)
    }

    @Test
    fun `a vote casket holds 500,000 coins and is kept when they do not fit`() {
        val p = player()
        p.inventory[3] = Item(VoteCasket.ITEM, 1)
        assertTrue(VoteCasket.open(p, 3))
        assertEquals(500_000, p.inventory.getItemCount(Items.COINS_995))
        assertEquals(0, p.inventory.getItemCount(VoteCasket.ITEM))
        assertFalse(VoteCasket.open(p, 3), "no casket in that slot any more")

        val rich = player()
        rich.inventory[0] = Item(Items.COINS_995, Int.MAX_VALUE - 10)
        rich.inventory[1] = Item(VoteCasket.ITEM, 1)
        assertFalse(VoteCasket.open(rich, 1))
        assertEquals(1, rich.inventory.getItemCount(VoteCasket.ITEM), "the casket stays")
        assertEquals(Int.MAX_VALUE - 10, rich.inventory.getItemCount(Items.COINS_995))

        val full = player()
        for (slot in 0 until full.inventory.capacity) full.inventory[slot] = Item(Items.ABYSSAL_WHIP, 1)
        full.inventory[5] = Item(VoteCasket.ITEM, 1)
        assertTrue(VoteCasket.open(full, 5), "the last casket makes room for its own coins")
        assertEquals(500_000, full.inventory.getItemCount(Items.COINS_995))
    }

    @Test
    fun `a Member has the white crown, a Legendary the purple one, staff keep their own`() {
        val p = player()
        on("2027-01-10")
        assertEquals(ChatCrown.NONE, Membership.crown(p))
        Membership.giveMember(p)
        assertEquals(ChatCrown.MEMBER, Membership.crown(p))
        Membership.giveLegendary(p, 1)
        assertEquals(ChatCrown.LEGENDARY, Membership.crown(p))
        on("2027-03-10")
        assertEquals(ChatCrown.MEMBER, Membership.crown(p), "back to the Member crown when Legendary ends")

        val hooks = SocialHooks().also { it.memberCrown = { m -> Membership.crown(m) } }
        every { p.world.socialHooks } returns hooks
        every { p.privilege } returns Privilege.DEFAULT
        assertEquals(ChatCrown.MEMBER, ChatCrown.of(p))
        assertEquals("<img=5>", ChatCrown.tag(p))
        every { p.privilege } returns Privilege(3, 2, "Owner", emptySet())
        assertEquals(ChatCrown.STAFF, ChatCrown.of(p))
        assertEquals("<img=1>", ChatCrown.tag(p))
    }
}
