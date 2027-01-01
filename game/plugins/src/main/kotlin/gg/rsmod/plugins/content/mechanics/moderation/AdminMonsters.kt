package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.areas.wilderness.MageArenaII
import gg.rsmod.plugins.content.areas.wilderness.MageArenaIIEncounter
import gg.rsmod.plugins.content.areas.wilderness.MageArenaIITracking
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.bosses.giants.GiantLairs
import gg.rsmod.plugins.content.bosses.guardians.GuardiansFight
import gg.rsmod.plugins.content.cmd.TestLib
import gg.rsmod.plugins.content.cmd.TestSpawnRegistry
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.quests.tab.DropSources
import gg.rsmod.plugins.content.skills.slayer.SlayerFreePass
import gg.rsmod.plugins.content.skills.slayer.SlayerSuperiors

/**
 * ITEMTOOL-2712 (owner 27-12 "zorg er ook voor dat ik monsters kan spawnen in de item tool"): the Monsters tab of the Item Tool. Every monster
 * that can be attacked, once per name and level; what is spawned here is tracked like `::npc`, so one button takes all of it away again.
 */
object AdminMonsters {
    /** The buttons, in this order; [words] = the words in a name that belong to it, see [kind]. */
    enum class Category(val label: String, words: String = "") {
        BOSSES("Bosses"),
        SLAYER("Slayer monsters"),
        DRAGONS("Dragons", "dragon wyvern drake wyrm elvarg vorkath"),
        DEMONS("Demons", "demon imp hellhound icefiend pyrefiend pyrelord waterfiend nechryael bloodveld delrith agrith-naar nezikchened tstanon balfrug skotizo"),
        UNDEAD(
            "Undead and vampyres",
            "skeleton skeletal zombie ghost ghostly ghoul shade shadow mummy ankou banshee spectre undead revenant wraith corpse spirit soul soulless risen ghast vampyre vampire vyrewatch " +
                "vyrelord vyrelady juvinate skraeling draugen spectral skogre zogre skoblin hand blighted wretched infested tainted corrupted defiled werewolf nazastarool",
        ),
        GIANTS("Giants, ogres and trolls", "giant troll ogre ogress jogre mogre cyclops cyclossus ork ourg hobgoblin minotaur titan"),
        SMALL_FOLK("Goblins, dwarves and gnomes", "goblin dwarf gnome cannoneer crossbowdwarf leprechaun"),
        ELEMENTALS("Elementals, armour, TzHaar", "elemental golem tzhaar-ket tzhaar-xil tzhaar-hur tzhaar-mej tz-kih tz-kek tok-xil ket-zek yt-mejkot toktz-ket-dill glacyte glacor armour"),
        CRAWLIES(
            "Spiders, insects and crabs",
            "spider scorpion locust lancer rider kalphite scarab scarabs scabarite crab lobster cockroach crawler bug mosquito swarm wasp ant slug rockslug snail larva fly worm bloodworm " +
                "strykewyrm drone leech",
        ),
        ANIMALS(
            "Animals and birds",
            "rat wolf bear dog cow calf chicken rooster bat snake frog lizard unicorn foal goat ram sheep rabbit bunny boar bird duck duckling monkey crocodile jackal fox lynx stag kebbit " +
                "chinchompa penguin seagull turkey vulture terrorbird toucan parrot pheasant cub mouse tortoise dagannoth jadinko beast roc hatchling young hound gull pig albatross yak yeti ugthanki unicow phoenix firebird",
        ),
        PEOPLE(
            "People and soldiers",
            "man woman guard warrior knight wizard mage ranger archer monk druid druidess priest bandit pirate thief rogue barbarian paladin soldier trooper farmer mercenary mugger " +
                "highwayman hero necromancer assassin outlaw captain sergeant colonel general commander cultist thug mourner bouncer miner worker gardener jailer forester tribesman fighter servant " +
                "berserker champion looter axeman watchman fremennik savage nomad agent sir h.a.m. brawler villager citizen witch summoner brute officer foreman warlord stranger outsider",
        ),
        OTHER("Quest monsters and others"),
        ;

        val words = words.split(' ').filter { it.isNotEmpty() }.toSet()
    }

