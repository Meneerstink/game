package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.PointBalance
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.social.ChatCrown
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.inter.gameframe.AccountManagement
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets
import gg.rsmod.plugins.content.skills.summoning.Pets
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * TIERS-2612 (owner 2026-12-26, chosen question by question): the two tiers and the Starter Pack.
 *  - 78 Member: once, for good ([CharacterCreatorRules.MEMBER78]). The 10 member skins, Pet goblin + Pet sheep, all five burden
 *    trinkets, 800 bank spaces and the white crown.
 *  - 78 Legendary: per month ([LEGENDARY_UNTIL]). Everything of a Member, the six Barrows pets, the nine looks and
 *    [LEGENDARY_TOKENS] tokens for every month paid. [CharacterCreatorRules.LEGENDARY78] stays the staff switch without an end date.
 *  - Starter Pack: once per account, [STARTER_TOKENS] tokens (its outfit is chosen later).
 *
 * Bought on the website they come in through StoreDelivery; staff can hand them out as well (membership.plugin.kts).
 */
object Membership {
    const val LEGENDARY_TOKENS = 900
    const val STARTER_TOKENS = 500
    const val MAX_MONTHS = 12

    /** Epoch second (UTC) the paid 78 Legendary ends. */
    val LEGENDARY_UNTIL = AttributeKey<Int>(persistenceKey = "legendary78_until")

    /** Months paid whose tokens are still to come, and the epoch second the next ones are due. */
    val TOKEN_MONTHS_DUE = AttributeKey<Int>(persistenceKey = "legendary78_token_months")
    val NEXT_TOKENS = AttributeKey<Int>(persistenceKey = "legendary78_next_tokens")

    /** The end date he was already told about, so "it has ended" is said once. */
    val END_TOLD = AttributeKey<Int>(persistenceKey = "legendary78_end_told")

    /**
     * A subscription's next payment always arrives after the period ends (Stripe charges about an hour later; a bank debit after iDEAL
     * takes some days), so Legendary runs on this long before it stops.
     */
    const val GRACE_SECONDS = 5 * 24 * 60 * 60

    val STARTER_PACK = AttributeKey<Boolean>(persistenceKey = "starter_pack78")

    /** The pets every member gets (their names in pets_667.tsv). */
    val MEMBER_PETS = listOf("Pet goblin", "Pet sheep")

    internal var clock: Clock = Clock.systemUTC()

    private fun now(): Int = clock.instant().epochSecond.toInt()

    private fun plusMonths(
        from: Int,
        months: Int,
    ): Int = Instant.ofEpochSecond(from.toLong()).atOffset(ZoneOffset.UTC).plusMonths(months.toLong()).toEpochSecond().toInt()

    fun legendary(player: Player): Boolean = player.attr[CharacterCreatorRules.LEGENDARY78] == true || running(player)

    private fun running(player: Player): Boolean = player.attr[LEGENDARY_UNTIL]?.let { it + GRACE_SECONDS > now() } ?: false

    private fun date(second: Int): String = Instant.ofEpochSecond(second.toLong()).atOffset(ZoneOffset.UTC).toLocalDate().toString()

    /** 78 Member, or 78 Legendary (which holds everything of a Member). */
    fun member(player: Player): Boolean = CharacterCreatorRules.rights(player).memberColours

    /** The crown before his name in the chat: purple with gold for Legendary, white for Member (owner 2026-12-26, colours 16 and 13). */
    fun crown(player: Player): Int =
        when {
            legendary(player) -> ChatCrown.LEGENDARY
            member(player) -> ChatCrown.MEMBER
            else -> ChatCrown.NONE
        }

    fun endDate(player: Player): String? =
        player.attr[LEGENDARY_UNTIL]?.takeIf { it > now() }?.let { date(it) }

    /** False when he already is a 78 Member. */
    fun giveMember(player: Player): Boolean {
        if (player.attr[CharacterCreatorRules.MEMBER78] == true) return false
        player.attr[CharacterCreatorRules.MEMBER78] = true
        done(player, "78 Member")
        player.message("<col=00ff00>You are now a 78 Member! Talk to Perdu at the Grand Exchange for your pets and trinkets.</col>")
        return true
    }

    /** Adds [months] behind the time he still has. The first month's tokens come at once, the others a month apart. */
    fun giveLegendary(
        player: Player,
        months: Int,
    ): Boolean {
        if (months !in 1..MAX_MONTHS) return false
        val now = now()
        val until = player.attr[LEGENDARY_UNTIL] ?: 0
        // Within the grace days the new month follows the old one, so the date never drifts.
        val running = running(player)
        player.attr[LEGENDARY_UNTIL] = plusMonths(if (running) until else now, months)
        if (!running && (player.attr[TOKEN_MONTHS_DUE] ?: 0) == 0) player.attr[NEXT_TOKENS] = now
        player.attr[TOKEN_MONTHS_DUE] = (player.attr[TOKEN_MONTHS_DUE] ?: 0) + months
        player.message("<col=00ff00>You are a 78 Legendary Member until ${endDate(player)}! Talk to Perdu at the Grand Exchange for your pets and trinkets.</col>")
        payTokens(player)
        done(player, "78 Legendary x$months month(s)")
        return true
    }

    /** The money of [months] went back: that time ends, and its tokens go - those still to come first, then what is left on his account. */
    fun takeLegendary(
        player: Player,
        months: Int,
    ) {
        val until = player.attr[LEGENDARY_UNTIL] ?: return
        val left = plusMonths(until, -months)
        // Money back = over at once: the days to renew are only for a payment that is late.
        if (left > now()) player.attr[LEGENDARY_UNTIL] = left else player.attr.remove(LEGENDARY_UNTIL)
        val due = player.attr[TOKEN_MONTHS_DUE] ?: 0
        player.attr[TOKEN_MONTHS_DUE] = (due - months).coerceAtLeast(0)
        val key = StoreCatalogue.Currency.DONATOR.attr
        val paid = (months - due).coerceAtLeast(0) * LEGENDARY_TOKENS
        PointBalance.take(player.attr, key, paid.coerceAtMost(PointBalance.of(player.attr, key).coerceAtLeast(0)))
    }

