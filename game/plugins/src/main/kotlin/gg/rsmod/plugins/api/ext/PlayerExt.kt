package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.EnumDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.message.impl.*
import gg.rsmod.game.model.*
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.bits.BitStorage
import gg.rsmod.game.model.bits.StorageBits
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.game.model.interf.InterfaceSet
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.shop.PurchasePolicy
import gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.*
import gg.rsmod.plugins.api.cfg.*
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackTooltips
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.items.armor.BrawlingGloves
import gg.rsmod.plugins.content.mechanics.music.RegionMusicService
import gg.rsmod.plugins.content.quests.Quest
import gg.rsmod.plugins.content.skills.crafting.jewellery.JewelleryData
import gg.rsmod.plugins.content.skills.crafting.silver.SilverData
import gg.rsmod.plugins.content.skills.farming.constants.Constants
import gg.rsmod.plugins.content.skills.farming.logic.FarmingManager
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment
import gg.rsmod.plugins.content.skills.smithing.data.BarProducts
import gg.rsmod.plugins.content.skills.smithing.data.BarType
import gg.rsmod.plugins.content.skills.smithing.data.SmithingType
import gg.rsmod.util.BitManipulation
import gg.rsmod.util.Misc
import java.lang.ref.WeakReference
import kotlin.math.roundToInt
import kotlin.math.max

/**
 * The interface key used by inventory overlays
 */
const val INVENTORY_INTERFACE_KEY = 93

/**
 * The id of the script used to initialise the interface overlay options. The 'big' variant of this script
 * is used as it supports up to eight options rather than five.
 *
 * https://github.com/RuneStar/cs2-scripts/blob/master/scripts/[clientscript,interface_inv_init_big].cs2
 */
const val INTERFACE_INV_INIT_BIG = 150

fun openCharacterCustomizing(player: Player) {
    player.openFullscreenInterface(1028)
    player.setEvents(interfaceId = 1028, component = 65, to = 11)
    player.setEvents(interfaceId = 1028, component = 128, to = 50)
    player.setEvents(interfaceId = 1028, component = 132, to = 250)
    player.setVarbit(Varbits.CUSTOMIZATION_GENDER, if (player.appearance.gender == Gender.MALE) 0 else 1)
    player.setVarc(197, 0)
    player.runClientScript(368, "str2")
    // script_368(widget(1028, 116), str2, getTextWidth(str2, 495) + 30, "");
    // player.setVarbit(Varbits.VARBIT_8246, 1)
    // player.setVarbit(Varbits.VARBIT_8247, 0)
    // player.setComponentText(interfaceId = 1028, component = 115, text = "Modify Further")
}

/**
 * Opens [currentShop] in the shop window. K01 deel 4 (N382): a shop built for one player (Perdu's Lost Property, the player's own
 * lost items) is opened directly; [openShop] by name looks a world shop up and comes here.
 */
/** The currencies cache enum 200 has a price icon for (coins 2181, trading sticks 2182, tokkul 2183, pieces of eight 2184). */
val SHOP_CURRENCY_ICONS = setOf(995, 6306, 6529, 8951)

fun Player.openShop(
    currentShop: gg.rsmod.game.model.shop.Shop,
    points: Boolean = false,
) {
    if (gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp.isHoldingTempGear(this)) {
        message("You can't access shops while in a Practice PvP match.")
        return
    }
    val shopInterface = 620
    val mainStockComponent = 25
    val freeStockComponent = 26

    run {
        // A shop opened over an open shop (a page turn of ShopPageGroups, a second Trade): close the old window first, with the old
        // shop still current so its close handler runs for it. Re-sending IF_OPENSUB for the same interface would keep the client's
        // old 620 state (InterfaceManager.closeSubInterface discards only when the id changes: shown sample headings, the samples
        // layer's children) and the replaced 620's close handler would close the 621 side panel opened just before it.
        if (isInterfaceVisible(shopInterface)) {
            closeInterface(shopInterface)
        }
        // Set the current shop attribute
        attr[CURRENT_SHOP_ATTR] = currentShop

        // Set the main stock container id
        setVarp(Varps.CURRENT_CONTAINER_ID, 4)

        // Set the secondary container id if the shop contains samples, otherwise set to -1
        if (currentShop.containsSamples) {
            setVarp(Varps.SECONDARY_CONTAINER_ID, 6)
        } else {
            setVarp(Varps.SECONDARY_CONTAINER_ID, -1)
        }

        // Set the currency for the shop; -1 (a point shop) hides the coin icon next to the prices (ShopWindowScriptTool) instead of
        // keeping the previous shop's currency. N420: the window draws the icon from cache enum 200, which only knows coins, trading
        // sticks, tokkul and pieces of eight - any other currency (Castle Wars tickets, Agility Arena tickets, tokens) fell back to the
        // coin, so those shops send -1 as well: no icon rather than a wrong one.
        val shownCurrency = currentShop.currency.currencyItem.takeIf { it in SHOP_CURRENCY_ICONS } ?: -1
        setVarp(Varps.SHOP_CURRENCY, shownCurrency)
        // N559: Perdu's Lost Property draws no stock numbers (ShopWindowScriptTool.NO_STOCK_VARP).
        setVarp(gg.rsmod.game.tools.importer.ShopWindowScriptTool.NO_STOCK_VARP, if (currentShop.hideStock) 1 else 0)

        shopDirty = true
        setVarc(199, -1)
        // N199: the window's load script reads the container varps above - they must reach the client before IF_OPENSUB.
        flushVarpsNow()

        // Open the shop interfaces
        openInterface(interfaceId = 621, dest = InterfaceDestination.TAB_AREA)
        openInterface(interfaceId = 620, dest = InterfaceDestination.MAIN_SCREEN)

        // Show item prices if the shop isn't a points shop
        if (!points) {
            for (i in 0..40) {
                setVarc(946 + i, 0) // sets price amount on individual item container
            }
        }

        // Enable interface events for main stock items: ops 1..7 (Info, Buy 1/5/10/50/500, Buy X) and 10 (Examine) on every child of
        // every row (ShopWindowScriptTool.CHILDREN_PER_ROW per row; a sold-out temporary row leaves a gap, so the whole array counts).
        setInterfaceEvents(
            interfaceId = shopInterface,
            component = mainStockComponent,
            range = 0..currentShop.items.size * gg.rsmod.game.tools.importer.ShopWindowScriptTool.CHILDREN_PER_ROW,
            setting = gg.rsmod.game.model.shop.Shop.STOCK_EVENTS,
        )

        // Enable interface events for free sample items if any
        if (currentShop.sampleItems.filterNotNull().isNotEmpty()) {
            setInterfaceEvents(
                interfaceId = shopInterface,
                component = freeStockComponent,
                range = 0..currentShop.sampleItems.filterNotNull().size * 4,
                setting = 1150,
            )
        }

        // Set the shop name in the interface; a point shop shows the player's balance with it (N275) and says it in the chat.
        setComponentText(interfaceId = shopInterface, component = 20, text = currentShop.name)
        (currentShop.currency as? gg.rsmod.plugins.content.mechanics.shops.PointCurrency)?.let { points ->
            points.showBalance(this, currentShop)
            message(points.balanceMessage(this))
        }
        // Keep the inventory/sell control synchronized with the shop being opened.
        // The previous state leaked from a prior general store into specialist shops.
        val acceptsPlayerItems = currentShop.purchasePolicy != PurchasePolicy.BUY_NONE
        setComponentHidden(interfaceId = shopInterface, component = 19, hidden = !acceptsPlayerItems)
        // Prev page / Page n / m / Next page row: shown only for a shop that is a page of a ShopPageGroups group.
        gg.rsmod.plugins.content.mechanics.shops.ShopPageGroups.render(this, currentShop)
    }
}

/**
 * Opens a shop interface for the player.
 *
 * @param shop The name of the shop to open.
 * @param points If true, the shop is a points shop and will not display item prices.
 */
fun Player.openShop(
    shop: String,
    points: Boolean = false,
) {
    val found = world.getShop(shop)
    if (found == null) {
        // Log a warning message if the shop does not exist
        World.logger.warn { "Player \"$username\" is unable to open shop \"$shop\" as it does not exist." }
        return
    }
    openShop(found, points)
}

fun Player.transformObject(
    objectId: Int,
    currentX: Int,
    currentZ: Int,
    currentRotation: Int,
    newObjectIdParam: Int,
    nextXParam: Int,
    nextZParam: Int,
    newRotationParam: Int,
    waitTimeParam: Int,
) {
    var waitTime = waitTimeParam
    var newObjectId = newObjectIdParam
    var nextX = nextXParam
    var nextZ = nextZParam
    var newRotation = newRotationParam

    if (newRotation == -1) newRotation = currentRotation
    if (newObjectId == -1) newObjectId = objectId
    if (nextX == -1) nextX = currentX
    if (nextZ == -1) nextZ = currentZ
    if (waitTime == -1) waitTime = 2

    val oldObject =
        DynamicObject(id = objectId, type = 0, rot = currentRotation, tile = Tile(x = currentX, z = currentZ, height = tile.height))

    lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        val newObject = DynamicObject(id = newObjectId, type = 0, rot = newRotation, tile = Tile(x = nextX, z = nextZ, height = tile.height))
        world.remove(oldObject)
        world.spawn(newObject)
        wait(waitTime)
        world.remove(newObject)
        world.spawn(oldObject)
    }
}

fun Player.handleTemporaryDoor(
    obj: DynamicObject,
    moveObjX: Int,
    moveObjZ: Int,
    newDoorId: Int,
    newRotation: Int,
    movePlayerX: Int,
    movePlayerZ: Int,
    waitTime: Int,
) {
    val moveX = if (moveObjX == -1) obj.tile.x else moveObjX
    // Was obj.tile.x (audit 2026-10-03): the open door of a caller that leaves the z out stood on a wrong tile.
    val moveZ = if (moveObjZ == -1) obj.tile.z else moveObjZ
    val nextDoorId = if (newDoorId == -1) obj.id else newDoorId
    val rotation = if (newRotation == -1) obj.rot else newRotation
    val wait = if (waitTime == -1) 2 else waitTime
    lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        world.remove(obj)
        val openDoor = DynamicObject(id = nextDoorId, type = 0, rot = newRotation, tile = Tile(x = moveX, z = moveZ, height = obj.tile.height))
        playSound(Sfx.DOOR_OPEN)
        world.spawn(openDoor)
        if (movePlayerX != -1 || movePlayerZ != -1) {
            // Owner hard rule E17: the walk to the door with collision first, then the one step through (never a collision-free
            // line from wherever the click left the player).
            gg.rsmod.plugins.content.skills.agility.doorStepFrom(this, this@handleTemporaryDoor, Tile(x = movePlayerX, z = movePlayerZ, height = tile.height))
        }
        wait(wait)
        world.remove(openDoor)
        world.spawn(obj)
        playSound(Sfx.DOOR_CLOSE)
    }
}

/**
 * Used primarily for firemaking, and finding the next available tile
 * for the player to walk to. Another use-case I found was for bird nests
 * from woodcutting
 */
