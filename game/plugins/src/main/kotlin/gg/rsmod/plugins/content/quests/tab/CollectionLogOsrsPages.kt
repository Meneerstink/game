package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.areas.burthorpe.WarriorsGuildDefenders

/**
 * The OSRS Collection log pages of the 'Other' tab whose items come from ordinary monsters (nachtrun 23-12: the log only had the four
 * superior uniques of OSRS' Slayer page and none of the others). The names are the pages of OSRS cache 2686 (enum 2102 > struct > enum,
 * Joshua-F osrs-dumps), in the cache's order; a page lists only what a monster HERE really drops, like the boss pages.
 *
 * The monsters are no kill-count source of these pages ([CollectionLogPages.Page.logSources]): OSRS has no kill line on them, and the
 * Drop Viewer keeps showing no log progress for a monster that merely shares the gem table.
 */
object CollectionLogOsrsPages {
    const val CYCLOPES = "cyclopes"

    /** Page title to the item names of the OSRS page. */
    val NAMES: Map<String, List<String>> =
        mapOf(
            "Elder Chaos Druids" to listOf(
                "Elder chaos top", "Elder chaos robe", "Elder chaos hood",
            ),
            "Glough's Experiments" to listOf(
                "Zenyte shard", "Light frame", "Heavy frame", "Ballista limbs", "Monkey tail", "Ballista spring",
            ),
            "Skilling Pets" to listOf(
                "Heron", "Rock golem", "Beaver", "Baby chinchompa", "Giant Squirrel", "Tangleroot", "Rocky", "Rift guardian", "Soup",
            ),
            "Slayer" to listOf(
                "Crawling hand", "Cockatrice head", "Basilisk head", "Kurask head", "Abyssal head", "Imbued heart", "Eternal gem",
                "Dust battlestaff", "Mist battlestaff", "Abyssal whip", "Granite maul", "Mudskipper hat", "Flippers", "Brine sabre",
                "Leaf-bladed sword", "Necklace of Fangs", "Leaf-bladed battleaxe", "Black mask (10)", "Granite longsword", "Granite boots",
                "Wyvern visage", "Granite legs", "Granite helm", "Draconic visage", "Bronze boots", "Iron boots", "Steel boots", "Black boots",
                "Mithril boots", "Adamant boots", "Rune boots", "Dragon boots", "Abyssal dagger", "Uncharged trident", "Kraken tentacle",
                "Dark bow", "Occult necklace", "Dragon chainbody", "Dragon thrownaxe", "Dragon harpoon", "Dragon shortsword", "Dragon knife",
                "Broken dragon hasta", "Drake's tooth", "Drake's claw", "Hydra tail", "Hydra's fang", "Hydra's eye", "Hydra's heart",
                "Mystic hat (light)", "Mystic robe top (light)", "Mystic robe bottom (light)", "Mystic gloves (light)", "Mystic boots (light)",
                "Mystic hat (dark)", "Mystic robe top (dark)", "Mystic robe bottom (dark)", "Mystic gloves (dark)", "Mystic boots (dark)",
                "Mystic hat (dusk)", "Mystic robe top (dusk)", "Mystic robe bottom (dusk)", "Mystic gloves (dusk)", "Mystic boots (dusk)",
                "Basilisk jaw", "Aquanite tendon", "Dagon'hai hat", "Dagon'hai robe top", "Dagon'hai robe bottom", "Blood shard",
                "Ancient ceremonial mask", "Ancient ceremonial top", "Ancient ceremonial legs", "Ancient ceremonial gloves",
                "Ancient ceremonial boots", "Warped sceptre (uncharged)", "Sulphur blades", "Teleport anchoring scroll", "Aranea boots",
                "Glacial temotli", "Pendant of Ates (inert)", "Frozen tear", "Earthbound tecpatl", "Antler guard", "Alchemist's signet",
                "Broken antler", "Dragon metal sheet", "Horn of Plenty (empty)", "Gryphon feather", "Venator tooth", "Venator fang",
                "Air diamond", "Water sapphire", "Earth emerald", "Fire ruby",
            ),
            "Tormented Demons" to listOf(
                "Tormented synapse", "Burning claw", "Guthixian temple teleport",
            ),
            "TzHaar" to listOf(
                "Obsidian cape", "Toktz-ket-xil", "Tzhaar-ket-om", "Toktz-xil-ak", "Toktz-xil-ek", "Toktz-mej-tal", "Toktz-xil-ul",
                "Obsidian helmet", "Obsidian platebody", "Obsidian platelegs",
            ),
            "Miscellaneous" to listOf(
                "Herbi", "Chompy chick", "Dragon warhammer", "Big swordfish", "Big shark", "Big bass", "Giant blue krill", "Golden haddock",
                "Orangefin", "Huge halibut", "Purplefin", "Swift marlin", "Long bone", "Curved bone", "Ecumenical key",
                "Pharaoh's sceptre (uncharged)", "Dark totem base", "Dark totem middle", "Dark totem top", "Chewed bones", "Dragon full helm",
                "Shield left half", "Dragon metal slice", "Dragon metal lump", "Dragon limbs", "Dragon spear", "Amulet of eternal glory",
                "Shaman mask", "Evil chicken head", "Evil chicken wings", "Evil chicken legs", "Evil chicken feet", "Mining gloves",
                "Superior mining gloves", "Expert mining gloves", "Right skull half", "Left skull half", "Top of sceptre", "Bottom of sceptre",
                "Mossy key", "Giant key", "Hespori seed", "Fresh crab claw", "Fresh crab shell", "Xeric's talisman (inert)", "Mask of Ranul",
                "Elven signet", "Crystal grail", "Enhanced crystal teleport seed", "Dragonstone full helm", "Dragonstone platebody",
                "Dragonstone platelegs", "Dragonstone gauntlets", "Dragonstone boots", "Uncut onyx", "Merfolk trident", "Orange egg sac",
                "Blue egg sac", "Broken zombie axe", "Broken zombie helmet", "Helmet of the moon", "Squid beak", "Jeweller's chisel",
            ),
        )

