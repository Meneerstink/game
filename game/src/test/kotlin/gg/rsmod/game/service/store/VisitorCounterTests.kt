package gg.rsmod.game.service.store

import com.sun.net.httpserver.HttpServer
import gg.rsmod.game.service.log.ActivityLog
import gg.rsmod.game.service.store.VisitorCounter.Step
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** MEET-2712: a visitor counts once a day per step, the totals survive a restart and no address reaches the disk. */
class VisitorCounterTests {
    private val file = Files.createTempDirectory("visitors").resolve("store/visitors.tsv")
    private var date = LocalDate.of(2027, 1, 1)
    private var time = 100_000L

    private fun counter() = VisitorCounter(file, { it.requestHeaders.getFirst("X-Test") }, { date }, { time })

    @Test
    fun `counts an address once a day per step and keeps the totals`() {
        val counter = counter()
        repeat(3) { counter.count(Step.SITE, "10.1.2.3") }
        counter.count(Step.SITE, "10.1.2.4")
        counter.count(Step.STORE, "10.1.2.3")
        date = date.plusDays(1)
        counter.count(Step.SITE, "10.1.2.3")
        counter.save()

        val again = counter()
        assertEquals(2, again.on(LocalDate.of(2027, 1, 1))[Step.SITE])
        assertEquals(1, again.on(LocalDate.of(2027, 1, 1))[Step.STORE])
        assertEquals(1, again.on(date)[Step.SITE])
        assertEquals(0, again.on(date.plusDays(1))[Step.SITE])
        assertFalse("10.1.2" in Files.readString(file))
    }

    @Test
    fun `writes at most once per ten seconds`() {
        val counter = counter()
        counter.count(Step.SITE, "a")
        counter.count(Step.SITE, "b")
        assertEquals(1, counter().on(date)[Step.SITE])
        time += VisitorCounter.SAVE_EVERY
        counter.count(Step.SITE, "c")
        assertEquals(3, counter().on(date)[Step.SITE])
    }

    @Test
    fun `the web page counts known steps only and always answers the same`() {
        val counter = counter()
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        counter.mount(http)
        http.start()
        try {
            for ((query, method) in listOf("step=download" to "POST", "step=download" to "GET", "step=nothing" to "POST", "" to "GET")) {
                val c = URL("http://127.0.0.1:${http.address.port}/vote/count?$query").openConnection() as HttpURLConnection
                c.requestMethod = method
                c.setRequestProperty("X-Test", "10.0.0.1")
                assertEquals(204, c.responseCode)
                assertEquals("*", c.getHeaderField("Access-Control-Allow-Origin"))
            }
        } finally {
            http.stop(0)
        }
        assertEquals(mapOf(Step.SITE to 0, Step.STORE to 0, Step.DOWNLOAD to 1, Step.CHECKOUT to 0, Step.PAYMENT to 0), counter.on(date))
    }

    @Test
    fun `counts the accounts in a day's log and the buyers of a day once each`() {
        val logs = Files.createTempDirectory("spelers")
        Files.write(
            logs.resolve("$date.log"),
            listOf("10:00:00 LOGIN account=\"Big Bob\" ip=10.0.0.1", "10:05:00 LOGIN account=\"big bob\" ip=10.0.0.1", "10:06:00 DROP account=\"Anna\" item=1x1", "11:00:00 LOGIN account=\"Anna\""),
        )
        assertEquals(2, ActivityLog.accounts(date, logs))
        assertNull(ActivityLog.accounts(date.plusDays(1), logs))

        val orders = PurchaseLedger(null)
        val at = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        orders.record("1", "Big Bob", "starter", now = at)
        orders.record("2", "big_bob", "tokens_250", now = at + 1)
        orders.record("3", "Anna", "member", now = at + 24 * 60 * 60 * 1000)
        assertEquals(1, orders.buyers(date))
    }
}
