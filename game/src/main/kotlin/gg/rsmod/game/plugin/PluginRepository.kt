package gg.rsmod.game.plugin

import com.google.common.collect.HashMultimap
import com.google.common.collect.Multimap
import gg.rsmod.game.Server
import gg.rsmod.game.event.Event
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.COMMAND_ARGS_ATTR
import gg.rsmod.game.model.attr.COMMAND_ATTR
import gg.rsmod.game.model.attr.DEATH_FLAG
import gg.rsmod.game.model.attr.INTERACTING_NPC_ATTR
import gg.rsmod.game.model.attr.RECENT_COMMANDS_ATTR
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.container.key.*
import gg.rsmod.game.model.entity.*
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.service.Service
import gg.rsmod.game.task.rethrowIfFatal
import gg.rsmod.util.ServerProperties
import io.github.classgraph.ClassGraph
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import it.unimi.dsi.fastutil.ints.IntOpenHashSet
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import mu.KLogging
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * A repository that is responsible for storing and executing plugins, as well
 * as making sure no plugin collides.
 *
 * @author Tom <rspsmods@gmail.com>
 */
class PluginRepository(
    val world: World,
) {
    /**
     * The total amount of plugins.
     */
    private var pluginCount = 0

    /**
     * Plugins that get executed when the world is initialised.
     */
    private val worldInitPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * Plugins that get executed once every plugin in [worldInitPlugins] has finished.
     *
     * Gap-filling fallbacks - "bind this only where nobody has written real behaviour" - have to
     * observe the complete set of bindings to be correct. [worldInitPlugins] run in plugin
     * discovery order, so a fallback registered from an ordinary world-init block races every
     * other world-init block: it either misses bindings it should have deferred to, or, since
     * [bindObject]/[bindNpc]/[bindItem] all throw on a duplicate, prevents the server from booting
     * at all. Registering the fallback here instead makes that deterministic.
     */
    private val lateWorldInitPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * The plugin that will executed when changing display modes.
     */
    private var windowStatusPlugin: (Plugin.() -> Unit)? = null

    /**
     * The plugin that will be executed when the core module wants
     * close the main modal the player has opened.
     *
     * This is used for things such as the [gg.rsmod.game.message.impl.MoveGameClickMessage].
     */
    private var closeModalPlugin: (Plugin.() -> Unit)? = null

    /**
     * This plugin is used to check if a player has a menu opened and any
     * [gg.rsmod.game.model.queue.QueueTask] with a [gg.rsmod.game.model.queue.TaskPriority.STANDARD]
     * priority should wait before executing.
     */
    private var isMenuOpenedPlugin: (Plugin.() -> Boolean)? = null

    /**
     * A list of plugins that will be executed upon login.
     */
    private val loginPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be executed upon logout.
     */
    private val logoutPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be executed upon an [gg.rsmod.game.model.entity.Npc]
     * being spawned into the world. Use sparingly.
     */
    private val globalNpcSpawnPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be executed upon an [gg.rsmod.game.model.entity.Npc]
     * with a specific id being spawned into the world. Use sparingly per npc.
     *
     * Note: any npc added to this map <strong>will</strong> still invoke the
     * [globalNpcSpawnPlugins] plugin.
     */
    private val npcSpawnPlugins = Int2ObjectOpenHashMap<MutableList<Plugin.() -> Unit>>()

    /**
     * The plugin that will handle initiating combat.
     */
    private var combatPlugin: (Plugin.() -> Unit)? = null

    /**
     * The plugin that will handle on death.
     */
    private var slayerLogic: (Plugin.() -> Unit)? = null

    /**
     * A map of plugins that contain custom combat plugins for specific npcs.
     */
    private val npcCombatPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of plugins that will handle spells on npcs depending on the interface
     * hash of the spell.
     */
    private val spellOnNpcPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /** Spell / interface target on an object: key = component hash, value = object id (-1 = any object) to plugin. */
    private val spellOnObjectPlugins = Int2ObjectOpenHashMap<MutableMap<Int, Plugin.() -> Unit>>()

    /**
     * A map that contains plugins that should be executed when the [TimerKey]
     * hits a value of [0] time left.
     */
    private val timerPlugins = hashMapOf<TimerKey, Plugin.() -> Unit>()

    /**
     * A map that contains plugins that should be executed when an interface
     * is opened.
     */
    private val interfaceOpenPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains plugins that should be executed when an interface
     * is closed.
     */
    private val interfaceClosePlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains command plugins. The pair has the privilege power
     * required to use the command on the left, and the plugin on the right.
     *
     * The privilege power left value can be set to null, which means anyone
     * can use the command.
     */
    private val commandPlugins = hashMapOf<String, Pair<String?, Plugin.() -> Unit>>()

    /**
     * A map of button click plugins. The key is a shifted value of the parent
     * and child id.
     */
    private val buttonPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of equipment option plugins.
     */
    private val equipmentOptionPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of plugins that contain plugins that should execute when equipping
     * items from a certain equipment slot.
     */
    private val equipSlotPlugins: Multimap<Int, Plugin.() -> Unit> = HashMultimap.create()

    /**
     * A map of plugins that contain plugins that should execute when un-equipping
     * items from a certain equipment slot.
     */
    private val unequipSlotPlugins: Multimap<Int, Plugin.() -> Unit> = HashMultimap.create()

    /**
     * Audit finding 9 remainder: [EquipAction.equip] silently moves whatever is already
     * equipped in a conflicting slot into the player's real inventory when a new item is worn
     * over it (a "gear replacement" swap), with no requirement hook at all - unlike equipping a
     * new item ([equipItemRequirementPlugins]) or the explicit Remove button (guarded manually
     * per call site), nothing could stop that swap. Multimap (like [unequipSlotPlugins], not a
     * single-bind map like [equipItemRequirementPlugins]) so more than one plugin can gate the
     * same slot; all must agree before the swap proceeds.
     */
    private val canUnequipSlotPlugins: Multimap<Int, Plugin.() -> Boolean> = HashMultimap.create()

    /**
     * A map of plugins that can stop an item from being equipped.
     */
    private val equipItemRequirementPlugins = Int2ObjectOpenHashMap<Plugin.() -> Boolean>()

    /**
     * A map of plugins that are executed when a player equips an item.
     */
    private val equipItemPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of plugins that are executed when a player un-equips an item.
     */
    private val unequipItemPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A plugin that executes when a player levels up a skill.
     */
    private var skillLevelUps = mutableListOf<(Plugin.() -> Unit)>()

    /**
     * A plugin that executes when a player experience goes up in a skill.
     */
    private var skillExperienceUps = mutableListOf<(Plugin.() -> Unit)>()

    private val componentItemSwapPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    private val componentToComponentItemSwapPlugins = Long2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains any plugin that will be executed upon entering a new
     * region. The key is the region id and the value is a list of plugins
     * that will execute upon entering the region.
     */
    private val enterRegionPlugins = Int2ObjectOpenHashMap<MutableList<Plugin.() -> Unit>>()

    /**
     * A map that contains any plugin that will be executed upon leaving a region.
     * The key is the region id and the value is a list of plugins that will execute
     * upon leaving the region.
     */
    private val exitRegionPlugins = Int2ObjectOpenHashMap<MutableList<Plugin.() -> Unit>>()

    /**
     * A map that contains any plugin that will be executed upon entering a new
     * [gg.rsmod.game.model.region.Chunk]. The key is the chunk id which can be
     * calculated via [gg.rsmod.game.model.region.ChunkCoords.hashCode].
     */
    private val enterChunkPlugins = Int2ObjectOpenHashMap<MutableList<Plugin.() -> Unit>>()

    /**
     * A map that contains any plugin that will be executed upon entering a new
     * [gg.rsmod.game.model.SimplePolygonArea]. The key is the area hash, which can be
     * calculated via [gg.rsmod.game.model.SimplePolygonArea.hashCode].
     */
    private val enterSimplePolygonAreaPlugins = Int2ObjectOpenHashMap<MutableList<Plugin.() -> Unit>>()

    /**
     * A map that contains any plugins that will be executed when a song ends on the client
     */
    private val songEndPlugins = mutableListOf<(Plugin.() -> Unit)>()

    /**
     * A map that contains any plugin that will be executed when leaving a
     * [gg.rsmod.game.model.region.Chunk]. The key is the chunk id which can be
     * calculated via [gg.rsmod.game.model.region.ChunkCoords.hashCode].
     */
    private val exitChunkPlugins = Int2ObjectOpenHashMap<MutableList<Plugin.() -> Unit>>()

    /**
     * A map that contains items and any associated menu-click and its respective
     * plugin logic, if any (would not be in the map if it doesn't have a plugin).
     */
    private val itemPlugins = Int2ObjectOpenHashMap<Int2ObjectOpenHashMap<Plugin.() -> Unit>>()

    /**
     * A map that contains ground items and any associated menu-click and its respective
     * plugin logic, if any (would not be in the map if it doesn't have a plugin).
     */
    private val groundItemPlugins = Int2ObjectOpenHashMap<Int2ObjectOpenHashMap<Plugin.() -> Unit>>()

    /**
     * A map that contains Boolean functions that will return false when a ground
     * item can not be picked up.
     */
    private val groundItemPickupConditions = Int2ObjectOpenHashMap<Plugin.(Boolean) -> Boolean>()
    private val groundItemPickupAmounts = Int2ObjectOpenHashMap<(Player, Int) -> Int>()

    /**
     * A map of plugins that check if an item with the associated key, can be
     * dropped on the floor.
     */
    private val canDropItemPlugins = Int2ObjectOpenHashMap<Plugin.() -> Boolean>()

    /**
     * A map that contains objects and any associated menu-click and its respective
     * plugin logic, if any (would not be in the map if it doesn't have a plugin).
     */
    private val objectPlugins = Int2ObjectOpenHashMap<Int2ObjectOpenHashMap<Plugin.() -> Unit>>()

    /**
     * Data-driven handlers consulted, in registration order, only when no [objectPlugins] entry
     * claimed an object option. Each returns true when it handled the click.
     */
    private val objectFallbacks = mutableListOf<(Player, gg.rsmod.game.model.entity.GameObject, Int) -> Boolean>()

    /**
     * A map that contains items and any objects that they may be used on, and it's
     * respective plugin logic.
     */
    private val itemOnObjectPlugins = Int2ObjectOpenHashMap<Int2ObjectOpenHashMap<Plugin.() -> Unit>>()

    /**
     * A map that contains all objects that should have their
     * respective plugin logic called when any item is used on them.
     */
    private val anyItemOnObjectPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains item on item plugins.
     *
     * Key: (itemId1 << 16) | itemId2
     * Value: plugin
     */
    private val itemOnItemPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains item on ground item plugins.
     *
     * Key: (invItem << 16) | groundItem
     * Value: plugin
     */
    private val itemOnGroundItemPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains magic spell on item plugins.
     *
     * Key: (fromComponentHash << 32) | toComponentHash
     * Value: plugin
     */
    private val spellOnItemPlugins = Long2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains magic spell on item plugins.
     *
     * Key: (fromComponentHash << 32) | toComponentHash
     * Value: plugin
     */
    private val spellOnGroundItemPlugins = Long2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of plugins that will handle spells on players depending on the interface
     * hash of the spell.
     */
    private val spellOnPlayerPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains npcs and any associated menu-click and its respective
     * plugin logic, if any (would not be in the map if it doesn't have a plugin).
     */
    private val npcPlugins = Int2ObjectOpenHashMap<Int2ObjectOpenHashMap<Plugin.() -> Unit>>()

    /**
     * A map of plugins for item on npc logic.
     *
     * Key: (item << 16) | npcId
     * Value: plugin
     */
    private val itemOnNpcPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of plugins for any item on npc logic.
     *
     * Key: npcId
     * Value: plugin
     */
    private val anyItemOnNpcPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of plugins for item on player logic.
     *
     * Key: (item << 16)
     * Value: plugin
     */
    private val itemOnPlayerPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map that contains npc ids as the key and their interaction distance as
     * the value. If map does not contain an npc, it will have the default interaction
     */
    private val npcInteractionDistancePlugins = Int2IntOpenHashMap()

    /**
     * A map that contains object ids as the key and their interaction distance as
     * the value. If map does not contain an object, it will have the default interaction
     */
    private val objInteractionDistancePlugins = Int2IntOpenHashMap()

    /**
     * A list of plugins that will be invoked when a ground item is picked up
     * by a player.
     */
    private val globalGroundItemPickUp = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be invoked when a player hits 0 hp.
     */
    private val playerPreDeathPlugins = mutableListOf<Plugin.() -> Unit>()

    /** Plugins invoked at the very start of a player's death, before the death animation (Void PlayerDeath: retribution, wrath). */
    private val playerDeathStartPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be invoked when a player dies and is teleported
     * back to the respawn location (after death animation played out).
     */
    private val playerDeathPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A map of plugins that are invoked when a player interaction option is executed
     */
    private val playerOptionPlugins = hashMapOf<String, Plugin.() -> Unit>()

    /**
     * A list of plugins that will be invoked when an npc hits 0 hp.
     */
    private val npcPreDeathPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be invoked when an npc dies
     * and is de-registered from the world.
     */
    private val npcDeathPlugins = Int2ObjectOpenHashMap<Plugin.() -> Unit>()

    /**
     * A map of plugins that occur when an [Event] is triggered.
     */
    private val eventPlugins = Object2ObjectOpenHashMap<Class<out Event>, MutableList<Plugin.(Event) -> Unit>>()

    /**
     * A list of plugins that will be invoked when a player adds another player to
     * their friend list
     */
    private val addFriendPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * Plugins invoked when the client answers a chatbox item search (RESUME_P_OBJDIALOG).
     */
    private val objDialogPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be invoked when a player deletes another player from
     * their friend list
     */
    private val deleteFriendPlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be invoked when a player adds another player to
     * their ignore list
     */
    private val addIgnorePlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * A list of plugins that will be invoked when a player deletes another player from
     * their ignore list
     */
    private val deleteIgnorePlugins = mutableListOf<Plugin.() -> Unit>()

    /**
     * The int value is calculated via [gg.rsmod.game.model.region.ChunkCoords.hashCode].
     */
    internal val multiCombatChunks = IntOpenHashSet()

    /**
     * The int value is calculated via [gg.rsmod.game.model.Tile.regionId].
     */
    internal val multiCombatRegions = IntOpenHashSet()

    /** Marks [region] as multi-combat at runtime (used for dynamically allocated instances). */
    fun addMultiCombatRegion(region: Int) {
        multiCombatRegions.add(region)
    }

    /** Undoes [addMultiCombatRegion] when a dynamic instance is released (the new-player intro's copy). */
    fun removeMultiCombatRegion(region: Int) {
        multiCombatRegions.remove(region)
    }

    /**
     * Temporarily holds all npc spawns set from plugins for this [PluginRepository].
     * This is then passed onto the [World] and is cleared.
     */
    internal val npcSpawns = mutableListOf<Npc>()

    /**
     * Temporarily holds all object spawns set from plugins for this [PluginRepository].
     * This is then passed onto the [World] and is cleared.
     */
    internal val objSpawns = mutableListOf<DynamicObject>()

    /**
     * Temporarily holds all ground item spawns set from plugins for this
     * [PluginRepository].
     * This is then passed onto the [World] and is cleared.
     */
    internal val itemSpawns = mutableListOf<GroundItem>()

    /**
     * A map of [NpcCombatDef]s that have been set by [KotlinPlugin]s.
     */
    internal val npcCombatDefs = Int2ObjectOpenHashMap<NpcCombatDef>()

    /**
     * Read-only view of every registered [NpcCombatDef], keyed by npc id. Exists so plugin-side
     * audits/diagnostics can inspect combat data without being able to mutate the live map.
     */
    fun allNpcCombatDefs(): Map<Int, NpcCombatDef> = npcCombatDefs

    /**
     * Data-sourced combat definitions that only take effect for npc ids no hand-written
     * definition claims. See [applyFallbackNpcCombatDefs].
     */
    internal val fallbackNpcCombatDefs = Int2ObjectOpenHashMap<NpcCombatDef>()

    fun bindNpcCombatDefFallback(
        npc: Int,
        def: NpcCombatDef,
    ) {
        check(!fallbackNpcCombatDefs.containsKey(npc)) { "Fallback npc combat definition has been previously set: $npc" }
        fallbackNpcCombatDefs[npc] = def
    }

    /** Corrections on top of every combat definition, hand-written or bulk (audit 30-12: one table with the OSRS Wiki values). */
    internal val npcCombatDefEdits = Int2ObjectOpenHashMap<(NpcCombatDef) -> NpcCombatDef>()

    fun bindNpcCombatDefEdit(
        npc: Int,
        edit: (NpcCombatDef) -> NpcCombatDef,
    ) {
        check(!npcCombatDefEdits.containsKey(npc)) { "Npc combat definition edit has been previously set: $npc" }
        npcCombatDefEdits[npc] = edit
    }

    private fun applyNpcCombatDefEdits() {
        npcCombatDefEdits.forEach { (npc, edit) -> npcCombatDefs[npc]?.let { npcCombatDefs[npc] = edit(it) } }
        npcCombatDefEdits.clear()
    }

    /**
     * Holds all valid shops set from plugins for this [PluginRepository].
     */
    internal val shops = Object2ObjectOpenHashMap<String, Shop>()

    /**
     * A list of [Service]s that have been requested for loading by a [KotlinPlugin].
     */
    internal val services = mutableListOf<Service>()

    /**
     * A list of [SimplePolygonArea]s that have been set for plugins.
     */
    internal val simplePolygonAreas = mutableListOf<SimplePolygonArea>()

    /**
     * Holds all container keys set from plugins for this [PluginRepository].
     */
    val containerKeys =
        ObjectOpenHashSet<ContainerKey>().apply {
            add(INVENTORY_KEY)
            add(EQUIPMENT_KEY)
            add(BANK_KEY)
            add(RANDOM_EVENT_GIFT_KEY)
            add(DEATH_RECOVERY_KEY)
            add(GRAVESTONE_KEY)
            add(SAFE_DEPOSIT_BOX_KEY)
        }

    /**
     * Initiates and populates all our plugins.
     */
    fun init(
        server: Server,
        world: World,
        jarPluginsDirectory: String,
    ) {
        loadPlugins(server, jarPluginsDirectory)
        applyFallbackNpcCombatDefs()
        applyNpcCombatDefEdits()
        loadServices(server, world)
        spawnEntities()
    }

    /**
     * Merge every [fallbackNpcCombatDefs] entry whose npc id has no hand-written
     * [KotlinPlugin.set_combat_def] into [npcCombatDefs]. Runs after *all* plugin scripts have
     * loaded (script discovery order is unspecified, so a bulk data table cannot know at its own
     * load time which ids a hand-written definition will still claim) and before [spawnEntities],
     * because [World.spawn] copies the combat def onto each npc at spawn time.
     */
    private fun applyFallbackNpcCombatDefs() {
        if (fallbackNpcCombatDefs.isEmpty()) {
            return
        }
        var applied = 0
        var overridden = 0
        fallbackNpcCombatDefs.forEach { (npc, def) ->
            if (npcCombatDefs.containsKey(npc)) {
                overridden++
            } else {
                npcCombatDefs[npc] = def
                applied++
            }
        }
        logger.info(
            "Npc combat defs: applied {} bulk fallback definitions ({} ids kept their hand-written definition).",
            applied,
            overridden,
        )
        fallbackNpcCombatDefs.clear()
    }

    /**
     * Locate and load all [KotlinPlugin]s.
     */
    private fun loadPlugins(
        server: Server,
        jarPluginsDirectory: String,
    ) {
        scanPackageForPlugins(server, world)
        scanJarDirectoryForPlugins(server, world, Paths.get(jarPluginsDirectory))
    }

    /**
     * Scan our local package to find any and all [KotlinPlugin]s.
     */
    private fun scanPackageForPlugins(
        server: Server,
        world: World,
    ) {
        ClassGraph().enableAllInfo().whitelistModules().scan().use { result ->
            val plugins = result.getSubclasses(KotlinPlugin::class.java.name).directOnly()
            plugins.forEach { p ->
                val pluginClass = p.loadClass(KotlinPlugin::class.java)
                val constructor =
                    pluginClass.getConstructor(
                        PluginRepository::class.java,
                        World::class.java,
                        Server::class.java,
                    )
                constructor.newInstance(this, world, server)
            }
        }
    }

    /**
     * Scan directory for any JAR file which may contain plugins.
     */
    private fun scanJarDirectoryForPlugins(
        server: Server,
        world: World,
        directory: Path,
    ) {
        if (Files.exists(directory)) {
            Files.walk(directory).forEach { path ->
                if (!path.fileName.toString().endsWith(".jar")) {
                    return@forEach
                }
                scanJarForPlugins(server, world, path)
            }
        }
    }

    /**
     * Scan JAR located in [path] for any and all valid [KotlinPlugin]s and
     * initialise them.
     */
    private fun scanJarForPlugins(
        server: Server,
        world: World,
        path: Path,
    ) {
        val urls = arrayOf(path.toFile().toURI().toURL())
        val classLoader = URLClassLoader(urls, PluginRepository::class.java.classLoader)

        ClassGraph().ignoreParentClassLoaders().addClassLoader(classLoader).enableAllInfo().scan().use { result ->
            val plugins = result.getSubclasses(KotlinPlugin::class.java.name).directOnly()
            plugins.forEach { p ->
                val pluginClass = p.loadClass(KotlinPlugin::class.java)
                val constructor =
                    pluginClass.getConstructor(
                        PluginRepository::class.java,
                        World::class.java,
                        Server::class.java,
                    )
                constructor.newInstance(this, world, server)
            }
        }
    }

    /**
     * Load and initialise [Service]s given to us by [KotlinPlugin]s.
     */
    private fun loadServices(
        server: Server,
        world: World,
    ) {
        services.forEach { service ->
            service.init(server, world, ServerProperties())
            world.services.add(service)
        }

        services.forEach { service ->
            service.postLoad(server, world)
        }
    }

    /**
     * Spawn any and all [gg.rsmod.game.model.entity.Entity]s given to us by
     * [KotlinPlugin]s.
     */
    private fun spawnEntities() {
        dropDoubleNpcSpawns()
        freeStuckNpcSpawns(Paths.get("data/cfg/npcs/spawn-free-tiles.tsv").takeIf { Files.exists(it) })
        npcSpawns.forEach { npc -> world.spawn(npc) }
        objSpawns.forEach { obj -> world.spawn(obj) }
        itemSpawns.forEach { item -> world.spawn(item) }
    }

    /**
     * MONSTER-IN-MUUR-0101: a hundred monsters had their spawn inside a tree, a rock or a wall and never took a step. [table] (npc, x, z, height, to x, to z)
     * gives each the nearest free tile, his post from then on.
     */
    internal fun freeStuckNpcSpawns(table: Path?): Int {
        if (table == null) return 0
        val moves = Files.readAllLines(table).filter { it.isNotBlank() && !it.startsWith("#") }.associate { line ->
            val (npc, x, z, height, toX) = line.split('\t').take(5).map { it.toInt() }
            (npc to Tile(x, z, height)) to Tile(toX, line.split('\t')[5].toInt(), height)
        }
        var moved = 0
        npcSpawns.forEach { npc ->
            val free = moves[npc.id to npc.tile] ?: return@forEach
            npc.tile = free
            npc.spawnTile = Tile(free)
            moved++
        }
        if (moves.isNotEmpty()) logger.info("Npc spawns: {} of {} stuck monsters put on a free tile.", moved, moves.size)
        return moved
    }

    /**
     * NPC-DUBBEL-0101: two files that each put the same npc on the same tile gave two of him (41 bankers, the dragons of the Forthos Dungeon).
     * One stays: the one that stands still when there is one (a banker behind his booth), else the first.
     */
    internal fun dropDoubleNpcSpawns(): Int {
        val before = npcSpawns.size
        val kept = LinkedHashMap<Pair<Int, Tile>, Npc>()
        npcSpawns.forEach { npc ->
            val key = npc.id to npc.tile
            val first = kept[key]
            if (first == null || (npc.static && !first.static)) kept[key] = npc
        }
        npcSpawns.clear()
        npcSpawns.addAll(kept.values)
        if (npcSpawns.size < before) logger.info("Npc spawns: {} doubles on the same tile left out.", before - npcSpawns.size)
        return before - npcSpawns.size
    }

    /**
     * Gracefully terminate this repository.
     */
    fun terminate() {
        npcSpawns.forEach { npc ->
            if (npc.isSpawned()) {
                world.remove(npc)
            }
        }

        objSpawns.forEach { obj ->
            if (obj.isSpawned(world)) {
                world.remove(obj)
            }
        }

        itemSpawns.forEach { item ->
            if (item.isSpawned(world)) {
                world.remove(item)
            }
        }

        world.services.removeAll(services)
    }

    /**
     * Get the total amount of plugins loaded from the plugins path.
     */
    fun getPluginCount(): Int = pluginCount

    fun getNpcInteractionDistance(npc: Int): Int? = npcInteractionDistancePlugins.getOrDefault(npc, null)

    /**
     * Lets players interact with [npc] from up to [distance] tiles in line of sight, like a banker across a booth, for
     * npcs that stand behind a counter whatever option plugin binds them.
     */
    fun setNpcInteractionDistance(
        npc: Int,
        distance: Int,
    ) {
        npcInteractionDistancePlugins[npc] = distance
    }

    fun getObjInteractionDistance(obj: Int): Int? = objInteractionDistancePlugins.getOrDefault(obj, null)

    /**
     * Void's `objectApproach` (owner priority #1, 2026-10-04): a player already within this many tiles of the object (same plane)
     * runs the option without being routed to it - the handler walks to its own start tile. For obstacles whose start tile cannot
     * see the object (a stepping stone across water), where routing to the object detoured round the whole area.
     */
    private val objApproachDistancePlugins = Int2IntOpenHashMap()

    fun setObjApproachDistance(
        obj: Int,
        distance: Int,
    ) {
        objApproachDistancePlugins[obj] = distance
    }

    fun getObjApproachDistance(obj: Int): Int? = objApproachDistancePlugins.getOrDefault(obj, null)

    fun bindWorldInit(plugin: Plugin.() -> Unit) {
        worldInitPlugins.add(plugin)
    }

    fun bindLateWorldInit(plugin: Plugin.() -> Unit) {
        lateWorldInitPlugins.add(plugin)
    }

    fun executeWorldInit(world: World) {
        worldInitPlugins.forEach { logic -> world.executePlugin(world, logic) }
        lateWorldInitPlugins.forEach { logic -> world.executePlugin(world, logic) }
    }

    fun bindSlayerLogic(plugin: Plugin.() -> Unit) {
        if (slayerLogic != null) {
            if (rejectDuplicateBinding("Slayer logic is already bound")) return
        }
        slayerLogic = plugin
    }

    fun executeSlayerLogic(pawn: Pawn) {
        if (slayerLogic != null) {
            pawn.executePlugin(slayerLogic!!)
        }
    }

    fun bindCombat(plugin: Plugin.() -> Unit) {
        if (combatPlugin != null) {
            if (rejectDuplicateBinding("Combat plugin is already bound")) return
        }
        combatPlugin = plugin
    }

    fun executeCombat(pawn: Pawn) {
        if (combatPlugin != null) {
            pawn.executePlugin(combatPlugin!!)
        }
    }

    fun bindNpcCombat(
        npc: Int,
        plugin: Plugin.() -> Unit,
    ) {
        if (npcCombatPlugins.containsKey(npc)) {
            if (rejectDuplicateBinding("Npc is already bound to a combat plugin: $npc")) return
        }
        npcCombatPlugins[npc] = plugin
        pluginCount++
    }

    fun hasNpcCombatPlugin(npc: Int): Boolean = npcCombatPlugins.containsKey(npc)

    fun executeNpcCombat(n: Npc): Boolean {
        val plugin = npcCombatPlugins[n.id] ?: return false
        n.executePlugin(plugin)
        return true
    }

    /**
     * Audit finding 13 (R14.26): a beginner-protected player must not participate in a
     * Breach (or any other designated lucrative Wilderness activity) at all - not just be
     * excluded from the reward roll. [Pawn.attack] is the single choke point every combat
     * initiator (a player's Attack click, an aggressive npc's own AI, spell/ranged
     * auto-attack) routes through, so gating there blocks it in both directions with one
     * check. A plain predicate list rather than a [Plugin]-wrapped, id-keyed map like
     * [npcCombatPlugins] since this has to see both pawns involved, not one id, and the
     * check itself needs no messaging/coroutine context - only [BeginnerProtection] and
     * [WildernessBreach] (both content-layer) know what "protected"/"Breach npc" mean.
     */
    private val canAttackPlugins = mutableListOf<(attacker: Pawn, target: Pawn) -> Boolean>()

    fun bindCanAttack(plugin: (attacker: Pawn, target: Pawn) -> Boolean) {
        canAttackPlugins.add(plugin)
        pluginCount++
    }

    /**
     * RCV-005 root cause (owner 2026-09-13: "the Aviansie is flying too high" spammed the chat without
     * attacking): hooks message the player when they refuse an attack, but this check also runs for
     * automatic attacks (auto-retaliate on every incoming hit). Hooks must only message while
     * [notifyAttackRefusal] is true, i.e. for an attack the player actually started.
     */
    var notifyAttackRefusal: Boolean = true
        private set

    /**
     * [notify] defaults to false: validity checks (familiar combat every tick, familiar specials, area scans)
     * must stay silent. Only [gg.rsmod.game.model.entity.Pawn.attack] passes true, for an attack the player
     * actually started - the first fix left the default at true, so a familiar fighting an Aviansie still
     * spammed the owner's chat every tick (owner retest 2026-09-13).
     */
    fun canAttack(
        attacker: Pawn,
        target: Pawn,
        notify: Boolean = false,
    ): Boolean {
        val previous = notifyAttackRefusal
        notifyAttackRefusal = notify
        try {
            val refusedBy = canAttackPlugins.firstOrNull { !it(attacker, target) } ?: return true
            // Debug toolkit (PvP/PvM): which can_attack rule refused - the lambda's class names its plugin script.
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) {
                fun name(p: Pawn) = (p as? Player)?.username ?: (p as? gg.rsmod.game.model.entity.Npc)?.let { "npc ${it.id}#${it.index}" } ?: "$p"
                "attack refused ${name(attacker)} -> ${name(target)} by ${refusedBy.javaClass.name.substringAfterLast('.').substringBefore('$')}${if (notify) "" else " (automatic)"}"
            }
            return false
        } finally {
            notifyAttackRefusal = previous
        }
    }

    fun bindPlayerDeathStart(plugin: Plugin.() -> Unit) {
        playerDeathStartPlugins.add(plugin)
    }

    fun executePlayerDeathStart(p: Player) {
        playerDeathStartPlugins.forEach { plugin ->
            try {
                p.executePlugin(plugin)
            } catch (e: Throwable) {
                // N56: every non-fatal Throwable (ExceptionInInitializerError, NoClassDefFoundError, TODO()), not only Exception.
                e.rethrowIfFatal()
                lifecycleHookFailed("Death-start", p, e)
            }
        }
    }

    fun bindPlayerPreDeath(plugin: Plugin.() -> Unit) {
        playerPreDeathPlugins.add(plugin)
    }

    fun executePlayerPreDeath(p: Player) {
        // Audit X-09: one failing hook must not skip the others (the item transfer is one of them).
        playerPreDeathPlugins.forEach { plugin ->
            try {
                p.executePlugin(plugin)
            } catch (e: Throwable) {
                e.rethrowIfFatal()
                lifecycleHookFailed("Pre-death", p, e)
            }
        }
    }

    fun bindPlayerOption(
        option: String,
        plugin: Plugin.() -> Unit,
    ) {
        playerOptionPlugins[option] = plugin
    }

    fun executePlayerOption(
        player: Player,
        option: String,
    ): Boolean {
        val logic = playerOptionPlugins[option] ?: return false
        player.executePlugin(logic)
        return true
    }

    fun bindPlayerDeath(plugin: Plugin.() -> Unit) {
        playerDeathPlugins.add(plugin)
    }

    fun executePlayerDeath(p: Player) {
        // N56: same per-hook net as the death-start and pre-death hooks - one failing hook must not skip the others.
        playerDeathPlugins.forEach { plugin ->
            try {
                p.executePlugin(plugin)
            } catch (e: Throwable) {
                e.rethrowIfFatal()
                lifecycleHookFailed("Death", p, e)
            }
        }
    }

    fun bindNpcPreDeath(
        npc: Int,
        plugin: Plugin.() -> Unit,
    ) {
        npcPreDeathPlugins[npc] = plugin
    }

    fun executeNpcPreDeath(npc: Npc) {
        npcPreDeathPlugins[npc.id]?.let { plugin ->
            npc.executePlugin(plugin)
        }
    }

    fun bindNpcDeath(
        npc: Int,
        plugin: Plugin.() -> Unit,
    ) {
        npcDeathPlugins[npc] = plugin
    }

    fun executeNpcDeath(npc: Npc) {
        npcDeathPlugins[npc.id]?.let { plugin ->
            npc.executePlugin(plugin)
        }
    }

    /**
     * A list of listeners invoked whenever ANY npc is killed by a player, regardless of npc id.
     * Unlike [npcDeathPlugins] (one bound plugin per npc id, silently overwritten on collision),
     * this is a plain list - any number of independent features (e.g. daily objectives) can
     * subscribe without risk of clobbering an npc-specific `on_npc_death` handler bound
     * elsewhere.
     */
    private val npcKilledListeners = ObjectArrayList<(Player, Npc) -> Unit>()
    private val npcCompletedListeners = ObjectArrayList<(Player, Npc) -> Unit>()

    fun bindNpcCompleted(listener: (Player, Npc) -> Unit) {
        npcCompletedListeners.add(listener)
        pluginCount++
    }

    fun executeNpcCompleted(killer: Player, npc: Npc) {
        if (!gg.rsmod.game.model.combat.NpcEncounter.claim(npc)) return
        try {
            executeSlayerLogic(npc)
        } catch (e: Throwable) {
            e.rethrowIfFatal()
            logger.error("NPC completed Slayer hook failed for id=${npc.id}; continuing rewards.", e)
        }
        npcCompletedListeners.forEach { listener ->
            try {
                listener(killer, npc)
            } catch (e: Throwable) {
                e.rethrowIfFatal()
                logger.error("NPC completed listener failed for id=${npc.id}; continuing other rewards.", e)
            }
        }
    }

    fun bindNpcKilled(listener: (Player, Npc) -> Unit) {
        npcKilledListeners.add(listener)
        pluginCount++
    }

    /** RUNELITE-PLUGINS-12/07 (Boss Timers): any npc that starts waiting its respawn delay, with that delay in ticks. */
    private val npcRespawnWaitListeners = ObjectArrayList<(Npc, Int) -> Unit>()

    fun bindNpcRespawnWait(listener: (Npc, Int) -> Unit) {
        npcRespawnWaitListeners.add(listener)
        pluginCount++
    }

    fun executeNpcRespawnWait(npc: Npc, ticks: Int) {
        npcRespawnWaitListeners.forEach { it(npc, ticks) }
    }

    fun executeNpcKilled(
        killer: Player,
        npc: Npc,
    ) {
        npcKilledListeners.forEach { it(killer, npc) }
    }

    fun bindSpellOnPlayer(
        parent: Int,
        child: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (parent shl 16) or child
        if (spellOnPlayerPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Spell is already bound to a plugin: [$parent, $child]")) return
        }
        spellOnPlayerPlugins[hash] = plugin
        pluginCount++
    }

    fun executeSpellOnPlayer(
        p: Player,
        parent: Int,
        child: Int,
    ): Boolean {
        val hash = (parent shl 16) or child
        val plugin = spellOnPlayerPlugins[hash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun bindSpellOnNpc(
        parent: Int,
        child: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (parent shl 16) or child
        if (spellOnNpcPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Spell is already bound to a plugin: [$parent, $child]")) return
        }
        spellOnNpcPlugins[hash] = plugin
        pluginCount++
    }

    fun bindSpellOnObject(
        parent: Int,
        child: Int,
        obj: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (parent shl 16) or child
        val map = spellOnObjectPlugins.getOrPut(hash) { mutableMapOf() }
        if (map.containsKey(obj)) {
            if (rejectDuplicateBinding("Spell on object is already bound: [$parent, $child] obj=$obj")) return
        }
        map[obj] = plugin
        pluginCount++
    }

    fun executeSpellOnObject(
        p: Player,
        parent: Int,
        child: Int,
        obj: Int,
    ): Boolean {
        val map = spellOnObjectPlugins[(parent shl 16) or child] ?: return false
        val plugin = map[obj] ?: map[-1] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun executeSpellOnNpc(
        p: Player,
        parent: Int,
        child: Int,
    ): Boolean {
        val hash = (parent shl 16) or child
        val plugin = spellOnNpcPlugins[hash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun bindWindowStatus(plugin: Plugin.() -> Unit) {
        if (windowStatusPlugin != null) {
            if (rejectDuplicateBinding("Window status is already bound to a plugin")) return
        }
        windowStatusPlugin = plugin
    }

    fun executeWindowStatus(p: Player) {
        if (windowStatusPlugin != null) {
            p.executePlugin(windowStatusPlugin!!)
        } else {
            logger.warn { "Window status is not bound to a plugin." }
        }
    }

    fun bindModalClose(plugin: Plugin.() -> Unit) {
        if (closeModalPlugin != null) {
            if (rejectDuplicateBinding("Modal close is already bound to a plugin")) return
        }
        closeModalPlugin = plugin
    }

    fun executeModalClose(p: Player) {
        if (closeModalPlugin != null) {
            p.executePlugin(closeModalPlugin!!)
        } else {
            logger.warn { "Modal close is not bound to a plugin." }
        }
    }

    fun setMenuOpenedCheck(plugin: Plugin.() -> Boolean) {
        if (isMenuOpenedPlugin != null) {
            if (rejectDuplicateBinding("\"Menu Opened\" is already bound to a plugin")) return
        }
        isMenuOpenedPlugin = plugin
    }

    fun isMenuOpened(p: Player): Boolean =
        if (isMenuOpenedPlugin !=
            null
        ) {
            p.executePlugin(isMenuOpenedPlugin!!)
        } else {
            false
        }

    fun <T : Event> bindEvent(
        event: Class<T>,
        plugin: Plugin.(Event) -> Unit,
    ) {
        val plugins = eventPlugins[event]
        if (plugins != null) {
            plugins.add(plugin)
        } else {
            val newList = ObjectArrayList<Plugin.(Event) -> Unit>(1)
            newList.add(plugin)
            eventPlugins[event] = newList
        }

        pluginCount++
    }

    fun <T : Event> executeEvent(
        p: Pawn,
        event: T,
    ) {
        eventPlugins[event::class.java]?.forEach { plugin ->
            p.executePlugin {
                plugin.invoke(this, event)
            }
        }
    }

    fun bindEarlyLogin(plugin: Plugin.() -> Unit) {
        loginPlugins.add(0, plugin)
        pluginCount++
    }

    fun bindLogin(plugin: Plugin.() -> Unit) {
        loginPlugins.add(plugin)
        pluginCount++
    }

    /*
     * Login and logout hooks are lifecycle-critical: one throwing hook must not skip the hooks
     * after it (friend lists, familiars, trade sessions), and on logout it must not prevent the
     * save and unregister that follow - which previously left the player stuck "online" and
     * re-throwing every tick without ever being saved.
     *
     * N56 (VPS 2026-10-16): the nets caught only Exception, so an ExceptionInInitializerError /
     * NoClassDefFoundError from a logout hook still escaped and stranded the player. Every
     * non-fatal Throwable is caught now (2009scape DisconnectionQueue.kt:70 `catch (t: Throwable)`
     * around the logout listeners; Audit T-01 [rethrowIfFatal] convention).
     */
    fun executeLogin(p: Player) {
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INPUT) { "login ${p.username} at ${p.tile.x},${p.tile.z},${p.tile.height} privilege=${p.privilege.name}" }
        loginPlugins.forEach { logic ->
            try {
                p.executePlugin(logic)
            } catch (e: Throwable) {
                e.rethrowIfFatal()
                lifecycleHookFailed("Login", p, e)
            }
        }
    }

    fun bindLogout(plugin: Plugin.() -> Unit) {
        logoutPlugins.add(plugin)
        pluginCount++
    }

    fun executeLogout(p: Player) {
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INPUT) { "logout ${p.username} at ${p.tile.x},${p.tile.z},${p.tile.height}" }
        logoutPlugins.forEach { logic ->
            try {
                p.executePlugin(logic)
            } catch (e: Throwable) {
                e.rethrowIfFatal()
                lifecycleHookFailed("Logout", p, e)
            }
        }
    }

    /** N56: a failed lifecycle hook is logged and traced as a PROBLEM line (TRACES.md); the lifecycle continues. */
    private fun lifecycleHookFailed(
        stage: String,
        p: Player,
        e: Throwable,
    ) {
        logger.error("$stage hook failed for username=${p.username}; continuing lifecycle.", e)
        gg.rsmod.game.model.Trace.crash("${stage.lowercase()} hook for ${p.username}", e)
    }

    fun bindComponentItemSwap(
        interfaceId: Int,
        component: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (interfaceId shl 16) or component
        componentItemSwapPlugins[hash] = plugin
    }

    fun executeComponentItemSwap(
        p: Player,
        interfaceId: Int,
        component: Int,
    ): Boolean {
        if (interfaceId == 679) p.recordAction()
        val hash = (interfaceId shl 16) or component
        val plugin = componentItemSwapPlugins[hash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun bindComponentToComponentItemSwap(
        srcInterfaceId: Int,
        srcComponent: Int,
        dstInterfaceId: Int,
        dstComponent: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val srcHash = (srcInterfaceId shl 16) or srcComponent
        val dstHash = (dstInterfaceId shl 16) or dstComponent
        val combinedHash = ((srcHash shl 32) or dstHash).toLong()
        componentToComponentItemSwapPlugins[combinedHash] = plugin
    }

    fun executeComponentToComponentItemSwap(
        p: Player,
        srcInterfaceId: Int,
        srcComponent: Int,
        dstInterfaceId: Int,
        dstComponent: Int,
    ): Boolean {
        if (srcInterfaceId == 679 || dstInterfaceId == 679) p.recordAction()
        val srcHash = (srcInterfaceId shl 16) or srcComponent
        val dstHash = (dstInterfaceId shl 16) or dstComponent
        val combinedHash = ((srcHash shl 32) or dstHash).toLong()
        val plugin = componentToComponentItemSwapPlugins[combinedHash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun bindGlobalNpcSpawn(plugin: Plugin.() -> Unit) {
        globalNpcSpawnPlugins.add(plugin)
        pluginCount++
    }

    fun bindNpcSpawn(
        npc: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val plugins = npcSpawnPlugins[npc]
        if (plugins != null) {
            plugins.add(plugin)
        } else {
            npcSpawnPlugins[npc] = arrayListOf(plugin)
        }
        pluginCount++
    }

    fun executeNpcSpawn(n: Npc) {
        val customPlugins = npcSpawnPlugins[n.id]
        if (customPlugins != null && customPlugins.isNotEmpty()) {
            customPlugins.forEach { logic -> n.executePlugin(logic) }
        }
        globalNpcSpawnPlugins.forEach { logic -> n.executePlugin(logic) }
    }

    fun bindTimer(
        key: TimerKey,
        plugin: Plugin.() -> Unit,
    ) {
        if (timerPlugins.containsKey(key)) {
            if (rejectDuplicateBinding("Timer key is already bound to a plugin: $key")) return
        }
        timerPlugins[key] = plugin
        pluginCount++
    }

    fun executeTimer(
        pawn: Pawn,
        key: TimerKey,
    ): Boolean {
        val plugin = timerPlugins[key]
        if (plugin != null) {
            pawn.executePlugin(plugin)
            return true
        }
        return false
    }

    fun executeWorldTimer(
        world: World,
        key: TimerKey,
    ): Boolean {
        val plugin = timerPlugins[key]
        if (plugin != null) {
            world.executePlugin(world, plugin)
            return true
        }
        return false
    }

    fun bindInterfaceOpen(
        interfaceId: Int,
        plugin: Plugin.() -> Unit,
    ) {
        if (interfaceOpenPlugins.containsKey(interfaceId)) {
            if (rejectDuplicateBinding("Component id is already bound to a plugin: $interfaceId")) return
        }
        interfaceOpenPlugins[interfaceId] = plugin
        pluginCount++
    }

    fun executeInterfaceOpen(
        p: Player,
        interfaceId: Int,
    ): Boolean {
        val plugin = interfaceOpenPlugins[interfaceId]
        if (plugin != null) {
            p.executePlugin(plugin)
            return true
        }
        return false
    }

    fun bindInterfaceClose(
        interfaceId: Int,
        plugin: Plugin.() -> Unit,
    ) {
        if (interfaceClosePlugins.containsKey(interfaceId)) {
            if (rejectDuplicateBinding("Component id is already bound to a plugin: $interfaceId")) return
        }
        interfaceClosePlugins[interfaceId] = plugin
        pluginCount++
    }

    fun executeInterfaceClose(
        p: Player,
        interfaceId: Int,
    ): Boolean {
        val plugin = interfaceClosePlugins[interfaceId]
        if (plugin != null) {
            p.executePlugin(plugin)
            return true
        }
        return false
    }

    fun bindCommand(
        command: String,
        powerRequired: String? = null,
        plugin: Plugin.() -> Unit,
    ) {
        val cmd = command.lowercase()
        if (commandPlugins.containsKey(cmd)) {
            if (rejectDuplicateBinding("Command is already bound to a plugin: $cmd")) return
        }
        commandPlugins[cmd] = Pair(powerRequired, plugin)
        pluginCount++
    }

    /** Read-only view of every bound command and the power it needs (null = everyone), for the staff command list. */
    fun allCommands(): Map<String, String?> = commandPlugins.mapValues { it.value.first }

    /** [RECENT_COMMANDS_ATTR] for staff, newest first and without duplicates; password commands and the list itself are left out. */
    private fun rememberCommand(
        p: Player,
        command: String,
        args: Array<String>?,
    ) {
        if (p.privilege.powers.isEmpty() || command in RECENT_COMMANDS_SKIPPED) return
        val line = (listOf(command) + args.orEmpty()).joinToString(" ")
        val recent = p.attr[RECENT_COMMANDS_ATTR].orEmpty().map { it.toString() }
        p.attr[RECENT_COMMANDS_ATTR] = (listOf(line) + recent.filter { it != line }).take(RECENT_COMMANDS_MAX).toMutableList()
    }

    fun executeCommand(
        p: Player,
        command: String,
        args: Array<String>? = null,
    ): Boolean {
        val commandPair = commandPlugins[command]
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INPUT) { "command ${p.username} '$command' args=${args?.joinToString(" ")} bound=${commandPair != null}" }
        if (commandPair != null) {
            val powerRequired = commandPair.first
            val plugin = commandPair.second

            if (powerRequired != null && !p.privilege.powers.contains(powerRequired.lowercase())) {
                return false
            }

            rememberCommand(p, command, args)
            p.attr.put(COMMAND_ATTR, command)
            if (args != null) {
                p.attr.put(COMMAND_ARGS_ATTR, args)
            } else {
                p.attr.put(COMMAND_ARGS_ATTR, emptyArray())
            }
            p.executePlugin(plugin)
            return true
        }
        return false
    }

    fun bindButton(
        parent: Int,
        child: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (parent shl 16) or child
        if (buttonPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Button hash already bound to a plugin: [parent=$parent, child=$child]")) return
        }
        buttonPlugins[hash] = plugin
        pluginCount++
    }

    /** Every component (interface shl 16 or component) with a button handler, for the test plan's `optall buttons`. */
    fun boundButtons(): Set<Int> = buttonPlugins.keys.toSet()

    /** Every component with a handler for being used on something (a spell, a scroll). */
    fun boundTargetComponents(): Set<Int> =
        spellOnItemPlugins.keys.map { (it shr 32).toInt() }.toSet() + spellOnGroundItemPlugins.keys.map { (it shr 32).toInt() } +
            spellOnNpcPlugins.keys + spellOnPlayerPlugins.keys + spellOnObjectPlugins.keys

    fun executeButton(
        p: Player,
        parent: Int,
        child: Int,
    ): Boolean {
        val hash = (parent shl 16) or child
        // Audit X-08: between the lethal hit and the item transfer (next tick) a dying player's
        // interface clicks - bank deposits included - are swallowed.
        if (p.attr[DEATH_FLAG] == true) return true
        val plugin = buttonPlugins[hash]
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERFACE) { "button ${p.username} $parent:$child handled=${plugin != null}" }
        if (plugin != null) {
            p.executePlugin(plugin)
            return true
        }
        return false
    }

    fun bindEquipmentOption(
        item: Int,
        option: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (item shl 16) or option
        if (equipmentOptionPlugins.containsKey(hash)) {
            logger.error(RuntimeException("Button hash already bound to a plugin: [item=$item, opt=$option]")) {}
            return
        }
        equipmentOptionPlugins[hash] = plugin
        pluginCount++
    }

    /** Whether a plugin handles worn-equipment [option] of item [item]. */
    fun hasEquipmentOption(
        item: Int,
        option: Int,
    ): Boolean = equipmentOptionPlugins.containsKey((item shl 16) or option)

    fun executeEquipmentOption(
        p: Player,
        item: Int,
        option: Int,
    ): Boolean {
        p.recordAction()
        val hash = (item shl 16) or option
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "worn-option ${p.username} item=$item option=$option handled=${equipmentOptionPlugins.containsKey(hash)}" }
        val plugin = equipmentOptionPlugins[hash] ?: return false
        val proceed = { p.executePlugin(plugin) }
        if (itemOptionInterceptor?.invoke(p, item, option, true, proceed) == true) return true
        proceed()
        return true
    }

    /**
     * Shared content hook around every bound inventory and worn-equipment item option (set once by the plugins module, see
     * `ItemActionGuard`). It receives the item, the 1-based option index, whether the option is a worn-equipment option and a
     * `proceed` callback that runs the bound plugin. Returns true when it took over the option (it then calls `proceed`
     * itself, e.g. after an "Are you sure" confirmation); false lets the plugin run immediately as before.
     */
    var itemOptionInterceptor: ((p: Player, item: Int, option: Int, worn: Boolean, proceed: () -> Unit) -> Boolean)? = null

    fun bindEquipSlot(
        equipSlot: Int,
        plugin: Plugin.() -> Unit,
    ) {
        equipSlotPlugins.put(equipSlot, plugin)
        pluginCount++
    }

    fun executeEquipSlot(
        p: Player,
        equipSlot: Int,
    ): Boolean {
        val plugin = equipSlotPlugins[equipSlot]
        if (plugin != null) {
            plugin.forEach { logic -> p.executePlugin(logic) }
            return true
        }
        return false
    }

    fun bindUnequipSlot(
        equipSlot: Int,
        plugin: Plugin.() -> Unit,
    ) {
        unequipSlotPlugins.put(equipSlot, plugin)
        pluginCount++
    }

    fun bindCanUnequipSlot(
        equipSlot: Int,
        plugin: Plugin.() -> Boolean,
    ) {
        canUnequipSlotPlugins.put(equipSlot, plugin)
        pluginCount++
    }

    /**
     * Returns false if any plugin bound to [equipSlot] refuses the un-equip/replace - checked
     * by [EquipAction] before an item currently in that slot is moved to inventory, whether via
     * the explicit Remove action or an equip that swaps it out. True (allowed) if none block it.
     */
    fun canUnequipSlot(
        p: Player,
        equipSlot: Int,
    ): Boolean {
        val plugins = canUnequipSlotPlugins[equipSlot]
        return plugins.all { logic -> p.executePlugin(logic) }
    }

    fun executeUnequipSlot(
        p: Player,
        equipSlot: Int,
    ): Boolean {
        val plugin = unequipSlotPlugins[equipSlot]
        if (plugin != null) {
            plugin.forEach { logic -> p.executePlugin(logic) }
            return true
        }
        return false
    }

    fun bindEquipItemRequirement(
        item: Int,
        plugin: Plugin.() -> Boolean,
    ) {
        if (equipItemRequirementPlugins.containsKey(item)) {
            if (rejectDuplicateBinding("Equip item requirement already bound to a plugin: [item=$item]")) return
        }
        equipItemRequirementPlugins[item] = plugin
        pluginCount++
    }

    /** RCV-010 C2: requirements that apply to every item (e.g. Duel Arena equipment locks). */
    private val globalEquipRequirementPlugins = mutableListOf<(Player, Int) -> Boolean>()

    fun bindGlobalEquipRequirement(plugin: (Player, Int) -> Boolean) {
        globalEquipRequirementPlugins.add(plugin)
        pluginCount++
    }

    fun executeEquipItemRequirement(
        p: Player,
        item: Int,
    ): Boolean {
        if (globalEquipRequirementPlugins.any { !it(p, item) }) {
            return false
        }
        val plugin = equipItemRequirementPlugins[item]
        if (plugin != null) {
            /*
             * Plugin returns true if the item can be equipped, false if it
             * should block the item from being equipped.
             */
            return p.executePlugin(plugin)
        }
        /*
         * Should always be able to wear items by default.
         */
        return true
    }

    fun bindEquipItem(
        item: Int,
        plugin: Plugin.() -> Unit,
    ) {
        if (equipItemPlugins.containsKey(item)) {
            if (rejectDuplicateBinding("Equip item already bound to a plugin: [item=$item]")) return
        }
        equipItemPlugins[item] = plugin
        pluginCount++
    }

    fun executeEquipItem(
        p: Player,
        item: Int,
    ): Boolean {
        val plugin = equipItemPlugins[item]
        if (plugin != null) {
            p.executePlugin(plugin)
            return true
        }
        return false
    }

    fun bindUnequipItem(
        item: Int,
        plugin: Plugin.() -> Unit,
    ) {
        if (unequipItemPlugins.containsKey(item)) {
            if (rejectDuplicateBinding("Unequip item already bound to a plugin: [item=$item]")) return
        }
        unequipItemPlugins[item] = plugin
        pluginCount++
    }

    fun executeUnequipItem(
        p: Player,
        item: Int,
    ): Boolean {
        val plugin = unequipItemPlugins[item]
        if (plugin != null) {
            p.executePlugin(plugin)
            return true
        }
        return false
    }

    fun bindSkillLevelUp(plugin: Plugin.() -> Unit) {
        skillLevelUps.add(plugin)
    }

    fun bindSkillExperienceUp(plugin: Plugin.() -> Unit) {
        skillExperienceUps.add(plugin)
    }

    fun executeSkillLevelUp(p: Player) {
        skillLevelUps.forEach { p.executePlugin(it) }
    }

    fun executeSkillExperienceUp(p: Player) {
        skillExperienceUps.forEach { p.executePlugin(it) }
    }

    fun bindRegionEnter(
        regionId: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val plugins = enterRegionPlugins[regionId]
        if (plugins != null) {
            plugins.add(plugin)
        } else {
            enterRegionPlugins[regionId] = arrayListOf(plugin)
        }
        pluginCount++
    }

    fun executeRegionEnter(
        p: Player,
        regionId: Int,
    ) {
        // N15: an instance region (a copied map: the player's house, the Pest Control island) is entered like the region its
        // chunks were copied from, so it plays that region's music; the allocator's dynamic region ids have no handlers of their own.
        val handlers = enterRegionPlugins[regionId]?.takeIf { it.isNotEmpty() } ?: instanceSourceRegion(p)?.let { enterRegionPlugins[it] }
        // Debug toolkit: region changes; a region nothing handles has no region music (region_songs binds every musical region).
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERACT) { "enter region $regionId ${p.username} at ${p.tile.x},${p.tile.z} handlers=${handlers?.size ?: 0}" }
        // A region whose music comes from a polygon area (Varrock centre: "Garden") has no region handler but does play -
        // only report it when no polygon area covers the player either (false PROBLEM, owner session 2026-10-01).
        if (handlers.isNullOrEmpty() && simplePolygonAreas.none { it.containsTile(p.tile) }) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.INTERACT) { "region $regionId (entered by ${p.username} at ${p.tile.x},${p.tile.z}) has no enter handler - no region music plays here" }
        }
        handlers?.forEach { logic -> p.executePlugin(logic) }
    }

    /** The real region the instance chunk under [p] was copied from, or null outside an instance (or over an empty chunk). */
    private fun instanceSourceRegion(p: Player): Int? {
        val map = p.world.instanceAllocator.getMap(p.tile) ?: return null
        val cx = (p.tile.x - map.area.bottomLeftX) shr 3
        val cz = (p.tile.z - map.area.bottomLeftZ) shr 3
        val chunk = map.chunks.values[gg.rsmod.game.model.instance.InstancedChunkSet.getCoordinates(cx, cz, p.tile.height)] ?: return null
        return gg.rsmod.game.model.Tile.fromRotatedHash(chunk.packed).regionId
    }

    fun bindRegionExit(
        regionId: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val plugins = exitRegionPlugins[regionId]
        if (plugins != null) {
            plugins.add(plugin)
        } else {
            exitRegionPlugins[regionId] = arrayListOf(plugin)
        }
        pluginCount++
    }

    fun executeRegionExit(
        p: Player,
        regionId: Int,
    ) {
        exitRegionPlugins[regionId]?.forEach { logic -> p.executePlugin(logic) }
    }

    fun bindChunkEnter(
        chunkHash: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val plugins = enterChunkPlugins[chunkHash]
        if (plugins != null) {
            plugins.add(plugin)
        } else {
            enterChunkPlugins[chunkHash] = arrayListOf(plugin)
        }
        pluginCount++
    }

    fun bindSimplePolygonAreaEnter(
        area: SimplePolygonArea,
        plugin: Plugin.() -> Unit,
    ) {
        val areaHash = area.hashCode()
        val plugins = enterSimplePolygonAreaPlugins[areaHash]
        simplePolygonAreas.add(area)
        if (plugins != null) {
            plugins.add(plugin)
        } else {
            enterSimplePolygonAreaPlugins[areaHash] = arrayListOf(plugin)
        }
        pluginCount++
    }

    fun executeSimplePolygonAreaEnter(
        p: Player,
        areaHash: Int,
    ) {
        enterSimplePolygonAreaPlugins[areaHash]?.forEach { logic -> p.executePlugin(logic) }
    }

    fun bindSoundSongEnd(plugin: Plugin.() -> Unit) {
        songEndPlugins.add(plugin)
    }

    fun executeSoundSongEnd(p: Player) {
        songEndPlugins.forEach { logic -> p.executePlugin(logic) }
    }

    fun executeChunkEnter(
        p: Player,
        chunkHash: Int,
    ) {
        enterChunkPlugins[chunkHash]?.forEach { logic -> p.executePlugin(logic) }
    }

    fun bindChunkExit(
        chunkHash: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val plugins = exitChunkPlugins[chunkHash]
        if (plugins != null) {
            plugins.add(plugin)
        } else {
            exitChunkPlugins[chunkHash] = arrayListOf(plugin)
        }
        pluginCount++
    }

    fun executeChunkExit(
        p: Player,
        chunkHash: Int,
    ) {
        exitChunkPlugins[chunkHash]?.forEach { logic -> p.executePlugin(logic) }
    }

    fun bindItem(
        id: Int,
        opt: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val optMap = itemPlugins[id] ?: Int2ObjectOpenHashMap(1)
        if (optMap.containsKey(opt)) {
            if (rejectDuplicateBinding("Item is already bound to a plugin: $id [opt=$opt]")) return
        }
        optMap[opt] = plugin
        itemPlugins[id] = optMap
        pluginCount++
    }

    /** Whether a plugin handles inventory [option] of item [id]. */
    fun hasItemOption(
        id: Int,
        option: Int,
    ): Boolean = itemPlugins[id]?.containsKey(option) == true

    fun executeItem(
        p: Player,
        id: Int,
        opt: Int,
    ): Boolean {
        p.recordAction() // legacy OpHeld handlers also reach this path, including options which change no items
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "item-option ${p.username} item=$id option=$opt handled=${itemPlugins[id]?.containsKey(opt) == true}" }
        val optMap = itemPlugins[id] ?: return false
        val logic = optMap[opt] ?: return false
        val proceed = { p.executePlugin(logic) }
        if (itemOptionInterceptor?.invoke(p, id, opt, false, proceed) == true) return true
        proceed()
        return true
    }

    fun bindGroundItem(
        id: Int,
        opt: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val optMap = groundItemPlugins[id] ?: Int2ObjectOpenHashMap(1)
        if (optMap.containsKey(opt)) {
            if (rejectDuplicateBinding("Ground item is already bound to a plugin: $id [opt=$opt]")) return
        }
        optMap[opt] = plugin
        groundItemPlugins[id] = optMap
        pluginCount++
    }

    fun executeGroundItem(
        p: Player,
        id: Int,
        opt: Int,
    ): Boolean {
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERACT) { "grounditem-option ${p.username} item=$id option=$opt handled=${groundItemPlugins[id]?.containsKey(opt) == true}" }
        val optMap = groundItemPlugins[id] ?: return false
        val logic = optMap[opt] ?: return false
        p.executePlugin(logic)
        return true
    }

    fun setGroundItemPickupCondition(
        item: Int,
        plugin: Plugin.() -> Boolean,
    ) = setGroundItemPickupConditionWithMethod(item) { plugin() }

    fun setGroundItemPickupConditionWithMethod(
        item: Int,
        plugin: Plugin.(telekinetic: Boolean) -> Boolean,
    ) {
        if (groundItemPickupConditions.containsKey(item)) {
            if (rejectDuplicateBinding("Ground item pick-up condition already set: $item")) return
        }
        groundItemPickupConditions[item] = plugin
        pluginCount++
    }

    fun canPickupGroundItem(
        p: Player,
        item: Int,
        telekinetic: Boolean = false,
    ): Boolean {
        val frozenUntil = p.attr[gg.rsmod.game.model.attr.GUARD_FROZEN_UNTIL_CYCLE_ATTR]
        if (frozenUntil != null && p.world.currentCycle < frozenUntil) {
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "pickup refused ${p.username} item=$item: frozen by a guard" }
            return false
        }
        val plugin = groundItemPickupConditions[item] ?: return true
        val allowed = p.executePlugin { plugin(telekinetic) }
        if (!allowed) gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "pickup refused ${p.username} item=$item by its pickup condition" }
        return allowed
    }

    /** Item-specific quantity caps. Unchanged for every item without a registered cap. */
    fun setGroundItemPickupAmount(item: Int, limit: (Player, Int) -> Int) {
        if (groundItemPickupAmounts.containsKey(item)) {
            if (rejectDuplicateBinding("Ground item pick-up amount already set: $item")) return
        }
        groundItemPickupAmounts[item] = limit
    }

    fun groundItemPickupAmount(player: Player, item: Int, amount: Int): Int =
        (groundItemPickupAmounts[item]?.invoke(player, amount) ?: amount).coerceIn(0, amount)

    fun bindCanItemDrop(
        item: Int,
        plugin: Plugin.() -> Boolean,
    ) {
        if (canDropItemPlugins.containsKey(item)) {
            if (rejectDuplicateBinding("Item already bound to a 'can-drop' plugin: $item")) return
        }
        canDropItemPlugins[item] = plugin
    }

    /** Whether a plugin decides what dropping [item] does (a pet comes out, ...): such a drop is never a plain floor drop. */
    fun hasDropHandler(item: Int): Boolean = canDropItemPlugins.containsKey(item)

    fun canDropItem(
        p: Player,
        item: Int,
    ): Boolean {
        val plugin = canDropItemPlugins[item]
        if (plugin != null) {
            return p.executePlugin(plugin)
        }
        return true
    }

    fun bindItemOnObject(
        obj: Int,
        item: Int,
        lineOfSightDistance: Int = -1,
        plugin: Plugin.() -> Unit,
    ) {
        val plugins = itemOnObjectPlugins[item] ?: Int2ObjectOpenHashMap(1)
        if (plugins.containsKey(obj)) {
            if (rejectDuplicateBinding("Item is already bound to an object plugin: $item [obj=$obj]")) return
        }

        if (lineOfSightDistance != -1) {
            objInteractionDistancePlugins[obj] = lineOfSightDistance
        }

        plugins[obj] = plugin
        itemOnObjectPlugins[item] = plugins
        pluginCount++
    }

    fun bindAnyItemOnObject(
        obj: Int,
        lineOfSightDistance: Int = -1,
        plugin: Plugin.() -> Unit,
    ) {
        if (anyItemOnObjectPlugins.containsKey(obj)) {
            if (rejectDuplicateBinding("Object is already bound to a plugin: [obj=$obj]")) return
        }

        if (lineOfSightDistance != -1) {
            objInteractionDistancePlugins[obj] = lineOfSightDistance
        }

        anyItemOnObjectPlugins[obj] = plugin
        pluginCount++
    }

    /**
     * Lets [obj] answer every item used on it the way [twin] does (an imported loc that is the same thing under another id: the
     * sinks, ranges and anvils of the Kourend map). A handler [obj] already has stays its own. Returns how many were added.
     */
    fun shareItemOnObject(
        obj: Int,
        twin: Int,
    ): Int {
        var added = 0
        itemOnObjectPlugins.values.forEach { byObject ->
            val logic = byObject[twin] ?: return@forEach
            if (byObject.putIfAbsent(obj, logic) == null) added++
        }
        val any = anyItemOnObjectPlugins[twin]
        if (any != null && anyItemOnObjectPlugins.putIfAbsent(obj, any) == null) added++
        pluginCount += added
        return added
    }

    fun executeItemOnObject(
        p: Player,
        obj: Int,
        item: Int,
    ): Boolean {
        val logic = itemOnObjectPlugins[item]?.get(obj) ?: anyItemOnObjectPlugins[obj] ?: return false
        p.executePlugin(logic)
        return true
    }

    fun bindItemOnItem(
        item1: Int,
        item2: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val max = Math.max(item1, item2)
        val min = Math.min(item1, item2)

        val hash = (max shl 16) or min

        if (itemOnItemPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Item on Item pair is already bound to a plugin: [item1=$item1, item2=$item2]")) return
        }

        itemOnItemPlugins[hash] = plugin
        pluginCount++
    }

    /** Whether [item1] used on [item2] (either way round) has a plugin. */
    fun hasItemOnItem(
        item1: Int,
        item2: Int,
    ): Boolean = itemOnItemPlugins.containsKey((Math.max(item1, item2) shl 16) or Math.min(item1, item2))

    fun executeItemOnItem(
        p: Player,
        item1: Int,
        item2: Int,
    ): Boolean {
        val max = Math.max(item1, item2)
        val min = Math.min(item1, item2)

        val hash = (max shl 16) or min
        val plugin = itemOnItemPlugins[hash] ?: return false
        val proceed = { p.executePlugin(plugin) }
        if (itemOnItemInterceptor?.invoke(p, item1, item2, proceed) == true) return true
        proceed()
        return true
    }

    /**
     * N444 (owner 2026-10-30, basilisk jaw on a helm of neitiznot: "geeft ook geen melding van are you sure"): runs in front of every
     * bound item-on-item route, like [itemOptionInterceptor] for item options. Returns true when it took the route over (it asks
     * first and runs [proceed] itself on Yes).
     */
    var itemOnItemInterceptor: ((p: Player, item1: Int, item2: Int, proceed: () -> Unit) -> Boolean)? = null

    fun bindItemOnGroundItem(
        invItem: Int,
        groundItem: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (invItem shl 16) or groundItem
        if (itemOnGroundItemPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Item on Item pair is already bound to a plugin: [inv_item=$invItem, ground_item=$groundItem]")) return
        }
        itemOnGroundItemPlugins[hash] = plugin
        pluginCount++
    }

    fun executeItemOnGroundItem(
        p: Player,
        invItem: Int,
        groundItem: Int,
    ): Boolean {
        val hash = (invItem shl 16) or groundItem
        val plugin = itemOnGroundItemPlugins[hash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun bindSpellOnItem(
        fromComponentHash: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash: Long = (fromComponentHash.toLong() shl 32)
        if (spellOnItemPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Spell on item already bound to a plugin: from=[${fromComponentHash shr 16}, ${fromComponentHash or 0xFFFF}]")) return
        }
        spellOnItemPlugins[hash] = plugin
        pluginCount++
    }

    fun bindSpellOnGroundItem(
        fromComponentHash: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash: Long = (fromComponentHash.toLong() shl 32)
        if (spellOnGroundItemPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Spell on ground item already bound to a plugin: from=[${fromComponentHash shr 16}, ${fromComponentHash or 0xFFFF}]")) return
        }
        spellOnGroundItemPlugins[hash] = plugin
        pluginCount++
    }

    fun executeSpellOnItem(
        p: Player,
        fromComponentHash: Int,
    ): Boolean {
        p.recordAction()
        val hash: Long = (fromComponentHash.toLong() shl 32)
        val plugin = spellOnItemPlugins[hash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun executeSpellOnGroundItem(
        p: Player,
        fromComponentHash: Int,
    ): Boolean {
        val hash: Long = (fromComponentHash.toLong() shl 32)
        val plugin = spellOnGroundItemPlugins[hash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    /**
     * RUNELITE-PLUGINS-12/31: the objects whose option handler was written in a script whose class name matches [owner] (e.g. the
     * agility courses and shortcuts), for client overlays that highlight them.
     */
    fun objectsBoundBy(owner: (String) -> Boolean): IntArray =
        objectPlugins.int2ObjectEntrySet().filter { e -> e.value.values.any { owner(it.javaClass.name) } }.map { it.intKey }.sorted().toIntArray()

    fun bindObject(
        obj: Int,
        opt: Int,
        lineOfSightDistance: Int = -1,
        plugin: Plugin.() -> Unit,
    ) {
        val optMap = objectPlugins[obj] ?: Int2ObjectOpenHashMap(1)
        if (optMap.containsKey(opt)) {
            if (rejectDuplicateBinding("Object is already bound to a plugin: $obj [opt=$opt]")) return
        }

        if (lineOfSightDistance != -1) {
            objInteractionDistancePlugins[obj] = lineOfSightDistance
        }

        optMap[opt] = plugin
        objectPlugins[obj] = optMap
        pluginCount++
    }

    fun executeObject(
        p: Player,
        id: Int,
        opt: Int,
    ): Boolean {
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERACT) { "object-option ${p.username} object=$id option=$opt plugin=${objectPlugins[id]?.containsKey(opt) == true} (false: a fallback may still take it)" }
        val optMap = objectPlugins[id] ?: return false
        val logic = optMap[opt] ?: return false
        p.executePlugin(logic)
        return true
    }

    fun bindObjectFallback(handler: (Player, gg.rsmod.game.model.entity.GameObject, Int) -> Boolean) {
        objectFallbacks.add(handler)
    }

    fun executeObjectFallback(
        p: Player,
        obj: gg.rsmod.game.model.entity.GameObject,
        opt: Int,
    ): Boolean = objectFallbacks.any { it(p, obj, opt) }

    /** Handlers asked before any object plugin (e.g. a world-edit teleport on that one object); true = handled. */
    private val objectOverrides = mutableListOf<(Player, gg.rsmod.game.model.entity.GameObject, Int) -> Boolean>()

    fun bindObjectOverride(handler: (Player, gg.rsmod.game.model.entity.GameObject, Int) -> Boolean) {
        objectOverrides.add(handler)
    }

    fun executeObjectOverride(
        p: Player,
        obj: gg.rsmod.game.model.entity.GameObject,
        opt: Int,
    ): Boolean = objectOverrides.any { it(p, obj, opt) }

    /**
     * Contextual NPC options, asked after pathing and before ordinary
     * dialogue. A handler returning false must leave the interaction untouched.
     * Treasure Trails can then use an existing quest/shop NPC without replacing
     * its Talk-to plugin for players who do not have the matching clue.
     */
    private val npcOverrides = mutableListOf<(Player, Npc, Int) -> Boolean>()

    fun bindNpcOverride(handler: (Player, Npc, Int) -> Boolean) {
        npcOverrides.add(handler)
    }

    private fun executeNpcOverride(p: Player, npc: Npc, opt: Int): Boolean =
        npcOverrides.any { it(p, npc, opt) }

    fun bindNpc(
        npc: Int,
        opt: Int,
        lineOfSightDistance: Int = -1,
        plugin: Plugin.() -> Unit,
    ) {
        val optMap = npcPlugins[npc] ?: Int2ObjectOpenHashMap(1)
        if (optMap.containsKey(opt)) {
            if (rejectDuplicateBinding("Npc is already bound to a plugin: $npc [opt=$opt]")) return
        }

        if (lineOfSightDistance != -1) {
            npcInteractionDistancePlugins[npc] = lineOfSightDistance
        }

        optMap[opt] = plugin
        npcPlugins[npc] = optMap
        pluginCount++
    }

    fun executeNpc(
        p: Player,
        id: Int,
        opt: Int,
    ): Boolean {
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERACT) { "npc-option ${p.username} npc=$id option=$opt handled=${npcPlugins[id]?.containsKey(opt) == true}" }
        if (npcOverrides.isNotEmpty()) {
            val target = p.attr[INTERACTING_NPC_ATTR]?.get()
            // This method is called after PawnPathAction has reached its NPC.
            // A stale/unrelated reference must never claim a different option.
            if (target != null && (target.id == id || target.getTransform(p) == id) && executeNpcOverride(p, target, opt)) return true
        }
        val optMap = npcPlugins[id] ?: return false
        val logic = optMap[opt] ?: return false
        p.executePlugin(logic)
        return true
    }

    /**
     * The 1-based option slots (matching [gg.rsmod.game.fs.def.NpcDef.options] index + 1)
     * that actually have a bound plugin for [npc]. Used by [gg.rsmod.game.model.npc.NpcCensus]
     * to report which advertised options (Talk-to, Trade, ...) are real vs dead menu entries.
     */
    fun boundNpcOptions(npc: Int): Set<Int> = npcPlugins[npc]?.keys ?: emptySet()
    /**
     * The 1-based option slots that have a bound handler for an object definition.
     * This lets object audits distinguish advertised cache options from executable routes.
     */
    fun boundObjectOptions(obj: Int): Set<Int> = objectPlugins[obj]?.keys?.toSet() ?: emptySet()

    /**
     * Whether any item-on-object route is registered for an object, including generic
     * any-item handlers.
     */
    fun hasItemOnObjectHandler(obj: Int): Boolean =
        anyItemOnObjectPlugins.containsKey(obj) || itemOnObjectPlugins.values.any { it.containsKey(obj) }

    /** Whether a generic any-item handler is bound to [obj] (a second one would be a duplicate binding). */
    fun hasAnyItemOnObjectHandler(obj: Int): Boolean = anyItemOnObjectPlugins.containsKey(obj)

    fun bindItemOnNpc(
        npc: Int,
        item: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (item shl 16) or npc
        if (itemOnNpcPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Item on npc is already bound to a plugin: npc=$npc, item=$item")) return
        }
        itemOnNpcPlugins[hash] = plugin
        pluginCount++
    }

    fun bindAnyItemOnNpc(
        npc: Int,
        plugin: Plugin.() -> Unit,
    ) {
        if (anyItemOnNpcPlugins.containsKey(npc)) {
            if (rejectDuplicateBinding("Any item on npc is already bound to a plugin: npc=$npc")) return
        }
        anyItemOnNpcPlugins[npc] = plugin
        pluginCount++
    }

    fun bindItemOnPlayer(
        item: Int,
        plugin: Plugin.() -> Unit,
    ) {
        val hash = (item shl 16)
        if (itemOnPlayerPlugins.containsKey(hash)) {
            if (rejectDuplicateBinding("Item on player is already bound to a plugin: item=$item")) return
        }
        itemOnPlayerPlugins[hash] = plugin
        pluginCount++
    }

    fun executeItemOnNpc(
        p: Player,
        npc: Int,
        item: Int,
    ): Boolean {
        val hash = (item shl 16) or npc
        val plugin = itemOnNpcPlugins[hash] ?: anyItemOnNpcPlugins[npc] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun executeItemOnPlayer(
        p: Player,
        item: Int,
    ): Boolean {
        val hash = (item shl 16)
        val plugin = itemOnPlayerPlugins[hash] ?: return false
        p.executePlugin(plugin)
        return true
    }

    fun bindGlobalGroundItemPickUp(plugin: Plugin.() -> Unit) {
        globalGroundItemPickUp.add(plugin)
    }

    fun executeGlobalGroundItemPickUp(p: Player) {
        globalGroundItemPickUp.forEach { plugin ->
            p.executePlugin(plugin)
        }
    }

    fun bindObjDialog(plugin: Plugin.() -> Unit) {
        objDialogPlugins.add(plugin)
    }

    fun executeObjDialog(p: Player) {
        objDialogPlugins.forEach { plugin -> p.executePlugin(plugin) }
    }

    fun bindAddFriend(plugin: Plugin.() -> Unit) {
        addFriendPlugins.add(plugin)
    }

    fun executeAddFriend(p: Player) {
        addFriendPlugins.forEach { plugin ->
            p.executePlugin(plugin)
        }
    }

    fun bindDeleteFriend(plugin: Plugin.() -> Unit) {
        deleteFriendPlugins.add(plugin)
    }

    fun executeDeleteFriend(p: Player) {
        deleteFriendPlugins.forEach { plugin ->
            p.executePlugin(plugin)
        }
    }

    fun bindAddIgnore(plugin: Plugin.() -> Unit) {
        addIgnorePlugins.add(plugin)
    }

    fun executeAddIgnore(p: Player) {
        addIgnorePlugins.forEach { plugin ->
            p.executePlugin(plugin)
        }
    }

    fun bindDeleteIgnore(plugin: Plugin.() -> Unit) {
        deleteIgnorePlugins.add(plugin)
    }

    fun executeDeleteIgnore(p: Player) {
        deleteIgnorePlugins.forEach { plugin ->
            p.executePlugin(plugin)
        }
    }

    /**
     * Every bind* collision funnels through here. Normally a duplicate binding is a boot-blocking
     * error (throws). Booting with `-Drsmod.tolerateDuplicateBinds=true` instead logs every
     * conflict - tagged DUPLICATE-BIND, with the plugin script that caused it - and returns true
     * so the caller keeps the FIRST binding and skips the new one. That turns "one crash per
     * restart" into a single audit boot that lists all conflicts at once. Never run production
     * with the property set: the skipped bindings are content bugs that must be fixed in source.
     */
    private fun rejectDuplicateBinding(message: String): Boolean {
        val culprit = Thread.currentThread().stackTrace.firstOrNull { it.className.startsWith("gg.rsmod.plugins.") }
        val detail = if (culprit != null) "$message <- ${culprit.className} (${culprit.fileName}:${culprit.lineNumber})" else message
        if (TOLERATE_DUPLICATE_BINDS) {
            logger.error("DUPLICATE-BIND: $detail")
            return true
        }
        logger.error(detail)
        throw IllegalStateException(detail)
    }

    companion object : KLogging() {
        private val TOLERATE_DUPLICATE_BINDS = System.getProperty("rsmod.tolerateDuplicateBinds") == "true"

        const val RECENT_COMMANDS_MAX = 25

        /** Never kept in [RECENT_COMMANDS_ATTR]: the list's own commands, and commands whose arguments are secrets. */
        val RECENT_COMMANDS_SKIPPED = setOf("mod", "commands", "cmds", "setemail") + gg.rsmod.game.message.handler.ClientCheatHandler.SENSITIVE_COMMANDS
    }
}