    /** Shows the tier he has now: the membership line, the bank size and his look. */
    fun refresh(player: Player) {
        AccountManagement.refreshMembership(player)
        Bank.applySize(player)
        takeOffLook(player)
    }

    /** False when this account already had its Starter Pack. */
    fun giveStarterPack(player: Player): Boolean {
        if (player.attr[STARTER_PACK] == true) return false
        player.attr[STARTER_PACK] = true
        PointBalance.add(player.attr, StoreCatalogue.Currency.DONATOR.attr, STARTER_TOKENS)
        done(player, "Starter Pack")
        player.message("<col=00ff00>Your Starter Pack: $STARTER_TOKENS 78 Tokens have been added to your account.</col>")
        return true
    }

    /** Pays every month whose tokens are due; returns the tokens given. */
    fun payTokens(player: Player): Int {
        var given = 0
        while ((player.attr[TOKEN_MONTHS_DUE] ?: 0) > 0 && (player.attr[NEXT_TOKENS] ?: 0) <= now()) {
            player.attr[TOKEN_MONTHS_DUE] = player.attr[TOKEN_MONTHS_DUE]!! - 1
            player.attr[NEXT_TOKENS] = plusMonths(player.attr[NEXT_TOKENS] ?: now(), 1)
            PointBalance.add(player.attr, StoreCatalogue.Currency.DONATOR.attr, LEGENDARY_TOKENS)
            given += LEGENDARY_TOKENS
        }
        if (given > 0) player.message("<col=00ff00>78 Legendary: $given 78 Tokens have been added to your account.</col>")
        return given
    }

    fun onLogin(player: Player) {
        if (payTokens(player) > 0) player.persistNow()
        takeOffLook(player)
        Bank.applySize(player)
        tellEnd(player)
    }

    /** At every login in the grace days, and once after them. */
    private fun tellEnd(player: Player) {
        val until = player.attr[LEGENDARY_UNTIL] ?: return
        if (until > now() || player.attr[CharacterCreatorRules.LEGENDARY78] == true) return
        if (running(player)) {
            player.message("Your 78 Legendary has not been renewed yet. It stops on ${date(until + GRACE_SECONDS)}.")
        } else if (player.attr[END_TOLD] != until) {
            player.attr[END_TOLD] = until
            player.message("Your 78 Legendary has ended. Your Barrows pets stay yours and follow you again when you renew.")
        } else {
            return
        }
        AccountManagement.link(player, "Renew it", AccountManagement.STORE)
    }

    /** The Legendary looks are for as long as he is Legendary: afterwards he wears the default look of his gender. */
    private fun takeOffLook(player: Player) {
        if (legendary(player)) return
        val worn = player.appearance
        val female = worn.gender == Gender.FEMALE
        LegendaryLooks.lookOf(worn.looks, female) ?: return
        val plain = (if (female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT).looks.copyOf()
        val rights = CharacterCreatorRules.rights(player)
        val kept = CharacterCreatorRules.finalize(CharacterCreatorRules.Choice(female, plain, worn.colors.copyOf()), rights)
        player.appearance = Appearance(kept.looks, kept.colours, worn.gender).also { it.renderAnim = worn.renderAnim }
        player.addBlock(UpdateBlockType.APPEARANCE)
        player.message("Your 78 Legendary has ended, so you wear your own clothes again. Choose a new look with the character customization.")
    }

    // ---- Perdu ------------------------------------------------------------------------------------------------------------------

    /** The member pets he never had; a lost one is Perdu's ordinary free return. */
    fun petsToClaim(player: Player): List<String> {
        if (!member(player)) return emptyList()
        val had = Pets.ownedOnce(player)
        return MEMBER_PETS.mapNotNull { name -> Pets.variants.firstOrNull { it.classic && it.name == name }?.pet }
            .filter { it !in had && !Pets.owns(player, it) }
    }

    /** The trinket kinds he never had. */
    fun trinketsToClaim(player: Player): List<BurdenTrinkets.Tier> {
        if (!member(player)) return emptyList()
        val had = BurdenTrinkets.ownedOnce(player)
        return BurdenTrinkets.Tier.values().filter { it.item !in had && BurdenTrinkets.owned(player, it.item) <= 0 }
    }

    fun hasClaims(player: Player): Boolean = petsToClaim(player).isNotEmpty() || trinketsToClaim(player).isNotEmpty()

    /** Hands over everything there is room for (backpack, then bank); the rest waits at Perdu. True when nothing is left. */
    fun claim(player: Player): Boolean {
        for (tier in trinketsToClaim(player)) {
            val ok =
                player.inventory.add(tier.item, 1, assureFullInsertion = true).hasSucceeded() ||
                    player.bank.add(tier.item, 1, assureFullInsertion = true).hasSucceeded()
            if (!ok) break
            player.message("You receive a ${tier.trinketName}.")
        }
        BurdenTrinkets.recordOwned(player)
        petsToClaim(player).forEach { Pets.award(player, it, purchased = true) }
        player.persistNow()
        return !hasClaims(player)
    }

    private fun done(
        player: Player,
        what: String,
    ) {
        AccountManagement.refreshMembership(player)
        Bank.applySize(player)
        player.persistNow()
        Trace.log(Trace.Cat.PLUGIN) { "membership: $what given to ${player.username}" }
    }
}