    /** The kind of a monster by its name; what the lists do not know = [Category.OTHER]. */
    internal fun kind(name: String): Category {
        val words = name.trim().lowercase().split(' ').map { it.trim('(', ')', ',', '\'') }
        val first = words.firstOrNull() ?: return Category.OTHER
        // "Undead cow", "Skeleton Mage", "Revenant ork" and "Animated Rune Armour": the first word says more than the last.
        if (first in Category.UNDEAD.words && first !in LAST_ONLY) return Category.UNDEAD
        // The last word that says something: "Giant rat" is a rat. What it is goes before what it does: a "Goblin guard" is a goblin.
        for (word in words.asReversed()) Category.values().firstOrNull { it != Category.PEOPLE && word in it.words }?.let { return it }
        return if (words.any { it in Category.PEOPLE.words }) Category.PEOPLE else Category.OTHER
    }

    /** "Shadow spider", "Spirit scorpion", "Skeletal Wyvern", "Corpse Spider": here the last word says what it is. */
    private val LAST_ONLY = setOf("shadow", "spirit", "hand", "soul", "skeletal", "corpse")

    enum class Section(val key: Char, val label: String, val from: Int) {
        L200('a', "Level 200 and higher", 200), L100('b', "Level 100 to 199", 100), L50('c', "Level 50 to 99", 50), L1('d', "Level 1 to 49", 1), NONE('e', "No level shown", Int.MIN_VALUE),
    }

    data class Entry(val id: Int, val category: Category, val section: Section, val osrs: Boolean)

    /** The 667 cache ends at 14376 (a chicken); 14377 (Ferox) is the first npc this server imported. */
    const val FIRST_OSRS_ID = 14_377
    const val MAX_AMOUNT = 25
    /** All spawned monsters of the tool together, so a click too many does not fill the world. */
    const val MAX_ALIVE = 150

    private val spawned = LinkedHashSet<Npc>()

    /** What the last teleport of each staff member brought up, see [bringUp]. */
    private val raised = HashMap<String, Npc>()

    /** What the last click put down. */
    private var lastClick = emptyList<Npc>()

    @Volatile
    private var cached: List<Entry>? = null

    fun entries(world: World): List<Entry> {
        cached?.let { return it }
        val combat = world.plugins.allNpcCombatDefs()
        val drops = DropTableFactory.tableIds().toSet()
        val defs = (0 until world.definitions.getCount(NpcDef::class.java)).mapNotNull { world.definitions.getNullable(NpcDef::class.java, it) }
        return build(defs, combat.keys, drops) { (combat[it]?.slayerReq ?: 0) > 1 }.also { cached = it }
    }

    /** [combat] = the npcs with fight stats of their own, [drops] = with a drop table, [slayer] = needs a Slayer level. */
    internal fun build(defs: List<NpcDef>, combat: Set<Int>, drops: Set<Int>, slayer: (Int) -> Boolean): List<Entry> {
        val listed = defs.filter { def ->
            val name = def.name.trim()
            val raid = AdminBossPlaces.isRaid(def.id, name)
            name.isNotEmpty() && !name.equals("null", ignoreCase = true) && (raid || !name.contains('<')) && def.isAttackable() &&
                def.options.none { it.equals("Pick-up", ignoreCase = true) } && (raid || def.combatLevel > 0 || def.id in combat && def.id in drops) &&
                (raid || !isDead(def, combat, drops))
        }
        // One name and level is often many ids: the one that drops, then the one with stats, then the oldest.
        val best = listed.groupBy { "${it.id >= FIRST_OSRS_ID}|${it.name.trim().lowercase()}|${it.combatLevel}" }.values.map { same ->
            same.minWithOrNull(compareBy({ it.id !in drops }, { it.id !in combat }, { it.id }))!!
        }
        return best.sortedWith(compareByDescending<NpcDef> { it.combatLevel }.thenBy { it.name.trim().lowercase() }.thenBy { it.id }).map { def ->
            val category = when {
                def.name.trim().lowercase() in DropSources.BOSS_NAMES || AdminBossPlaces.isRaid(def.id, def.name) -> Category.BOSSES
                slayer(def.id) -> Category.SLAYER
                else -> kind(def.name)
            }
            Entry(def.id, category, Section.values().first { def.combatLevel >= it.from }, def.id >= FIRST_OSRS_ID)
        }
    }