fun Player.findWesternTile(): Tile {
    return listOf(
        Direction.WEST,
        Direction.EAST,
        Direction.SOUTH,
        Direction.NORTH,
    ).firstNotNullOfOrNull { direction ->
        if (world.collision.isBlocked(tile, direction, false)) {
            null
        } else {
            tile.step(direction, 1).takeUnless(world.collision::isClipped)
        }
    } ?: tile
}

fun Player.message(
    message: String,
    type: ChatMessageType = ChatMessageType.GAME_MESSAGE,
    username: String? = null,
) {
    // A Check / Inspect item option in progress shows its lines in the item dialogue instead (ItemActionGuard).
    if (type == ChatMessageType.GAME_MESSAGE && attr.has(gg.rsmod.plugins.content.items.ItemActionGuard.STATUS_CAPTURE)) {
        (attr[gg.rsmod.plugins.content.items.ItemActionGuard.STATUS_CAPTURE] as? MutableList<String>)?.let {
            it += message
            return
        }
    }
    write(MessageGameMessage(type = type.id, message = message, username = username))
}

fun Player.filterableMessage(message: String) {
    write(MessageGameMessage(type = ChatMessageType.FILTERED.id, message = message, username = null))
}

fun Player.runClientScript(
    id: Int,
    vararg args: Any,
) {
    write(RunClientScriptMessage(id, *args))
}

fun Player.runClientScriptReversed(
    id: Int,
    vararg args: Any,
) {
    val reversedArgs = args.reversedArray()
    write(RunClientScriptMessage(id, *reversedArgs))
}

fun Player.focusTab(tab: Int) {
    runClientScript(115, tab)
}

fun Player.unlockIComponentOptionSlots(
    interfaceId: Int,
    component: Int,
    fromSlot: Int,
    toSlot: Int,
    vararg optionSlots: Int,
) {
    var settingsHash = 0
    for (slot in optionSlots) {
        settingsHash = settingsHash or (2 shl slot)
    }
    setInterfaceEvents(interfaceId, component, fromSlot..toSlot, settingsHash)
}

fun Player.setInterfaceEvents(
    interfaceId: Int,
    component: Int,
    range: IntRange,
    setting: Int,
) {
    write(
        IfSetEventsMessage(
            hash = ((interfaceId shl 16) or component),
            fromChild = range.first,
            toChild = range.last,
            setting = setting,
        ),
    )
}

fun Player.setComponentText(
    interfaceId: Int,
    component: Int,
    text: String,
) {
    write(IfSetTextMessage(interfaceId, component, text))
}

fun Player.setVarcString(
    id: Int,
    text: String,
) {
    write(VarcStringMessage(id, text))
}

fun Player.setComponentHidden(
    interfaceId: Int,
    component: Int,
    hidden: Boolean,
) {
    write(IfSetHideMessage(hash = ((interfaceId shl 16) or component), hidden = hidden))
}

/** Moves a component inside its parent (the client keeps the position until the interface is reopened). */
fun Player.setComponentPosition(
    interfaceId: Int,
    component: Int,
    x: Int,
    y: Int,
) {
    write(gg.rsmod.game.message.impl.IfSetPositionMessage(hash = ((interfaceId shl 16) or component), x = x, y = y))
}

fun Player.setComponentSprite(
    interfaceId: Int,
    component: Int,
    sprite: Int,
) {
    write(IfSetSpriteMessage(hash = ((interfaceId shl 16) or component), sprite = sprite))
}

fun Player.setComponentItem(
    interfaceId: Int,
    component: Int,
    item: Int,
    amountOrZoom: Int,
) {
    write(IfSetObjectMessage(hash = ((interfaceId shl 16) or component), item = item, amount = amountOrZoom))
}

/** Clientscript 5442 (int component, string opbase) = gg.rsmod.game.tools.importer.OpBaseScriptImportTool.SCRIPT. */
const val OPBASE_SCRIPT = 5442

/**
 * HERCONTROLE-COX 08 (nachtrun 01-12): [setComponentItem] for a clickable item slot - also names the item behind its options
 * like OSRS ("Withdraw-1 <col=ff9040>Item"); the 667 client only shows the component's opbase, never the drawn item's name.
 */
fun Player.setComponentItemNamed(
    interfaceId: Int,
    component: Int,
    item: Int,
    amount: Int,
) {
    setComponentItem(interfaceId, component, item, amount)
    val def = world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, item) ?: return
    // RAID-REWARDS-OPTIES: a banknote has no name of its own in the cache (the client copies the item's), so take the linked item's.
    val named = if (def.name.isBlank() && def.noted) world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, def.noteLinkId) ?: def else def
    val name = named.name
    runClientScript(OPBASE_SCRIPT, (interfaceId shl 16) or component, "<col=ff9040>$name")
}

fun Player.setComponentNpcHead(
    interfaceId: Int,
    component: Int,
    npc: Int,
) {
    write(IfSetNpcHeadMessage(hash = ((interfaceId shl 16) or component), npc = npc))
    // A4: an npc dialogue head always gets its camera and position (2009scape sends both with every npc dialogue) - the
    // cache values, or for an OSRS pet head bigger than the dialogue the zoom/position that keeps it inside
    // (NpcChatheadFit). Always both: a dialogue re-opened on the same interface keeps the previous head's move.
    if (NpcChatheadFit.isDialogueHead(interfaceId, component)) {
        NpcChatheadFit.send(this, NpcChatheadFit.DIALOGUE, interfaceId, component, npc, resetPosition = true)
    }
}

fun Player.setComponentPlayerHead(
    interfaceId: Int,
    component: Int,
) {
    write(IfSetPlayerHeadMessage(hash = ((interfaceId shl 16) or component)))
}

fun Player.setComponentAnim(
    interfaceId: Int,
    component: Int,
    anim: Int,
) {
    write(IfSetAnimMessage(hash = ((interfaceId shl 16) or component), anim = anim))
}

/**
 * Use this method to open an interface id on top of an [InterfaceDestination]. This
 * method should always be preferred over
 *
 * ```
 * openInterface(parent: Int, child: Int, component: Int, type: Int, isMainComponent: Boolean)
 * ```
 *
 * as it holds logic that must be handled for certain [InterfaceDestination]s.
 */
fun Player.openInterface(
    interfaceId: Int,
    dest: InterfaceDestination,
    fullscreen: Boolean = false,
) {
    val displayMode = if (!fullscreen) interfaces.displayMode else DisplayMode.FULLSCREEN
    val child = getChildId(dest, displayMode)
    val parent = getDisplayComponentId(displayMode)
    if (displayMode == DisplayMode.FULLSCREEN) {
        openOverlayInterface(displayMode)
    }
    openInterface(
        parent,
        child,
        interfaceId,
        if (dest.clickThrough) 1 else 0,
        isModal = dest == InterfaceDestination.MAIN_SCREEN || dest == InterfaceDestination.MAIN_SCREEN_FULL,
    )
    // RCV-012 B5: mounting a side inventory over the tab area (bank, shop, GE, trade, duel, price checker, equipment
    // stats, BoB) makes the client redraw the tab strip with the cache's baked flags - re-arm at this one shared point.
    if (dest == InterfaceDestination.TAB_AREA) {
        GameframeRebuild.rearm(this)
    }
    PaneMountHooks.afterMount(this, interfaceId)
}

/**
 * Handles opening of fullscreen interfaces.
 * Example: World Map
 */
fun Player.openFullscreenInterface(interfaceId: Int) {
    interfaces.open(0, 0, interfaceId)
    write(IfOpenTopMessage(interfaceId, 0))
    GameframeRebuild.rearm(this)
}

fun Player.closeFullscreenInterface() {
    val display = if (interfaces.displayMode.isResizable()) 746 else 548
    write(IfOpenTopMessage(display, 2))
    // RCV-010 A4: the restored top level comes back with the cache's baked tab-strip flags.
    GameframeRebuild.rearm(this)
}

/**
 * Use this method to open an interface id on top of an [InterfaceDestination]. This
 * method should always be preferred over
 *
 * ```
 * openInterface(parent: Int, child: Int, component: Int, type: Int, isMainComponent: Boolean)
 * ```
 *
 * as it holds logic that must be handled for certain [InterfaceDestination]s.
 */
fun Player.openChatboxInterface(
    interfaceId: Int,
    child: Int,
    dest: InterfaceDestination,
    fullscreen: Boolean = false,
) {
    val displayMode = if (!fullscreen) interfaces.displayMode else DisplayMode.FULLSCREEN
    val parent = dest.interfaceId
    if (displayMode == DisplayMode.FULLSCREEN) {
        openOverlayInterface(displayMode)
    }
    openInterface(
        parent,
        child,
        interfaceId,
        if (dest.clickThrough) 1 else 0,
        isModal = dest == InterfaceDestination.MAIN_SCREEN,
    )
}

/**
 * Use this method to "re-open" an [InterfaceDestination]. This method should always
 * be preferred over
 *
 * ```
 * openInterface(parent: Int, child: Int, interfaceId: Int, type: Int, mainInterface: Boolean)
 * ````
 *
 * as it holds logic that must be handled for certain [InterfaceDestination]s.
 */
fun Player.openInterface(
    dest: InterfaceDestination,
    autoClose: Boolean = false,
) {
    val displayMode = if (!autoClose) interfaces.displayMode else DisplayMode.FULLSCREEN
    val child = getChildId(dest, displayMode)
    val parent = getDisplayComponentId(displayMode)
    if (displayMode == DisplayMode.FULLSCREEN) {
        openOverlayInterface(displayMode)
    }
    openInterface(
        parent,
        child,
        dest.interfaceId,
        if (dest.clickThrough) 1 else 0,
        isModal = dest == InterfaceDestination.MAIN_SCREEN,
    )
    // ROOT_CAUSES #143: a re-mounted tab comes up without its server-set events (the client drops them on close/re-open);
    // the same post-mount hooks as the overload above re-send them (inventory item ops, combat style buttons).
    PaneMountHooks.afterMount(this, dest.interfaceId)
}

fun Player.openInterface(
    parent: Int,
    child: Int,
    interfaceId: Int,
    type: Int = 0,
    isModal: Boolean = false,
) {
    if (isModal) {
        gg.rsmod.game.model.interf.OpenWindowRule.beforeOpen(this, interfaceId)
        val replacedHash = interfaces.openModal(parent, child, interfaceId)
        if (replacedHash != -1) {
            write(IfCloseSubMessage(replacedHash))
        }
    } else {
        interfaces.open(parent, child, interfaceId)
    }
    write(IfOpenSubMessage(parent, child, interfaceId, type))
}

fun Player.closeInterface(interfaceId: Int) {
    val hash = interfaces.close(interfaceId)
    if (hash != -1) {
        write(IfCloseSubMessage(hash))
    }
}

/**
 * Closes the exact type-0 destination tracked by [InterfaceSet]. The client's CLOSE_MODAL
 * packet has no interface id and locally removes every type-0 sub-interface; mirroring the
 * destination hash prevents an old fixed/resizable entry from surviving as an invisible menu.
 */
fun Player.closeModalInterface() {
    val hash = interfaces.closeModal()
    if (hash != -1) {
        write(IfCloseSubMessage(hash))
    }
}

