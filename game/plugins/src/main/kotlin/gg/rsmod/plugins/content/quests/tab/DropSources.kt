package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.npcs.bulk.BulkNpcDropTables
import gg.rsmod.plugins.content.activity.tempoross.TemporossFight
import gg.rsmod.plugins.content.activity.tempoross.TemporossRewards
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.areas.kourend.forthos.GrubbyChest
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTable
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.GUARANTEED_TABLE_NAME
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls
import gg.rsmod.plugins.content.mechanics.prayer.RuinousBookDrops
import gg.rsmod.plugins.content.mechanics.prayer.RuinousUnlocks
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachLoot
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachMonsters
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestConfig
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestIds
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestLoot
import gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem
import gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows
import gg.rsmod.plugins.content.skills.summoning.Pets
import kotlin.math.ceil
import kotlin.math.pow

/**
 * Everything a kill (or a chest) can give, per Drop Viewer entry (N108 + A37, owner design 2026-10-24 GOEDGEKEURD 01-03, spec
 * NACHTOPDRACHT sections A, E and G). Every chance is read from the code the reward itself runs - nothing here is a second list:
 *
 *  - monster tables: [DropTableFactory.tables] + [DropTableFactory.lineChances] (the roll's own chances, the 2x rate
 *    included); a shared nested table ("Rare drop table") is one line that folds open to its own lines, rolled at 1x inside;
 *  - the boss pet: [Pets.dropChance] (the `on_npc_killed` roll, with the 2x since N313; a breach boss its own pet);
 *  - the tier 1 Deadman emblem: [DeadmanEmblem.dropChance] (150+ hp, only without an emblem, +10% in the Wilderness);
 *  - breach monsters: [BreachLoot] (the chest-list extra without pets (N306), the rare trigger, the prayer scroll, the two regular rolls) and the
 *    Archaic emblem for 250+ damage;
 *  - the Deadman's chest: [DeadmanChestLoot] (fixed items + pets, owned pets excluded for the opener) and its prayer scroll;
 *  - Zemouregal: the Archaic emblem for the top damage dealer; TzTok-Jad: the Fire cape; the Barrows chest: [Barrows.chances].
 *
 * "Your chance" uses the player's own rate; "Normal" is the same code at 1x.
 */
object DropSources {
    enum class Group(val title: String) { FAVOURITES("Favourites"), DEADMAN("Deadman"), BOSSES("Bosses"), MONSTERS("Monsters"), CLUES("Clues") }

    enum class Kind { NPC, BREACH, CHEST, GUARDIAN, BARROWS, JAD, TOA, COX, CLUE, MIMIC, IMPLING_JAR, GRUBBY, KEY_CHEST, TEMPOROSS }

    class Source(
        val key: String,
        val name: String,
        /** The npc whose model the viewer shows (-1: none). */
        val modelNpc: Int,
        /** Every npc id whose kill counts for this entry (kill count, collection log). */
        val npcs: IntArray,
        val level: Int,
        val group: Group,
        val kind: Kind,
        /** The npc id whose drop table is read ([Kind.NPC]). */
        val tableNpc: Int = -1,
        val modelItem: Int = -1,
        /** UITERLIJK-667: where the imported kind lives when the 667 monster of the same name is here too ("Kourend"); in game both keep the plain name. */
        val place: String? = null,
    ) {
        /** As the viewer shows it: "Abyssal demon (Kourend)". */
        val title: String get() = if (place == null) name else "$name ($place)"
    }

    enum class Tag { NONE, PET, TABLE }

    /** One line of the viewer. [your] / [normal] are chances per kill; [kids] the lines of a nested table (folded by default). */
    class Line(
        val key: String,
        val item: Int,
        val name: String,
        val quantity: String,
        val your: Double,
        val normal: Double,
        val tag: Tag = Tag.NONE,
        val kids: List<Line> = emptyList(),
        /** Extra words after the chance ("250+ damage", "Fire cape for the Fight Caves"). */
        val note: String? = null,
        /** N312: a second, smaller line under the name ("1 item from the Deadman's Chest"). */
        val sub: String? = null,
    )

    class View(val always: List<Line>, val lines: List<Line>)

    // ------------------------------------------------------------------ the entries

    /** Bosses group (owner: the bosses that exist here); matched on the npc name. */
    val BOSS_NAMES =
        setOf(
            "king black dragon", "kalphite queen", "chaos elemental", "corporeal beast", "dagannoth rex", "dagannoth prime",
            "dagannoth supreme", "tormented demon", "glacor", "wildywyrm", "bork", "nex", "general graardor", "kree'arra",
            "commander zilyana", "k'ril tsutsaroth", "giant mole", "chaos fanatic", "crazy archaeologist", "scorpia", "venenatis", "spindel",
            "vet'ion", "callisto", "artio", "calvar'ion", "kalphite king", "queen black dragon", "tztok-jad", "jad", "revenant maledictus",
            "porazdir", "derwen", "justiciar zachariah", "alchemical hydra", "sarachnis", "skotizo",
            // DONOR-2312-BAZEN-KLEIN
            "zulrah",
            "vorkath",
            "cerberus", "abyssal sire",
            "kraken", "thermonuclear smoke devil", "dusk",
            "obor", "bryophyta",
        )

