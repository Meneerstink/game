package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.content.areas.kourend.KourendTeleports
import gg.rsmod.plugins.content.areas.poh.PohTeleports
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.content.items.EnchantedLyre
import gg.rsmod.plugins.content.items.osrs.CasketTeleportScrolls
import gg.rsmod.plugins.content.items.osrs.MaxCapeTeleports
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.teleports.JewelleryDestinations
import gg.rsmod.plugins.content.magic.teleports.TeleportSpell
import gg.rsmod.plugins.content.mechanics.travel.FairyRings
import gg.rsmod.plugins.content.mechanics.travel.SpiritTrees

/**
 * SPELER-20261224-19 (owner 24-12: 'veel teleport locaties staan niet in de worldmap check portal nexus check osrs donors'):
 * RuneLite's World Map plugin puts an icon with a tooltip on the destination of every teleport (TeleportLocationData). The
 * client draws them (RspsWorldMapTeleports, RuneLite's own icons and its switch per kind); the destinations are OURS and come
 * from here: every teleport of the Portal Nexus directory ([PohTeleports]) plus the items that directory leaves out.
 *
 * Wire: `tps|clear`, then `tps|add|<kind>,<icon>,<x>,<z>,<tooltip>;...` ([ClientHud.MAX_PAYLOAD] per message).
 */
object WorldMapTeleports {
    /** [code] on the wire; the client's switches carry RuneLite's names for the same kinds. */
    enum class Kind(val code: Char, val prefix: String = "") {
        STANDARD('n'),
        ANCIENT('a', "Ancient - "),
        LUNAR('l', "Lunar - "),
        JEWELLERY('j'),
        SCROLL('s'),
        MISC('m'),
    }

    /** [icon] = RuneLite's file name without `_icon.png`. */
    data class Entry(val kind: Kind, val icon: String, val tile: Tile, val tooltip: String)

    /** RuneLite has no icon for the 667-only spells: the icon of the same city, or its scroll. */
    private val SPELL_ICON =
        mapOf(
            TeleportSpell.MOBILISING_ARMIES to "scroll_teleport", TeleportSpell.CARRALLANGAR to "carrallanger_teleport",
            TeleportSpell.SOUTH_FALADOR to "falador_teleport", TeleportSpell.NORTH_ARDOUGNE to "ardougne_teleport",
            TeleportSpell.LUNAR_TROLLHEIM to "trollheim_teleport",
        )

    private val JEWELLERY_ICON =
        mapOf(
            "Amulet of glory" to "amulet_of_glory_teleport", "Games necklace" to "games_necklace_teleport",
            "Ring of dueling" to "ring_of_dueling_teleport", "Skills necklace" to "skills_necklace_teleport",
            "Combat bracelet" to "combat_bracelet_teleport", "Ring of wealth" to "ring_of_wealth_teleport",
            "Ring of slaying" to "slayer_ring_teleport",
        )

    /** Tiles of items/jewellery/burning_amulet.plugin.kts and items/teleport_items.plugin.kts (scripts: their values are not reachable). */
    private val ITEMS =
        listOf(
            Entry(Kind.JEWELLERY, "burning_amulet_teleport", Tile(3234, 3634), "Burning amulet - Chaos Temple"),
            Entry(Kind.JEWELLERY, "burning_amulet_teleport", Tile(3038, 3651), "Burning amulet - Bandit Camp"),
            Entry(Kind.JEWELLERY, "burning_amulet_teleport", Tile(3028, 3842), "Burning amulet - Lava Maze"),
            Entry(Kind.JEWELLERY, "digsite_pendant_teleport", Tile(3340, 3445), "Digsite pendant - Digsite"),
            Entry(Kind.JEWELLERY, "camulet_teleport", Tile(3191, 2924), "Camulet - Enakhra's Temple entrance"),
            Entry(Kind.MISC, "teleport_crystal", Tile(2332, 3170), "Teleport crystal - Lletya"),
            Entry(Kind.MISC, "ectophial_teleport", Tile(3660, 3523), "Ectophial - Ectofuntus"),
            Entry(Kind.MISC, "pharaohs_sceptre_teleport", Tile(1934, 4428, 3), "Pharaoh's sceptre - Jalsavrah"),
            Entry(Kind.MISC, "pharaohs_sceptre_teleport", Tile(3341, 2827), "Pharaoh's sceptre - Jaleustrophos"),
            Entry(Kind.MISC, "pharaohs_sceptre_teleport", Tile(3232, 2897), "Pharaoh's sceptre - Jaldraocht"),
            Entry(Kind.MISC, "pharaohs_sceptre_teleport", Tile(3313, 2718), "Pharaoh's sceptre - Jaltevas"),
            Entry(Kind.MISC, "ardougne_cloak", Tile(2606, 3219), "Ardougne cloak - Kandarin Monastery"),
            Entry(Kind.MISC, "ardougne_cloak", Tile(2665, 3374), "Ardougne cloak - Ardougne Farm"),
            Entry(Kind.MISC, "karamja_gloves", Tile(2840, 9386), "Karamja gloves - Gem mine"),
            Entry(Kind.MISC, "karamja_gloves", Tile(2869, 2981), "Karamja gloves - Duradel"),
            Entry(Kind.MISC, "drakans_medallion_teleport", Tile(3561, 3311), "Drakan's medallion - Barrows"),
            Entry(Kind.MISC, "drakans_medallion_teleport", Tile(3496, 3202), "Drakan's medallion - Burgh de Rott"),
            Entry(Kind.MISC, "drakans_medallion_teleport", Tile(3627, 9617), "Drakan's medallion - Meiyerditch"),
            Entry(Kind.MISC, "drakans_medallion_teleport", Tile(3625, 3365), "Drakan's medallion - Darkmeyer"),
        )

