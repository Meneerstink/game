package gg.rsmod.game.plugin

import com.google.gson.GsonBuilder
import gg.rsmod.game.Server
import gg.rsmod.game.event.Event
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.container.key.ContainerKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.shop.PurchasePolicy
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.game.model.shop.ShopCurrency
import gg.rsmod.game.model.shop.StockType
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.service.Service
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.script.experimental.annotations.KotlinScript

/**
 * Represents a KotlinScript plugin.
 *
 * @author Tom <rspsmods@gmail.com>
 */
@KotlinScript(
    displayName = "Kotlin Plugin",
    fileExtension = "plugin.kts",
    compilationConfiguration = KotlinPluginConfiguration::class,
)
abstract class KotlinPlugin(
    private val r: PluginRepository,
    val world: World,
    val server: Server,
) {
    /**
     * A map of properties that will be copied from the [PluginMetadata] and
     * exposed to the plugin.
     */
    private var properties: MutableMap<String, Any> = mutableMapOf()

    /**
     * Get property associated with [key] casted as [T].
     */
    @Suppress("UNCHECKED_CAST")
    fun <T> getProperty(key: String): T? = properties[key] as? T?

    /**
     * Set the [PluginMetadata] for this plugin.
     */
    fun load_metadata(metadata: PluginMetadata) {
        checkNotNull(metadata.propertyFileName) { "Property file name must be set in order to load metadata." }

        val file = gg.rsmod.util.io.SharedDataFiles.of(
            METADATA_PATH.resolve("${metadata.propertyFileName}.json").toString(),
            createIfMissing = false,
        ).toPath()
        val gson =
            GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .create()

        if (!Files.exists(file)) {
            Files.createDirectories(file.parent)
            Files.newBufferedWriter(file).use { writer ->
                gson.toJson(metadata, PluginMetadata::class.java, writer)
            }
        }

        Files.newBufferedReader(file).use { reader ->
            val data = gson.fromJson(reader, PluginMetadata::class.java)
            if (data.properties.isNotEmpty()) {
                properties = mutableMapOf()
                data.properties.forEach { key, value ->
                    properties[key] = if (value is Double) value.toInt() else value
                }
            }
        }
    }

    /**
     * Load [service] on plugin start-up.
     */
    fun load_service(service: Service) {
        r.services.add(service)
    }

    /**
     * Set the [gg.rsmod.game.model.region.ChunkCoords] with [chunk] as its
     * [gg.rsmod.game.model.region.ChunkCoords.hashCode], as a multi-combat area.
     */
    fun set_multi_combat_chunk(chunk: Int) {
        r.multiCombatChunks.add(chunk)
    }

    /**
     * Set the 8x8 [gg.rsmod.game.model.region.ChunkCoords]s that belong to [region]
     * as multi-combat areas.
     */
    fun set_multi_combat_region(region: Int) {
        r.multiCombatRegions.add(region)
    }

    /**
     * Set the [NpcCombatDef] for npcs with [Npc.id] of [npc].
     */
    fun set_combat_def(
        npc: Int,
        def: NpcCombatDef,
    ) {
        check(!r.npcCombatDefs.containsKey(npc)) { "Npc combat definition has been previously set: $npc" }
        r.npcCombatDefs[npc] = def
    }

    /**
     * Register [def] for [npc] as a data-sourced fallback: it is only used when no plugin calls
     * [set_combat_def] for the same id, regardless of plugin load order.
     */
    fun set_combat_def_fallback(
        npc: Int,
        def: NpcCombatDef,
    ) = r.bindNpcCombatDefFallback(npc, def)

    /** Correct the finished definition of [npc], whoever wrote it. */
    fun edit_combat_def(
        npc: Int,
        edit: (NpcCombatDef) -> NpcCombatDef,
    ) = r.bindNpcCombatDefEdit(npc, edit)

    /**
     * Set the [NpcCombatDef] for npcs with [Npc.id] of [npc] and [others].
     */
    fun set_combat_def(
        npc: Int,
        vararg others: Int,
        def: NpcCombatDef,
    ) {
        set_combat_def(npc, def)
        others.forEach { other -> set_combat_def(other, def) }
    }

    /**
     * Set the [NpcCombatDef] for npcs with [Npc.id] of [npc].
     */
    fun set_combat_def(
        vararg npc: Int,
        def: NpcCombatDef,
    ) {
        npc.forEach { set_combat_def(it, def) }
    }

    /**
     * Create a [Shop] in our world.
     */
    fun create_shop(
        name: String,
        currency: ShopCurrency,
        stockType: StockType = StockType.NORMAL,
        stockSize: Int = Shop.DEFAULT_STOCK_SIZE,
        purchasePolicy: PurchasePolicy = PurchasePolicy.BUY_TRADEABLES,
        containsSamples: Boolean = true,
        init: Shop.() -> Unit,
    ) {
        val shop =
            Shop(name, stockType, purchasePolicy, currency, arrayOfNulls(stockSize), arrayOfNulls(6), containsSamples)
        r.shops[name] = shop
        init(shop)
        // Bug run 2026-10-03: the shop window draws only the first Shop.CLIENT_VISIBLE_SLOTS rows (inv 4 is 40 in the cache), so a
        // longer stock silently hid its tail (Home PK Supplies lost all its bolts). Name it at boot; split such a shop instead.
        val hidden = shop.items.withIndex().count { it.index >= Shop.CLIENT_VISIBLE_SLOTS && it.value != null }
        if (hidden > 0) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) {
                "shop '$name' stocks $hidden row(s) past slot ${Shop.CLIENT_VISIBLE_SLOTS - 1}; the client never draws them - split the shop"
            }
        }
    }

    /**
     * Create a [ContainerKey] to register to the [World] for serialization
     * later on.
     */
    fun register_container_key(key: ContainerKey) {
        r.containerKeys.add(key)
    }

    /**
     * Spawn an [Npc] on the given coordinates.
     */
    fun spawn_npc(
        npc: Int,
        x: Int,
        z: Int,
        height: Int = 0,
        walkRadius: Int = 0,
        direction: Direction = Direction.SOUTH,
        static: Boolean = false,
    ) {
        val n = Npc(npc, Tile(x, z, height), world)
        n.respawns = true
        n.walkRadius = walkRadius
        n.lastFacingDirection = direction
        n.static = static
        r.npcSpawns.add(n)
    }

    /**
     * Spawn a [DynamicObject] on the given coordinates.
     */
    fun spawn_obj(
        obj: Int,
        x: Int,
        z: Int,
        height: Int = 0,
        type: Int = 10,
        rot: Int = 0,
    ) {
        val o = DynamicObject(obj, type, rot, Tile(x, z, height))
        r.objSpawns.add(o)
    }

    /**
     * Spawn a [GroundItem] on the given coordinates.
     */
    fun spawn_item(
        item: Int,
        amount: Int,
        x: Int,
        z: Int,
        height: Int = 0,
        respawnCycles: Int = GroundItem.DEFAULT_RESPAWN_CYCLES,
    ) {
        val ground = GroundItem(item, amount, Tile(x, z, height))
        ground.respawnCycles = respawnCycles
        r.itemSpawns.add(ground)
    }

    /**
     * Invoke [logic] when the [option] option is clicked on an inventory
     * [gg.rsmod.game.model.item.Item].
     *
     * This method should be used over the option-int variant whenever possible.
     */
    fun on_item_option(
        item: Int,
        option: String,
        logic: (Plugin).() -> Unit,
    ) {
        val opt = option.lowercase()
        val def = world.definitions.get(ItemDef::class.java, item)
        val slot = def.inventoryMenu.indexOfFirst { it?.lowercase() == opt }

        if (slot == -1 && missingOption(
            "Option \"$option\" not found for item $item [options=${def.inventoryMenu.filterNotNull().filter {
                it
                    .isNotBlank()
            }}]"
        )) return

        r.bindItem(item, slot + 1, logic)
    }

    /**
     * Invoke [logic] when the [option] option is clicked on an equipment
     * [gg.rsmod.game.model.item.Item].
     */
    fun on_equipment_option(
        item: Int,
        option: String,
        logic: (Plugin).() -> Unit,
    ) {
        val opt = option.lowercase()
        val def = world.definitions.get(ItemDef::class.java, item)
        val slot = def.equipmentMenu.indexOfFirst { it?.lowercase() == opt }

        if (slot == -1 && missingOption(
            "Option \"$option\" not found for item equipment $item [options=${def.equipmentMenu.filterNotNull().filter {
                it
                    .isNotBlank()
            }}]"
        )) return

        r.bindEquipmentOption(item, slot + 1, logic)
    }

    /**
     * Invoke [logic] when the [option] option is clicked on a
     * [gg.rsmod.game.model.entity.GameObject].
     *
     * This method should be used over the option-int variant whenever possible.
     */
    fun on_obj_option(
        obj: Int,
        option: String,
        lineOfSightDistance: Int = -1,
        logic: (Plugin).() -> Unit,
    ) {
        val opt = option.lowercase()
        val def = world.definitions.get(ObjectDef::class.java, obj)
        val slot = def.options.indexOfFirst { it?.lowercase() == opt }

        if (slot == -1 && missingOption(
            "Option \"$option\" not found for object $obj [options=${def.options.filterNotNull().filter {
                it
                    .isNotBlank()
            }}]"
        )) return

        r.bindObject(obj, slot + 1, lineOfSightDistance, logic)
    }

    /**
     * Invoke [logic] when the [options] option is clicked on multiple
     * [gg.rsmod.game.model.entity.GameObject] at once.
     *
     * This checks multiple objects at the same time for possible options found in [options], then
     * applies appropriate logic.
     */
    fun on_obj_options(
        vararg objects: Int,
        options: Array<String>,
        lineOfSightDistance: Int = -1,
        logic: Plugin.() -> Unit,
    ) {
        objects.forEach { o ->
            val def = world.definitions.get(ObjectDef::class.java, o)
            val slot = getSlot(def, *options)

            if (slot == -1 && missingOption(
                "None of the supplied options were found for object $o [options=${def.options.filterNotNull().filter {
                    it
                        .isNotBlank()
                }}]"
            )) return@forEach

            r.bindObject(o, slot + 1, lineOfSightDistance, logic)
        }
    }

    private fun getSlot(
        def: ObjectDef,
        vararg options: String,
    ): Int {
        val lowerOptions = options.map { s -> s.lowercase() }
        for (i in def.options.indices) {
            if (def.options[i]?.lowercase() in lowerOptions) {
                return i
            }
        }
        return -1
    }

    /**
     * Checks if an [npc] has [option] in the cache. Use it to guard an [on_npc_option] bind for
     * an npc id whose menu differs between caches, instead of failing the whole boot.
     */
    fun if_npc_has_option(
        npc: Int,
        option: String,
    ): Boolean {
        val opt = option.lowercase()
        val def = world.definitions.get(NpcDef::class.java, npc)
        return def.options.any { it?.lowercase() == opt }
    }

    /**
     * Checks if a [obj] has [option]
     * Returns true if that option found for that object.
     */
    fun if_obj_has_option(
        obj: Int,
        option: String,
    ): Boolean {
        val opt = option.lowercase()
        val def = world.definitions.get(ObjectDef::class.java, obj)
        val slot =
            def.options.indexOfFirst {
                it?.lowercase() == opt
            }
        if (slot == -1) {
            return false
        }
        return true
    }

    /**
     * Invoke [logic] when the [option] option is clicked on an [Npc].
     *
     * This method should be used over the option-int variant whenever possible.
     *
     * @param lineOfSightDistance
     * If the npc is behind an object such as a prison cell or bank booth, this
     * distance should be set. If the npc can be reached normally, you shouldn't
     * specify this value.
     */
    fun on_npc_option(
        npc: Int,
        option: String,
        lineOfSightDistance: Int = -1,
        logic: (Plugin).() -> Unit,
    ) {
        val opt = option.lowercase()
        val def = world.definitions.get(NpcDef::class.java, npc)
        val slot = def.options.indexOfFirst { it?.lowercase() == opt }

        if (slot == -1 && missingOption(
            "Option \"$option\" not found for npc $npc [options=${def.options.filterNotNull().filter { it.isNotBlank() }}]"
        )) return

        r.bindNpc(npc, slot + 1, lineOfSightDistance, logic)
    }

    /**
     * Invoke [logic] when [option] option is clicked on a [GroundItem].
     *
     * This method should be used over the option-int variant whenever possible.
     */
    fun on_ground_item_option(
        item: Int,
        option: String,
        logic: (Plugin).() -> Unit,
    ) {
        val opt = option.lowercase()
        val def = world.definitions.get(ItemDef::class.java, item)
        val slot = def.groundMenu.indexOfFirst { it?.lowercase() == opt }

        if (slot == -1 && missingOption(
            "Option \"$option\" not found for ground item $item [options=${def.groundMenu.filterNotNull().filter {
                it
                    .isNotBlank()
            }}]"
        )) return

        r.bindGroundItem(item, slot + 1, logic)
    }

    /**
     * Invoke [logic] when an [item] is used on a [gg.rsmod.game.model.entity.GameObject]
     *
     * @param obj the game object id
     * @param item the item id
     */
    fun on_item_on_obj(
        obj: Int,
        item: Int,
        lineOfSightDistance: Int = -1,
        logic: (Plugin).() -> Unit,
    ) {
        r.bindItemOnObject(obj, item, lineOfSightDistance, logic)
    }

    /**
     * Invoke [logic] when an [item] is used on a [gg.rsmod.game.model.entity.GameObject]
     *
     * @param obj the game object id
     * @param item the item id
     */
    fun on_item_on_obj(
        obj: Array<Int>,
        item: Int,
        lineOfSightDistance: Int = -1,
        logic: (Plugin).() -> Unit,
    ) {
        obj.forEach { r.bindItemOnObject(it, item, lineOfSightDistance, logic) }
    }

    /**
     * Invoke [logic] when an [item] is used on a [gg.rsmod.game.model.entity.GameObject]
     *
     * @param obj the game object id
     * @param item the item id
     */
    fun on_any_item_on_obj(
        obj: Int,
        lineOfSightDistance: Int = -1,
        logic: (Plugin).() -> Unit,
    ) {
        r.bindAnyItemOnObject(obj, lineOfSightDistance, logic)
    }

    /**
     * Invoke [plugin] when [item1] is used on [item2] or vise-versa.
     */
    fun on_item_on_item(
        item1: Int,
        item2: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindItemOnItem(item1, item2, plugin)

    /**
     * Invoke [plugin] when [itemUsed] is used with one of the items in [itemsList].
     */
    fun on_item_on_item(
        itemUsed: Int,
        itemsList: IntArray,
        plugin: Plugin.() -> Unit,
    ) {
        val remainderItems = itemsList.filterNot { it == itemUsed }.toIntArray()
        remainderItems.forEach { item ->
            r.bindItemOnItem(itemUsed, item, plugin)
        }
    }

    /**
     * Invoke [plugin] when [item] in inventory is used on [groundItem] on ground.
     */
    fun on_item_on_ground_item(
        item: Int,
        groundItem: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindItemOnGroundItem(item, groundItem, plugin)

    /**
     * Set the logic to execute when [gg.rsmod.game.message.impl.WindowStatusMessage]
     * is handled.
     */
    fun set_window_status_logic(logic: (Plugin).() -> Unit) = r.bindWindowStatus(logic)

    /**
     * Set the logic to execute when [gg.rsmod.game.message.impl.CloseModalMessage]
     * is handled.
     */
    fun set_modal_close_logic(logic: (Plugin).() -> Unit) = r.bindModalClose(logic)

    /**
     * Set the logic to check if a player has a menu opened and any [gg.rsmod.game.model.queue.QueueTask]
     * with a [gg.rsmod.game.model.queue.TaskPriority.STANDARD] priority should wait before executing.
     *
     * @see PluginRepository.isMenuOpenedPlugin
     *
     * @return
     * True if the player has a menu opened and any standard task should wait
     * before executing.
     */
    fun set_menu_open_check(logic: Plugin.() -> Boolean) = r.setMenuOpenedCheck(logic)

    /**
     * Set the logic to execute by default when [gg.rsmod.game.model.entity.Pawn.attack]
     * is handled.
     */
    fun set_combat_logic(logic: (Plugin).() -> Unit) = r.bindCombat(logic)

    /**
     * Set the logic to execute by default when [gg.rsmod.game.model.entity.Pawn.death]
     * is handled.
     */
    fun set_slayer_logic(logic: (Plugin).() -> Unit) = r.bindSlayerLogic(logic)

    /**
     * Set the logic to execute when a player levels a skill.
     */
    fun set_level_up_logic(logic: (Plugin).() -> Unit) = r.bindSkillLevelUp(logic)

    /**
     * Set the logic to execute when a player gains experience in a skill.
     */
    fun set_experience_up_logic(logic: (Plugin).() -> Unit) = r.bindSkillExperienceUp(logic)

    /**
     * Invoke [logic] when [World.postLoad] is handled.
     */
    fun on_world_init(logic: (Plugin).() -> Unit) = r.bindWorldInit(logic)

    /**
     * Invoke [logic] once every [on_world_init] block has run.
     *
     * Reserved for gap-filling fallbacks that bind only what nobody else claimed: those have to see
     * the finished binding tables, and binding the same slot twice throws.
     */
    fun on_world_init_late(logic: (Plugin).() -> Unit) = r.bindLateWorldInit(logic)

    /**
     * Invoke [logic] when an [Event] is triggered.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Event> on_event(
        event: Class<out T>,
        logic: Plugin.(T) -> Unit,
    ) = r.bindEvent(event, logic as Plugin.(Event) -> Unit)

    /**
     * Invoke [logic] on player log in.
     */
    fun on_login(logic: (Plugin).() -> Unit) = r.bindLogin(logic)

    /** Runs before ordinary login hooks so the opening chat line is sent first. */
    fun on_login_early(logic: (Plugin).() -> Unit) = r.bindEarlyLogin(logic)

    /**
     * Invoke [logic] on player log out.
     */
    fun on_logout(logic: (Plugin).() -> Unit) = r.bindLogout(logic)

    /**
     * Invoked when an item is swapped on the same component.
     */
    fun on_component_item_swap(
        interfaceId: Int,
        component: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindComponentItemSwap(interfaceId, component, plugin)

    /**
     * Invoked when an item is swapped between two components.
     */
    fun on_component_to_component_item_swap(
        srcInterfaceId: Int,
        srcComponent: Int,
        dstInterfaceId: Int,
        dstComponent: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindComponentToComponentItemSwap(srcInterfaceId, srcComponent, dstInterfaceId, dstComponent, plugin)

    /**
     * Invokes when a player interaction option is executed
     */
    fun on_player_option(
        option: String,
        plugin: Plugin.() -> Unit,
    ) = r.bindPlayerOption(option, plugin)

    /**
     * Invoked at the very start of a player's death, before the death animation (Void PlayerDeath: retribution / wrath).
     */
    fun on_player_death_start(plugin: Plugin.() -> Unit) = r.bindPlayerDeathStart(plugin)

    /**
     * Invoked when a player hits 0 hp and is starting their death task.
     */
    fun on_player_pre_death(plugin: Plugin.() -> Unit) = r.bindPlayerPreDeath(plugin)

    /**
     * Invoked when a player is sent back to their respawn location on
     * death.
     */
    fun on_player_death(plugin: Plugin.() -> Unit) = r.bindPlayerDeath(plugin)

    /**
     * Invoked when npc with [Npc.id] of [npc] invokes their death task.
     */
    fun on_npc_pre_death(
        vararg npc: Int,
        plugin: Plugin.() -> Unit,
    ) = npc.forEach { r.bindNpcPreDeath(it, plugin) }

    /**
     * Invoked when npc with [Npc.id] of [npc] finishes their death task and
     * is de-registered from the world.
     */
    fun on_npc_death(
        vararg npc: Int,
        plugin: Plugin.() -> Unit,
    ) = npc.forEach { r.bindNpcDeath(it, plugin) }

    /**
     * Invoked whenever ANY npc is killed by a [Player], regardless of npc id. Safe to register
     * from multiple independent plugin files (see [gg.rsmod.game.plugin.PluginRepository.bindNpcKilled]) -
     * unlike [on_npc_death], this never overwrites another feature's handler.
     */
    fun on_npc_killed(listener: (killer: Player, npc: Npc) -> Unit) = r.bindNpcKilled(listener)

    /** One reward event after the death animation, excluding intermediate encounter forms. */
    fun on_npc_completed(listener: (killer: Player, npc: Npc) -> Unit) = r.bindNpcCompleted(listener)

    /**
     * Set the combat logic for [npc] and [others], which will override the [set_combat_logic]
     * logic.
     */
    fun on_npc_combat(
        npc: Int,
        vararg others: Int,
        logic: (Plugin).() -> Unit,
    ) {
        r.bindNpcCombat(npc, logic)
        others.forEach { other -> r.bindNpcCombat(other, logic) }
    }

    /**
     * Set the combat logic for all [npcs], which will override the [set_combat_logic] logic.
     * @author Kevin Senez <ksenez94@gmail.com>
     */
    fun on_npc_combat(
        vararg npcs: Int,
        logic: (Plugin).() -> Unit,
    ) {
        npcs.forEach { npc ->
            r.bindNpcCombat(npc, logic)
        }
    }

    /**
     * Invoke [logic] when [gg.rsmod.game.message.impl.OpNpcTMessage] is handled.
     */
    fun on_spell_on_player(
        parent: Int,
        child: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindSpellOnPlayer(parent, child, logic)

    /**
     * Invoke [logic] when [gg.rsmod.game.message.impl.OpNpcTMessage] is handled.
     */
    fun on_spell_on_npc(
        parent: Int,
        child: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindSpellOnNpc(parent, child, logic)

    /**
     * Invoke [logic] when a spell / interface target [parent]:[child] is used on object [obj] (-1 = any object), after the
     * player has walked to it ([gg.rsmod.game.message.impl.OpLocTMessage]).
     */
    fun on_spell_on_obj(
        parent: Int,
        child: Int,
        obj: Int = -1,
        logic: (Plugin).() -> Unit,
    ) = r.bindSpellOnObject(parent, child, obj, logic)

    /**
     * Invoke [logic] when [gg.rsmod.game.message.impl.IfOpenSubMessage] is handled.
     */
    fun on_interface_open(
        interfaceId: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindInterfaceOpen(interfaceId, logic)

    /**
     * Invoke [logic] when [gg.rsmod.game.model.interf.InterfaceSet.closeByHash]
     * is handled.
     */
    fun on_interface_close(
        interfaceId: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindInterfaceClose(interfaceId, logic)

    /**
     * Invoke [logic] when [gg.rsmod.game.message.impl.IfButtonMessage] is handled.
     */
    fun on_button(
        interfaceId: Int,
        component: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindButton(interfaceId, component, logic)

    /**
     * Invoke [logic] when [gg.rsmod.game.message.impl.IfButtonMessage] is handled.
     */
    fun on_button(
        interfaceId: Int,
        component: Array<Int>,
        logic: (Plugin).() -> Unit,
    ) {
        component.forEach {
            r.bindButton(interfaceId, it, logic)
        }
    }

    /**
     * Invoke [logic] when [key] reaches a time value of 0.
     */
    fun on_timer(
        key: TimerKey,
        logic: (Plugin).() -> Unit,
    ) = r.bindTimer(key, logic)

    /**
     * Invoke [logic] when any npc is spawned into the game with [World.spawn].
     */
    fun on_global_npc_spawn(logic: (Plugin).() -> Unit) = r.bindGlobalNpcSpawn(logic)

    /**
     * Invoke [logic] when a ground item is picked up by a [gg.rsmod.game.model.entity.Player].
     */
    fun on_global_item_pickup(logic: Plugin.() -> Unit) = r.bindGlobalGroundItemPickUp(logic)

    /**
     * Invoke [logic] when an npc with [Npc.id] matching [npc] is spawned into
     * the game with [World.spawn].
     */
    fun on_npc_spawn(
        npc: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindNpcSpawn(npc, logic)

    /**
     * Invoke [logic] when [gg.rsmod.game.message.impl.ClientCheatMessage] is handled.
     */
    fun on_command(
        command: String,
        powerRequired: String? = null,
        logic: (Plugin).() -> Unit,
    ) = r.bindCommand(command, powerRequired, logic)

    /**
     * Invoke [logic] when an item is equipped onto equipment slot [equipSlot].
     */
    fun on_equip_to_slot(
        equipSlot: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindEquipSlot(equipSlot, logic)

    /**
     * Invoke [logic] when an item is un-equipped from equipment slot [equipSlot].
     */
    fun on_unequip_from_slot(
        equipSlot: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindUnequipSlot(equipSlot, logic)

    /**
     * Return false to stop whatever is equipped in [equipSlot] from being un-equipped or
     * swapped out for another item (see [EquipAction]'s "gear replacement" swap). True if
     * nothing blocks it.
     */
    fun can_unequip_from_slot(
        equipSlot: Int,
        logic: (Plugin).() -> Boolean,
    ) = r.bindCanUnequipSlot(equipSlot, logic)

    /**
     * Return false to block [attacker] from attacking [target] - checked in both
     * directions from the single [Pawn.attack] choke point, so this covers a player's
     * Attack click, an aggressive npc's own AI, and spell/ranged auto-attack alike.
     */
    fun can_attack(logic: (attacker: Pawn, target: Pawn) -> Boolean) = r.bindCanAttack(logic)

    /**
     * Return true if [item] can be equipped, false if it can't.
     */
    fun can_equip_item(
        item: Int,
        logic: (Plugin).() -> Boolean,
    ) = r.bindEquipItemRequirement(item, logic)

    /** Return false from [logic] to block equipping any item (checked before per-item requirements). */
    fun can_equip_any_item(logic: (player: Player, item: Int) -> Boolean) = r.bindGlobalEquipRequirement(logic)

    /**
     * Invoke [logic] when [item] is equipped.
     */
    fun on_item_equip(
        item: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindEquipItem(item, logic)

    /**
     * Invoke [logic] when [item] is removed from equipment.
     */
    fun on_item_unequip(
        item: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindUnequipItem(item, logic)

    /**
     * Invoke [logic] when a player enters a region (8x8 Chunks).
     */
    fun on_enter_region(
        regionId: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindRegionEnter(regionId, logic)

    /**
     * Invoke [logic] when a player exits a region (8x8 Chunks).
     */
    fun on_exit_region(
        regionId: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindRegionExit(regionId, logic)

    /**
     * Invoke [logic] when a player enters a chunk (8x8 Tiles).
     */
    fun on_enter_chunk(
        chunkHash: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindChunkEnter(chunkHash, logic)

    /**
     * Invoke [logic] when a player enters a [SimplePolygonArea]
     */
    fun on_enter_simple_polygon_area(
        area: SimplePolygonArea,
        logic: Plugin.() -> Unit,
    ) = r.bindSimplePolygonAreaEnter(area, logic)

    /**
     * Invoke [logic] when a song ends for a player
     */
    fun on_song_end(logic: Plugin.() -> Unit) = r.bindSoundSongEnd(logic)

    /**
     * Invoke [logic] when a player exits a chunk (8x8 Tiles).
     */
    fun on_exit_chunk(
        chunkHash: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindChunkExit(chunkHash, logic)

    /**
     * Invoke [logic] when the the option in index [option] is clicked on an inventory item.
     *
     * String option method should be used over this method whenever possible.
     */
    fun on_item_option(
        item: Int,
        option: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindItem(item, option, logic)

    /**
     * Invoke [logic] when the the option in index [option] is clicked on a
     * [gg.rsmod.game.model.entity.GameObject].
     *
     * String option method should be used over this method whenever possible.
     *
     * @param lineOfSightDistance
     * If the npc is behind an object such as a prison cell or bank booth, this
     * distance should be set. If the npc can be reached normally, you shouldn't
     * specify this value.
     */
    fun on_obj_option(
        obj: Int,
        option: Int,
        lineOfSightDistance: Int = -1,
        logic: (Plugin).() -> Unit,
    ) = r.bindObject(obj, option, lineOfSightDistance, logic)

    /**
     * Invoke [logic] when the the option in index [option] is clicked on an [Npc].
     *
     * String option method should be used over this method whenever possible.
     */
    fun on_npc_option(
        npc: Int,
        option: Int,
        lineOfSightDistance: Int = -1,
        logic: (Plugin).() -> Unit,
    ) = r.bindNpc(npc, option, lineOfSightDistance, logic)

    /**
     * Invoke [logic] when the the option in index [option] is clicked on a [GroundItem].
     *
     * String option method should be used over this method whenever possible.
     */
    fun on_ground_item_option(
        item: Int,
        option: Int,
        logic: (Plugin).() -> Unit,
    ) = r.bindGroundItem(item, option, logic)

    /**
     * Set the condition of whether [item] can be picked up as a ground item.
     *
     * @return false if the item can not be picked up.
     */
    fun set_ground_item_condition(
        item: Int,
        plugin: Plugin.() -> Boolean,
    ) = r.setGroundItemPickupCondition(item, plugin)

    /** A pickup condition that distinguishes taking an item by hand from Telekinetic Grab. */
    fun set_ground_item_condition_with_method(
        item: Int,
        plugin: Plugin.(telekinetic: Boolean) -> Boolean,
    ) = r.setGroundItemPickupConditionWithMethod(item, plugin)

    fun set_ground_item_pickup_amount(item: Int, limit: (Player, Int) -> Int) = r.setGroundItemPickupAmount(item, limit)

    /**
     * Invoke [plugin] when a spell is used on an item.
     */
    fun on_spell_on_item(
        fromInterface: Int,
        fromComponent: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindSpellOnItem(
        (fromInterface shl 16) or fromComponent,
        plugin,
    )

    /**
     * Invoke [plugin] when a spell is used on a ground item.
     */
    fun on_spell_on_ground_item(
        fromInterface: Int,
        fromComponent: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindSpellOnGroundItem(
        (fromInterface shl 16) or fromComponent,
        plugin,
    )

    /**
     * Returns true if the item can be dropped on the floor via the 'drop' menu
     * option - return false otherwise.
     */
    fun can_drop_item(
        item: Int,
        plugin: (Plugin).() -> Boolean,
    ) = r.bindCanItemDrop(item, plugin)

    /**
     * Invoke [plugin] when [item] is used on [npc].
     */
    fun on_item_on_npc(
        item: Int,
        npc: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindItemOnNpc(npc = npc, item = item, plugin = plugin)

    /**
     * Invoke [plugin] when any [item] is used on [npc].
     */
    fun on_any_item_on_npc(
        npc: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindAnyItemOnNpc(npc = npc, plugin = plugin)

    /**
     * Invoke [plugin] when [item] is used on [player].
     */
    fun on_item_on_player(
        item: Int,
        plugin: Plugin.() -> Unit,
    ) = r.bindItemOnPlayer(item = item, plugin = plugin)

    /**
     * Invoke [plugin] when a player is added to the friend list
     */
    fun on_add_friend(plugin: Plugin.() -> Unit) = r.bindAddFriend(plugin)

    /**
     * Invoke [plugin] when the client returns an item from the chatbox item search; the id is in OBJ_DIALOG_ITEM_ATTR.
     */
    fun on_obj_dialog(plugin: Plugin.() -> Unit) = r.bindObjDialog(plugin)

    /**
     * Invoke [plugin] when a player is deleted from the friend list
     */
    fun on_delete_friend(plugin: Plugin.() -> Unit) = r.bindDeleteFriend(plugin)

    /**
     * Invoke [plugin] when a player is added to the ignore list
     */
    fun on_add_ignore(plugin: Plugin.() -> Unit) = r.bindAddIgnore(plugin)

    /**
     * Invoke [plugin] when a player is deleted from the ignore list
     */
    fun on_delete_ignore(plugin: Plugin.() -> Unit) = r.bindDeleteIgnore(plugin)

    companion object {
        private val METADATA_PATH = Paths.get("./plugins", "configs")
    }

    /**
     * A plugin asked for an option name the cache does not have on that entity. Normally that is a
     * boot-blocking error (throws). With `-Drsmod.tolerateDuplicateBinds=true` (audit mode, see
     * PluginRepository.rejectDuplicateBinding) it is logged as MISSING-OPTION with the plugin script
     * that caused it and the binding is skipped, so one boot lists every such content bug at once.
     */
    private fun missingOption(message: String): Boolean {
        if (System.getProperty("rsmod.tolerateDuplicateBinds") == "true") {
            val culprit = Thread.currentThread().stackTrace.firstOrNull { it.className.startsWith("gg.rsmod.plugins.") }
            val where = if (culprit != null) " <- ${culprit.className} (${culprit.fileName}:${culprit.lineNumber})" else ""
            System.err.println("MISSING-OPTION: $message$where")
            return true
        }
        throw IllegalStateException(message)
    }
}