    /** Nothing in this server knows how it fights, or it lived in Daemonheim: Dungeoneering is out of the game (owner 2026-10-11). */
    private fun isDead(def: NpcDef, combat: Set<Int>, drops: Set<Int>): Boolean =
        def.id !in drops && def.name.trim().lowercase().let { it !in DropSources.BOSS_NAMES && it !in AdminBossPlaces.TABLE } && (def.id !in combat || DUNGEONEERING.any { def.id in it })

    private val DUNGEONEERING = listOf(9_725..10_985, 11_086..11_225, 11_708..12_100, 12_436..13_023)

    /** `admncat|<n>|<button>`, `admnsec|<key>|<heading>`, `admnpc|<category, base 36><0/1 OSRS><section>|<id>,<step>,...`: as [AdminItems.lines]. */
    fun lines(player: Player): List<String> = lines(entries(player.world))

    internal fun lines(entries: List<Entry>): List<String> =
        Category.values().map { "admncat|${it.ordinal}|${it.label}" } + Section.values().map { "admnsec|${it.key}|${it.label}" } +
            entries.groupBy { "${it.category.ordinal.toString(36)}${if (it.osrs) 1 else 0}${it.section.key}" }.toSortedMap()
                .flatMap { (group, monsters) -> AdminItems.steps("admnpc|$group|", monsters.map { it.id }) }

    /** `hud admin spawn <npc> <amount> <comes back 0/1> <stands still 0/1>`: around the player, on tiles it can stand on. */
    fun spawn(player: Player, args: List<Int>) {
        val world = player.world
        val id = args.getOrNull(0) ?: return
        val def = world.definitions.getNullable(NpcDef::class.java, id)
        if (def == null || entries(world).none { it.id == id }) {
            AdminItems.tell(player, "That monster is not in the list.")
            return
        }
        spawned.removeIf { !world.npcs.contains(it) }
        val amount = (args.getOrNull(1) ?: 1).coerceIn(1, MAX_AMOUNT).coerceAtMost(MAX_ALIVE - spawned.size)
        if (amount <= 0) {
            AdminItems.tell(player, "There are already $MAX_ALIVE spawned monsters. Remove them first.")
            return
        }
        val size = def.size.coerceAtLeast(1)
        val taken = HashSet<Tile>()
        val now = mutableListOf<Npc>()
        var done = 0
        for (tile in around(player.tile, size)) {
            if (done == amount) break
            val body = body(tile, size)
            if (body.any { it in taken || !TestLib.standable(world, it) }) continue
            val npc = Npc(id, tile, world)
            npc.respawnOverride = args.getOrNull(2) == 1
            npc.walkRadius = if (args.getOrNull(3) == 1) 0 else 5
            if (!world.spawn(npc)) break
            taken += body
            spawned += npc
            now += npc
            TestSpawnRegistry.trackNpc(npc)
            done++
        }
        if (now.isNotEmpty()) lastClick = now
        Trace.log(Trace.Cat.INTERACT) { "admintool spawn ${player.username} npc $id x$amount done=$done at ${player.tile.x},${player.tile.z}" }
        AdminItems.tell(player, if (done == 0) "No room here for ${def.name}: go to an open place." else "Spawned ${if (done > 1) "$done x " else ""}${def.name}.")
    }

    /**
     * Owner 2026-12-28 "een knop remove npc als je em hebt gespawnd": `hud admin unspawn last` = what the last click put down, `all`, or a number =
     * every one of that kind. Only what this tool spawned.
     */
    fun remove(player: Player, what: String?) {
        val world = player.world
        spawned.removeIf { !world.npcs.contains(it) }
        val gone = when {
            what == "all" -> spawned.toList()
            what?.toIntOrNull() != null -> spawned.filter { it.id == what.toInt() }
            else -> lastClick.filter { it in spawned }.ifEmpty { spawned.lastOrNull()?.let { listOf(it) }.orEmpty() }
        }
        if (gone.isEmpty()) {
            AdminItems.tell(player, "There is no monster of the Item Tool to remove.")
            return
        }
        gone.forEach { npc ->
            npc.respawns = false
            world.remove(npc)
        }
        spawned.removeAll(gone.toSet())
        lastClick = emptyList()
        val names = gone.map { world.definitions.get(NpcDef::class.java, it.id).name }.distinct()
        AdminItems.tell(player, "Removed ${if (gone.size > 1) "${gone.size} x " else ""}${names.singleOrNull() ?: "monsters"}.${if (spawned.isEmpty()) "" else " ${spawned.size} left."}")
    }

