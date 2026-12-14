package gg.rsmod.plugins.content.cmd.conformance

internal class GearSelection(args: List<String>) {
    private val raw = args.filter { '=' in it }
    private val options = raw.associate { it.substringBefore('=') to it.substringAfter('=') }
    private val words = args - raw.toSet()
    private val kind = words.firstOrNull { it == "armour" || it == "weapons" }
    private val name = filter("name") ?: words.filterNot { it in setOf("armour", "weapons", "high", "inventory") }
        .joinToString(" ").takeIf { it.isNotBlank() }
    private val id = number("id", 0..Int.MAX_VALUE)
    private val family = filter("family")
    private val variant = filter("variant")
    private val slot = filter("slot")
    private val style = filter("style")
    val high = "high" in words
    val inventoryOnly = "inventory" in words
    val offset = number("from", 0..Int.MAX_VALUE) ?: 0
    val count = if (options["count"] == "all") Int.MAX_VALUE else number("count", 1..Int.MAX_VALUE) ?: 50
    val lanes = number("lanes", 1..8) ?: 4
    val resume = options["resume"]?.also { require(it.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9_-]{0,47}"))) { "Invalid resume key." } }

    init {
        val known = setOf("id", "name", "family", "variant", "slot", "style", "from", "count", "lanes", "resume")
        require(raw.size == options.size && options.keys.all { it in known } && options.values.none(String::isBlank)) { HELP }
        require(slot == null || slot in setOf("head", "cape", "neck", "weapon", "body", "offhand", "legs", "hands", "feet", "ring", "ammo", "none") ||
            slot.toIntOrNull() != null) { "Unknown equipment slot: $slot" }
        require(style == null || style in setOf("melee", "magic", "ranged", "hybrid")) { "Unknown combat style: $style" }
    }

    fun matches(row: GearInventory.Row): Boolean =
        (kind == null || (row.slot == "weapon") == (kind == "weapons")) &&
            (id == null || id == row.id) &&
            (name == null || row.name.contains(name, ignoreCase = true)) &&
            (family == null || row.family.equals(family, ignoreCase = true)) &&
            (variant == null || row.variant.equals(variant, ignoreCase = true)) &&
            (slot == null || row.slot.equals(slot, ignoreCase = true) || row.slotId?.toString() == slot || slot == "none" && row.slot == null) &&
            (style == null || style in row.style.split('/') || style == "hybrid" && '/' in row.style)

    private fun filter(key: String) = options[key]?.lowercase()?.replace('_', ' ')

    private fun number(key: String, valid: IntRange) = options[key]?.let {
        it.toIntOrNull()?.takeIf(valid::contains) ?: throw IllegalArgumentException("Invalid $key=$it")
    }

    companion object {
        const val HELP = "conform equipment [inventory] [id=ID] [name=words] [family=NAME] [style=melee|ranged|magic|hybrid] " +
            "[slot=NAME] [variant=NAME] [count=N|all] [from=N] [lanes=1..8] [resume=KEY]. Use underscores for spaces."
    }
}
