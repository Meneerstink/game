package gg.rsmod.plugins.content.items.store

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import mu.KLogging
import java.io.File

/**
 * STORE-INHOUD-2912: `data/cfg/store/boxes.yml` - every chance, amount, list and guarantee of the lamps, keys and boxes of the 78 Store
 * (the fields are explained there). A file with a mistake is refused as a whole: then nothing opens, instead of opening with wrong odds.
 */
class StoreBoxConfig(
    val boxes: Map<Int, Box>,
    val pots: Map<String, List<Prize>>,
    val lists: Map<String, List<List<Int>>>,
    val pets: Map<String, List<String>>,
    val lamps: Map<Int, Lamp>,
) {
    class Box(
        val item: Int,
        val name: String,
        val guarantee: Int,
        val sounds: List<Int>,
        val prizes: List<Prize>,
    )

    class Prize(
        val chance: Int,
        val name: String,
        val list: String? = null,
        val coins: IntRange? = null,
        val item: Int? = null,
        val pot: String? = null,
        val pet: String? = null,
        val trinket: Boolean = false,
        val once: Boolean = false,
        val jackpot: Boolean = false,
    )

    class Lamp(
        val item: Int,
        val skills: String,
        val xp: Int,
        /** Chance in percent to experience, for a lamp whose amount is drawn. */
        val draw: List<Pair<Int, Int>>,
        val broadcast: Int,
        val days: Int,
        val maxLevel: Int,
        val sounds: List<Int>,
    )

    companion object : KLogging() {
        const val PATH = "./data/cfg/store/boxes.yml"
        const val FIGHTING = "fighting"
        const val BURDEN_TRINKETS = "burden_trinkets"
        val SKILL_GROUPS = setOf("skilling", "combat", "all")

        /** Read once, on first use. */
        val current: StoreBoxConfig? by lazy { load() }

        fun load(file: File = File(PATH)): StoreBoxConfig? =
            runCatching { parse(ObjectMapper(YAMLFactory()).readTree(file)) }
                .getOrElse { e ->
                    logger.error(e) { "$PATH unreadable - the Store lamps, keys and boxes stay shut until it is fixed." }
                    null
                }

        fun parse(root: JsonNode): StoreBoxConfig {
            val config =
                StoreBoxConfig(
                    boxes = root.path("boxes").map(::box).associateBy { it.item },
                    pots = root.path("pots").fields().asSequence().associate { (name, rows) -> name to rows.map(::prize) },
                    lists = root.path("lists").fields().asSequence().associate { (name, rows) -> name to entries(rows) },
                    pets = root.path("pets").fields().asSequence().associate { (name, rows) -> name to rows.map { it.asText() } },
                    lamps = root.path("lamps").map(::lamp).associateBy { it.item },
                )
            config.check()
            return config
        }

        private fun box(row: JsonNode) =
            Box(row.path("item").asInt(-1), row.path("name").asText(), row.path("guarantee").asInt(0), row.path("sounds").map { it.asInt() }, row.path("prizes").map(::prize))

        private fun prize(row: JsonNode): Prize {
            val known = setOf("chance", "name", "list", "coins", "item", "pot", "pet", "trinket", "once", "jackpot")
            val unknown = row.fieldNames().asSequence().filterNot { it in known }.toList()
            require(unknown.isEmpty()) { "unknown field $unknown in prize '${row.path("name").asText()}'" }
            return Prize(
                chance = row.path("chance").asInt(0),
                name = row.path("name").asText(),
                list = row.get("list")?.asText(),
                coins = row.get("coins")?.let { it[0].asInt()..it[1].asInt() },
                item = row.get("item")?.asInt(),
                pot = row.get("pot")?.asText(),
                pet = row.get("pet")?.asText(),
                trinket = row.path("trinket").asBoolean(false),
                once = row.path("once").asBoolean(false),
                jackpot = row.path("jackpot").asBoolean(false),
            )
        }

        private fun entries(rows: JsonNode): List<List<Int>> =
            if (rows.isObject) {
                (rows.path("from").asInt()..rows.path("to").asInt() step rows.path("step").asInt(1)).map { listOf(it) }
            } else {
                rows.map { row -> if (row.isArray) row.map { it.asInt() } else listOf(row.asInt()) }
            }

        private fun lamp(row: JsonNode) =
            Lamp(
                item = row.path("item").asInt(-1),
                skills = row.path("skills").asText(),
                xp = row.path("xp").asInt(0),
                draw = row.path("draw").map { it[0].asInt() to it[1].asInt() },
                broadcast = row.path("broadcast").asInt(Int.MAX_VALUE),
                days = row.path("days").asInt(0),
                maxLevel = row.path("level").asInt(0),
                sounds = row.path("sounds").map { it.asInt() },
            )
    }

    private fun checkTable(
        name: String,
        prizes: List<Prize>,
        inPot: Boolean,
    ) {
        require(prizes.sumOf { it.chance } == 100 && prizes.all { it.chance > 0 }) { "$name adds up to ${prizes.sumOf { it.chance }}, not 100" }
        prizes.forEach { p ->
            require(listOfNotNull(p.list, p.coins, p.item, p.pot, p.pet).size == 1) { "$name '${p.name}' needs exactly one of list, coins, item, pot, pet" }
            p.list?.let { require(!lists[it].isNullOrEmpty()) { "$name '${p.name}' names an unknown list '$it'" } }
            p.coins?.let { require(it.first in 1..it.last) { "$name '${p.name}' has bad coins $it" } }
            p.pot?.let { require(!inPot && it in pots) { "$name '${p.name}' names an unknown pot '$it', or is in a pot itself" } }
            p.pet?.let { require(it == FIGHTING || !pets[it].isNullOrEmpty()) { "$name '${p.name}' names an unknown pet list '$it'" } }
            require(!p.trinket || !lists[BURDEN_TRINKETS].isNullOrEmpty()) { "$name '${p.name}' needs the list $BURDEN_TRINKETS" }
        }
        // Something that can always be given: a table of nothing but once-only prizes could run dry.
        require(prizes.any { !it.once && it.pot == null && !it.jackpot }) { "$name has no prize that can always be given" }
    }

    private fun check() {
        require(boxes.isNotEmpty() && lamps.isNotEmpty()) { "no boxes or no lamps" }
        pots.forEach { (name, prizes) -> checkTable("pot $name", prizes, inPot = true) }
        boxes.values.forEach { box ->
            checkTable(box.name, box.prizes, inPot = false)
            require(box.guarantee > 0 && box.prizes.any { it.jackpot }) { "${box.name} has no guarantee or no jackpot" }
        }
        lamps.values.forEach { lamp ->
            require(lamp.skills in SKILL_GROUPS) { "lamp ${lamp.item} has unknown skills '${lamp.skills}'" }
            require((lamp.xp > 0) != (lamp.draw.isNotEmpty() || lamp.maxLevel > 0)) { "lamp ${lamp.item} needs exactly one of xp, draw, level" }
            require(lamp.draw.isEmpty() || lamp.draw.sumOf { it.first } == 100) { "lamp ${lamp.item} draws ${lamp.draw.sumOf { it.first }}, not 100" }
        }
    }
}