fun Player.closeInterface(dest: InterfaceDestination) {
    val displayMode = interfaces.displayMode
    val child = getChildId(dest, displayMode)
    val parent = getDisplayComponentId(displayMode)
    val hash = interfaces.close(parent, child)
    if (hash != -1) {
        write(IfCloseSubMessage((parent shl 16) or child))
        // RCV-012 B5: restoring the tab area (any modal close, bank/shop/GE/duel/BoB exit) redraws the tab strip too.
        if (dest == InterfaceDestination.TAB_AREA) {
            GameframeRebuild.rearm(this)
        }
    }
}

fun Player.closeMainInterface() {
    closeInterface(InterfaceDestination.MAIN_SCREEN)
    closeInterface(InterfaceDestination.MAIN_SCREEN_FULL)
    closeInterface(InterfaceDestination.MAIN_SCREEN_OVERLAY)
}

fun Player.closeComponent(
    parent: Int,
    child: Int,
) {
    interfaces.close(parent, child)
    write(IfCloseSubMessage((parent shl 16) or child))
}

fun Player.closeInputDialog() {
    runClientScript(101)
}

fun Player.getInterfaceAt(dest: InterfaceDestination): Int {
    val displayMode = interfaces.displayMode
    val child = getChildId(dest, displayMode)
    val parent = getDisplayComponentId(displayMode)
    return interfaces.getInterfaceAt(parent, child)
}

fun Player.isInterfaceVisible(interfaceId: Int): Boolean = interfaces.isVisible(interfaceId)

/** Panes without an interface of their own that minigames mount their overlays in (Pest Control, GWD, Barrows, ...). */
private val OVERLAY_PANES = listOf(
    InterfaceDestination.PVP_OVERLAY,
    InterfaceDestination.MAIN_SCREEN_OVERLAY,
    InterfaceDestination.COLLECTION_NOTIFICATION,
)

fun Player.toggleDisplayInterface(newMode: DisplayMode) {
    if (interfaces.displayMode != newMode) {
        // Owner 2026-10-11 (tab audit): the loop below re-opens only panes with an interface of their own, so a minigame's
        // overlay (Pest Control, GWD kill count, Barrows, Fight Caves, clan wars, duel) vanished after a window-mode switch
        // until the player left and came back. Remember them here and mount them again in the new gameframe.
        val overlays = OVERLAY_PANES.mapNotNull { pane -> getInterfaceAt(pane).takeIf { it != -1 }?.let { pane to it } }
        // CLAN-OF-FC-WEG/10 (testclient 10-12): the chat-channel tab may hold the CoX party tab instead of the Friends Chat (1109);
        // the loop below put 1109 back, empty ('not in a channel'), and the party tab was gone until the player left the raid.
        val chatChannelTab = getInterfaceAt(InterfaceDestination.FRIEND_CHAT_TAB)
        val previousParent = getDisplayComponentId(interfaces.displayMode)
        // Owner A1 2026-10-11 "zoom gone after a window-mode switch": IF_OPENTOP does NOT discard sub-interfaces in the 667
        // client (ServerConnectionReader IF_OPENTOP only sets the top level), so the Graphics Options window (742, the switch
        // is clicked there) stayed behind as an invisible MODAL under the old gameframe and blocked the wheel zoom
        // (InterfaceManager.hasSceneModalSubInterface) until the window was opened and closed again. Darkan
        // (InterfaceManager.switchDisplayModes) closes the open subs in the client first (removeSub -> IF_CLOSESUB), sets the
        // new top level and opens them again, the central one included. Closed here: the MODAL (type 0) ones - the main
        // screen destinations and the tracked modal. Tabs and the chatbox pane are overlays and are re-mounted below; closing
        // the chatbox pane would also close a running dialogue nested in it.
        val oldMode = interfaces.displayMode
        val modal = interfaces.getModal()
        val modalHash = interfaces.getModalHash()
        val mainScreen = (previousParent shl 16) or getChildId(InterfaceDestination.MAIN_SCREEN, oldMode)
        val modalSlots = setOf(mainScreen, (previousParent shl 16) or getChildId(InterfaceDestination.MAIN_SCREEN_FULL, oldMode))
        interfaces.hashesOn(previousParent)
            .filter { hash -> hash in modalSlots || hash == modalHash }
            .forEach { hash -> write(IfCloseSubMessage(hash)) }
        // A full-screen top level (the fixed-mode store, world map, canoe map; openFullscreenInterface keeps it at 0:0) is replaced
        // by the new gameframe in the client, but stayed "open" here: the store then refused to open again (StoreUi.isOpen) until a
        // relog (night run 2026-10-11, store open in fixed mode -> switch to resizable). Close it here too, with its close hooks.
        if (interfaces.getInterfaceAt(0, 0) != -1) interfaces.close(0, 0)
        interfaces.displayMode = newMode

        openOverlayInterface(newMode)
        // IF_OPENTOP discards every sub-interface under the previous gameframe in the client.
        // Remove the same parent from server bookkeeping after the new top level is active. A
        // modal close hook can therefore restore any required tab on the new display mode.
        interfaces.clearDisplay(previousParent)
        InterfaceDestination.values.filter { pane -> pane.interfaceId != -1 }.forEach { pane ->
            val keep = chatChannelTab.takeIf { pane == InterfaceDestination.FRIEND_CHAT_TAB && it != -1 }
            openInterface(keep ?: spellbookInterfaceId(pane), pane)
        }
        if (getInterfaceAt(InterfaceDestination.FRIEND_CHAT_TAB) == InterfaceDestination.FRIEND_CHAT_TAB.interfaceId) {
            gg.rsmod.plugins.content.inter.friends.FriendsChatTab.reopened(this)
        }
        overlays.forEach { (pane, interfaceId) -> openInterface(interfaceId, pane) }
        // Darkan re-sends the central sub too: the Graphics Options window stays open in the new mode. Only that window -
        // other main-screen modals (bank, shops) need their own open logic and stay closed (their close hook already ran).
        if (modal == GRAPHICS_OPTIONS_INTERFACE && modalHash == mainScreen) {
            openInterface(interfaceId = modal, dest = InterfaceDestination.MAIN_SCREEN)
        }
    }
}

/** Graphics Options (Settings tab -> monitor icon): fixed / resizable / fullscreen are switched from here. */
private const val GRAPHICS_OPTIONS_INTERFACE = 742

fun Player.openOverlayInterface(displayMode: DisplayMode) {
    val component = getDisplayComponentId(displayMode)
    interfaces.setVisible(parent = getDisplayComponentId(displayMode), child = 0, visible = true)
    write(IfOpenTopMessage(component, 1))
    GameframeRebuild.rearm(this)
}

fun Player.sendItemContainer(
    key: Int,
    items: Array<Item?>,
) {
    write(UpdateInvFullMessage(containerKey = key, items = items, invother = false))
}

fun Player.sendItemContainer(
    key: Int,
    container: ItemContainer,
) = sendItemContainer(key, container.rawItems)

/**
 * Sends a container type referred to as 'invother' in CS2, which is used for displaying a second container with
 * the same container key. An example of this is the trade accept screen, where the list of items being traded is stored
 * in container 90 for both the player's container, and the partner's container. A container becomes 'invother' when it's
 * component hash is less than -70000, which internally translates the container key to (key + 32768). We can achieve this by either
 * sending a component hash of less than -70000, or by setting the key ourselves. I feel like the latter makes more sense.
 *
 * Special thanks to Polar for explaining this concept to me.
 *
 * https://github.com/RuneStar/cs2-scripts/blob/a144f1dceb84c3efa2f9e90648419a11ee48e7a2/scripts/script768.cs2
 *
 *
 * -- Note* Alycia
 * It appears that 667 has a new way of doing this, and that is by sending a byte in the packet
 * to flag if the inventory/container is an "invother". More research into this would provide
 * better documentation, but I assume this is pretty self-explanatory with regard to the above note.
 *
 */
fun Player.sendItemContainerOther(
    key: Int,
    container: ItemContainer,
) {
    write(UpdateInvFullMessage(containerKey = key, items = container.rawItems, invother = true))
}

fun Player.sendRunEnergy(energy: Int) {
    write(UpdateRunEnergyMessage(energy))
}

/**
 * [amount] coins out of the backpack for a service, with the sound of every shop purchase. SPELER-20270102-35 (owner: "pay saniboch geen
 * geluid zijne r meer npcs met zelfde issue"): some eighty npcs, boats, gates and quest payments took their coins in silence.
 */
fun Player.takeCoins(
    amount: Int,
    assureFullRemoval: Boolean = false,
): gg.rsmod.game.model.container.ItemTransaction {
    val paid = inventory.remove(gg.rsmod.plugins.api.cfg.Items.COINS_995, amount, assureFullRemoval)
    if (paid.hasSucceeded() && paid.completed > 0) playSound(gg.rsmod.plugins.api.cfg.Sfx.COINS_JINGLE_1)
    return paid
}

fun Player.playSound(
    id: Int,
    volume: Int = 255,
    delay: Int = 0,
    rate: Int = 256,
    loops: Int = 1,
) {
    // The caller (first frame outside this file) tells which feature sent it (owner 2026-09-28: sound issues).
    gg.rsmod.game.model.AvTrace.log {
        val caller = Throwable().stackTrace.firstOrNull { !it.fileName.orEmpty().startsWith("PlayerExt") }?.let { "${it.fileName}:${it.lineNumber}" }
        "sound player=$username id=$id loops=$loops delay=$delay volume=$volume rate=$rate cycle=${world.currentCycle} from=$caller"
    }
    gg.rsmod.game.model.Trace.noteSound("p:$username", world.currentCycle)
    if (gg.rsmod.game.model.AvTrace.enabled && !world.soundExists(id)) {
        gg.rsmod.game.model.AvTrace.log { "PROBLEM sound id=$id sent to $username does not exist in the cache (synth 4 / vorbis 14) - silent" }
    }
    gg.rsmod.game.model.GearTrace.event("SYNTH_SOUND_PACKET", this) {
        "id=$id loops=$loops delay=$delay volume=$volume rate=$rate"
    }
    write(SynthSoundMessage(sound = id, loops = loops, delay = delay, volume = volume, rate = rate))
}

/**
 * Jingles (quest completion, level up, slayer task) go out as [MusicEffectMessage] / ServerProt.MIDI_JINGLE.
 * The client gates these on `ClientOptions.musicVolume`, not on the sound-effects volume
 * (`SoundManager.playMidiJingle` returns early when `musicVolume * volume >> 8 == 0`), so with the music
 * slider muted every jingle is silent while ordinary synth sounds still play. This trace lets a live test
 * tell "the server never sent it" apart from "the client dropped it" (owner 2026-09-20: "i hear no quest
 * complete sound and a level up skill sound").
 */
fun Player.playJingle(
    id: Int,
    volume: Int = 255,
) {
    gg.rsmod.game.model.AvTrace.log { "jingle player index=$index id=$id volume=$volume" }
    write(MusicEffectMessage(id = id, volume = volume))
}

/**
 * Sends a [MidiSongMessage] to the [Player] based on the provided [id]. The player's music tab
 * interface is also updated using the provided [name]. The player's currently playing song varbit
 * is also updated.
 *
 * @param id: The ID of the song to be played
 * @param name: The name of the song to be played
 */
