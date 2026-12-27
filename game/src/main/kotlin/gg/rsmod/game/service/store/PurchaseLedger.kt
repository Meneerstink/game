package gg.rsmod.game.service.store

import com.google.gson.GsonBuilder
import mu.KLogging
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * TIERS-2612 (owner 2026-12-26: "als iemand een van de 2 tieren koopt moet die dat in game krijgen ... custom pack ... in zn inventory"):
 * every paid order of the website. One order id counts once, however often the payment provider reports it. An order waits as
 * [Status.PENDING] until the game handed it out - at once when the player is online, otherwise at his next login. Written to [file] after
 * every change; the web threads record, the game thread hands out.
 */
class PurchaseLedger(
    private val file: Path?,
) {
    enum class Status {
        PENDING,
        DELIVERED,

        /** He already has it (Member twice, a once-per-account pack twice): nothing given, the owner should pay it back. */
        ALREADY_OWNED,

        /** Paid back or disputed after delivery: the game still has to take it back. */
        TAKE_BACK,
        CANCELLED,
    }

    class Order(
        val id: String = "",
        var account: String = "",
        val product: String = "",
        /** The provider's payment id, for a refund or a dispute. */
        val payment: String = "",
        /** The invoice of a subscription month; its payment is in [State.invoicePayments]. */
        val invoice: String = "",
        val subscription: String = "",
        val at: Long = 0,
        /** What was paid, in cents, for [sales]. */
        val cents: Int = 0,
        val currency: String = "",
        var status: Status = Status.PENDING,
    )

    private class State(
        val orders: MutableList<Order> = ArrayList(),
        /** subscription id -> [account, product], for the monthly renewals. */
        val subscriptions: MutableMap<String, List<String>> = HashMap(),
        /** invoice id -> the payment it was paid with. */
        val invoicePayments: MutableMap<String, String> = HashMap(),
    )

    private val state: State = load()

    /** The account key: lower case, '_' and ' ' the same (as the save files and the login treat them). */
    fun key(username: String): String = username.trim().lowercase().replace('_', ' ')

    /** False when [id] is known already. */
    @Synchronized
    fun record(
        id: String,
        username: String,
        product: String,
        payment: String = "",
        subscription: String = "",
        invoice: String = "",
        cents: Int = 0,
        currency: String = "",
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (id.isBlank() || state.orders.any { it.id == id }) return false
        state.orders += Order(id, key(username), product, payment, invoice, subscription, now, cents, currency.lowercase())
        if (subscription.isNotBlank()) state.subscriptions[subscription] = listOf(key(username), product)
        save()
        return true
    }

    /** Invoice [invoice] was paid with [payment]; Stripe reports that apart from the order, before or after it. */
    @Synchronized
    fun invoicePayment(
        invoice: String,
        payment: String,
    ) {
        if (invoice.isBlank() || payment.isBlank() || state.invoicePayments.put(invoice, payment) == payment) return
        save()
    }

    /** (account, product) of a subscription this server sold. */
    @Synchronized
    fun subscription(id: String): Pair<String, String>? = state.subscriptions[id]?.let { it[0] to it[1] }

    /** Orders of [username] the game still has to hand out or take back. */
    @Synchronized
    fun waiting(username: String): List<Order> = state.orders.filter { it.account == key(username) && (it.status == Status.PENDING || it.status == Status.TAKE_BACK) }

    @Synchronized
    fun orders(username: String? = null): List<Order> = state.orders.filter { username == null || it.account == key(username) }

    /** The orders of [month] (UTC) whose money stayed: per product how many, and the cents per currency. */
    @Synchronized
    fun sales(month: YearMonth): Sales {
        val kept = state.orders.filter { it.status != Status.CANCELLED && it.status != Status.TAKE_BACK && YearMonth.from(Instant.ofEpochMilli(it.at).atOffset(ZoneOffset.UTC)) == month }
        return Sales(
            kept.groupingBy { it.product }.eachCount(),
            kept.filter { it.cents > 0 }.groupBy { it.currency }.mapValues { (_, all) -> all.sumOf { it.cents.toLong() } },
            kept.map { it.account }.toSet().size,
        )
    }

    /** How many accounts bought something on [day] (UTC). */
    @Synchronized
    fun buyers(day: LocalDate): Int =
        state.orders.filter { it.status != Status.CANCELLED && it.status != Status.TAKE_BACK && Instant.ofEpochMilli(it.at).atOffset(ZoneOffset.UTC).toLocalDate() == day }
            .map { it.account }.toSet().size

    class Sales(
        val products: Map<String, Int>,
        val cents: Map<String, Long>,
        val buyers: Int,
    )

    @Synchronized
    fun order(id: String): Order? = state.orders.firstOrNull { it.id == id }

    @Synchronized
    fun mark(
        id: String,
        status: Status,
    ) {
        val order = order(id) ?: return
        order.status = status
        save()
    }

    /** The money of [payment] went back: an order not handed out yet is cancelled, a delivered one is taken back. Null = not ours. */
    @Synchronized
    fun reverse(payment: String): Order? {
        val order = state.orders.firstOrNull { payment.isNotBlank() && (it.payment == payment || state.invoicePayments[it.invoice] == payment) } ?: return null
        order.status =
            when (order.status) {
                Status.DELIVERED -> Status.TAKE_BACK
                Status.TAKE_BACK -> Status.TAKE_BACK
                else -> Status.CANCELLED
            }
        save()
        return order
    }

    /** A buyer who typed the wrong name: the waiting order moves to [username]. */
    @Synchronized
    fun move(
        id: String,
        username: String,
    ): Boolean {
        val order = order(id)?.takeIf { it.status == Status.PENDING } ?: return false
        order.account = key(username)
        if (order.subscription.isNotBlank()) state.subscriptions[order.subscription] = listOf(order.account, order.product)
        save()
        return true
    }

    private fun load(): State {
        val file = file ?: return State()
        if (!Files.exists(file)) return State()
        // Never start empty over an unreadable file: that would forget paid orders and hand out old ones again.
        return GSON.fromJson(Files.readString(file), State::class.java) ?: State()
    }

    private fun save() {
        val file = file ?: return
        Files.createDirectories(file.toAbsolutePath().parent)
        val tmp = file.resolveSibling("${file.fileName}.tmp")
        Files.writeString(tmp, GSON.toJson(state))
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object : KLogging() {
        private val GSON = GsonBuilder().setPrettyPrinting().create()

        /** Set by [StoreWebhook.mount] at boot; null on a server without the store. */
        @Volatile var instance: PurchaseLedger? = null

        /** Called on the game thread with the account name of every new or reversed order. */
        @Volatile var onOrder: ((String) -> Unit)? = null
    }
}
