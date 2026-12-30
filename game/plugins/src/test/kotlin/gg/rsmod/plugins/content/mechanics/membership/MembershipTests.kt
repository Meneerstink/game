package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.fs.def.ItemDef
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
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.mechanics.vote.VoteCasket
import gg.rsmod.plugins.content.newplayer.DeathsDelegate
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets
import gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import gg.rsmod.plugins.content.skills.summoning.UniquePet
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
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
        }

        @AfterClass
        @JvmStatic
        fun reset() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
        }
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
        every { world.npcUpdateBlocks } returns SummoningTestCache.npcUpdateBlocks
        val inventory = ItemContainer(SummoningTestCache.definitions, INVENTORY_KEY)
        val bank = ItemContainer(SummoningTestCache.definitions, BANK_KEY)
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        every { player.varcs } returns MutableList(2000) { 0 }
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
        on("2027-05-04")
        assertTrue(Membership.legendary(p), "the next payment may take some days")
        on("2027-05-06")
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
    fun `a renewal that arrives some days late follows the old month and pays its tokens at once`() {
        val p = player()
        on("2027-01-10")
        Membership.giveLegendary(p, 1)
        on("2027-02-13")
        Membership.giveLegendary(p, 1)
        assertEquals("2027-03-10", Membership.endDate(p))
        assertEquals(1800, tokens(p))
        assertEquals(0, Membership.payTokens(p))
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
        // PETSPEC-2912: Scrap, the starter pet, is free for everybody; Knockout Bob too (owner 2026-12-29). Sushi Chef is for the Store since 2026-12-30.
        val free = BarrowsPets.claimable(nobody)
        assertEquals(listOf<Any>(UniquePet.SCRAP, UniquePet.KNOCKOUT_BOB), free.toList<Any>())
        val member = player().also { Membership.giveMember(it) }
        val legendary = player().also { Membership.giveLegendary(it, 1) }
        for (p in listOf(member, legendary)) {
            assertEquals(listOf(26280, 26282), Membership.petsToClaim(p).map { assertNotNull(Pets.baseItem(it)) })
            assertEquals(BurdenTrinkets.Tier.values().toList(), Membership.trinketsToClaim(p))
        }
        assertEquals(free, BarrowsPets.claimable(member), "the Barrows pets are Legendary")
        assertEquals(8, BarrowsPets.claimable(legendary).size)
    }

    /** PETSPEC-2912: Death gives a new player a pet, once. */
    @Test
    fun `the starter pet is given once`() {
        val p = player()
        // PETS-TIERS-3012: one of three, Lil' Chicken too although Perdu does not have him.
        val three = listOf(UniquePet.SCRAP, UniquePet.KNOCKOUT_BOB, UniquePet.LIL_CHICKEN)
        assertEquals(three, DeathsDelegate.startersFor(p))
        assertEquals(three.toSet(), DeathsDelegate.STARTERS.keys)
        assertFalse(DeathsDelegate.giveStarterPet(p, UniquePet.SUSHI_CHEF))
        assertTrue(DeathsDelegate.giveStarterPet(p, UniquePet.LIL_CHICKEN))
        assertTrue(Pets.owns(p, assertNotNull(UniquePet.LIL_CHICKEN.variant).pet))
        assertTrue(DeathsDelegate.startersFor(p).isEmpty())
        three.forEach { assertFalse(DeathsDelegate.giveStarterPet(p, it), it.petName) }
        val scrap = player().also { DeathsDelegate.giveStarterPet(it, UniquePet.SCRAP) }
        assertFalse(BarrowsPets.claimable(scrap).any { it == UniquePet.SCRAP }, "Perdu has no second one")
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
        on("2027-02-14")
        Membership.onLogin(p)
        assertNotNull(LegendaryLooks.lookOf(worn.looks, false), "the grace days")
        on("2027-02-16")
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
    fun `the bank holds 516 items, 800 with a membership, and nobody loses an item when it ends`() {
        val p = player()
        val stackable = SummoningTestCache.definitions
        val ids = generateSequence(1000) { it + 1 }.filter { id ->
            stackable.getNullable(ItemDef::class.java, id)?.let { !it.noted && it.placeholderTemplate <= 0 && it.name.isNotBlank() && it.name != "null" } == true
        }.take(810).toList()
        fun fill() = ids.count { p.bank.add(it, 1, applyCreationRedirect = false).hasSucceeded() }
        on("2027-01-10")
        Bank.applySize(p)
        fill()
        assertEquals(516, p.bank.occupiedSlotCount)
        assertFalse(p.bank.hasSpace)
        assertEquals(-1, Bank.determineDepositSlot(p, Item(ids.last(), 1)), "bank full")
        assertEquals(0, Bank.determineDepositSlot(p, Item(ids.first(), 1)), "a stack he already has still grows")
        assertTrue(p.bank.add(ids.first(), 5).hasSucceeded())

        Membership.giveLegendary(p, 1)
        fill()
        assertEquals(800, p.bank.occupiedSlotCount)
        on("2027-03-10")
        Membership.onLogin(p)
        assertEquals(516, p.bank.slotLimit)
        assertEquals(800, p.bank.occupiedSlotCount, "nothing is lost")
        assertFalse(p.bank.hasSpace)
        repeat(300) { p.bank[799 - it] = null }
        assertTrue(p.bank.add(ids.last(), 1).hasSucceeded(), "room again below 516")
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