    /** Our key per page title; "slayer" existed already (the superior uniques). */
    fun key(title: String): String = title.lowercase().replace("'", "").replace(' ', '_')

    /** What a page lists here: the ids in the OSRS order and the monsters that drop them. */
    class Found(val items: List<Int>, val sources: List<String>)

    /**
     * [names] against what drops: [droppers] = item id (unnoted) to the keys of the monsters that drop it. Two of our items can share an
     * OSRS name (a 667 and an imported one); the one that drops from the most monsters is the log item.
     */
    fun match(names: List<String>, droppers: Map<Int, Set<String>>, name: (Int) -> String): Found {
        val byName = droppers.keys.groupBy { name(it).lowercase() }
        val items = names.mapNotNull { want -> byName[want.lowercase()]?.sortedWith(compareBy({ -droppers.getValue(it).size }, { it }))?.first() }.distinct()
        return Found(items, items.flatMap { droppers.getValue(it) }.distinct())
    }

    /** Every item an ordinary monster or boss drops (no breach, raid or casket), and the Grubby Chest, unnoted, with its monsters. */
    private fun droppers(player: Player): Map<Int, Set<String>> {
        val out = HashMap<Int, MutableSet<String>>()
        for (source in DropSources.all(player)) {
            if (source.kind != DropSources.Kind.NPC && source.kind != DropSources.Kind.GRUBBY && source.kind != DropSources.Kind.KEY_CHEST) continue
            for ((id, chance) in DropSources.itemChances(DropSources.view(player, source, 1.0))) {
                if (chance.second <= 0.0) continue
                val def = player.world.definitions.getNullable(ItemDef::class.java, id) ?: continue
                out.getOrPut(if (def.noted && def.noteLinkId > 0) def.noteLinkId else id) { LinkedHashSet() } += source.key
            }
        }
        return out
    }

    /**
     * The pages for the log. [existing] are the pages built so far: the Slayer page there keeps its kill line and gets the OSRS items;
     * a monster with a page of its own (Tormented demon as a boss) gets no second one.
     */
    fun addTo(existing: MutableList<CollectionLogPages.Page>, player: Player) {
        val droppers = droppers(player)
        fun name(id: Int) = player.world.definitions.getNullable(ItemDef::class.java, id)?.name ?: ""
        val pets = existing.firstOrNull { it.key == "pets" }?.items.orEmpty()
        for ((title, names) in NAMES) {
            val key = key(title)
            val old = existing.indexOfFirst { it.key == key }
            if (title == "Skilling Pets") {
                val items = names.mapNotNull { want -> pets.firstOrNull { name(it).equals(want, true) } }
                if (items.isNotEmpty()) existing += CollectionLogPages.Page(key, CollectionLogPages.Category.OTHER, title, emptyList(), items)
                continue
            }
            val found = match(names, droppers, ::name)
            if (old >= 0) {
                val page = existing[old]
                // OSRS' order first; what only this page had stays on it.
                val items = names.mapNotNull { want -> (found.items + page.items).firstOrNull { name(it).equals(want, true) } }
                existing[old] = CollectionLogPages.Page(page.key, page.category, page.name, page.sources, (items + page.items).distinct(), page.countLabel, found.sources)
            } else if (found.items.isNotEmpty() && existing.none { page -> page.items.containsAll(found.items) }) {
                existing += CollectionLogPages.Page(key, CollectionLogPages.Category.OTHER, title, emptyList(), found.items, logSources = found.sources)
            }
        }
        // The defenders are no table drop (WarriorsGuildDefenders): warriors_guild.plugin.kts records them under this key.
        existing += CollectionLogPages.Page(CYCLOPES, CollectionLogPages.Category.OTHER, "Cyclopes", emptyList(), WarriorsGuildDefenders.ORDER)
        // Every scroll is called "Champion's scroll" here, so this page goes by id (OSRS' order: by race, the cape last).
        val scrolls = gg.rsmod.plugins.content.activity.champions.Champion.CHALLENGERS.sortedBy { it.scroll }.map { it.scroll }
        existing += CollectionLogPages.Page(
            gg.rsmod.plugins.content.activity.champions.ChampionsRewards.PAGE, CollectionLogPages.Category.OTHER, "Champion's Challenge", emptyList(),
            scrolls + gg.rsmod.plugins.content.activity.champions.ChampionsRewards.CAPE, logSources = scrolls.flatMap { droppers[it].orEmpty() }.distinct(),
        )
        // OSRS "Chompy Bird Hunting": Rantz's 18 hats (ChompyHunting.claim records them under this key) and the pet.
        existing += CollectionLogPages.Page(gg.rsmod.plugins.content.activity.chompy.ChompyHunting.LOG_KEY, CollectionLogPages.Category.OTHER, "Chompy Bird Hunting", emptyList(),
            listOfNotNull(pets.firstOrNull { name(it).equals(gg.rsmod.plugins.content.activity.chompy.ChompyHunting.PET, true) }) + gg.rsmod.plugins.content.activity.chompy.ChompyHunting.HATS.map { it.item })
    }

    /** The 'Other' tab in OSRS' order: by name, Miscellaneous last. */
    val ORDER: Comparator<CollectionLogPages.Page> = compareBy({ it.name == "Miscellaneous" }, { it.name.lowercase() })
}
