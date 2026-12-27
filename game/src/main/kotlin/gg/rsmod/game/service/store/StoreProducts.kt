package gg.rsmod.game.service.store

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import mu.KLogging
import java.io.File

/** What the website sells, from `data/cfg/store/products.yml` (the fields are explained there). */
object StoreProducts : KLogging() {
    const val PATH = "./data/cfg/store/products.yml"

    data class PackItem(
        val id: Int,
        val amount: Int,
    )

    data class Product(
        val id: String,
        val name: String,
        val member: Boolean = false,
        val legendaryMonths: Int = 0,
        val tokens: Int = 0,
        val items: List<PackItem> = emptyList(),
        val once: Boolean = false,
        /** Fighting pets by their name in pets_667.tsv (PETS-9-2712): his for good, never just an item. */
        val pets: List<String> = emptyList(),
    )

    fun load(file: File = File(PATH)): List<Product> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = ObjectMapper(YAMLFactory()).readTree(file)
            root.path("products").map { row ->
                val id = row.path("id").asText("").trim()
                require(id.matches(Regex("[a-z0-9_]{1,40}"))) { "bad product id '$id'" }
                val product =
                    Product(
                        id = id,
                        name = row.path("name").asText(id),
                        member = row.path("member").asBoolean(false),
                        legendaryMonths = row.path("legendary_months").asInt(0),
                        tokens = row.path("tokens").asInt(0),
                        items = row.path("items").map { PackItem(it.path("id").asInt(-1), it.path("amount").asInt(1)) },
                        once = row.path("once").asBoolean(false),
                        pets = row.path("pets").map { it.asText("").trim() },
                    )
                require(product.legendaryMonths in 0..12 && product.tokens >= 0 && product.items.all { it.id > 0 && it.amount > 0 } && product.pets.none { it.isEmpty() }) { "bad product $product" }
                product
            }.also { all -> require(all.map { it.id }.toSet().size == all.size) { "a product id is used twice" } }
        }.getOrElse { e ->
            logger.error(e) { "$PATH unreadable - the store delivers nothing until it is fixed (paid orders wait)." }
            emptyList()
        }
    }

    fun find(
        id: String,
        file: File = File(PATH),
    ): Product? = load(file).firstOrNull { it.id == id }
}