    private val DIARY =
        listOf(
            Entry(Kind.MISC, "explorers_ring", DiaryItems.CABBAGE_PATCH, "Explorer's ring - Cabbage patch"),
            Entry(Kind.MISC, "fremennik_boots", DiaryItems.RELLEKKA_MARKET, "Fremennik sea boots - Rellekka"),
            Entry(Kind.MISC, "morytania_legs", DiaryItems.SLIME_PIT, "Morytania legs - Slime Pit"),
            Entry(Kind.MISC, "morytania_legs", DiaryItems.BURGH_DE_ROTT, "Morytania legs - Burgh de Rott"),
            Entry(Kind.MISC, "desert_amulet", DiaryItems.NARDAH, "Desert amulet - Nardah"),
            Entry(Kind.MISC, "desert_amulet", DiaryItems.KALPHITE_CAVE, "Desert amulet - Kalphite Cave"),
        )

    /**
     * TESTPLAN-3012 270: RuneLite TeleportLocationData also has these, and our items go there; the tiles are the items' own.
     */
    val BOOKS_AND_CAPES: List<Entry> =
        KourendTeleports.MEMORIES.map { Entry(Kind.MISC, "kharedsts_memoirs_teleport", it.tile, "Kharedst's memoirs - ${it.name}") } +
            EnchantedLyre.DESTINATIONS.map { Entry(Kind.MISC, "enchanted_lyre_teleport", it.tile, "Enchanted lyre - ${it.name}") } +
            MaxCapeTeleports.POH_PORTALS.map { Entry(Kind.MISC, "construction_cape", it.tile, "Construction cape - ${it.name}") } +
            listOf(
                Entry(Kind.MISC, "strength_cape", MaxCapeTeleports.WARRIORS_GUILD.tile, "Strength cape - Warriors' Guild"),
                Entry(Kind.MISC, "fishing_cape", MaxCapeTeleports.FISHING_GUILD.tile, "Fishing cape - Fishing Guild"),
                Entry(Kind.MISC, "fishing_cape", MaxCapeTeleports.OTTOS_GROTTO.tile, "Fishing cape - Otto's Grotto"),
                Entry(Kind.MISC, "crafting_cape", MaxCapeTeleports.CRAFTING_GUILD.tile, "Crafting cape - Crafting Guild"),
                Entry(Kind.MISC, "hunter_cape", MaxCapeTeleports.FELDIP_HUNTER.tile, "Hunter cape - Carnivorous Chinchompas"),
                Entry(Kind.MISC, "hunter_cape", MaxCapeTeleports.WILDERNESS_HUNTER.tile, "Hunter cape - Black Chinchompas"),
                Entry(Kind.MISC, "quest_cape", MaxCapeTeleports.LEGENDS_GUILD.tile, "Quest cape - Legends' Guild"),
                Entry(Kind.MISC, "music_cape", Tile(2689, 3549), "Music cape - Falo the Bard"),
                Entry(Kind.MISC, "kandarin_headgear", DiaryItems.SHERLOCK, "Kandarin headgear - Sherlock"),
                Entry(Kind.MISC, "western_banner", DiaryItems.PISCATORIS, "Western banner - Piscatoris"),
                Entry(Kind.MISC, "royal_seed_pod_teleport", Tile(2465, 3497), "Grand seed pod - Grand Tree"),
            )

    /** Tiles of items/jewellery/silver_jewellery.plugin.kts, items/teleport_items.plugin.kts and stronghold_of_security.plugin.kts (scripts). */
    private val PASSAGE_AND_SCEPTRE =
        listOf(
            Entry(Kind.JEWELLERY, "necklace_of_passage_teleport", Tile(3114, 3179), "Necklace of passage - Wizards' Tower"),
            Entry(Kind.JEWELLERY, "necklace_of_passage_teleport", Tile(2430, 3349), "Necklace of passage - The Outpost"),
            Entry(Kind.JEWELLERY, "necklace_of_passage_teleport", Tile(3405, 3158), "Necklace of passage - Eagles' Eyrie"),
            Entry(Kind.MISC, "skull_sceptre_teleport", Tile(3081, 3421), "Skull sceptre - Barbarian Village"),
            Entry(Kind.MISC, "scroll_teleport", Tile(2953, 2933), "Juju teleport spiritbag - Herblore Habitat"),
        )