    /** Owner 1-1-2027 (Zulrah, Kraken): bosses that only wake in a fight of their own have no place in the world, so the tool goes to where that fight starts. */
    private val FIGHT_STARTS: Map<String, Tile> by lazy {
        mapOf(
            "zulrah" to gg.rsmod.plugins.content.bosses.zulrah.ZulrahFight.PIER,
            "kraken" to gg.rsmod.plugins.content.bosses.kraken.KrakenCove.OUTSIDE_POOL,
            "dusk" to gg.rsmod.plugins.content.bosses.guardians.GuardiansFight.TOWER,
            "dawn" to gg.rsmod.plugins.content.bosses.guardians.GuardiansFight.TOWER,
            "tztok-jad" to gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaves.OUTSIDE,
            "alchemical hydra" to gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra.OUTSIDE,
            "obor" to gg.rsmod.plugins.content.bosses.giants.GiantLairs.OBOR.arena.exit,
            "bryophyta" to gg.rsmod.plugins.content.bosses.giants.GiantLairs.BRYOPHYTA.arena.exit,
            "skotizo" to gg.rsmod.plugins.content.areas.kourend.catacombs.Skotizo.OUTSIDE,
            "sarachnis" to gg.rsmod.plugins.content.areas.kourend.forthos.Sarachnis.OUTSIDE,
            "vorkath" to gg.rsmod.plugins.content.bosses.vorkath.VorkathFight.OUTSIDE,
            "nex" to gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.ENTRY_TILE,
        )
    }

    /** The place of the last teleport: the monster and which of its places. */
    private val PLACE = AttributeKey<Pair<Int, Int>>()

    /**
     * Owner 2026-12-28 "ik wil ook dat je de itemtool een optie geeft om naar zijn locatie te teleporteren": to where this monster lives, the place with
     * the most of them first; the same monster again = its next place. `hud admin goto <npc>`.
     */
    fun teleport(player: Player, id: Int) {
        val world = player.world
        val def = world.definitions.getNullable(NpcDef::class.java, id)
        if (def == null || entries(world).none { it.id == id }) {
            AdminItems.tell(player, "That monster is not in the list.")
            return
        }
        SlayerFreePass.give(player)
        if (AdminBossPlaces.toRaid(player, id, def.name)) return
        // Vorkath sleeps in everybody's crater, but is fought in a room of one's own behind the ice chunks.
        val places = if (def.name.trim().equals("vorkath", ignoreCase = true)) emptyList() else places(homes(world, def))
        if (places.isEmpty()) {
            (FIGHT_STARTS[def.name.trim().lowercase()] ?: AdminBossPlaces.DOORS[def.name.trim().lowercase()])?.let { start ->
                AdminItems.teleport(player, start)
                AdminItems.tell(player, "Teleported to where the fight with ${def.name} starts.")
                openDoor(player, def.name.trim().lowercase())
                return
            }
            if (toFollower(player, def.name)) return
            bringUp(player, def)
            return
        }
        val at = player.attr[PLACE]?.takeIf { it.first == id }?.let { (it.second + 1) % places.size } ?: 0
        player.attr[PLACE] = id to at
        val home = places[at]
        // Night run 1-1-2027: beside the Abyssal Sire lies a strip of ground nobody can walk off, and he landed on it. First a tile with room around it.
        val spots = around(home, 1).filter { TestLib.standable(world, it) }.toList()
        val spot = spots.firstOrNull { gg.rsmod.game.model.collision.Landing.pocket(world.collision, it, ROOM).size >= ROOM } ?: spots.firstOrNull() ?: home
        AdminItems.teleport(player, spot)
        AdminItems.tell(player, "Teleported to ${def.name}${if (places.size > 1) ", place ${at + 1} of ${places.size}: choose it again for the next place" else ""}.")
        if (isWyrm(def)) AdminItems.tell(player, "Investigate the mound and the ${def.name} comes up.")
        if (comesFrom(def).isNotEmpty()) AdminItems.tell(player, "${def.name} only comes up now and then when these monsters are killed.")
    }