fun Player.playSong(
    id: Int,
    name: String = "",
) {
    setComponentText(interfaceId = 187, component = 4, text = name)
    gg.rsmod.game.model.AvTrace.log { "song player=$username id=$id name='$name' at=${tile.x},${tile.z} region=${tile.regionId}" }
    write(MidiSongMessage(10, id, 255))

    val index =
        world.definitions
            .get(EnumDef::class.java, 1351)
            .getKeyForValue(id)
    setVarbit(Varbits.CURRENT_SONG_INDEX, index)
}

/** SETTINGS-OSRS-ALLSETTINGS: All Settings > Audio "Music unlock message" (OSRS id 33); unset = on (OSRS default). */
val MUSIC_UNLOCK_MESSAGE = AttributeKey<Boolean>(persistenceKey = "music_unlock_message")

/**
 * Unlocks a song for the player based on trackIndex and writes a message to the player's chat window.
 *
 * @param trackIndex: The index used to identify the song the cache
 * @param sendMessage: Whether to send a message to the [Player] when this song is unlocked
 */
fun Player.unlockSong(
    trackIndex: Int,
    sendMessage: Boolean = true,
) {
    val musicTrack =
        world
            .getService(
                RegionMusicService::class.java,
            )!!
            .musicTrackList
            .first { trackIndex == it.index }
    // N462: no unlock varp (667 unused range 864-895, OSRS imports above 1023) - the track still plays.
    if (musicTrack.varp < 0) return

    val bitNum = musicTrack.bitNum
    val oldValue = getVarp(musicTrack.varp)

    // Return if the player has already unlocked this song
    if (oldValue shr bitNum and 1 == 1) {
        return
    }

    val newValue = (1 shl bitNum) + oldValue
    setVarp(musicTrack.varp, newValue)

    val trackName = world.definitions.get(EnumDef::class.java, 1345).getString(trackIndex)
    if (sendMessage && attr[MUSIC_UNLOCK_MESSAGE] != false) {
        message(
            "<col=ff0000>You have unlocked a new music track: $trackName",
            ChatMessageType
                .GAME_MESSAGE,
        )
    }
}

/**
 * Add a song to the [Player]s playlist based off of the interface slot that was interacte with.
 * If the interface slot is odd that means that the "+" button was clicked, not right-click add song.
 * Song indices are stored in varbits 7081 - 7092
 *
 * @param interfaceSlot: The slot number of the interface that was clicked
 */
fun Player.addSongToPlaylist(interfaceSlot: Int) {
    var slot = interfaceSlot
    if (slot % 2 != 0) slot -= 1

    val trackIndex = slot / 2
    val playlistVarbit = (Varbits.PLAYLIST_SLOT_1..Varbits.PLAYLIST_SLOT_12).first { getVarbit(it) == 32767 }
    setVarbit(playlistVarbit, trackIndex)
}

/**
 * Remove a song from the [Player]s play based on the interface slot in either the main track list.
 * If [fromTrackList] is true, we need to figure out which varbit that song is in, otherwise we can just
 * use [interfaceSlot] to determine the varbit we need to remove. All songs in the following varbits are
 * moved back into the previous varbit.
 *
 * @param interfaceSlot: The slot number of the interface that was clicked
 * @param fromTrackList: Whether the clicked slot was on the main track list or on the playlist interface
 */
fun Player.removeSongFromPlaylist(
    interfaceSlot: Int,
    fromTrackList: Boolean = false,
) {
    var playlistSlot = interfaceSlot

    if (fromTrackList) {
        if (playlistSlot % 2 != 0) playlistSlot -= 1
        playlistSlot /= 2
        playlistSlot =
            (Varbits.PLAYLIST_SLOT_1..Varbits.PLAYLIST_SLOT_12).indexOfFirst {
                getVarbit(it) == playlistSlot
            }
    } else {
        if (playlistSlot > 11) playlistSlot -= 12
    }
    (playlistSlot..11).forEach {
        if (it == 11) {
            setVarbit(Varbits.PLAYLIST_SLOT_1 + it, -1)
            return@forEach
        }
        setVarbit(Varbits.PLAYLIST_SLOT_1 + it, getVarbit(Varbits.PLAYLIST_SLOT_1 + it + 1))
    }
}

/**
 * Sets all the [Player]s playlist varbits to -1 (Underflows to 32767)
 */
fun Player.clearPlaylist() {
    (Varbits.PLAYLIST_SLOT_1..Varbits.PLAYLIST_SLOT_12).forEach {
        setVarbit(it, -1)
    }
}

/**
 * Flips the [Player]s playlist varbit to 0 or 1
 */
fun Player.togglePlaylist() {
    setVarbit(Varbits.TOGGLE_PLAYLIST, getVarbit(Varbits.TOGGLE_PLAYLIST) + 1) // value of 2 overflows back to 0
}

/**
 * Flips the [Player]s playlist shuffle varbit to 0 or 1
 */
fun Player.togglePlaylistShuffle() {
    // value of 2 overflows back to 0
    setVarbit(Varbits.TOGGLE_PLAYLIST_SHUFFLE, getVarbit(Varbits.TOGGLE_PLAYLIST_SHUFFLE) + 1)
}

fun Player.getVarp(id: Int): Int = varps.getState(id)

fun Player.setVarp(
    id: Int,
    value: Int,
) {
    varps.setState(id, value)
}

fun Player.toggleVarp(id: Int) {
    varps.setState(id, varps.getState(id) xor 1)
}

fun Player.syncVarp(id: Int) {
    setVarp(id, getVarp(id))
}

fun Player.getVarbit(id: Int): Int {
    val def = world.definitions.get(VarbitDef::class.java, id)
    return varps.getBit(def.varp, def.startBit, def.endBit)
}

fun Player.setVarbit(
    id: Int,
    value: Int,
) {
    val def = world.definitions.get(VarbitDef::class.java, id)
    varps.setBit(def.varp, def.startBit, def.endBit, value)
}

fun Player.setVarc(
    id: Int,
    value: Int,
) {
    val message =
        // RCV-012: the small packet carries the VALUE as one byte, so the choice depends on the value (Novite
        // DefaultGameEncoder.sendGlobalConfig); choosing by id truncated any low-id varc holding a larger value.
        if (value in Byte.MIN_VALUE..Byte.MAX_VALUE) VarcSmallMessage(id, value) else VarcLargeMessage(id, value)
    write(message)
    varcs[id] = value
}

fun Player.getVarc(id: Int): Int {
    return varcs[id]
}

/**
 * Write a varbit message to the player's client without actually modifying
 * its varp value in [Player.varps].
 */
fun Player.sendTempVarbit(
    id: Int,
    value: Int,
) {
    val def = world.definitions.get(VarbitDef::class.java, id)
    val state = BitManipulation.setBit(varps.getState(def.varp), def.startBit, def.endBit, value)
    val message =
        if (state in -Byte.MAX_VALUE..Byte.MAX_VALUE) {
            VarpSmallMessage(def.varp, state)
        } else {
            VarpLargeMessage(
                def.varp,
                state,
            )
        }
    write(message)
}

fun Player.toggleVarbit(id: Int) {
    val def = world.definitions.get(VarbitDef::class.java, id)
    varps.setBit(def.varp, def.startBit, def.endBit, getVarbit(id) xor 1)
}

fun Player.setMapFlag(
    x: Int,
    z: Int,
) {
    write(SetMapFlagMessage(x, z))
}

fun Player.clearMapFlag() {
    setMapFlag(255, 255)
}

fun Player.setMinimapState(state: Int) {
    write(MinimapToggleMessage(state))
}

fun Player.sendOption(
    option: String,
    id: Int,
    leftClick: Boolean = false,
) {
    check(id in 1..options.size) { "Option id must range from [1-${options.size}]" }
    val index = id - 1
    options[index] = option
    write(SetOpPlayerMessage(option, index, leftClick, -1))
}

/**
 * Checks if the player has an option with the name [option] (case-sensitive).
 */
fun Player.hasOption(
    option: String,
    id: Int = -1,
): Boolean {
    check(id == -1 || id in 1..options.size) { "Option id must range from [1-${options.size}]" }
    return if (id != -1) options.any { it == option } else options[id - 1] == option
}

/**
 * Removes the option with [id] from this player.
 */
fun Player.removeOption(id: Int) {
    check(id in 1..options.size) { "Option id must range from [1-${options.size}]" }
    val index = id - 1
    write(SetOpPlayerMessage("null", index, false, -1))
    options[index] = null
}

fun Player.getStorageBit(
    storage: BitStorage,
    bits: StorageBits,
): Int = storage.get(this, bits)

fun Player.hasStorageBit(
    storage: BitStorage,
    bits: StorageBits,
): Boolean = storage.get(this, bits) != 0

fun Player.setStorageBit(
    storage: BitStorage,
    bits: StorageBits,
    value: Int,
) {
    storage.set(this, bits, value)
}

fun Player.toggleStorageBit(
    storage: BitStorage,
    bits: StorageBits,
) {
    storage.set(this, bits, storage.get(this, bits) xor 1)
}

fun Player.heal(
    amount: Int,
    capValue: Int = 0,
) {
    // Smoke ancient sceptre: 20 % less healing for 6 seconds after smoke spell damage while poisoned (AncientSceptres).
    val healed =
        if (timers.has(gg.rsmod.game.model.timer.SMOKE_SCEPTRE_HEAL_REDUCTION_TIMER)) {
            kotlin.math.floor(amount * gg.rsmod.plugins.content.items.osrs.AncientSceptres.SMOKE_HEAL_MULTIPLIER).toInt()
        } else {
            amount
        }
    val before = getCurrentLifepoints()
    alterLifepoints(value = healed, capValue = capValue)
    // RUNELITE-PLUGINS-12/10 PvP Performance Tracker "HP healed": what really came back (not past the cap).
    gg.rsmod.plugins.content.mechanics.hud.PvpPerformance.healed(this, getCurrentLifepoints() - before)
}

fun Player.restorePrayer(
    amount: Int,
    capValue: Int = 0,
) {
    alterPrayerPoints(value = amount, capValue = capValue)
}

fun Player.hasSpellbook(book: Spellbook): Boolean = getVarbit(Varbits.SPELLBOOK) == book.id

fun Player.getSpellbook(): Spellbook = Spellbook.values.first { getVarbit(Varbits.SPELLBOOK) == it.id }

/**
 * Varbit 357 (varp 439 bits 0-1) is the 667 client's own spellbook value: CS2 1121 (the spellbook's onVarTransmit) reads it
 * to pick the autocast highlight components (0 = 192:30/29, 1 = 193:50/49). Only [Varbits.SPELLBOOK] used to be set, so an
 * Ancient Magicks autocast worked but was never highlighted (owner 2026-09-19).
 */
const val CLIENT_SPELLBOOK_VARBIT = 357

fun Player.setSpellbook(book: Spellbook) {
    setVarbit(Varbits.SPELLBOOK, book.id)
    setVarbit(CLIENT_SPELLBOOK_VARBIT, book.id)
}

fun Player.getWeaponType(): Int = attr[LAST_KNOWN_WEAPON_TYPE] ?: 0

fun Player.getMaximumMakeQuantity(): Int = getVarbit(Varbits.MAKE_MAX_QUANTITY)

fun Player.getMakeQuantity(): Int = getVarbit(Varbits.MAKE_QUANTITY)

fun Player.getAttackStyle(): Int = getVarp(Varps.ATTACK_STYLE)