    /** RuneLite FairyRingLocation ("Fairy Ring - AIQ") and TransportationPointLocation ("Spirit Tree", "Gnome Glider"), at our own stations. */
    val NETWORKS: List<Entry> =
        FairyRings.CODES.map { (code, ring) -> Entry(Kind.MISC, "fairy_ring_travel", ring.tile, "Fairy Ring - ${code.uppercase()}") } +
            SpiritTrees.STATIONS.map { Entry(Kind.MISC, "transportation", it.tile, "Spirit Tree - ${it.label}") } +
            // tiles of mechanics/travel/gnome_glider.plugin.kts
            listOf(
                "Feldip Hills" to Tile(2544, 2973), "Al Kharid" to Tile(3285, 3213), "White Wolf Mountain" to Tile(2847, 3499),
                "Grand Tree" to Tile(2465, 3504, 3), "Karamja" to Tile(2970, 2973), "Ruins of Gu'Tanoth" to Tile(2496, 3189),
            ).map { (name, tile) -> Entry(Kind.MISC, "transportation", tile, "Gnome Glider - $name") }

    private val READ_SCROLLS =
        listOf("Nardah", "Bandit Camp", "Miscellania", "Phoenix Lair", "Tai Bwo Wannai").zip(CasketTeleportScrolls.READ_SCROLLS.values)
            .map { (name, d) -> Entry(Kind.SCROLL, "scroll_teleport", Tile(d.centreX, d.centreZ), "$name Teleport") }

    /** [level] gives a spell's Magic level (the spellbook's own requirement), 0 when unknown. */
    fun spells(level: (TeleportSpell) -> Int): List<Entry> =
        TeleportSpell.values.map { spell ->
            val kind = when (spell.type) { TeleportType.ANCIENT -> Kind.ANCIENT; TeleportType.LUNAR -> Kind.LUNAR; else -> Kind.STANDARD }
            val area = spell.endArea
            val name = spell.spellName.removeSuffix(" Teleport").removePrefix("Teleport to ")
            val lvl = level(spell).let { if (it > 0) " - lvl $it" else "" }
            Entry(kind, SPELL_ICON[spell] ?: (spell.name.lowercase() + "_teleport"), Tile((area.bottomLeftX + area.topRightX) / 2, (area.bottomLeftZ + area.topRightZ) / 2, spell.level),
                kind.prefix + name + lvl)
        }

    private fun magicLevel(spell: TeleportSpell): Int =
        (spell.spriteId?.let { MagicSpells.getMetadata(it) } ?: MagicSpells.metadataByName(spell.spellName))?.lvl ?: 0

    private fun branch(name: String) = PohTeleports.ROOT.children.filterIsInstance<PohTeleports.Branch>().first { it.name == name }

    /** Every teleport destination; [player] only decides the spots the nexus picks per player (Home, a free tile of a small area). */
    fun entries(player: Player): List<Entry> {
        val jewellery =
            branch("Jewellery").children.filterIsInstance<PohTeleports.Branch>().flatMap { item ->
                PohTeleports.leaves(item).mapNotNull { leaf -> leaf.tile(player)?.let { Entry(Kind.JEWELLERY, JEWELLERY_ICON.getValue(item.name), it, "${item.name} - ${leaf.name}") } }
            } + JewelleryDestinations.RING_OF_WEALTH_WORN_EXTRA.map { (name, tile) -> Entry(Kind.JEWELLERY, "ring_of_wealth_teleport", tile, "Ring of wealth - $name") }
        val scrolls =
            PohTeleports.leaves(branch("Tablets and scrolls")).mapNotNull { leaf ->
                val icon = if (leaf.name == "Home") "respawn_teleport" else "scroll_teleport"
                leaf.tile(player)?.let { Entry(if (leaf.name == "Home") Kind.MISC else Kind.SCROLL, icon, it, "${leaf.name} Teleport") }
            }
        val talisman = gg.rsmod.plugins.content.areas.kourend.KourendTeleports.XERIC.map { Entry(Kind.JEWELLERY, "xerics_talisman_teleport", it.tile, "Xeric's talisman - ${it.name}") }
        return (spells(::magicLevel) + jewellery + scrolls + talisman + READ_SCROLLS + ITEMS + DIARY + BOOKS_AND_CAPES + PASSAGE_AND_SCEPTRE + NETWORKS).distinctBy { it.tooltip }
    }

    fun payloads(entries: List<Entry>): List<String> {
        val out = mutableListOf("tps|clear")
        var line = StringBuilder("tps|add|")
        for (e in entries) {
            val text = "${e.kind.code},${e.icon},${e.tile.x},${e.tile.z},${e.tooltip}"
            if (line.length > 8 && line.length + 1 + text.length > ClientHud.MAX_PAYLOAD) {
                out += line.toString()
                line = StringBuilder("tps|add|")
            }
            if (line.length > 8) line.append(';')
            line.append(text)
        }
        if (line.length > 8) out += line.toString()
        return out
    }

    fun send(player: Player) = payloads(entries(player)).forEach { ClientHud.send(player, it) }
}