    /**
     * GIDSEN-DROPS-LOG-2812 (owner 28-12: go through the whole Drop Viewer): monsters with an old 667 drop table that this game never
     * spawns ("name|level"); nobody can find or kill them, so the viewer leaves them out while none of them stands in the world.
     */
    val NEVER_SPAWNED: Set<String> by lazy {
        requireNotNull(javaClass.getResourceAsStream("/dropviewer/never_spawned.tsv")) { "missing dropviewer/never_spawned.tsv" }
            .bufferedReader(Charsets.UTF_8).readLines().filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.trim().replace('\t', '|') }.toSet()
    }

    @Volatile private var built: List<Source>? = null

    /** Every entry; built once from the registered tables ([player] only builds the tables, see [DropTableFactory.tables]). */
    fun all(player: Player): List<Source> =
        built ?: synchronized(this) {
            built ?: run {
                val start = System.nanoTime()
                ArrayList<Source>().also {
                    build(player, it).forEach { }
                    built = it
                    gg.rsmod.game.Server.logger.info("Drop Viewer: {} entries built in {} ms.", it.size, (System.nanoTime() - start) / 1_000_000)
                }
            }
        }

    /** Test hook: rebuilds from the registered tables. */
    fun reset() {
        built = null
        viewCache.clear()
        indexes.clear()
    }

    fun byKey(player: Player, key: String?): Source? = key?.let { k -> all(player).firstOrNull { it.key == k } }

    fun npcName(world: World, id: Int): String = world.definitions.getNullable(NpcDef::class.java, id)?.name?.takeIf { it.isNotBlank() && it != "null" } ?: ""

    fun npcLevel(world: World, id: Int): Int = world.definitions.getNullable(NpcDef::class.java, id)?.combatLevel ?: 0

    /** The highest npc id of the revision-667 cache is 14361 (Ophelia); everything above was imported from OSRS. */
    const val FIRST_IMPORTED_NPC = 14362
    private const val IMPORTED = "|osrs"

    /** Monsters that share a name and a level but not their loot: "name|level" to the kinds, as the OSRS Wiki names them. */
    private val KINDS: Map<String, Map<String, Set<Int>>> =
        mapOf(
            "hobgoblin|28" to mapOf(
                "Unarmed" to setOf(Npcs.HOBGOBLIN, Npcs.HOBGOBLIN_2686, Npcs.HOBGOBLIN_2687, Npcs.HOBGOBLIN_13100),
                "Armed" to setOf(Npcs.HOBGOBLIN_2688, Npcs.HOBGOBLIN_4898),
            ),
        )

    /** Fills [out] in small steps, so [warmUp] can spread the ~400 ms over ticks; draining it at once gives the same list. */
    private fun build(player: Player, out: MutableList<Source>): Sequence<Unit> = sequence {
        val world = player.world
        val breachIds = BreachMonsters.ROSTER.map { it.id }.toSet()
        val guardian = DeadmanChestIds.guardianNpc
        // One entry per name + level; the id with the most table lines is the one shown (Kalphite Queen's second form drops).
        val byName = LinkedHashMap<String, MutableList<Int>>()
        for (id in DropTableFactory.tableIds().sorted()) {
            if (id in breachIds || id == guardian) continue
            val name = npcName(world, id)
            if (name.isBlank()) continue
            byName.getOrPut("${name.lowercase()}|${npcLevel(world, id)}") { ArrayList() } += id
        }
        yield(Unit)
        // UITERLIJK-667 (owner 28-12-2026: the place behind the name when there are two kinds): a monster of the 667 world and its OSRS counterpart with
        // drops of its own ("Abyssal demon" in the Slayer Tower and in the Catacombs of Kourend) are two entries, also at the same level.
        val placeOf = HashMap<String, String>()
        val names = byName.keys.groupBy { it.substringBeforeLast('|') }
        for ((name, keys) in names) {
            yield(Unit)
            if (name in BOSS_NAMES) continue
            val native = keys.flatMap { byName.getValue(it) }.filter { it < FIRST_IMPORTED_NPC }
            if (native.none { DropViewerPlaces.spawnOf(world, it) != null }) continue
            for (key in keys) {
                val ids = byName.getValue(key)
                val imported = ids.filter { it >= FIRST_IMPORTED_NPC }
                val place = imported.firstNotNullOfOrNull { id -> DropViewerPlaces.spawnOf(world, id)?.let(DropViewerPlaces::land) } ?: continue
                if (imported.size == ids.size) { placeOf[key] = place; continue }
                byName[key] = (ids - imported.toSet()).toMutableList()
                byName[key + IMPORTED] = imported.toMutableList()
                placeOf[key + IMPORTED] = place
            }
        }
        // SNELPLAN 31-12: one name and level, two loot tables on the OSRS Wiki ("Hobgoblin", Unarmed and Armed): both are listed.
        for ((key, kinds) in KINDS) {
            val ids = byName[key] ?: continue
            for ((kind, own) in kinds) {
                val here = ids.filter { it in own }
                if (here.isEmpty()) continue
                byName["$key|$kind"] = here.toMutableList()
                placeOf["$key|$kind"] = kind
            }
            val rest = ids.filter { id -> kinds.values.none { id in it } }
            if (rest.isEmpty()) byName.remove(key) else byName[key] = rest.toMutableList()
        }
        // Every npc id with the same name and level counts for the entry's kill count, also a copy without a table of its own
        // (the farm's chickens are several ids).
        val sameName = HashMap<String, MutableList<Int>>()
        val count = runCatching { world.definitions.getCount(NpcDef::class.java) }.getOrDefault(0)
        for (id in 0 until count) {
            if (id % 256 == 0) yield(Unit)
            if (id in breachIds || id == guardian) continue
            val name = npcName(world, id)
            if (name.isBlank()) continue
            val key = "${name.lowercase()}|${npcLevel(world, id)}"
            val kind = KINDS[key]?.entries?.firstOrNull { id in it.value }?.key
            val own = if (kind != null) "$key|$kind" else if (id >= FIRST_IMPORTED_NPC && key + IMPORTED in byName) key + IMPORTED else key
            if (own in byName) sameName.getOrPut(own) { ArrayList() } += id
        }
        for ((key, ids) in byName) {
            yield(Unit)
            // A hand-written table is the one a kill rolls: the Kalphite Queen's first form has a (longer) row in drop-tables.json, but only turns into
            // the second one, so her entry had neither the jar nor the pet (GIDSEN-DROPS-LOG-2812).
            val real = if (npcName(world, ids.first()).lowercase() in BOSS_NAMES) ids.filterNot { it in BulkNpcDropTables.registered }.ifEmpty { ids } else ids
            // A kind that stands in the world goes before one nobody can kill, however long that one's table is: Greater demon, Dwarf, Guard and Thug
            // showed the table of an unused copy and missed their charms (TESTPLAN-3012). A boss keeps the longest table: his last form is not a spawn.
            val boss = npcName(world, ids.first()).lowercase() in BOSS_NAMES
            val table = (if (boss) real else real.filter { DropViewerPlaces.spawnOf(world, it) != null }.ifEmpty { real }).maxWithOrNull(
                compareBy({ id -> DropTableFactory.tables(player, id)?.sumOf { it.entries.size } ?: 0 }, { id -> DropViewerPlaces.spawnOf(world, id) != null }, { id -> -id }),
            ) ?: continue
            val name = npcName(world, table)
            val all = (ids + sameName[key].orEmpty()).distinct().sorted().toIntArray()
            if ("$name|${npcLevel(world, table)}" in NEVER_SPAWNED && all.none { DropViewerPlaces.spawnOf(world, it) != null }) continue
            out += Source("npc:$table", name, table, all, npcLevel(world, table), if (boss) Group.BOSSES else Group.MONSTERS, Kind.NPC, table, place = placeOf[key])
        }
        // TzTok-Jad: no table, the Fire cape comes from the Fight Caves.
        world.definitions.getNullable(NpcDef::class.java, Jad.ID)?.let {
            if (out.none { s -> s.npcs.contains(Jad.ID) }) out += Source("jad", "TzTok-Jad", Jad.ID, intArrayOf(Jad.ID), it.combatLevel, Group.BOSSES, Kind.JAD)
        }
        out += Source("barrows", "Barrows chest", Barrows.Brother.values().first().npc, intArrayOf(), 0, Group.BOSSES, Kind.BARROWS)
        // N462: the Tombs of Amascut reward chest (key = the Collection Log page CollectionLogPages.TOA); model Tumeken's Warden (OSRS 11762).
        gg.rsmod.plugins.content.activity.toa.ToaIds.npc(11762)?.let { warden ->
            out += Source(CollectionLogPages.TOA, "Tombs of Amascut", warden, intArrayOf(), 0, Group.BOSSES, Kind.TOA)
        }
        // CoX: the Ancient chest (key = the Collection Log page CollectionLogPages.COX); model the Great Olm's head (OSRS 7554).
        if (gg.rsmod.plugins.content.activity.cox.CoxRelease.OPEN) gg.rsmod.plugins.content.activity.cox.CoxIds.npc(7554)?.let { olm ->
            out += Source(CollectionLogPages.COX, "Chambers of Xeric", olm, intArrayOf(), 0, Group.BOSSES, Kind.COX)
        }
        // The reward pool in Unkah; the count is the times Tempoross was subdued.
        gg.rsmod.plugins.content.bosses.BossIds.npc(TemporossFight.BOSS)?.let { boss ->
            out += Source(TemporossRewards.SOURCE, "Tempoross", boss, intArrayOf(), 0, Group.BOSSES, Kind.TEMPOROSS)
        }
        // Maledictus awards two dragon rolls but is a separate kill, model and source.
        val maledictus = gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.NPC
        if (DropTableFactory.hasTable(Npcs.REVENANT_DRAGON_OSRS) && npcName(world, maledictus).isNotBlank()) {
            out += Source("npc:$maledictus", npcName(world, maledictus), maledictus, intArrayOf(maledictus), npcLevel(world, maledictus), Group.BOSSES, Kind.NPC, Npcs.REVENANT_DRAGON_OSRS)
        }
        out += Source(GrubbyChest.KEY, "Grubby Chest", -1, intArrayOf(), 0, Group.MONSTERS, Kind.GRUBBY, modelItem = KourendItems.GRUBBY_KEY)
        // The chests of Obor and Bryophyta: with the monsters, so the giants keep the only boss page.
        for (lair in gg.rsmod.plugins.content.bosses.giants.GiantLairs.ALL) {
            val key = lair.keyItem ?: continue
            out += Source(lair.chestKey, lair.chestName, -1, intArrayOf(), 0, Group.MONSTERS, Kind.KEY_CHEST, modelItem = key)
        }
        for (chest in UnlockChests.ALL) out += Source(chest.key, chest.name, -1, intArrayOf(), 0, Group.MONSTERS, Kind.KEY_CHEST, modelItem = chest.item)
        out += Source("chest", "Deadman's Chest", -1, intArrayOf(), 0, Group.DEADMAN, Kind.CHEST)
        if (guardian > 0) out += Source("guardian", npcName(world, guardian).ifBlank { "Zemouregal" }, guardian, intArrayOf(guardian), npcLevel(world, guardian), Group.DEADMAN, Kind.GUARDIAN)
        BreachMonsters.ROSTER.filter { !it.summon }.forEach { m ->
            out += Source("breach:${m.id}", m.name, m.id, intArrayOf(m.id), npcLevel(world, m.id), Group.DEADMAN, Kind.BREACH)
        }
        listOf("mimic_elite" to "The Mimic (elite)", "mimic_master" to "The Mimic (78)").forEach { (key, name) ->
            out += Source(key, name, Npcs.THE_MIMIC_14402, intArrayOf(Npcs.THE_MIMIC_14402), 186, Group.BOSSES, Kind.MIMIC)
        }
        gg.rsmod.plugins.content.scrolls.ClueScrollTier.values().filter { it.casketId >= 0 }.forEach { tier ->
            out += Source(tier.key, tier.casketName, -1, intArrayOf(), 0, Group.CLUES, Kind.CLUE, modelItem = tier.casketId)
        }
        gg.rsmod.plugins.content.skills.hunter.ImplingData.JAR_TIERS.filter {
            it.npcId in gg.rsmod.plugins.content.scrolls.ClueImplings.sources
        }.forEach { tier ->
            out += Source("impling_jar:${tier.jarItem}", itemName(world, tier.jarItem), -1, intArrayOf(), 0,
                Group.CLUES, Kind.IMPLING_JAR, tableNpc = tier.npcId, modelItem = tier.jarItem)
        }
    }

    /** The source a kill of [npcId] counts for (kill count, collection log). */
    fun forNpc(player: Player, npcId: Int): Source? = all(player).firstOrNull { s -> s.npcs.contains(npcId) }

    private object Jad {
        const val ID = 2745
    }

    // ------------------------------------------------------------------ the lines

    private val viewCache = java.util.concurrent.ConcurrentHashMap<String, View>()

    private fun playerDependent(npcId: Int): Boolean =
        gg.rsmod.plugins.content.scrolls.ClueGuardianDropCatalogue.playerDependent(npcId) ||
        gg.rsmod.plugins.content.areas.wilderness.npcs.WildernessNpcDrops.isPlayerDependent(npcId) ||
            gg.rsmod.plugins.content.scrolls.ClueNpcSources.has(npcId) ||
            npcId in gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossClues.NPCS

    private fun playerDependent(source: Source): Boolean = source.kind == Kind.CLUE || source.kind == Kind.MIMIC ||
        source.kind == Kind.IMPLING_JAR || playerDependent(source.tableNpc)

    /** The view of [source] at [rate] for [player] (cached per source + rate; the player-specific parts are added on top). */
    fun view(player: Player, source: Source, rate: Double = DropViewer.sourceRate(player, source)): View {
        // N522: Avarice notes, RoW, MM2 and diary tables are evaluated for the requesting player. A shared base would leak
        // the first viewer's state to everyone else. This is table data only; rendering and all existing sources stay unchanged.
        val base = if (playerDependent(source)) {
            buildView(player, source, rate)
        } else viewCache.getOrPut("${source.key}|$rate") { buildView(player, source, rate) }
        val personal = personal(player, source, base)
        // N490: only the new drop line; ownership/unlock is personal and must never enter the shared view cache.
        val kind = ruinousSource(player.world, source) ?: return personal
        val chance = 1.0 / kind.denominator
        val eligible = RuinousUnlocks.eligibleForDrop(player)
        val line = Line("ruinous", Items.RUINOUS_POWERS, itemName(player.world, Items.RUINOUS_POWERS), "1",
            if (eligible) chance else 0.0, chance, note = if (eligible) null else "Already unlocked or owned")
        return View(personal.always, sorted(player.world, personal.lines + line))
    }

    fun ruinousSource(world: World, source: Source): RuinousBookDrops.Source? = when (source.kind) {
        Kind.CHEST -> RuinousBookDrops.Source.CHEST
        Kind.NPC, Kind.BREACH, Kind.GUARDIAN, Kind.JAD -> RuinousBookDrops.sourceOf(world, if (source.kind == Kind.NPC) source.tableNpc else source.modelNpc)
        else -> null
    }

    /** Lines that depend on the player himself: the emblem (only without one), a chest pet he already owns. */
    private fun personal(player: Player, source: Source, base: View): View {
        val world = player.world
        return when (source.kind) {
            Kind.NPC -> {
                val emblem = emblemLine(world, source) ?: return base
                val owns = runCatching { DeadmanEmblem.ownedTier(player) > 0 }.getOrDefault(false)
                val line = if (owns) Line(emblem.key, emblem.item, emblem.name, emblem.quantity, 0.0, emblem.normal, note = "You have one") else emblem
                View(base.always, sorted(world, base.lines + line))
            }
            Kind.CHEST -> {
                val owned = Pets.infos.keys.filter { runCatching { Pets.owns(player, it) }.getOrDefault(false) }.toSet()
                if (owned.isEmpty()) base else chestView(world, rate = 1.0, owned = owned)
            }
            Kind.BARROWS -> if (!Barrows.hasDiaryRunes(player)) base else View(base.always, base.lines.map { l ->
                val runes = Barrows.diaryQuantity(l.item) ?: return@map l
                Line(l.key, l.item, l.name, runes, l.your, l.normal, l.tag, l.kids, l.note, l.sub)
            })
            else -> base
        }
    }

    private fun buildView(player: Player, source: Source, rate: Double): View {
        val world = player.world
        return when (source.kind) {
            Kind.NPC -> if (source.modelNpc == gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.NPC) maledictusView(player, source, rate) else npcView(player, source, rate)
            Kind.BREACH -> breachView(world, rate, source.modelNpc)
            Kind.CHEST -> chestView(world, 1.0, emptySet())
            Kind.GUARDIAN -> View(listOfNotNull(archaic(world, "top damage")), sorted(world, trinketLines(world, source.modelNpc)))
            Kind.BARROWS -> barrowsView(world, rate)
            Kind.JAD -> jadView(world, source, rate)
            Kind.TOA -> toaView(world)
            Kind.MIMIC -> gg.rsmod.plugins.content.areas.watson.MimicRewardView.view(player,
                if (source.key == "mimic_elite") gg.rsmod.plugins.content.scrolls.ClueScrollTier.ELITE else gg.rsmod.plugins.content.scrolls.ClueScrollTier.MASTER)
            Kind.CLUE -> gg.rsmod.plugins.content.scrolls.ClueRewardView.view(player,
                checkNotNull(gg.rsmod.plugins.content.scrolls.ClueCompletions.tierForKey(source.key)))
            Kind.IMPLING_JAR -> gg.rsmod.plugins.content.scrolls.ClueImplingView.view(player,
                checkNotNull(gg.rsmod.plugins.content.skills.hunter.ImplingData.byJar(source.modelItem)))
            Kind.COX -> coxView(world)
            Kind.GRUBBY -> grubbyView(world)
            Kind.KEY_CHEST -> keyChestView(player, source)
            Kind.TEMPOROSS -> temporossView(player)
        }
    }

    /** The item's name; a bank note reads "<item> (noted)" (667 notes carry no name of their own). */
    fun itemName(world: World, id: Int): String {
        val def = world.definitions.getNullable(ItemDef::class.java, id) ?: return "Item $id"
        if (def.noted && def.noteLinkId > 0) return itemName(world, def.noteLinkId) + " (noted)"
        return def.name.takeIf { it.isNotBlank() && it != "null" } ?: "Item $id"
    }

    /** The picture to show for [id]: a note shows its item (the Wiki does the same). */
    /**
     * The amount the picture is drawn for: the largest number of the Qty ("20500-21000" -> 21000), so coins, arrows and runes show
     * their stack picture like the OSRS Wiki drop tables. The viewer never draws the count itself (client RspsUi.OWN_COUNT_INTERFACES).
     */
    fun pictureAmount(quantity: String): Int {
        val numbers =
            Regex("([0-9][0-9,.]*)\\s*([KkMm]?)").findAll(quantity).mapNotNull { m ->
                val n = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
                val mult = when (m.groupValues[2].lowercase()) { "k" -> 1_000.0; "m" -> 1_000_000.0; else -> 1.0 }
                (n * mult).toLong().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
        return numbers.maxOrNull()?.coerceAtLeast(1) ?: 1
    }

    fun picture(world: World, id: Int): Int {
        val def = world.definitions.getNullable(ItemDef::class.java, id) ?: return id
        return if (def.noted && def.noteLinkId > 0) def.noteLinkId else id
    }

    private fun npcView(player: Player, source: Source, rate: Double): View {
        val world = player.world
        val tables = DropTableFactory.tables(player, source.tableNpc) ?: emptyList()
        val always = ArrayList<Line>()
        val lines = ArrayList<Line>()
        for (table in tables) {
            if (table.name.equals(GUARANTEED_TABLE_NAME, ignoreCase = true)) {
                // Every line of the guaranteed table drops on every kill (DropTableFactory.guaranteedItems).
                for ((at, entry) in table.entries.withIndex()) {
                    when (val d = entry.drop) {
                        is DropEntry.ItemDrop -> always += Line("a:$at", d.item.id, itemName(world, d.item.id), d.item.amount.toString(), 1.0, 1.0)
                        is DropEntry.ItemRangeDrop -> always += Line("a:$at", d.item.id, itemName(world, d.item.id), "${d.quantityRange.first}-${d.quantityRange.last}", 1.0, 1.0)
                        is DropEntry.MultiDrop -> d.items.forEachIndexed { i, it -> always += Line("a:$at.$i", it.id, itemName(world, it.id), it.amount.toString(), 1.0, 1.0) }
                        else -> Unit
                    }
                }
                continue
            }
            val main = table.name == "main"
            val longBone = tables.firstOrNull { it.name == "long_bone" }
            val boneWeight = if (table.name == "curved_bone" && longBone != null) 1 - DropTableFactory.lineChances(longBone, rate).sum() else 1.0
            val normalBoneWeight = if (table.name == "curved_bone" && longBone != null) 1 - DropTableFactory.lineChances(longBone, 1.0).sum() else 1.0
            walk(world, table, DropTableFactory.lineChances(table, rate), DropTableFactory.lineChances(table, 1.0),
                if (main) DropTableFactory.mainTableWeight(source.tableNpc, tables, rate) else boneWeight,
                if (main) DropTableFactory.mainTableWeight(source.tableNpc, tables, 1.0) else normalBoneWeight, "t:${table.name}", lines)
        }
        superiorRolls(player, source, rate)?.let { rolls ->
            always += rolls.always
            lines += rolls.lines
        }
        petLine(world, source.tableNpc, rate)?.let { lines += it }
        lines += DropSourcesExtra.lines(world, source)
        lines += trinketLines(world, source.tableNpc)
        lines += gg.rsmod.plugins.content.scrolls.ClueNpcSources.lines(player, source.tableNpc)
        return View(mergeAlways(always), sorted(world, merge(lines)))
    }

    /**
     * GIDSEN-DROPS-LOG-2812: a superior Slayer monster also gives three rolls on the table of its normal kind (SlayerSuperiors.drop, as in
     * OSRS); the viewer only showed the four uniques. One folded line, the chances in it are those of three rolls.
     */
    private fun superiorRolls(player: Player, source: Source, rate: Double): View? {
        val superior = gg.rsmod.plugins.content.skills.slayer.SlayerSuperiors.BY_ID[source.tableNpc] ?: return null
        val inferior = built.orEmpty().filter { it.kind == Kind.NPC && it.name.lowercase() in superior.inferiors }.maxByOrNull { it.level } ?: return null
        val rolls = ArrayList<Line>()
        fun thrice(line: Line): Line =
            Line("superior/${line.key}", line.item, line.name, line.quantity, atLeastOnce(line.your, 3), atLeastOnce(line.normal, 3), line.tag, line.kids.map(::thrice), line.note, line.sub)
        val tables = DropTableFactory.tables(player, inferior.tableNpc)?.filterNot { it.name.equals(GUARANTEED_TABLE_NAME, ignoreCase = true) } ?: return null
        for (table in tables) {
            val main = table.name == "main"
            walk(player.world, table, DropTableFactory.lineChances(table, rate), DropTableFactory.lineChances(table, 1.0),
                if (main) DropTableFactory.mainTableWeight(inferior.tableNpc, tables, rate) else 1.0,
                if (main) DropTableFactory.mainTableWeight(inferior.tableNpc, tables, 1.0) else 1.0, "t:${table.name}", rolls)
        }
        val always = DropTableFactory.tables(player, inferior.tableNpc)?.firstOrNull { it.name.equals(GUARANTEED_TABLE_NAME, ignoreCase = true) }
            ?.let { DropTableFactory.guaranteedItems(it) }.orEmpty().mapIndexed { at, item -> Line("superior:a:$at", item.id, itemName(player.world, item.id), item.amount.toString(), 1.0, 1.0) }
        val kids = sorted(player.world, merge(rolls).map(::thrice))
        if (kids.isEmpty()) return View(always, emptyList())
        val fold = Line("superior", kids.maxByOrNull { it.normal }?.item ?: -1, "${inferior.name} drops", "1", 1.0, 1.0, Tag.TABLE, kids, sub = "3 rolls")
        return View(always, listOf(fold))
    }

    /** The chance of a line in one roll, over [rolls] rolls. */
    fun atLeastOnce(chance: Double, rolls: Int): Double = if (rolls == 1) chance else 1 - Math.pow(1 - chance.coerceIn(0.0, 1.0), rolls.toDouble())

    /** The top-damage reward and participation supplies, in the existing viewer row format. */
    private fun maledictusView(player: Player, source: Source, rate: Double): View {
        val world = player.world
        val dragon = npcView(player, source, rate)
        val flat = ArrayList<Line>()
        fun flatten(line: Line) { if (line.tag == Tag.TABLE) line.kids.forEach(::flatten) else flat += line }
        dragon.lines.forEach(::flatten)
        val lines = merge(flat).map { line ->
            Line(line.key, line.item, line.name, line.quantity, twice(line.your), twice(line.normal), note = "Top damage; 2 rolls")
        }.toMutableList()
        for (tier in 1..2) {
            val item = gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants.emblem(tier)
            val at = lines.indexOfFirst { it.item == item && it.quantity == "1" }
            val prior = lines.getOrNull(at)
            val line = Line("maledictus:emblem:$tier", item, itemName(world, item), "1", 1 - 0.5 * (1 - (prior?.your ?: 0.0)),
                1 - 0.5 * (1 - (prior?.normal ?: 0.0)), note = "Top damage")
            if (at >= 0) lines[at] = line else lines += line
        }
        fun supply(item: Int, quantity: String, chance: Double) = Line("maledictus:supply:$item", item, itemName(world, item), quantity, chance, chance, note = "Other damage dealers")
        lines += supply(Items.BLIGHTED_SUPER_RESTORE4, "1", 1.0)
        listOf(Items.BLIGHTED_ANGLERFISH, Items.BLIGHTED_KARAMBWAN, Items.BLIGHTED_MANTA_RAY).forEach { lines += supply(it, "2", 1.0 / 3) }
        val always = dragon.always.map { line ->
            val quantity = Regex("\\d+").replace(line.quantity) { (it.value.toInt() * 2).toString() }
            Line(line.key, line.item, line.name, quantity, 1.0, 1.0, note = "Top damage; 2 rolls")
        }
        return View(always, sorted(world, lines))
    }

    fun twice(chance: Double): Double = 1 - (1 - chance) * (1 - chance)

    /**
     * N423 deel 5: the burden trinkets a kill of [npc] can give - the same chance for everyone (no bracket boost), so Your = Normal
     * ([gg.rsmod.plugins.content.skills.summoning.BurdenTrinketDrops]).
     */
    private fun trinketLines(world: World, npc: Int): List<Line> {
        val drops = gg.rsmod.plugins.content.skills.summoning.BurdenTrinketDrops
        val kind = drops.sourceOf(world, npc) ?: return emptyList()
        return trinketLines(world, kind)
    }

    private fun trinketLines(world: World, kind: gg.rsmod.plugins.content.skills.summoning.BurdenTrinketDrops.Source): List<Line> {
        val drops = gg.rsmod.plugins.content.skills.summoning.BurdenTrinketDrops
        return drops.DROPPED.map { t ->
            val c = drops.chance(kind, t)
            Line("trinket:${t.item}", t.item, itemName(world, t.item), "1", c, c)
        }
    }

    /** N313: the boss pet of [npc] - Normal the OSRS chance, Your chance with the 2x of every kill (the roll's own [Pets.dropChance]). */
    private fun petLine(world: World, npc: Int, rate: Double): Line? {
        val pet = Pets.dropFor(npc) ?: return null
        val item = Pets.baseItem(pet.pet) ?: return null
        return Line("pet", item, itemName(world, item), "1", Pets.dropChance(npc, rate), Pets.dropChance(npc), Tag.PET)
    }

    /** The tier 1 emblem line of a monster with 150+ hp outside the guards (deadman_emblem.plugin.kts). */
    private fun emblemLine(world: World, source: Source): Line? {
        val combatId = if (source.modelNpc == gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.NPC) source.modelNpc else source.tableNpc
        val combat = world.plugins.allNpcCombatDefs()[combatId] ?: return null
        if (gg.rsmod.plugins.content.mechanics.pvp.CityGuards.GUARD_IDS.contains(source.tableNpc)) return null
        val wild = combatId == gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.NPC || DropViewerPlaces.inWilderness(world, combatId)
        val chance = DeadmanEmblem.dropChance(combat.lifepoints, wild)
        if (chance <= 0.0) return null
        val item = DeadmanEmblem.FIRST_EMBLEM
        return Line("emblem", item, itemName(world, item), "1", chance, chance, note = if (wild) "Wilderness +10%" else null)
    }

    /**
     * One table's lines at [weight] (the chance of reaching it): [your] / [normal] are its line chances at the player's rate and
     * at 1x. A named nested table is one line with its own lines folded under it (rolled at 1x inside, like the roll).
     */
    private fun walk(
        world: World,
        table: DropTable,
        your: DoubleArray,
        normal: DoubleArray,
        yourWeight: Double,
        normalWeight: Double,
        path: String,
        out: MutableList<Line>,
        /** GIDSEN-DROPS-LOG-2812: a nested table that is rolled [rolls] times when it is hit; [reach] = the way from that table to this one. */
        rolls: Int = 1,
        reach: Double = 1.0,
    ) {
        for ((at, entry) in table.entries.withIndex()) {
            val y = yourWeight * atLeastOnce(reach * your[at], rolls)
            val n = normalWeight * atLeastOnce(reach * normal[at], rolls)
            when (val drop = entry.drop) {
                is DropEntry.ItemDrop -> out += Line("$path/$at", drop.item.id, itemName(world, drop.item.id), drop.item.amount.toString(), y, n)
                is DropEntry.ItemRangeDrop -> out += Line("$path/$at", drop.item.id, itemName(world, drop.item.id), "${drop.quantityRange.first}-${drop.quantityRange.last}", y, n)
                is DropEntry.MultiDrop -> drop.items.forEachIndexed { i, it -> out += Line("$path/$at.$i", it.id, itemName(world, it.id), it.amount.toString(), y, n) }
                is DropEntry.TableDrop -> {
                    val inner = DropTableFactory.lineChances(drop.table, 1.0)
                    // The viewer counted one roll of a table that rolls twice (Nechryael's seeds showed half their chance).
                    fun nested(into: MutableList<Line>) =
                        if (rolls == 1) walk(world, drop.table, inner, inner, y, n, "$path/$at", into, drop.rolls)
                        else walk(world, drop.table, inner, inner, yourWeight, normalWeight, "$path/$at", into, rolls * drop.rolls, reach * normal[at])
                    if (drop.label == null) {
                        nested(out)
                    } else {
                        val kids = ArrayList<Line>()
                        nested(kids)
                        val sortedKids = sorted(world, merge(kids))
                        val icon = TABLE_ICONS[drop.label] ?: sortedKids.firstOrNull()?.item ?: -1
                        out += Line("$path/$at", icon, drop.label, "1", y, n, Tag.TABLE, sortedKids)
                    }
                }
                DropEntry.NothingDrop -> Unit
            }
        }
    }

    private val TABLE_ICONS =
        mapOf(
            "Rare drop table" to Items.LOOP_HALF_OF_A_KEY,
            "Gem drop table" to Items.UNCUT_SAPPHIRE,
            "Mega-rare drop table" to Items.SHIELD_LEFT_HALF,
            "Herb drop table" to Items.GRIMY_RANARR,
            "Seed drop table" to Items.RANARR_SEED,
        )

    /** The same item and quantity from two tables of one kill: one line, chances added (at most 1). Table lines stay apart. */
    fun merge(lines: List<Line>): List<Line> {
        val merged = LinkedHashMap<String, Line>()
        for (l in lines) {
            val k = if (l.tag == Tag.TABLE) l.key else "${l.item}|${l.quantity}|${l.tag}"
            val have = merged[k]
            merged[k] = if (have == null) l else Line(have.key, l.item, l.name, l.quantity, minOf(1.0, have.your + l.your), minOf(1.0, have.normal + l.normal), l.tag, l.kids, l.note ?: have.note, l.sub ?: have.sub)
        }
        return merged.values.toList()
    }

    private fun mergeAlways(lines: List<Line>): List<Line> = lines.distinctBy { "${it.item}|${it.quantity}" }

    /**
     * N279 (owner 2026-10-24, replaces the N272 price order): the pet at the top, then the rarest on the NORMAL chance (the order of
     * a monster never moves with the rate), the same item together ([DropGroups.RAREST_FIRST]). The viewer then puts the lines
     * in their groups ([DropGroups]); the Always bar stays apart, in its own order.
     */
    fun sorted(world: World, lines: List<Line>): List<Line> = lines.sortedWith(compareBy<Line> { it.tag != Tag.PET }.then(DropGroups.RAREST_FIRST))

    /** "100" -> 100, "20-78" -> 49 (the viewer's quantity text). */
    fun averageQuantity(quantity: String): Double {
        val parts = quantity.replace(",", "").split('-').mapNotNull { it.trim().toIntOrNull() }
        return if (parts.isEmpty()) 1.0 else parts.average()
    }

    // ---- breach monsters

    /** `random.nextInt(bound) < x` is true for ceil(x) of the bound's values. */
    private fun intChance(x: Double, bound: Int): Double = ceil(x).coerceIn(0.0, bound.toDouble()) / bound

    private fun archaic(world: World, note: String): Line? {
        val item = BreachIds.ARCHAIC_EMBLEM_TIER_5
        if (gg.rsmod.plugins.content.mechanics.deadman.BreachRetirement.enabled || item <= 0) return null
        return Line("archaic", item, itemName(world, item), "1", 1.0, 1.0, note = note)
    }

    private fun breachView(world: World, rate: Double, npc: Int): View {
        val lines = ArrayList<Line>()
        // N306: a breach boss gives only its own pet (pet_tiers drop npcs), at the 2x of every kill (N313).
        petLine(world, npc, rate)?.let { lines += it }
        lines += trinketLines(world, npc)
        // The chest-list extra roll (BreachLoot.roll, BREACH_EXTRA_CHANCE), then one pick of the chest list's items (no pets, N306).
        val chestY = intChance(rate, DeadmanChestConfig.BREACH_EXTRA_CHANCE)
        val chestN = intChance(1.0, DeadmanChestConfig.BREACH_EXTRA_CHANCE)
        // N312 (owner 2026-10-24, A): "Chest reward" with the explanation on its own line, the items under it with their real chance.
        lines += Line("chest", Items.TRINKET_OF_FAIRIES, "Chest reward", "1", chestY, chestN, Tag.TABLE, chestLines(world, chestY, chestN, emptySet(), withPets = false), sub = "1 item from the Deadman's Chest")
        // The rare trigger, then 1/92 the mega-rare equipment (equal), else one RARE line by weight.
        val rareY = intChance(BreachLoot.RARE_TRIGGER * rate, BreachLoot.RARE_DENOMINATOR)
        val rareN = intChance(BreachLoot.RARE_TRIGGER.toDouble(), BreachLoot.RARE_DENOMINATOR)
        val rareKids = ArrayList<Line>()
        val mega = 1.0 / BreachLoot.MEGA_RARE_CHANCE
        BreachLoot.MEGA_RARE.forEachIndexed { i, item ->
            val c = mega / BreachLoot.MEGA_RARE.size
            rareKids += Line("rare/m$i", item, itemName(world, item), "1", rareY * c, rareN * c)
        }
        BreachLoot.RARE.forEachIndexed { i, l ->
            val c = (1 - mega) * l.weight / BreachLoot.RARE_TOTAL
            rareKids += Line("rare/r$i", l.item, itemName(world, l.item), qty(l.min, l.max), rareY * c, rareN * c)
        }
        // DMM-ARMAGEDDON D3 (owner 20-11-2026): only the MvP (most damage) rolls this table.
        lines += Line("rare", Items.VESTAS_LONGSWORD, "Rare table", "1", rareY, rareN, Tag.TABLE, sorted(world, merge(rareKids)), sub = "Only the MvP (most damage)")
        // N98: 1 in 200 one of the two prayer scrolls (not boosted).
        PrayerScrolls.SCROLLS.forEachIndexed { i, item ->
            val c = 1.0 / PrayerScrolls.BREACH_CHANCE / PrayerScrolls.SCROLLS.size
            lines += Line("scroll$i", item, itemName(world, item), "1", c, c)
        }
        // Two regular rolls: the chance of a line at least once per kill.
        val yourRegular = BreachLoot.regularChances(rate)
        val normalRegular = BreachLoot.regularChances(1.0)
        BreachLoot.REGULAR.forEachIndexed { i, l ->
            fun twice(p: Double) = 1 - (1 - p).pow(BreachLoot.REGULAR_ROLLS)
            lines += Line("reg$i", l.item, itemName(world, l.item) + if (l.noted) " (noted)" else "", qty(l.min, l.max), twice(yourRegular[i]), twice(normalRegular[i]))
        }
        // N307 (owner 2026-10-24, B): the emblem is once per account per breach (DeadmanBreach.claimArchaicEmblem), not every kill.
        return View(listOfNotNull(archaic(world, "${BreachLoot.EMBLEM_DAMAGE}+ dmg, 1x per breach")), sorted(world, merge(lines)))
    }

    private fun qty(min: Int, max: Int) = if (max > min) "$min-$max" else "$min"

    // ---- the Deadman's chest

    private fun chestLines(world: World, yourWeight: Double, normalWeight: Double, owned: Set<String>, withPets: Boolean = true): List<Line> {
        val out = ArrayList<Line>()
        val pets = if (withPets) DeadmanChestLoot.pets() else emptyList()
        val yourPets = pets.filterNot { it.first in owned }
        val normalTotal = DeadmanChestLoot.FIXED.sumOf { it.weight } + pets.size * DeadmanChestLoot.PET_WEIGHT
        val yourTotal = DeadmanChestLoot.FIXED.sumOf { it.weight } + yourPets.size * DeadmanChestLoot.PET_WEIGHT
        DeadmanChestLoot.FIXED.forEachIndexed { i, e ->
            out += Line("chest/f$i", e.item, itemName(world, e.item), e.amount.toString(), yourWeight * e.weight / yourTotal, normalWeight * e.weight / normalTotal)
        }
        pets.forEachIndexed { i, (pet, item) ->
            val mine = pet !in owned
            out += Line("chest/p$i", item, itemName(world, item), "1", if (mine) yourWeight * DeadmanChestLoot.PET_WEIGHT / yourTotal else 0.0, normalWeight * DeadmanChestLoot.PET_WEIGHT / normalTotal, Tag.PET, note = if (mine) null else "You have it")
        }
        return sorted(world, out)
    }

    private fun chestView(world: World, rate: Double, owned: Set<String>): View {
        val lines = ArrayList(chestLines(world, rate.coerceAtMost(1.0), 1.0, owned))
        PrayerScrolls.SCROLLS.forEachIndexed { i, item ->
            val c = 1.0 / PrayerScrolls.CHEST_CHANCE / PrayerScrolls.SCROLLS.size
            lines += Line("scroll$i", item, itemName(world, item), "1", c, c)
        }
        lines += trinketLines(world, gg.rsmod.plugins.content.skills.summoning.BurdenTrinketDrops.Source.CHEST)
        return View(emptyList(), sorted(world, lines))
    }

    // ---- Barrows chest: all brothers, the highest reward potential (1012), seven rolls

    /** One key: two food rolls, a potion roll and a main roll, with the two egg sacs beside them ([GrubbyChest.roll]). */
    /** A chest that rolls a registered table of its key (Obor, Bryophyta). */
    private fun keyChestView(player: Player, source: Source): View {
        val world = player.world
        UnlockChests.byKey(source.key)?.let { return View(emptyList(), sorted(world, merge(it.lines(player)))) }
        val tables = DropTableFactory.tables(player, source.modelItem, gg.rsmod.plugins.content.drops.DropTableType.CHEST) ?: emptyList()
        return View(emptyList(), sorted(world, merge(tables.flatMap { linesOf(world, it) })))
    }

    /** The lines of one opening of a chest's [table]. */
    fun linesOf(world: World, table: DropTable): List<Line> {
        val lines = ArrayList<Line>()
        val chances = DropTableFactory.lineChances(table, 1.0)
        walk(world, table, chances, chances, 1.0, 1.0, "t:${table.name}", lines)
        return lines
    }

    /** One search of the reward pool, with the fish for the player's own Fishing level. */
    private fun temporossView(player: Player): View {
        val world = player.world
        val lines = ArrayList<Line>()
        Pets.baseItem(TemporossRewards.PET)?.let { pet ->
            val chance = 1.0 / TemporossRewards.PET_CHANCE
            lines += Line("pet", pet, itemName(world, pet), "1", chance, chance, Tag.PET)
        }
        val level = player.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.FISHING)
        val normal = TemporossRewards.lines(level, uniqueRate = 1.0)
        TemporossRewards.lines(level).forEachIndexed { i, (item, amount, chance) ->
            lines += Line("pool$i", item, itemName(world, item), amount, chance, normal[i].third)
        }
        return View(emptyList(), sorted(world, lines))
    }

    private fun grubbyView(world: World): View {
        val lines = ArrayList<Line>()
        fun table(prefix: String, table: List<GrubbyChest.Line>, rolls: Int) {
            val total = table.sumOf { it.weight }.toDouble()
            table.forEachIndexed { i, line ->
                val chance = 1 - (1 - line.weight / total).pow(rolls)
                line.items.forEach { lines += Line("$prefix$i:${it.id}", it.id, itemName(world, it.id), "${it.amount}", chance, chance) }
            }
        }
        table("main", GrubbyChest.MAIN, 1)
        table("potion", GrubbyChest.POTIONS, 1)
        table("food", GrubbyChest.FOOD, 2)
        listOf(KourendItems.ORANGE_EGG_SAC, KourendItems.BLUE_EGG_SAC).forEach { sac ->
            lines += Line("sac:$sac", sac, itemName(world, sac), "1", 1.0 / GrubbyChest.EGG_SAC, 1.0 / GrubbyChest.EGG_SAC)
        }
        return View(emptyList(), sorted(world, lines))
    }

    private fun barrowsView(world: World, rate: Double): View {
        val kills = 6
        val potential = Barrows.rewardPotential(1000, kills)
        val rolls = Barrows.rollCount(kills)
        val your = Barrows.chances(potential, kills, rate)
        val normal = Barrows.chances(potential, kills, 1.0)
        fun perChest(p: Double) = 1 - (1 - p).pow(rolls)
        val lines = ArrayList<Line>()
        val chestPets = gg.rsmod.plugins.content.npcs.definitions.barrows.BarrowsChestPets
        chestPets.PETS.values.forEach { pet ->
            val chance = 1.0 / chestPets.ONE_IN_WITH_ALL / chestPets.PETS.size
            lines += Line("barrows:pet${pet.item}", pet.item, itemName(world, pet.item), "1", chance, chance, Tag.PET, note = "Any pet: 1/1,500 with all seven brothers killed, 1/2,000 with six")
        }
        val pieces = Barrows.ALL_ARMOUR
        pieces.forEachIndexed { i, item ->
            lines += Line("arm$i", item, itemName(world, item), "1", perChest(your[0] / pieces.size), perChest(normal[0] / pieces.size))
        }
        Barrows.TABLE.forEachIndexed { i, l ->
            lines += Line("tab$i", l.item, itemName(world, l.item), l.quantity, perChest(your[i + 1]), perChest(normal[i + 1]))
        }
        return View(emptyList(), sorted(world, merge(lines)))
    }

    /** N462 the ToA chest for one reference raid ([TOA_REFERENCE_POINTS] points, solo, Normal): every chance from [ToaLoot] (Chest wiki
     *  oldid 15385393 formulas), the purple 3x for everybody. */
    const val TOA_REFERENCE_POINTS = 20_000
    val TOA_REFERENCE_LEVEL = gg.rsmod.plugins.content.activity.toa.core.ToaMode.NORMAL.raidLevel

    private fun toaView(world: World): View {
        val loot = gg.rsmod.plugins.content.activity.toa.core.ToaLoot
        val local = gg.rsmod.plugins.content.activity.toa.core.ToaLootItems::local
        val points = TOA_REFERENCE_POINTS
        val level = TOA_REFERENCE_LEVEL
        val purple = loot.purpleChance(points, level)
        val normalPurple = loot.normalPurpleChance(points, level)
        val weights = gg.rsmod.plugins.content.activity.toa.core.ToaLoot.Unique.values().sumOf { it.weight }.toDouble()
        val lines = ArrayList<Line>()
        gg.rsmod.plugins.content.activity.toa.core.ToaLoot.Unique.values().forEach { u ->
            val id = local(u.osrsItem) ?: return@forEach
            lines += Line("toa:${u.name}", id, itemName(world, id), "1", purple * u.weight / weights, normalPurple * u.weight / weights)
        }
        local(loot.TUMEKENS_GUARDIAN)?.let { id ->
            val p = loot.petChance(points, level)
            lines += Line("toa:pet", id, itemName(world, id), "1", p, p, Tag.PET)
        }
        local(loot.THREAD_OF_ELIDINIS)?.let { id ->
            val p = loot.threadChance(0, false)
            lines += Line("toa:thread", id, itemName(world, id), "1", p, p, note = "First raid; 3/10 at 15 raids, 1/50 once you had one")
        }
        loot.JEWELS.forEach { osrs ->
            val id = local(osrs) ?: return@forEach
            val p = loot.jewelChance(0, false) / loot.JEWELS.size
            lines += Line("toa:jewel:$osrs", id, itemName(world, id), "1", p, p, note = "A jewel you do not have yet")
        }
        local(loot.CLUE_SCROLL_ELITE)?.let { id ->
            val p = loot.eliteClueChance(points)
            lines += Line("toa:clue", id, itemName(world, id), "1", p, p)
        }
        // Three rolls of 1/27 over the commons; the purple winner gets none.
        val roll = 1 - Math.pow(1 - 1.0 / gg.rsmod.plugins.content.activity.toa.core.ToaLoot.Common.values().size, 3.0)
        val commons = gg.rsmod.plugins.content.activity.toa.core.ToaLoot.Common.values().mapNotNull { c ->
            val id = local(c.osrsItem) ?: return@mapNotNull null
            val shown = if (c.noted) world.definitions.getNullable(ItemDef::class.java, id)?.noteLinkId?.takeIf { it > 0 } ?: id else id
            Line("toa:common:${c.name}", shown, itemName(world, shown), loot.commonAmount(c, points, level).toString(), roll * (1 - purple), roll * (1 - normalPurple))
        }
        local(gg.rsmod.plugins.content.activity.toa.core.ToaLoot.Common.COINS.osrsItem)?.let { icon ->
            lines += Line("toa:commons", icon, "Common loot", "1", 1 - purple, 1 - normalPurple, Tag.TABLE, sorted(world, commons), sub = "3 rolls, without a purple")
        }
        // Challenge rewards (owner 2026-11-06 22:1x): from Expert, nobody in the party died, never one you own.
        (loot.CHALLENGE_KITS + loot.REMNANTS.first()).forEach { osrs ->
            val id = local(osrs) ?: return@forEach
            lines += Line("toa:challenge:$osrs", id, itemName(world, id), "1", 0.0, 0.0, note = "Expert, nobody died")
        }
        return View(emptyList(), sorted(world, lines))
    }

    /**
     * CoX: the Ancient chest for one reference raid of [COX_REFERENCE_POINTS] points (OSRS Wiki Ancient chest, Olmlet note: 'with 26,025
     * points per raid, the Olmlet rate is ~1/1,765'), solo, normal mode - every chance from CoxLoot (Wiki numbers, uniques 3x for everybody). Shown only once the raid
     * is released (CoxRelease.OPEN).
     */
    const val COX_REFERENCE_POINTS = 26_025

    private fun coxView(world: World): View {
        val loot = gg.rsmod.plugins.content.activity.cox.CoxLoot
        val local = gg.rsmod.plugins.content.activity.cox.CoxLootItems::local
        val unique = loot.uniqueChance(COX_REFERENCE_POINTS)
        val normal = loot.normalUniqueChance(COX_REFERENCE_POINTS)
        val weights = loot.UNIQUES.sumOf { it.weight }.toDouble()
        val lines = ArrayList<Line>()
        loot.UNIQUES.forEach { u ->
            val id = local(u.osrs) ?: return@forEach
            lines += Line("cox:${u.osrs}", id, itemName(world, id), "1", unique * u.weight / weights, normal * u.weight / weights)
        }
        local(loot.OLMLET)?.let { id -> val p = normal / loot.OLMLET_CHANCE; lines += Line("cox:pet", id, itemName(world, id), "1", p, p, Tag.PET) }
        local(loot.ELITE_CLUE)?.let { id -> lines += Line("cox:clue", id, itemName(world, id), "1", (1 - unique) / 12.0, (1 - normal) / 12.0) }
        local(loot.ANCIENT_TABLET)?.let { id -> lines += Line("cox:tablet", id, itemName(world, id), "1", (1 - unique) / 10.0, (1 - normal) / 10.0, note = "If you do not own one") }
        local(loot.DARK_JOURNAL)?.let { id -> lines += Line("cox:journal", id, itemName(world, id), "1", 1.0, 1.0, note = "If it is not in your bank") }
        // Two different rolls on the 33 commons; quantities at the reference points (max x points / 131,071).
        val share = minOf(COX_REFERENCE_POINTS, loot.COMMON_CAP).toDouble() / loot.COMMON_CAP
        val commons = loot.COMMONS.mapNotNull { c ->
            val id = local(c.osrs) ?: return@mapNotNull null
            val shown = if (c.noted) world.definitions.getNullable(ItemDef::class.java, id)?.noteLinkId?.takeIf { it > 0 } ?: id else id
            val p = 2.0 / loot.COMMONS.size
            Line("cox:common:${c.osrs}", shown, itemName(world, shown), maxOf(1, (c.max * share).toInt()).toString(), p * (1 - unique), p * (1 - normal))
        }
        local(560)?.let { icon ->
            lines += Line("cox:commons", icon, "Common loot", "1", 1 - unique, 1 - normal, Tag.TABLE, sorted(world, commons), sub = "2 rolls, if no unique")
        }
        return View(emptyList(), sorted(world, lines))
    }

    private fun jadView(world: World, source: Source, rate: Double): View {
        val lines = ArrayList<Line>()
        petLine(world, source.modelNpc, rate)?.let { lines += it }
        lines += trinketLines(world, source.modelNpc)
        return View(listOf(Line("cape", Items.FIRE_CAPE, itemName(world, Items.FIRE_CAPE), "1", 1.0, 1.0, note = "Fight Caves")), lines)
    }

    /** One item line of a raw table, every fold opened (tests compare it with the roll; the viewer itself uses [view]). */
    class FlatRow(val item: Int, val quantity: String, val chance: Double, val normal: Double)

    /**
     * Every item of drop table [tableId] at [rate] as one list: the Always items at 1, the rest per kill, a folded table's lines
     * included, the same item and quantity added up (at most 1) - the chances the roll gives.
     */
    fun tableRows(player: Player, tableId: Int, rate: Double = DropTableFactory.killRate(player)): List<FlatRow> {
        val source = Source("npc:$tableId", "", -1, intArrayOf(tableId), 0, Group.MONSTERS, Kind.NPC, tableId)
        val view = npcView(player, source, rate)
        val out = LinkedHashMap<String, FlatRow>()
        fun add(l: Line) {
            if (l.tag == Tag.TABLE) {
                l.kids.forEach(::add)
                return
            }
            val k = "${l.item}|${l.quantity}"
            val have = out[k]
            out[k] = if (have == null) FlatRow(l.item, l.quantity, l.your, l.normal) else FlatRow(l.item, l.quantity, minOf(1.0, have.chance + l.your), minOf(1.0, have.normal + l.normal))
        }
        view.always.forEach(::add)
        view.lines.forEach(::add)
        return out.values.toList()
    }

    // ------------------------------------------------------------------ search

    /** Per item: every entry that can give it, with the chance per kill (your, normal), at one drop rate. */
    class ItemIndex(val names: Map<Int, String>, val sources: Map<Int, List<Triple<Source, Double, Double>>>)

    // Snapshot the drop rate and the Fortuity effect separately; neither may leak into the other player's search.
    private val indexes = java.util.concurrent.ConcurrentHashMap<String, ItemIndex>()
    private fun bracketRate(player: Player) = gg.rsmod.plugins.content.mechanics.pvp.annihilation.AnnihilationTier.DROP_RATE
    private fun indexKey(rate: Double, bonus: Double) = "$rate|$bonus"
    private fun indexRate(player: Player, source: Source, rate: Double, bonus: Double): Double {
        val npc = when (source.kind) {
            Kind.NPC -> source.tableNpc
            Kind.BREACH, Kind.GUARDIAN, Kind.JAD -> source.modelNpc
            else -> null
        }
        val boss = npc == null || gg.rsmod.plugins.content.skills.summoning.BurdenTrinketDrops.sourceOf(player.world, npc) ==
            gg.rsmod.plugins.content.skills.summoning.BurdenTrinketDrops.Source.BOSS
        return rate + if (boss) bonus else 0.0
    }

    @Volatile private var warming = false

    /**
     * Live log 1-1-2027: the first login after every restart held the server for 1.1 s (this list, then the collection log). Nobody is online
     * yet when the world starts, so both are built there, for a player who is never in the world.
     */
    fun buildAtStart(world: World) {
        val nobody = object : Player(world) {
            override fun handleMessages() = Unit
            override fun write(vararg messages: gg.rsmod.game.message.Message) = Unit
            override fun write(vararg messages: Any) = Unit
            override fun channelFlush() = Unit
            override fun channelClose() = Unit
        }
        // Tables that ask where the player stands fell out of the list without one (live, release 20270101-090514).
        nobody.tile = gg.rsmod.game.model.Tile(3222, 3218, 0)
        all(nobody)
        CollectionLogPages.all(nobody)
        warmUp(nobody)
    }

    /**
     * Builds the entries and the item index of the drop rate on the game thread, at most [WARM_UP_MS] per tick (first login after a
     * start), so no player's first search waits ~1 s in one tick. The entries themselves are part of it: made in one go they held the
     * whole world up for 0.4 s at the first login (live log 30-12-2026). A search before it is done builds what it needs itself.
     */
    fun warmUp(player: Player) {
        val bonus = gg.rsmod.plugins.content.mechanics.deadman.DeadmanTrinkets.bonus(player)
        if (warming || RATES.all { indexes.containsKey(indexKey(it, bonus)) }) return
        warming = true
        player.world.queue {
            try {
                var until = System.nanoTime() + WARM_UP_MS * 1_000_000L
                if (built == null) {
                    val list = ArrayList<Source>()
                    for (step in build(player, list)) if (System.nanoTime() >= until) {
                        wait(1)
                        until = System.nanoTime() + WARM_UP_MS * 1_000_000L
                    }
                    synchronized(DropSources) { if (built == null) built = list }
                }
                val sources = all(player)
                // The logged-in player's own rate first: most likely the first search.
                val own = bracketRate(player)
                for (rate in listOf(own) + RATES.filter { it != own }) {
                    if (indexes.containsKey(indexKey(rate, bonus))) continue
                    val names = HashMap<Int, String>()
                    val bySource = HashMap<Int, MutableList<Triple<Source, Double, Double>>>()
                    for (s in sources) {
                        for ((item, c) in itemChances(view(player, s, indexRate(player, s, rate, bonus)))) {
                            names.getOrPut(item) { itemName(player.world, item) }
                            bySource.getOrPut(item) { ArrayList() } += Triple(s, c.first, c.second)
                        }
                        if (System.nanoTime() >= until) {
                            wait(1)
                            until = System.nanoTime() + WARM_UP_MS * 1_000_000L
                        }
                    }
                    indexes.putIfAbsent(indexKey(rate, bonus), ItemIndex(names, bySource))
                }
            } finally { warming = false }
        }
    }

    /** Share of a 600 ms tick the warm-up may use. */
    private const val WARM_UP_MS = 20L

    private val RATES: List<Double> = listOf(gg.rsmod.plugins.content.mechanics.pvp.annihilation.AnnihilationTier.DROP_RATE)

    /** Built once per drop rate and Fortuity state; personal source variants are refreshed per viewer. */
    fun itemIndex(player: Player, rate: Double = bracketRate(player)): ItemIndex {
        val bonus = gg.rsmod.plugins.content.mechanics.deadman.DeadmanTrinkets.bonus(player)
        val key = indexKey(rate, bonus)
        return (indexes[key] ?: synchronized(indexes) {
            indexes[key] ?: run {
                val start = System.nanoTime()
                val names = HashMap<Int, String>()
                val bySource = HashMap<Int, MutableList<Triple<Source, Double, Double>>>()
                for (s in all(player)) {
                    for ((item, c) in itemChances(view(player, s, indexRate(player, s, rate, bonus)))) {
                        names.getOrPut(item) { itemName(player.world, item) }
                        bySource.getOrPut(item) { ArrayList() } += Triple(s, c.first, c.second)
                    }
                }
                ItemIndex(names, bySource).also {
                    indexes[key] = it
                    gg.rsmod.game.Server.logger.info("Drop Viewer: item index at {}x ({} items) built in {} ms.", rate, names.size, (System.nanoTime() - start) / 1_000_000)
                }
            }
        }).let { personalWildernessIndex(player, it, rate) }
    }

    /** N522: refresh only the new player-dependent NPC contributions in an otherwise shared item-search index. */
    internal fun personalWildernessIndex(player: Player, base: ItemIndex, rate: Double, sources: List<Source> = all(player)): ItemIndex {
        val dynamic = sources.filter { playerDependent(it) }
        if (dynamic.isEmpty()) return base
        val names = HashMap(base.names)
        val bySource = base.sources.mapValuesTo(HashMap()) { (_, entries) ->
            entries.filterNot { playerDependent(it.first) }.toMutableList()
        }
        bySource.entries.removeIf { it.value.isEmpty() }
        dynamic.forEach { source ->
            itemChances(view(player, source, indexRate(player, source, rate, gg.rsmod.plugins.content.mechanics.deadman.DeadmanTrinkets.bonus(player)))).forEach { (item, chance) ->
                names.getOrPut(item) { itemName(player.world, item) }
                bySource.getOrPut(item) { ArrayList() } += Triple(source, chance.first, chance.second)
            }
        }
        return ItemIndex(names.filterKeys { it in bySource }, bySource)
    }


    /** Every item of a view with its chance per kill (folded tables included, the same item added up). */
    fun itemChances(view: View): Map<Int, Pair<Double, Double>> {
        val out = HashMap<Int, Pair<Double, Double>>()
        fun add(l: Line) {
            if (l.tag == Tag.TABLE) {
                l.kids.forEach(::add)
                return
            }
            val have = out[l.item]
            out[l.item] = if (have == null) l.your to l.normal else minOf(1.0, have.first + l.your) to minOf(1.0, have.second + l.normal)
        }
        view.always.forEach(::add)
        view.lines.forEach(::add)
        return out
    }
}