fun Player.hasWeaponType(
    type: WeaponType,
    vararg others: WeaponType,
): Boolean = getWeaponType() == type.id || others.isNotEmpty() && getWeaponType() in others.map { it.id }

fun Player.hasEquipped(
    slot: EquipmentType,
    vararg items: Int,
): Boolean {
    check(items.isNotEmpty()) { "Items shouldn't be empty." }
    return items.any { equipment.hasAt(slot.id, it) }
}

fun Player.hasEquipped(items: IntArray) = items.all { equipment.contains(it) }

fun Player.hasEquippedWithName(nameKeywords: Array<String>): Boolean {
    return EquipmentType.values.any { slot ->
        val item = getEquipment(slot)
        item?.let { itemName ->
            nameKeywords.any { keyword -> itemName.getName(world.definitions).contains(keyword, ignoreCase = true) }
        } ?: false
    }
}

fun Player.getEquipment(slot: EquipmentType): Item? = equipment[slot.id]

fun Player.setSkullIcon(icon: SkullIcon) {
    skullIcon = icon.id
    addBlock(UpdateBlockType.APPEARANCE)
}

fun Player.skull(
    icon: SkullIcon,
    durationCycles: Int,
) {
    check(icon != SkullIcon.NONE)
    setSkullIcon(icon)
    timers[SKULL_ICON_DURATION_TIMER] = durationCycles
}

fun Player.hasSkullIcon(icon: SkullIcon): Boolean = skullIcon == icon.id

fun Player.isClientResizable(): Boolean =
    interfaces.displayMode == DisplayMode.RESIZABLE_NORMAL || interfaces.displayMode == DisplayMode.FULLSCREEN

fun Player.sendWorldMapTile() {
    runClientScript(1749, tile.as30BitInteger)
}

/** The type of the weapon he holds now; bare hands are [WeaponType.NONE]. */
private fun Player.refreshWeaponType() {
    val weapon = getEquipment(EquipmentType.WEAPON)
    attr[LAST_KNOWN_WEAPON_TYPE] = if (weapon == null) WeaponType.NONE.id else max(0, world.definitions.get(ItemDef::class.java, weapon.id).weaponType)
}

fun Player.sendWeaponComponentInformation() {
    for (slot in 11..14) {
        setEvents(interfaceId = 884, component = slot, from = -1, to = 0, setting = 2)
    }
    refreshWeaponType()
    val weapon = getEquipment(EquipmentType.WEAPON)
    // Hide the special attack bar (component 4) for weapons with no registered special attack.
    val hasSpecial = weapon != null && SpecialAttacks.hasSpecialAttack(weapon.id)
    setComponentHidden(interfaceId = 884, component = 4, hidden = !hasSpecial)
    // Graphic 884:4 carries the hover text. The stock percentage label is a separate component.
    setComponentText(884, 4, weapon?.takeIf { hasSpecial }?.let { SpecialAttackTooltips.hoverText(it.id) }.orEmpty())
}

fun Player.getGnomeAgilityStage(): Int {
    val lastStage = attr[GNOME_AGILITY_STAGE]
    if (lastStage == null) {
        setGnomeAgilityStage(0)
        return getGnomeAgilityStage()
    }
    return lastStage
}

fun Player.setGnomeAgilityStage(stage: Int) {
    attr[GNOME_AGILITY_STAGE] = stage
}

val PRECISE_COMBAT_LEVEL = AttributeKey<Boolean>(persistenceKey = "precise_combat_level")

/** The OSRS formula, max 126.10: Summoning does not count (owner 24-12-2026: "summoning mag geen combat level meer beinvloeden"). */
private fun Player.exactCombatLevel(): Double {
    val attack = skills.getMaxLevel(Skills.ATTACK)
    val defence = skills.getMaxLevel(Skills.DEFENCE)
    val strength = skills.getMaxLevel(Skills.STRENGTH)
    val hitpoints = skills.getMaxLevel(Skills.CONSTITUTION)
    val prayer = skills.getMaxLevel(Skills.PRAYER)
    val ranged = skills.getMaxLevel(Skills.RANGED)
    val magic = skills.getMaxLevel(Skills.MAGIC)
    val base = 0.25 * (defence + hitpoints + prayer / 2)
    val style = maxOf(attack + strength, ranged + ranged / 2, magic + magic / 2)
    return base + 0.325 * style
}

private const val COMBAT_LEVEL_VARC = gg.rsmod.game.tools.importer.AllSettingsInterfaceImportTool.COMBAT_LEVEL_VARC

/** Always sent: the server counts from 0 and a fresh client from -1 (SPELER-20261225-17). */
fun Player.refreshCombatLevelDisplay() {
    val value = if (attr[PRECISE_COMBAT_LEVEL] == true) -(exactCombatLevel() * 100).roundToInt() else 0
    setVarc(COMBAT_LEVEL_VARC, value)
}

fun Player.calculateAndSetCombatLevel(): Boolean {
    val old = combatLevel
    combatLevel = exactCombatLevel().toInt()
    if (attr[PRECISE_COMBAT_LEVEL] == true) refreshCombatLevelDisplay()

    val changed = combatLevel != old
    if (changed) {
        addBlock(UpdateBlockType.APPEARANCE)
        return true
    }
    return false
}

fun Player.buildSmithingInterface(bar: BarType) {
    val type = BarProducts.getBars(bar)
    attr[BAR_TYPE] = bar.item
    val componentIds = arrayOf(266, 169, 65, 97, 81, 89, 209, 161, 169)
    // Hide all the "extra" components, dart tips, lanterns, claws, etc..
    componentIds.forEach { component ->
        setComponentHidden(interfaceId = 300, component = component, hidden = true)
    }

    // Unlocks pickaxe component
    setComponentHidden(interfaceId = 300, component = 266, hidden = false)

    type.filterNotNull().filter { it.smithingType.componentId >= 0 }.forEach {
        // Unlock "extra" components if the type exists
        when (it.smithingType) {
            SmithingType.TYPE_GRAPPLE_TIP -> setComponentHidden(interfaceId = 300, component = 169, hidden = false)
            SmithingType.TYPE_DART_TIPS -> setComponentHidden(interfaceId = 300, component = 65, hidden = false)
            SmithingType.TYPE_IRON_SPIT -> setComponentHidden(interfaceId = 300, component = 89, hidden = false)
            SmithingType.TYPE_WIRE -> setComponentHidden(interfaceId = 300, component = 81, hidden = false)
            SmithingType.TYPE_CLAWS -> setComponentHidden(interfaceId = 300, component = 209, hidden = false)
            SmithingType.TYPE_OIL_LANTERN -> setComponentHidden(interfaceId = 300, component = 161, hidden = false)
            SmithingType.TYPE_BULLSEYE -> setComponentHidden(interfaceId = 300, component = 161, hidden = false)
            SmithingType.TYPE_STUDS -> setComponentHidden(interfaceId = 300, component = 97, hidden = false)
            else -> {}
        }

        var color = ""

        // If the level requirement matches or exceeds the players current level
        if (skills.getCurrentLevel(Skills.SMITHING) >= it.level) {
            color = "<col=FFFFFF>"
        }

        // Set the items name
        setComponentText(
            interfaceId = 300,
            component = it.smithingType.componentId,
            text = "$color${Misc.formatSentence(
                it.smithingType.name
                    .replace("TYPE_", "")
                    .replace("_", " "),
            )}",
        )

        // If the players inventory contains the proper amount of bars
        if (inventory.getItemCount(it.barType.item) >= it.smithingType.barRequirement) {
            color = "<col=2DE120>"
            val str = "Bar"
            setComponentText(
                interfaceId = 300,
                component = it.smithingType.componentId + 1,
                text = "$color${it.smithingType.barRequirement} ${str.pluralSuffix(it.smithingType.barRequirement)}",
            )
        }

        // Finally, send the item on the interface
        setComponentItem(
            interfaceId = 300,
            component = it.smithingType.componentId - 1,
            item = it.result,
            amountOrZoom = it.smithingType.producedAmount,
        )
    }

    // Send the title
    setComponentText(interfaceId = 300, component = 14, text = bar.barName)

    // Open the main interface
    openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 300)
}

fun openTanningInterface(player: Player) {
    player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 324)
}

/**
 * Opens the interface used for crafting summoning pouches.
 *
 * @param player: The [Player] to open the interface for
 */
fun openPouchInterface(player: Player) {
    player.openInterface(672, InterfaceDestination.MAIN_SCREEN)
    val scriptId = 757
    val interfaceId = 672
    val componentId = 16
    val slotLength = 78
    val width = 8
    val height = 10
    val setting = 254

    player.runClientScript(
        scriptId,
        (interfaceId shl 16 or componentId),
        width,
        height,
        "Infuse<col=FF9040>",
        "Infuse-5<col=FF9040>",
        "Infuse-10<col=FF9040>",
        "Infuse-X<col=FF9040>",
        "Infuse-All<col=FF9040>",
        "List<col=FF9040>",
        1,
        slotLength,
    )
    player.setInterfaceEvents(interfaceId, componentId, IntRange(0, 400), setting)
}

/**
 * Opens the interface used for crafting summoning scrolls.
 *
 * @param player: The [Player] to open the interface for
 */
fun openScrollInterface(player: Player) {
    player.openInterface(666, InterfaceDestination.MAIN_SCREEN)
    val scriptId = 763
    val interfaceId = 666
    val componentId = 16
    val slotLength = 78
    val width = 8
    val height = 10
    val setting = 254

    player.runClientScript(
        scriptId,
        (interfaceId shl 16 or componentId),
        width,
        height,
        "Transform<col=FF9040>",
        "Transform-5<col=FF9040>",
        "Transform-10<col=FF9040>",
        "Transform-X<col=FF9040>",
        "Transform-All<col=FF9040>",
        1,
        slotLength,
    )
    player.setInterfaceEvents(interfaceId, componentId, IntRange(0, 400), setting)
}

/**
 * Opens the interface used for trading in summoning scrolls for shards.
 *
 * @param player: The [Player] to open the interface for
 */
