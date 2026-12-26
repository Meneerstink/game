package gg.rsmod.game.service.store

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import gg.rsmod.game.service.vote.VoteLedger
import mu.KLogging
import java.net.URLDecoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * TIERS-2612: the two web addresses of the store. They hang under `/vote/`, the only path the VPS's HTTPS proxy passes on:
 *  - `POST /vote/store/stripe`: Stripe reports a payment here. Only a body signed with the webhook's signing secret counts (Stripe docs
 *    "Verify webhook signatures": HMAC-SHA256 of `timestamp.body`, at most five minutes old). The secret is one line in
 *    `store-webhook.secret` next to game.yml on the server itself, never in git or a backup; without it every call is refused and nothing can be bought.
 *  - `GET /vote/store/account?name=`: whether that account exists, so the website can warn for a typing error before someone pays.
 *
 * The payment link carries the product id as metadata `product`; the website adds the account name as `client_reference_id`.
 */
class StoreWebhook(
    private val ledger: PurchaseLedger,
    private val secret: () -> String,
    private val accountExists: (String) -> Boolean,
    private val now: () -> Long = System::currentTimeMillis,
    /** Runs on the game thread for the account of a new or reversed order. */
    private val changed: (String) -> Unit,
) {
    fun mount(http: HttpServer) {
        http.createContext("/vote/store/stripe") { stripe(it) }
        http.createContext("/vote/store/account") { account(it) }
    }

    private fun account(exchange: HttpExchange) {
        exchange.responseHeaders.add("Access-Control-Allow-Origin", "*")
        val name =
            exchange.requestURI.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("name=") }
                ?.let { runCatching { URLDecoder.decode(it.substring(5), "UTF-8") }.getOrNull() }.orEmpty().trim()
        val exists = name.matches(VoteLedger.NAME) && accountExists(name)
        reply(exchange, 200, "{\"exists\":$exists}", "application/json")
    }

    private fun stripe(exchange: HttpExchange) {
        val body = if (exchange.requestMethod == "POST") exchange.requestBody.readNBytes(MAX_BODY + 1) else ByteArray(0)
        val key = secret()
        if (key.isBlank() || body.isEmpty() || body.size > MAX_BODY || !signed(body, exchange.requestHeaders.getFirst("Stripe-Signature").orEmpty(), key)) {
            logger.warn { "Store: refused a call to the payment address (secret ${if (key.isBlank()) "missing" else "set"}, ${body.size} bytes)" }
            reply(exchange, 400, "Refused")
            return
        }
        // A failure answers 500: Stripe reports the same payment again later, and an order id counts once.
        val outcome = runCatching { handle(JSON.readTree(body)) }.onFailure { logger.error(it) { "Store: payment report failed" } }
        reply(exchange, if (outcome.isSuccess) 200 else 500, if (outcome.isSuccess) "OK" else "Error")
    }

    fun signed(
        body: ByteArray,
        header: String,
        key: String,
    ): Boolean {
        val fields = header.split(',').mapNotNull { f -> f.trim().split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }
        val timestamp = fields.firstOrNull { it.first == "t" }?.second?.toLongOrNull() ?: return false
        if (kotlin.math.abs(now() / 1000 - timestamp) > TOLERANCE_SECONDS) return false
        val expected = sign(body, timestamp, key).toByteArray()
        return fields.any { it.first == "v1" && MessageDigest.isEqual(it.second.toByteArray(), expected) }
    }

    /** Returns what happened, for the log and the tests. */
    fun handle(event: JsonNode): String {
        val data = event.path("data").path("object")
        val result =
            when (event.path("type").asText()) {
                "checkout.session.completed", "checkout.session.async_payment_succeeded" -> paid(data)
                "invoice.paid" -> renewed(data)
                "invoice_payment.paid" -> {
                    ledger.invoicePayment(data.text("invoice"), data.path("payment").text("payment_intent"))
                    "payment of ${data.text("invoice")} noted"
                }
                "charge.refunded" -> if (data.path("refunded").asBoolean(false)) reversed(data) else "partly paid back: nothing taken"
                "charge.dispute.created" -> reversed(data)
                else -> "not used"
            }
        logger.info { "Store: ${event.path("type").asText()} ${data.path("id").asText()}: $result" }
        return result
    }

    private fun paid(session: JsonNode): String {
        // iDEAL and cards are paid at once; a slower method reports completed/unpaid first and async_payment_succeeded later.
        if (session.path("payment_status").asText() != "paid") return "not paid yet"
        val id = session.path("id").asText()
        val account = session.text("client_reference_id")
        val product = session.path("metadata").text("product")
        if (product.isEmpty() || account.isEmpty()) {
            // Paid without a name or product: kept under a name nobody has, so staff see it in ::orders and can move it.
            ledger.record(id, account.ifEmpty { UNKNOWN }, product.ifEmpty { UNKNOWN }, session.text("payment_intent"), session.text("subscription"), session.text("invoice"), session.path("amount_total").asInt(0), session.text("currency"))
            logger.error { "Store: PROBLEM - order $id was paid without an account name or product. Use ::moveorder." }
            return "paid without a name or product"
        }
        if (!ledger.record(id, account, product, session.text("payment_intent"), session.text("subscription"), session.text("invoice"), session.path("amount_total").asInt(0), session.text("currency"))) return "already known"
        if (!accountExists(account.replace('_', ' '))) logger.error { "Store: PROBLEM - order $id is for '$account', an account that does not exist. Use ::moveorder." }
        changed(account)
        return "order for $account: $product"
    }

    /** The next months of a subscription; its first month is the checkout itself. */
    private fun renewed(invoice: JsonNode): String {
        val subscription = invoice.text("subscription").ifEmpty { invoice.path("parent").path("subscription_details").text("subscription") }
        val id = invoice.path("id").asText()
        // Older API versions name the payment on the invoice, newer ones report it as invoice_payment.paid.
        ledger.invoicePayment(id, invoice.text("payment_intent"))
        if (invoice.path("billing_reason").asText() != "subscription_cycle") return "first invoice, counted by the checkout"
        val (account, product) = ledger.subscription(subscription) ?: error("renewal of unknown subscription '$subscription'")
        if (!ledger.record(id, account, product, invoice = id, cents = invoice.path("amount_paid").asInt(0), currency = invoice.text("currency"))) return "already known"
        changed(account)
        return "renewal for $account: $product"
    }

    private fun reversed(charge: JsonNode): String {
        val payment = charge.text("payment_intent")
        val order = ledger.reverse(payment)
        if (order == null) {
            logger.error { "Store: PROBLEM - payment '$payment' went back, but no order has it. Take the product back by hand (::orders)." }
            return "no order with payment '$payment'"
        }
        changed(order.account)
        return "money back for ${order.account}: ${order.product} (${order.status})"
    }

    /** A Stripe field that is a string, or an expanded object with an id. */
    private fun JsonNode.text(field: String): String = path(field).let { if (it.isObject) it.path("id").asText("") else if (it.isNull) "" else it.asText("") }.trim()

    private fun reply(
        exchange: HttpExchange,
        code: Int,
        text: String,
        type: String = "text/plain; charset=utf-8",
    ) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", type)
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    companion object : KLogging() {
        const val TOLERANCE_SECONDS = 300
        const val MAX_BODY = 512 * 1024

        /** 'unknown?' cannot be an account name. */
        const val UNKNOWN = "unknown?"
        private val JSON = ObjectMapper()

        fun sign(
            body: ByteArray,
            timestamp: Long,
            key: String,
        ): String {
            val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key.toByteArray(), "HmacSHA256")) }
            mac.update("$timestamp.".toByteArray())
            return mac.doFinal(body).joinToString("") { "%02x".format(it) }
        }

        /** Reads the signing secret on every call: it can be put on the server without a restart. */
        fun secretFrom(file: Path): () -> String = { runCatching { Files.readString(file).trim() }.getOrDefault("") }
    }
}
