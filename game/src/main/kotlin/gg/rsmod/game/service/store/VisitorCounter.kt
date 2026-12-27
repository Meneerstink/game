package gg.rsmod.game.service.store

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import mu.KLogging
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TreeMap

/**
 * MEET-2712 (owner 2026-12-27): how many visitors a day reach each [Step] of the website, from the first page to the payment page. The
 * website calls `/vote/count?step=<step>` (public/count.js); an address counts once a day per step.
 *
 * Only the totals are kept, in [file] (`date <tab> step <tab> number`). Addresses stay in memory until the day ends and are never written,
 * so a restart can count someone twice.
 */
class VisitorCounter(
    private val file: Path,
    private val address: (HttpExchange) -> String,
    private val today: () -> LocalDate = { LocalDate.now(ZoneOffset.UTC) },
    private val now: () -> Long = System::currentTimeMillis,
) {
    enum class Step { SITE, STORE, DOWNLOAD, CHECKOUT, PAYMENT }

    private val totals: TreeMap<LocalDate, IntArray> = load()
    private var day: LocalDate = today()
    private val seen = HashSet<String>()
    private var saved = 0L

    fun mount(http: HttpServer) {
        http.createContext("/vote/count") { exchange ->
            // Always the same empty answer: the website does not wait for it and has nothing to do with a refusal.
            try {
                val step = exchange.requestURI.rawQuery.orEmpty().removePrefix("step=")
                Step.values().firstOrNull { it.name.equals(step, ignoreCase = true) }?.let { count(it, address(exchange)) }
            } finally {
                exchange.responseHeaders.add("Access-Control-Allow-Origin", "*")
                exchange.sendResponseHeaders(204, -1)
                exchange.close()
            }
        }
    }

    @Synchronized
    fun count(
        step: Step,
        from: String,
    ) {
        val date = today()
        if (date != day) {
            day = date
            seen.clear()
        }
        if (seen.size >= MAX_SEEN || !seen.add("$step $from")) return
        totals.getOrPut(date) { IntArray(Step.values().size) }[step.ordinal]++
        if (now() - saved >= SAVE_EVERY) save()
    }

    @Synchronized
    fun on(date: LocalDate): Map<Step, Int> = Step.values().associateWith { totals[date]?.get(it.ordinal) ?: 0 }

    @Synchronized
    fun save() {
        saved = now()
        try {
            Files.createDirectories(file.toAbsolutePath().parent)
            val tmp = file.resolveSibling("${file.fileName}.tmp")
            Files.write(tmp, totals.flatMap { (date, counts) -> Step.values().map { "$date\t$it\t${counts[it.ordinal]}" } })
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            logger.warn("PROBLEM Could not write the visitor totals: {}", e.message)
        }
    }

    private fun load(): TreeMap<LocalDate, IntArray> {
        val read = TreeMap<LocalDate, IntArray>()
        if (!Files.exists(file)) return read
        Files.readAllLines(file).map { it.split('\t') }.filter { it.size == 3 }.forEach { (date, step, number) ->
            read.getOrPut(LocalDate.parse(date)) { IntArray(Step.values().size) }[Step.valueOf(step).ordinal] = number.toInt()
        }
        return read
    }

    companion object : KLogging() {
        const val SAVE_EVERY = 10_000L

        /** A flood of made-up visitors may not fill the memory. */
        const val MAX_SEEN = 200_000

        /** Set by VoteService at boot; null on a server without the vote page. */
        @Volatile var instance: VisitorCounter? = null
    }
}