fun openScrollTradeInInterface(player: Player) {
    val scrollTradeInComponentScriptId = 320

    val scrollTradeInComponentId = 14
    val pouchTradeInComponentId = 15
    val scrollTabScrollBarComponentId = 16
    val pouchTabScrollBarComponentId = 17
    val pouchTradeInTextComponentId = 18
    val scrollTradeInTextComponentId = 19
    val pouchTabBackgroundComponentId = 24
    val pouchTabSpriteComponentId = 25
    val scrollTabBackgroundComponentId = 26
    val scrollTabSpriteComponentId = 27
    val tradeInInterfaceId = 78

    val activeBackgroundSprite = 952
    val inactiveBackgroundSprite = 953
    val scrollTabActiveSprite = 1190
    val pouchTabInactiveSprite = 1193

    val slotLength = 78
    val width = 8
    val height = 10
    // Six right click options with no examine
    val setting = 190

    player.openInterface(tradeInInterfaceId, InterfaceDestination.MAIN_SCREEN)

    // Hide pouch trade in and show scroll trade in
    player.setComponentHidden(tradeInInterfaceId, scrollTradeInTextComponentId, false)
    player.setComponentHidden(tradeInInterfaceId, pouchTradeInTextComponentId, true)
    player.setComponentHidden(tradeInInterfaceId, scrollTradeInComponentId, false)
    player.setComponentHidden(tradeInInterfaceId, pouchTradeInComponentId, true)

    // Updating the tab icon sprites
    player.setComponentSprite(tradeInInterfaceId, pouchTabSpriteComponentId, pouchTabInactiveSprite)
    player.setComponentSprite(tradeInInterfaceId, scrollTabSpriteComponentId, scrollTabActiveSprite)

    // Updating the tab background sprites
    player.setComponentSprite(tradeInInterfaceId, scrollTabBackgroundComponentId, activeBackgroundSprite)
    player.setComponentSprite(tradeInInterfaceId, pouchTabBackgroundComponentId, inactiveBackgroundSprite)

    // Showing the correct scroll bar
    player.setComponentHidden(tradeInInterfaceId, scrollTabScrollBarComponentId, false)
    player.setComponentHidden(tradeInInterfaceId, pouchTabScrollBarComponentId, true)

    // Builds the trade components with scroll icons
    player.runClientScript(
        scrollTradeInComponentScriptId,
        (tradeInInterfaceId shl 16 or scrollTradeInComponentId),
        width,
        height,
        1,
        slotLength,
        "Value<col=FF9040>",
        "Trade<col=FF9040>",
        "Trade-5<col=FF9040>",
        "Trade-10<col=FF9040>",
        "Trade-X<col=FF9040>",
        "Trade-All<col=FF9040>",
    )

    // Sets up the options / right-click menu for trading
    player.setInterfaceEvents(tradeInInterfaceId, scrollTradeInComponentId, IntRange(0, 400), setting)
}

/**
 * Opens the interface used for trading in summoning pouches for shards.
 *
 * @param player: The [Player] to open the interface for
 */
fun openPouchTradeInInterface(player: Player) {
    val pouchTradeInComponentScriptId = 317

    val scrollTradeInComponentId = 14
    val pouchTradeInComponentId = 15
    val scrollTabScrollBarComponentId = 16
    val pouchTabScrollBarComponentId = 17
    val pouchTradeInTextComponentId = 18
    val scrollTradeInTextComponentId = 19
    val pouchTabBackgroundComponentId = 24
    val pouchTabSpriteComponentId = 25
    val scrollTabBackgroundComponentId = 26
    val scrollTabSpriteComponentId = 27
    val tradeInInterfaceId = 78

    val activeBackgroundSprite = 952
    val inactiveBackgroundSprite = 953
    val pouchTabActiveSprite = 1191
    val scrollTabInactiveSprite = 1192

    val slotLength = 78
    val width = 8
    val height = 10
    // Six right click options with no examine
    val setting = 190

    player.openInterface(tradeInInterfaceId, InterfaceDestination.MAIN_SCREEN)

    // Hide scroll trade in and show pouch trade in
    player.setComponentHidden(tradeInInterfaceId, scrollTradeInTextComponentId, true)
    player.setComponentHidden(tradeInInterfaceId, pouchTradeInTextComponentId, false)
    player.setComponentHidden(tradeInInterfaceId, scrollTradeInComponentId, true)
    player.setComponentHidden(tradeInInterfaceId, pouchTradeInComponentId, false)

    // Updating the tab icon sprites
    player.setComponentSprite(tradeInInterfaceId, pouchTabSpriteComponentId, pouchTabActiveSprite)
    player.setComponentSprite(tradeInInterfaceId, scrollTabSpriteComponentId, scrollTabInactiveSprite)

    // Updating the tab background sprites
    player.setComponentSprite(tradeInInterfaceId, scrollTabBackgroundComponentId, inactiveBackgroundSprite)
    player.setComponentSprite(tradeInInterfaceId, pouchTabBackgroundComponentId, activeBackgroundSprite)

    // Showing the correct scroll bar
    player.setComponentHidden(tradeInInterfaceId, scrollTabScrollBarComponentId, true)
    player.setComponentHidden(tradeInInterfaceId, pouchTabScrollBarComponentId, false)

    // Builds the trade components with pouch icons
    player.runClientScript(
        pouchTradeInComponentScriptId,
        (tradeInInterfaceId shl 16 or pouchTradeInComponentId),
        width,
        height,
        1,
        slotLength,
        "Value<col=FF9040>",
        "Trade<col=FF9040>",
        "Trade-5<col=FF9040>",
        "Trade-10<col=FF9040>",
        "Trade-X<col=FF9040>",
        "Trade-All<col=FF9040>",
    )

    // Sets up the options / right-click menu for trading
    player.setInterfaceEvents(tradeInInterfaceId, pouchTradeInComponentId, IntRange(0, 400), setting)
}

fun essenceTeleport(
    player: Player,
    dialogue: String = "Senventior disthine molenko!",
    targetTile: Tile,
) {
    val npc = player.getInteractingNpc()
    gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate.requestNpcTeleport(player) { castEssenceTeleport(player, npc, dialogue, targetTile) }
}

private fun castEssenceTeleport(
    player: Player,
    npc: Npc,
    dialogue: String,
    targetTile: Tile,
) {
    npc.attr[INTERACTING_PLAYER_ATTR] = WeakReference(player)
    val p = npc.getInteractingPlayer()
    npc.queue {
        npc.facePawn(npc.getInteractingPlayer())
        npc.forceChat(dialogue)
        npc.animate(Anims.CAST_BIND_SPELL)
        npc.graphic(Gfx.CURSE_SPELL)
        val projectile = npc.createProjectile(p, Gfx.CURSE_SPELL_PROJ, ProjectileType.MAGIC)
        p.world.spawn(projectile)
        p.playSound(Sfx.CURSE_CAST_AND_FIRE)
        wait(MagicCombatStrategy.getHitDelay(npc.tile, p.tile) + 1)
        if (p.isDead()) return@queue
        p.attr[ESSENCE_MINE_INTERACTED_WITH] = npc.id
        p.moveTo(targetTile)
        wait(1)
        p.graphic(Gfx.CURSE_SPELL_TARGET_EFFECT)
        p.playSound(Sfx.CURSE_HIT)
    }
}

// Note: this does not take ground items, that may belong to the player, into
// account.
fun Player.hasItem(
    item: Int,
    amount: Int = 1,
): Boolean = containers.entries.any { (key, container) ->
    // Safe-box items are owned (Possessions), but cannot supply tools or usable items.
    key != gg.rsmod.game.model.container.key.SAFE_DEPOSIT_BOX_KEY && container.getItemCount(item) >= amount
}

fun Player.isPrivilegeEligible(to: String): Boolean = world.privileges.isEligible(privilege, to)

fun Player.getSummoningBonus(): Int = equipmentBonuses[BonusSlot.SUMMONING_BONUS.id]

fun Player.getStrengthBonus(): Int = equipmentBonuses[BonusSlot.STRENGTH_BONUS.id] - gg.rsmod.plugins.content.items.osrs.KerisOfAmascut.outsideToa(this)

fun Player.getRangedStrengthBonus(): Int =
    when {
        hasWeaponType(WeaponType.THROWN) || hasWeaponType(WeaponType.CHINCHOMPA) || hasWeaponType(WeaponType.SLING) -> {
            // The weapon is its own ammunition, so whatever sits in the ammo slot does not count - but every OTHER worn item does.
            // The 667 rule here was "the weapon's own bonus only", which was equivalent in 2011 (only ammunition carried ranged strength)
            // and silently dropped the ranged strength of the imported OSRS gear (Necklace of anguish, Masori, Zaryte vambraces,
            // Dizana's quiver, ...) for knives, darts, blowpipes, chinchompas and the Tonalztics (combat audit 2026-09-17c).
            val ammoSlot =
                equipment[EquipmentType.AMMO.id]?.let { world.definitions.get(ItemDef::class.java, it.id).bonuses[BonusSlot.RANGED_STRENGTH_BONUS.id] } ?: 0
            equipmentBonuses[BonusSlot.RANGED_STRENGTH_BONUS.id] - ammoSlot +
                // OSRS Wiki "Toxic blowpipe": its +20 stacks with the loaded darts' ranged strength (dragon darts: +55).
                gg.rsmod.plugins.content.items.osrs.Blowpipe.dartStrength(equipment[3])
        }
        // Dizana's Sunfire: +1 Ranged strength for arrows and bolts while the quiver is charged or blessed.
        // A shot from Dizana's quiver's second slot uses the stored ammo's strength instead of the unused slot ammo's.
        else ->
            equipmentBonuses[BonusSlot.RANGED_STRENGTH_BONUS.id] + gg.rsmod.plugins.content.items.osrs.DizanasQuiver.strengthBonus(this) +
                gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.quiverBonusCorrection(this, BonusSlot.RANGED_STRENGTH_BONUS)
    }

fun Player.getMagicDamageBonus(): Int = equipmentBonuses[BonusSlot.MAGIC_DAMAGE_BONUS.id]

/** Amulet of the damned with Verac's set: "an additional +7 Prayer bonus" (AmuletOfTheDamned). */
fun Player.getPrayerBonus(): Int = equipmentBonuses[BonusSlot.PRAYER_BONUS.id] + gg.rsmod.plugins.content.items.osrs.AmuletOfTheDamned.veracPrayerBonus(this)

fun Player.completedAllQuests(): Boolean {
    return gg.rsmod.plugins.content.quests.QuestStatus.hasAllQuestPoints(this)
}

fun Player.checkEquipment() {
    equipment.filterNotNull().forEach { item ->
        if ((item.id == Items.QUEST_POINT_HOOD || item.id == Items.QUEST_POINT_CAPE) && !completedAllQuests()) {
            disableEquipment(item.id)
        }
    }
}

fun Player.disableEquipment(itemId: Int) {
    val itemName = world.definitions.get(ItemDef::class.java, itemId).name
    equipment.remove(itemId)
    val container = if (inventory.hasSpace) inventory else bank
    container.add(itemId)
    message(
        "Your $itemName was removed from your equipment and added to your ${if (container == bank) "bank" else "inventory"}.",
    )
}

fun Player.setSkillTargetEnabled(
    skill: Int,
    enabled: Boolean,
) {
    enabledSkillTarget[skill] = enabled
    refreshSkillTarget()
}

fun Player.setSkillTargetMode(
    skill: Int,
    enabled: Boolean,
) {
    skillTargetMode[skill] = enabled
    refreshSkillTargetMode()
}

fun Player.setSkillTargetValue(
    skill: Int,
    value: Int,
) {
    skillTargetValue[skill] = value
    refreshSkillsTargetsValues()
}

fun Player.refreshSkillTarget() {
    val value: Int = Misc.get32BitValue(enabledSkillTarget, true)
    setVarp(Varps.SKILL_TARGETS_SET, value)
}

fun Player.refreshSkillTargetMode() {
    val value: Int = Misc.get32BitValue(skillTargetMode, true)
    setVarp(Varps.SKILL_TARGET_MODES, value)
}

fun Player.refreshSkillsTargetsValues() {
    for (i in 0..24) {
        setVarp(Varps.SKILL_TARGET_ATTACK + i, skillTargetValue[i])
    }
}

fun Player.setSkillTarget(
    usingLevel: Boolean,
    skill: Int,
    target: Int,
) {
    setSkillTargetEnabled(skill, true)
    setSkillTargetMode(skill, usingLevel)
    setSkillTargetValue(skill, target)
}