    /**
     * Owner 1-1-2027 "alle quest bosses ... ik moet overal na toe kunnen teleporteren": a monster that only comes in a quest. To its place out of the
     * table, or to an empty arena when no source gives one, and it comes up there; what an earlier click brought up there is used again.
     */
    private fun bringUp(player: Player, def: NpcDef) {
        val world = player.world
        val size = def.size.coerceAtLeast(1)
        val known = AdminBossPlaces.TABLE[def.name.trim().lowercase()]?.tile
        for (home in listOfNotNull(known, AdminBossPlaces.ARENA)) {
            spawned.removeIf { !world.npcs.contains(it) }
            val up = spawned.firstOrNull { it.id == def.id && !it.isDead() && it.tile.height == home.height && it.tile.isWithinRadius(home, TOGETHER) }
            val at = up?.tile ?: (sequenceOf(home) + around(home, size)).firstOrNull { to -> body(to, size).all { TestLib.standable(world, it) } } ?: continue
            val taken = body(at, size).toSet()
            val spot = around(at, 1).firstOrNull { it !in taken && TestLib.standable(world, it) } ?: continue
            if (up == null) {
                // One at a time: what his last teleport brought up goes away, otherwise they pile up in the arena.
                raised.remove(player.username.lowercase())?.takeIf { it in spawned }?.let { last ->
                    last.respawns = false
                    world.remove(last)
                    spawned -= last
                }
                if (spawned.size >= MAX_ALIVE) return AdminItems.tell(player, "There are already $MAX_ALIVE spawned monsters. Remove them first.")
                val npc = Npc(def.id, at, world)
                npc.respawnOverride = false
                npc.walkRadius = 5
                if (!world.spawn(npc)) continue
                spawned += npc
                raised[player.username.lowercase()] = npc
                lastClick = listOf(npc)
                TestSpawnRegistry.trackNpc(npc)
            }
            AdminItems.teleport(player, spot)
            AdminItems.tell(player, if (home == known) "Teleported to where ${def.name} belongs, it comes up now." else "${def.name} has no place in this game: it comes up in the arena under the Champions' Guild.")
            return
        }
        AdminItems.tell(player, "No room for ${def.name} at its place. You can spawn it here.")
    }

    /** What the door of this fight asks for: the locks of Obor, Bryophyta and the Slayer Tower roof are open, and the key or totem is in the backpack. */
    private fun openDoor(player: Player, name: String) {
        val lair = GiantLairs.byBoss(name)
        if (lair != null) player.attr[lair.unlocked] = true
        if (name == "dusk" || name == "dawn") player.attr[GuardiansFight.UNLOCKED] = true
        val item = lair?.keyItem ?: if (name == "skotizo") KourendItems.DARK_TOTEM else return
        if (player.inventory.contains(item)) return
        val given = player.inventory.add(item).hasSucceeded()
        val what = player.world.definitions.get(ItemDef::class.java, item).name
        AdminItems.tell(player, if (given) "You got a $what: you need it here." else "You need a $what here, but your backpack is full.")
    }

    private fun isWyrm(def: NpcDef) = def.id == Npcs.WILDYWYRM

    /** The monsters a boss comes up from: a superior Slayer monster (Night beast: Dark beast) and the Revenant maledictus. */
    private fun comesFrom(def: NpcDef): Collection<String> =
        SlayerSuperiors.BY_ID[def.id]?.inferiors ?: if (def.name.trim().equals("revenant maledictus", ignoreCase = true)) listOf("revenant dragon") else emptyList()

