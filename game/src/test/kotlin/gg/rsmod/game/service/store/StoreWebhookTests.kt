package gg.rsmod.game.service.store

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Before
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** TIERS-2612: a payment reported by Stripe becomes exactly one order, only with a good signature, through the real web page. */
class StoreWebhookTests {
    private val file = Files.createTempDirectory("store-orders").resolve("orders.json")
    private val changed = ArrayList<String>()
    private var secret = "whsec_test"
    private lateinit var ledger: PurchaseLedger
    private lateinit var http: HttpServer

    @Before
    fun start() {
        ledger = PurchaseLedger(file)
        http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        StoreWebhook(ledger, { secret }, { it.lowercase() in setOf("big bob", "anna") }, changed = { changed += it }).mount(http)
        http.start()
    }

    @After
    fun stop() = http.stop(0)

    private fun post(
        json: String,
        key: String = secret,
        time: Long = System.currentTimeMillis() / 1000,
        signature: String = StoreWebhook.sign(json.toByteArray(), time, key),
    ): Int {
        val c = URL("http://127.0.0.1:${http.address.port}/vote/store/stripe").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Stripe-Signature", "t=$time,v1=$signature,v0=old")
        c.outputStream.use { it.write(json.toByteArray()) }
        return c.responseCode
    }

    private fun checkout(
        id: String,
        name: String = "\"Big_Bob\"",
        product: String = "member",
        status: String = "paid",
        payment: String = "\"pi_$id\"",
        subscription: String = "null",
        invoice: String = "null",
        type: String = "checkout.session.completed",
    ) = """{"type":"$type","data":{"object":{"id":"$id","client_reference_id":$name,"payment_status":"$status","amount_total":799,"currency":"eur",
        "payment_intent":$payment,"subscription":$subscription,"invoice":$invoice,"metadata":{"product":"$product"}}}}"""

    @Test
    fun `a paid checkout is one order, however often it is reported, and survives a restart`() {
        assertEquals(200, post(checkout("cs_1")))
        assertEquals(200, post(checkout("cs_1")))
        assertEquals(listOf("Big_Bob"), changed)
        val order = PurchaseLedger(file).waiting("big bob").single()
        assertEquals("member", order.product)
        assertEquals(PurchaseLedger.Status.PENDING, order.status)
    }

    @Test
    fun `an unsigned, wrong, old or switched off call gives nothing`() {
        val now = System.currentTimeMillis() / 1000
        assertEquals(400, post(checkout("cs_1"), key = "whsec_other"))
        assertEquals(400, post(checkout("cs_1"), time = now - 301))
        assertEquals(400, post(checkout("cs_1"), signature = StoreWebhook.sign(checkout("cs_2").toByteArray(), now, secret)))
        secret = ""
        assertEquals(400, post(checkout("cs_1"), key = "x"))
        assertTrue(ledger.orders().isEmpty() && changed.isEmpty())
    }

    @Test
    fun `a slow payment method counts when the money is in`() {
        post(checkout("cs_1", status = "unpaid"))
        assertTrue(ledger.orders().isEmpty())
        post(checkout("cs_1", type = "checkout.session.async_payment_succeeded"))
        assertEquals(1, ledger.waiting("Big Bob").size)
    }

    @Test
    fun `a subscription gives one order per paid month, on both invoice layouts`() {
        fun invoice(
            id: String,
            reason: String,
            old: Boolean,
        ) = """{"type":"invoice.paid","data":{"object":{"id":"$id","billing_reason":"$reason",""" +
            (if (old) """"subscription":"sub_1","payment_intent":"pi_$id"""" else """"parent":{"subscription_details":{"subscription":"sub_1"}}""") + "}}}"
        post(invoice("in_1", "subscription_create", old = false))
        post(checkout("cs_1", name = "\"anna\"", product = "legendary", payment = "null", subscription = "\"sub_1\"", invoice = "\"in_1\""))
        post(invoice("in_2", "subscription_cycle", old = true))
        post(invoice("in_3", "subscription_cycle", old = false))
        post(invoice("in_3", "subscription_cycle", old = false))
        assertEquals(listOf("legendary", "legendary", "legendary"), ledger.waiting("Anna").map { it.product })
        listOf("in_1", "in_3").forEach { post("""{"type":"invoice_payment.paid","data":{"object":{"id":"inpay_$it","invoice":"$it","payment":{"type":"payment_intent","payment_intent":"pi_$it"}}}}""") }
        assertEquals(listOf("cs_1", "in_2", "in_3"), listOf("in_1", "in_2", "in_3").map { ledger.reverse("pi_$it")?.id }, "money back finds the right month")
        assertEquals(500, post("""{"type":"invoice.paid","data":{"object":{"id":"in_9","billing_reason":"subscription_cycle","subscription":"sub_9"}}}"""), "unknown: reported again later")
    }