fun Player.getWeaponRenderAnimation(): Int {
    val weapon = equipment[3]
    if (weapon != null) {
        val def: Any = gg.rsmod.game.model.RenderAnimations.forWeapon(weapon.id) ?: weapon.getDef(world.definitions).params.get(644) ?: 1426
        return def as Int
    }
    return 1
}

/**
 * Where a ladder / staircase climb really lands (conform traversal 2026-10-03, batch 6: 87 handlers move the player to his own x/z
 * on the other floor; when the counterpart is not straight above, that tile is inside the floor's scenery - Varrock West Bank
 * 3184,3446, the Yanille wall ladder 2562,3074). The computed tile when it is usable ground, else the nearest usable tile within
 * two tiles on that floor; none at all is traced as a PROBLEM and the computed tile kept (it is sourced).
 */
fun climbLanding(
    player: Player,
    target: Tile,
): Tile {
    val world = player.world
    if (gg.rsmod.plugins.content.skills.agility.isUsableLanding(world, target)) return target
    val near =
        (-2..2).flatMap { dx -> (-2..2).map { dz -> Tile(target.x + dx, target.z + dz, target.height) } }
            .filter { it != target && gg.rsmod.plugins.content.skills.agility.isUsableLanding(world, it) }
            .minByOrNull { (it.x - target.x) * (it.x - target.x) + (it.z - target.z) * (it.z - target.z) }
    if (near == null) {
        gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "climb landing ${target} for ${player.username} is no usable ground and nothing usable within 2 tiles" }
        return target
    }
    return near
}

fun Player.handleLadder(
    x: Int = -1,
    z: Int = -1,
    height: Int = 0,
    underground: Boolean = false,
) {
    val climbUp = getInteractingGameObj().getDef(world.definitions).options.any { it?.lowercase() == "climb-up" }
    lockingQueue(lockState = LockState.FULL) {
        wait(1)
        animate(Anims.LADDER_CLIMB, idleOnly = true)
        wait(2)
        val zOffset =
            when (climbUp) {
                true -> -6400
                false -> 6400
            }
        moveTo(
            climbLanding(
                this@handleLadder,
                Tile(
                    if (x > -1) x else player.tile.x,
                    if (z > -1) z else if (underground) player.tile.z + zOffset else player.tile.z,
                    height,
                ),
            ),
        )
    }
}

fun Player.handleStairs(
    x: Int = -1,
    z: Int = -1,
    height: Int = 0,
    underground: Boolean = false,
) {
    val climbUp = getInteractingGameObj().getDef(world.definitions).options.any { it?.lowercase() == "climb-up" }
    lockingQueue(lockState = LockState.FULL) {
        val zOffset =
            when (climbUp) {
                true -> -6400
                false -> 6400
            }
        wait(2)
        moveTo(
            climbLanding(
                this@handleStairs,
                Tile(
                    if (x > -1) x else player.tile.x,
                    if (z > -1) z else if (underground) player.tile.z + zOffset else player.tile.z,
                    height,
                ),
            ),
        )
    }
}

/**
 * Handle the opening of the Jewellery Crafting Interface
 * @author Kevin Senez <ksenez94@gmail.com>
 */
fun Player.openJewelleryCraftingInterface() = gg.rsmod.plugins.content.skills.crafting.jewellery.GoldJewelleryUi.open(this)

/** The old 667 window 446 (cache without the OSRS port, INTERFACES-OSRS-GROOTTE/30). */
fun Player.openJewelleryCraftingInterfaceLegacy() {
    openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 446)

    /**
     * Check for moulds and hide text if there.
     */
    setComponentHidden(interfaceId = 446, component = 17, hidden = inventory.contains(Items.RING_MOULD))
    setComponentHidden(interfaceId = 446, component = 21, hidden = inventory.contains(Items.NECKLACE_MOULD))
    setComponentHidden(interfaceId = 446, component = 26, hidden = inventory.contains(Items.AMULET_MOULD))
    setComponentHidden(interfaceId = 446, component = 30, hidden = inventory.contains(Items.BRACELET_MOULD))

    /**
     * Hide category if inventory doesn't contain mould
     */
    setComponentHidden(interfaceId = 446, component = 18, hidden = !inventory.contains(Items.RING_MOULD))
    setComponentHidden(interfaceId = 446, component = 23, hidden = !inventory.contains(Items.NECKLACE_MOULD))
    setComponentHidden(interfaceId = 446, component = 27, hidden = !inventory.contains(Items.AMULET_MOULD))
    setComponentHidden(interfaceId = 446, component = 31, hidden = !inventory.contains(Items.BRACELET_MOULD))

    /**
     * Hide of show model/option components according to if the player has the required items or not.
     */
    if (inventory.contains(Items.GOLD_BAR)) {
        JewelleryData.values.forEach { data ->
            data.products.filter { it.modelComponent != JewelleryData.NO_COMPONENT }.forEach product@{ product ->
                if (data != JewelleryData.GOLD) {
                    if (inventory.contains(data.gemRequired)) {
                        if (data == JewelleryData.SLAYER_RING &&
                            attr[CRAFT_ROS] != true
                        ) {
                            return@product
                        }

                        setComponentItem(
                            interfaceId = 446,
                            component = product.modelComponent,
                            item = product.resultItem,
                            amountOrZoom = 1,
                        )
                    } else {
                        setComponentHidden(interfaceId = 446, component = product.modelComponent, hidden = true)
                        setComponentHidden(interfaceId = 446, component = product.optionComponent, hidden = true)
                    }
                } else {
                    setComponentItem(
                        interfaceId = 446,
                        component = product.modelComponent,
                        item = product.resultItem,
                        amountOrZoom = 1,
                    )
                }
            }
        }
    }
}

fun Player.contactSlayerMaster(fromRing: Boolean = false) {
    gg.rsmod.plugins.content.skills.slayer.SlayerGem.open(this, fromRing)
}

fun Player.getSlayerKillsRemaining() {
    gg.rsmod.plugins.content.skills.slayer.SlayerGem.check(this)
}

/**
 * Handle opening of the Silver Crafting interface.
 * @author Kevin Senez <ksenez94@gmail.com>
 */
fun Player.openSilverCraftingInterface() {
    // ZILVER-EDELSTEEN-SIERADEN 18-12: a gem + jewellery mould opens the OSRS opal/jade/topaz menu (no slot in window 438).
    if (gg.rsmod.plugins.content.skills.crafting.silver.SilverGemJewellery.tryOpen(this)) return

    /**
     * Hides the silver key option (not used)
     */
    setComponentHidden(interfaceId = 438, component = 78, hidden = true)

    /**
     * Sends the related data on interface open
     */
    SilverData.windowRows.forEach { data ->
        if (!inventory.contains(data.mould.id)) {
            setComponentHidden(interfaceId = 438, component = data.componentArray[0], hidden = true)
            setComponentHidden(interfaceId = 438, component = data.componentArray[4], hidden = false)
            setComponentItem(
                interfaceId = 438,
                component = data.componentArray[5],
                item = data.mould.id,
                amountOrZoom = 1,
            )
        } else {
            // Show the result item in interface
            setComponentItem(
                interfaceId = 438,
                component = data.componentArray[2],
                item = data.resultItem.id,
                amountOrZoom = 1,
            )
            // Show the options as available
            setComponentHidden(interfaceId = 438, component = data.componentArray[1], hidden = false)

            // Set text to red if players current crafting level isn't high enough to craft item
            if (skills.getCurrentLevel(Skills.CRAFTING) < data.levelRequired) {
                setComponentText(
                    interfaceId = 438,
                    component = data.componentArray[3],
                    text = "<col=ff0000>Make<br><col=ff0000>${
                        world.definitions.get(
                            ItemDef::class.java,
                            data.resultItem.id,
                        ).name.replace(" ", "<br><col=ff0000>")
                    }",
                )
            }
        }
    }

    openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 438)
}

fun Player.farmingManager(): FarmingManager {
    if (this.attr[Constants.farmingManagerAttr] == null) {
        this.attr[Constants.farmingManagerAttr] = FarmingManager(this)
    }
    return this.attr[Constants.farmingManagerAttr]!!
}

fun Player.sendTabs() {
    InterfaceDestination.values.filter { pane -> pane.interfaceId != -1 }.forEach { pane ->
        openInterface(spellbookInterfaceId(pane), pane)
    }
}

/**
 * The interface that belongs in [InterfaceDestination.MAGIC_TAB] for this player's current
 * spellbook: 192 standard, 193 Ancient Magicks, 430 Lunar (ids decoded from the production cache).
 */
fun Player.spellbookInterfaceId(pane: InterfaceDestination = InterfaceDestination.MAGIC_TAB): Int =
    if (pane != InterfaceDestination.MAGIC_TAB) pane.interfaceId else when (getSpellbook()) {
        Spellbook.ANCIENT -> 193
        Spellbook.LUNAR -> 430
        else -> 192
    }

/**
 * Switches the player to [book], clears any autocast/cast state and re-opens the magic tab.
 */
fun Player.switchSpellbook(book: Spellbook) {
    setSpellbook(book)
    attr.remove(gg.rsmod.plugins.content.combat.Combat.CASTING_SPELL)
    // OSRS: a spell of the old book can no longer be autocast; the autocast registry decides and logs the reset.
    gg.rsmod.plugins.content.combat.magic.Autocast.onSpellbookChanged(this)
    closeInterface(InterfaceDestination.MAGIC_TAB)
    openInterface(spellbookInterfaceId(), InterfaceDestination.MAGIC_TAB)
}

/**
 * SPELER-20270101-9 (owner: "de sigils die bonuses geven zijn niet te zien in het venster show equipment stats"): an attack or defence bonus
 * as the combat formulas count it, so with the attuned sigils and Dizana's quiver.
 */
private fun Player.wornBonus(index: Int): Int {
    val slot = BonusSlot.values().firstOrNull { it.id == index } ?: return equipmentBonuses[index]
    val sigils = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat
    val extra =
        when (slot) {
            BonusSlot.ATTACK_STAB -> -gg.rsmod.plugins.content.items.osrs.KerisOfAmascut.outsideToaStab(this)
            BonusSlot.ATTACK_RANGED ->
                gg.rsmod.plugins.content.items.osrs.DizanasQuiver.accuracyBonus(this) +
                    gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.quiverBonusCorrection(this, slot)
            else -> 0
        }
    return equipmentBonuses[index] + extra + sigils.attackBonus(this, slot) + sigils.defenceBonus(this, slot)
}