    /**
     * Owner 1-1-2027 "mage arena 2 bosses kan ik ook niet komen": Porazdir, Derwen and Justiciar Zachariah only come for a player's own enchanted
     * symbol. The tool takes him to one of their places in the Wilderness and brings the follower up there, as the symbol does.
     */
    private fun toFollower(player: Player, name: String): Boolean {
        val god = when (name.trim().lowercase()) {
            "justiciar zachariah" -> MageArenaII.God.SARADOMIN
            "derwen" -> MageArenaII.God.GUTHIX
            "porazdir" -> MageArenaII.God.ZAMORAK
            else -> return false
        }
        val world = player.world
        fun beside(tile: Tile) = around(tile, 1).firstOrNull { to ->
            TestLib.standable(world, to) && (to.x !in tile.x until tile.x + MageArenaIITracking.FOLLOWER_SIZE || to.z !in tile.z until tile.z + MageArenaIITracking.FOLLOWER_SIZE)
        }
        MageArenaIIEncounter.active(player, god)?.let { up ->
            AdminItems.teleport(player, beside(up.tile) ?: up.tile)
            AdminItems.tell(player, "Teleported to $name.")
            return true
        }
        for (point in MageArenaIITracking.POINTS.indices.shuffled()) {
            val tile = MageArenaIITracking.spawnTile(player, MageArenaIITracking.POINTS[point])
            val to = beside(tile) ?: continue
            if (MageArenaIIEncounter.summon(player, god, MageArenaIITracking.Location(point, tile)) == null) continue
            AdminItems.teleport(player, to)
            AdminItems.tell(player, "Teleported to $name, it comes up now.")
            return true
        }
        return false
    }

    /** Where the world itself put the monsters with this name and level; not what somebody spawned, a pet, or a room that exists for a moment. */
    private fun homes(world: World, def: NpcDef): List<Tile> {
        val defs = world.definitions
        val named = world.npcs.entries.filterNotNull().filter { npc ->
            npc.owner == null && npc !in spawned && !TestSpawnRegistry.isTracked(npc) && defs.getNullable(NpcDef::class.java, npc.id)?.name?.trim().equals(def.name.trim(), ignoreCase = true) &&
                world.instanceAllocator.getMap(npc.spawnTile) == null
        }
        fun level(npc: Npc) = defs.get(NpcDef::class.java, npc.id).combatLevel
        return named.filter { it.id == def.id }.ifEmpty { named.filter { level(it) == def.combatLevel } }.ifEmpty { named }
            // Owner 1-1-2027 "wildy wyrm": it sleeps under the mounds.
            .ifEmpty { if (isWyrm(def)) world.npcs.entries.filterNotNull().filter { it.id == Npcs.MOUND && it !in spawned } else emptyList() }
            .ifEmpty {
                val from = comesFrom(def)
                if (from.isEmpty()) emptyList() else world.npcs.entries.filterNotNull().filter { npc ->
                    npc.owner == null && npc !in spawned && defs.getNullable(NpcDef::class.java, npc.id)?.name?.trim()?.lowercase() in from && world.instanceAllocator.getMap(npc.spawnTile) == null
                }
            }.map { it.spawnTile }
    }

    /** One tile per group of [homes] that belong together, the largest group first: the one with the others closest around it. */
    internal fun places(homes: List<Tile>): List<Tile> {
        val left = homes.sortedWith(compareBy({ it.height }, { it.x }, { it.z })).toMutableList()
        val groups = mutableListOf<List<Tile>>()
        while (left.isNotEmpty()) {
            val group = mutableListOf(left.removeAt(0))
            var i = 0
            while (i < group.size) {
                val near = left.filter { it.height == group[i].height && it.isWithinRadius(group[i], TOGETHER) }
                left.removeAll(near.toSet())
                group += near
                i++
            }
            groups += group
        }
        return groups.sortedByDescending { it.size }.map { group -> group.minByOrNull { a -> group.sumOf { b -> maxOf(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.z - b.z)) } }!! }
    }

    /** A tile from where at least this many others can be walked to is not a dead corner. */
    private const val ROOM = 60

    /** Monsters this near each other are one place. */
    private const val TOGETHER = 20

    /** South-west tiles for a [size] x [size] monster, nearest first, never on top of the player. */
    internal fun around(from: Tile, size: Int): Sequence<Tile> =
        (-(8 + size)..8).flatMap { dx -> (-(8 + size)..8).map { dz -> dx to dz } }.asSequence()
            .filter { (dx, dz) -> !(0 in dx until dx + size && 0 in dz until dz + size) }
            .sortedBy { (dx, dz) -> distance(dx, size) * distance(dx, size) + distance(dz, size) * distance(dz, size) }
            .map { (dx, dz) -> from.transform(dx, dz) }

    private fun distance(d: Int, size: Int): Int = if (d > 0) d else if (d + size - 1 < 0) -(d + size - 1) else 0

    private fun body(tile: Tile, size: Int): List<Tile> = (0 until size).flatMap { dx -> (0 until size).map { dz -> tile.transform(dx, dz) } }
}