    @Test
    fun `money back cancels a waiting order and takes a delivered one back`() {
        fun back(
            id: String,
            full: Boolean = true,
        ) = """{"type":"charge.refunded","data":{"object":{"id":"ch_1","payment_intent":"pi_$id","refunded":$full}}}"""
        post(checkout("cs_1"))
        post(checkout("cs_2", product = "starter"))
        ledger.mark("cs_2", PurchaseLedger.Status.DELIVERED)
        post(back("cs_1", full = false))
        assertEquals(PurchaseLedger.Status.PENDING, ledger.order("cs_1")!!.status, "a partial refund changes nothing")
        post(back("cs_1"))
        post(back("cs_2"))
        assertEquals(PurchaseLedger.Status.CANCELLED, ledger.order("cs_1")!!.status)
        assertEquals(PurchaseLedger.Status.TAKE_BACK, ledger.order("cs_2")!!.status)
        assertEquals(listOf("cs_2"), ledger.waiting("big bob").map { it.id })
    }

    @Test
    fun `a payment without a name is kept and can be moved to the buyer`() {
        assertEquals(200, post(checkout("cs_1", name = "null", subscription = "\"sub_1\"", product = "legendary")))
        assertEquals(StoreWebhook.UNKNOWN, ledger.orders().single().account)
        assertTrue(ledger.move("cs_1", "Anna"))
        assertEquals("cs_1", ledger.waiting("anna").single().id)
        assertEquals("anna" to "legendary", ledger.subscription("sub_1"), "the next months go to her as well")
        ledger.mark("cs_1", PurchaseLedger.Status.DELIVERED)
        assertFalse(ledger.move("cs_1", "big bob"), "a delivered order stays")
    }

    @Test
    fun `the income of a month counts what was paid and kept`() {
        val month = java.time.YearMonth.now(java.time.ZoneOffset.UTC)
        post(checkout("cs_1"))
        post(checkout("cs_2", name = "\"anna\"", product = "starter"))
        post(checkout("cs_3", name = "\"anna\"", product = "starter"))
        ledger.reverse("pi_cs_3")
        val sales = PurchaseLedger(file).sales(month)
        assertEquals(mapOf("eur" to 1598L), sales.cents)
        assertEquals(mapOf("member" to 1, "starter" to 1), sales.products)
        assertEquals(2, sales.buyers)
        assertTrue(ledger.sales(month.minusMonths(1)).cents.isEmpty())
    }

    @Test
    fun `the website can check a name before someone pays`() {
        fun ask(name: String) = URL("http://127.0.0.1:${http.address.port}/vote/store/account?name=$name").readText()
        assertEquals("{\"exists\":true}", ask("Big%20Bob"))
        assertEquals("{\"exists\":false}", ask("nobody"))
        assertEquals("{\"exists\":false}", ask("..%2F..%2Fgame"))
    }

    @Test
    fun `the products file sells the two tiers, tokens and the packs`() {
        val path = Paths.get("..", "data", "cfg", "store", "products.yml").toFile()
        val all = StoreProducts.load(path)
        assertEquals(listOf("member", "legendary", "starter", "tokens_250", "tokens_550", "tokens_1200", "tokens_3250", "legendary_3"), all.map { it.id }.take(8))
        all.filter { it.id.startsWith("tokens_") }.forEach { assertEquals(it.id.substringAfter('_').toInt(), it.tokens) }
        assertTrue(assertNotNull(StoreProducts.find("member", path)).member)
        assertEquals(1, assertNotNull(StoreProducts.find("legendary", path)).legendaryMonths)
        assertEquals(500, assertNotNull(StoreProducts.find("starter", path)).tokens)
        assertNull(StoreProducts.find("nothing", path))
        val pack = File.createTempFile("products", ".yml").apply { writeText("products:\n  - id: pack\n    items:\n      - { id: 11802, amount: 2 }\n") }
        assertEquals(listOf(StoreProducts.PackItem(11802, 2)), StoreProducts.load(pack).single().items)
        pack.writeText("products:\n  - id: pack\n    items:\n      - { id: 11802, amount: -2 }\n")
        assertTrue(StoreProducts.load(pack).isEmpty(), "a mistake sells nothing instead of something wrong")
    }
}