fun Player.refreshBonuses() {
    // EquipAction mutates the container before the next Player.cycle() marks the cached array
    // clean. Recalculate here as well so the equipment interface cannot display one cycle of
    // stale values after an equip, unequip, death cleanup, or OSRS weapon ammo swap.
    calculateBonuses()
    // RANGED-STR-JAVELINS-2712: which ammunition counts depends on the weapon that was put on just now.
    refreshWeaponType()

    val names =
        listOf(
            "Stab", "Slash", "Crush", "Magic", "Ranged",
            "Stab", "Slash", "Crush", "Magic", "Ranged",
            "Melee STR", "Ranged STR", "Magic DMG", "Prayer",
        )
    val bonusIndices = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 14, 15, 17, 16)
    val components = intArrayOf(31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 45, 46, 47, 48)

    setVarc(779, getWeaponRenderAnimation())
    for (i in bonusIndices.indices) {
        val bonusIndex = bonusIndices[i]
        var bonusName: String = StringBuilder(names[i]).append(": ").toString()
        // RANGED-STR-JAVELINS-2712 (owner: "met javelins aan staat Ranged STR op +265"): what a shot really gets, so no ammunition this weapon
        // does not fire.
        // The Keris partisan of amascut has other numbers outside the Tombs of Amascut.
        val bonus: Int =
            when (bonusIndex) {
                BonusSlot.RANGED_STRENGTH_BONUS.id -> getRangedStrengthBonus()
                BonusSlot.STRENGTH_BONUS.id -> getStrengthBonus()
                BonusSlot.PRAYER_BONUS.id -> getPrayerBonus()
                else -> wornBonus(bonusIndex)
            }
        // Slot 17 (magic damage) holds tenths of a percent: 5 -> "0.5", 150 -> "15".
        val value = if (bonusIndex == 17 && bonus % 10 != 0) String.format(java.util.Locale.ROOT, "%.1f", bonus / 10.0) else if (bonusIndex == 17) (bonus / 10).toString() else bonus.toString()
        bonusName = StringBuilder(bonusName).append(if (bonus >= 0) "+" else "").append(value).toString()
        if (bonusIndex == 17) {
            bonusName = StringBuilder(bonusName).append("%").toString()
        }
        setComponentText(667, components[i], bonusName)
    }
    // These are valid combat-internal fields but are not part of the OSRS equipment-bonus
    // screen. Clear their old 667 text so an earlier cached value can never remain visible.
    for (component in 41..44) {
        setComponentText(667, component, "")
    }
}

/**
 * Sets the [Player]'s camera angle with a roll of 0.
 *
 * @param pitch The pitch of the camera
 * @param yaw The yaw of the camera
 */
fun Player.forceCameraAngle(
    pitch: Int,
    yaw: Int,
) {
    write(CameraForceAngleMessage(pitch, yaw))
}

/**
 * Snaps or pans the camera to the specified location
 *
 * @param rate How fast the camera moves to the specified location. Values >= 100 are instant movement.
 * @param x The local x location to move the camera to.
 * @param z The local z location to move the camera to.
 * @param height The height to move the camera to.
 * @param step Currently uncertain exactly what this setting does.
 */
fun Player.moveCameraTo(
    rate: Int,
    x: Int,
    z: Int,
    height: Int,
    step: Int,
) {
    write(CameraMoveToMessage(rate, x, z, height, step))
}

/**
 * Resets the camera to its default state instantly.
 */
fun Player.resetCamera() {
    write(CameraResetMessage())
}

/**
 * Resets the camera to its default state slowly.
 */
fun Player.resetCameraSmooth() {
    write(CameraSmoothResetMessage())
}

/**
 * Forces the camera to look at a specific point in the local area.
 *
 * @param x The x coord in the local area to look at
 * @param z The z coord in the local area to look at
 * @param height The height to look at
 * @param step How many steps are taken in moving the camera
 * @param speed The speed at which the camera moves. Values >= 100 are instant
 */
fun Player.cameraLookAt(
    x: Int,
    z: Int,
    height: Int,
    step: Int,
    speed: Int,
) {
    write(CameraLookAtMessage(x, z, height, step, speed))
}

/**
 * Shakes the [Player]'s camera
 *
 * @param frequency How quickly the camera shakes
 * @param index The direction being shaken: 0=x, 1=y, 2=z, 3=yaw, 4=pitch
 * @param time Uncertain at the moment what this does
 * @param center How shaky the movement is (Think 0 as bobbing on the water, higher as explosions)
 * @param amplitude How far the up and down / left and right / etc. the camera moves
 */
fun Player.shakeCamera(
    frequency: Int,
    index: Int,
    time: Int,
    center: Int,
    amplitude: Int,
) {
    write(CameraShakeMessage(frequency, index, time, center, amplitude))
}

private val entranaPermittedItems: List<Int> =
    listOf(
        Items.PENANCE_GLOVES,
        Items.PENANCE_GLOVES_10554,
        Items.ICE_GLOVES,
        Items.GLOVES_OF_SILENCE,
        Items.SPINACH_ROLL,
        Items.BREAD,
        Items.CHOCOLATE_SLICE,
        Items.BAGUETTE,
        Items.KEBAB,
        Items.STEW,
        Items.SPICY_STEW,
        Items.CABBAGE,
        Items.ONION,
        Items.SPICY_SAUCE,
        Items.CHILLI_CON_CARNE,
        Items.SCRAMBLED_EGG,
        Items.EVIL_TURNIP,
        Items._23_EVIL_TURNIP,
        Items._13_EVIL_TURNIP,
        Items.TUNA_AND_CORN,
        Items.POT_OF_CREAM,
        Items.DWELLBERRIES,
        Items.PEACH,
        Items.ROLL,
        Items.CHOCOLATE_BAR,
        Items.ANCHOVIES,
        Items.STUFFED_SNAKE,
        Items.UGTHANKI_MEAT,
        Items.SHRIMPS,
        Items.SARDINE,
        Items.HERRING,
        Items.MACKEREL,
        Items.COD,
        Items.TROUT,
        Items.CAVE_EEL,
        Items.CAVE_EEL_O,
        Items.PIKE,
        Items.SALMON,
        Items.TUNA,
        Items.FURY_SHARK,
        Items.LAVA_EEL,
        Items.LOBSTER,
        Items.BASS,
        Items.SHARK,
        Items.SHARK_6969,
        Items.SEA_TURTLE,
        Items.MANTA_RAY,
        Items.CRAB_MEAT,
        Items.FROG_MASK,
        Items.FROG_MASK_10721,
        Items.GNOME_SCARF,
        Items.GNOME_SCARF_22215,
        Items.GNOME_SCARF_22216,
        Items.GNOME_SCARF_22217,
        Items.GNOME_SCARF_22218,
    )

fun Player.hasEntranaRestrictedEquipment(): Boolean {
    // Deadman starter pack wiki rev15188784: an unopened pack cannot be smuggled onto Entrana.
    if (inventory.contains(gg.rsmod.plugins.content.newplayer.NewPlayerConfig.current.starterChestItem)) return true
    val allItemsList =
        (inventory.sequence() + equipment.sequence())
            .filterNot { item ->
                exceptionList(item) ||
                    excludedNames(this, item) ||
                    isPlainClothing(item) ||
                    item.getDef(world.definitions).equipSlot < 0
            }.toList()

    return allItemsList.any()
}

/**
 *  Adds the given experience, giving extra if there are brawling gloves that
 *  are being worn and have charges to take
 *  Returns the boost that was given. Will be 1.0 if no boost given
 */
fun Player.addXp(skill: Int, xp: Double, checkBrawlingGloves: Boolean = false): Double {
    // Refuse before a brawling-glove charge can be consumed; Player.addXp also guards every other route.
    if (gg.rsmod.game.model.skill.ExperienceLocks.blocks(this, skill)) return 1.0
    val type = BrawlingGloves.values().firstOrNull { skill == it.skill }
    val gloves = equipment[EquipmentType.GLOVES.id]
    val inWildy = tile.getWildernessLevel() > 0
    if (!BrawlingGloves.ACTIVE || type == null || gloves == null || !checkBrawlingGloves) {
        addXp(skill, xp)
        return 1.0
    }
    var tookCharge = false
    if (gloves.id == type.itemId) {
        if (gloves.hasAnyAttr()) {
            val charges = gloves.attr[ItemAttribute.CHARGES]
            val newCharges = charges!! - 1
            gloves.attr[ItemAttribute.CHARGES] = newCharges
            if (newCharges <= 0) {
                equipment.remove(gloves)
                message("<col=ff0000>Your brawling gloves disintegrate.")
                graphic(Graphic(Gfx.GFX_1858, 0, 0))
            }
            tookCharge = true
        }
        else {
            val charges = type.maxCharges.coerceAtMost(
                interpolate(
                    (type.maxCharges / 2.0),
                    type.maxCharges.toDouble(),
                    skills.getMaxLevel(type.skill)
                ).toInt()
            )
            gloves.attr[ItemAttribute.CHARGES] = charges - 1
            tookCharge = true
        }
    }
    val xpBoost = if (inWildy) type.wildernessBonus else type.nonWildernessBonus
    val xpToGive = if (tookCharge) xp * xpBoost else xp
    addXp(skill, xpToGive)
    return if (tookCharge) xpBoost else 1.0
}

/**
 * OSRS Wiki "Entrana": "Generally, players cannot take any armour with attack or defence bonuses to the island", most clothing is fine; RuneScape
 * Wiki "Entrana" lists the allowed outfits, tiaras among them. Without this a law tiara kept its wearer inside the Law Altar.
 * Held items stay refused (Wiki: insect nets, banners, the noose wand...), and so do the two outfits the Wiki names.
 */
private fun Player.isPlainClothing(item: Item): Boolean {
    val def = item.getDef(world.definitions)
    if (def.equipSlot == EquipmentType.WEAPON.id || def.equipSlot == EquipmentType.SHIELD.id) return false
    if (def.name.contains("prospector", ignoreCase = true) || def.name.startsWith("Zealot's", ignoreCase = true)) return false
    return def.bonuses.withIndex().all { (slot, bonus) -> bonus == 0 || slot == BonusSlot.PRAYER_BONUS.id }
}

private fun exceptionList(item: Item): Boolean {
    return item.id in entranaPermittedItems
}

private fun excludedNames(
    player: Player,
    item: Item,
): Boolean {
    val name = item.getName(player.world.definitions)
    if (name.startsWith("Ring of ")) {
        return true
    }
    if (name.startsWith("Amulet of ")) {
        return true
    }
    if (name.startsWith("Ancient ceremonial")) {
        return true
    }
    if (name.contains(" ring")) {
        return true
    }
    if (name.contains(" amulet")) {
        return true
    }
    if (name.contains(" necklace")) {
        return true
    }
    if (name.contains(" pendant")) {
        return true
    }
    if (name.contains(" bracelet")) {
        return true
    }
    if (name.endsWith(" cloak")) {
        return true
    }
    if (name.endsWith(" dragon mask")) {
        return true
    }
    if (name.endsWith(" bolts")) {
        return true
    }
    if (name.endsWith(" bolts (e)")) {
        return true
    }
    if (name.endsWith(" afro")) {
        return true
    }
    if (name.lowercase().contains("arrow")) {
        return true
    }
    if (name.endsWith(" (p)")) {
        return true
    }
    if (name.endsWith(" (p+)")) {
        return true
    }
    if (name.endsWith(" (p++)")) {
        return true
    }
    if (name.endsWith(" partyhat")) {
        return true
    }
    if (name.endsWith(" of lightness")) {
        return true
    }
    if (name.contains("cavalier")) {
        return true
    }
    if (name.contains("book")) {
        return true
    }
    if (name.contains(" cape")) {
        return true
    }
    if (name.contains("beret")) {
        return true
    }
    if (name.startsWith("Ghostly")) {
        return true
    }
    return false
}

fun Player.setComponentModel(
    interfaceId: Int,
    component: Int,
    model: Int,
) {
    write(IfSetModelMessage(hash = ((interfaceId shl 16) or component), model = model))
}
