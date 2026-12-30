package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import gg.rsmod.plugins.content.mechanics.pvp.DangerWarning
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.quests.foundation.LunarDiplomacy
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards

/**
 * QUESTS-VOLLEDIG: Lunar Diplomacy outside the conversations (donor TSPS-241 LunarDiplomacy.Quest.js r. 1824-2440, itself from an rsprox
 * capture of OSRS): the ships, the five symbols, the potion, the staff, the clothes, the ring, the brazier and the walk into the town.
 */
object LunarWorld {
    private const val BRAZIER_LIT = 2430
    private const val FADE_IN = 115
    private const val FADE_OUT = 170

    enum class Route(val landing: Tile) {
        COVE(Tile(2213, 3795, 0)),
        RELLEKKA(Tile(2621, 3685, 0)),
        LUNAR_ISLE(Tile(2130, 3899, 2)),
        COVE_FROM_ISLE(Tile(2222, 3796, 2)),
    }

    class Symbol(val varbit: Int, val animation: Int, val face: Tile? = null)

    val SYMBOLS =
        mapOf(
            15587 to Symbol(2431, 4368),
            17015 to Symbol(2432, 4369),
            17016 to Symbol(2433, 4368),
            17017 to Symbol(2434, 4368, Tile(2222, 3791, 2)),
            17018 to Symbol(2435, 4369),
        )

    /** Varbits 2436-2443: what the Oneiromancer already has, in the order of the cache. */
    private val GIVEN = listOf("helm", "cape", "amulet", "torso", "gloves", "boots", "trousers", "ring").withIndex().associate { (i, key) -> key to 2436 + i }

    /** Varbits 2444-2447: whose hint about the clothes the player has heard; it changes what the Moon Clan people wear. */
    val HEARD = mapOf("pauline" to 2444, "selene" to 2445, "meteora" to 2446, "rimae" to 2447)

    val SUQAHS = 4527..4533

    private val departKey = AttributeKey<Route>()
    private val jackKey = AttributeKey<Npc>()

    private fun stage(player: Player) = LunarDiplomacy.stage(player)

    private fun between(player: Player, from: Int, before: Int) = stage(player) in from until before

    private fun held(player: Player, item: Int) = player.inventory.contains(item)

    private fun swap(player: Player, take: List<Int>, give: Int): Boolean {
        if (take.any { !held(player, it) }) return false
        take.forEach { player.inventory.remove(it) }
        player.inventory.add(give)
        return true
    }

    // ------------------------------------------------------------------------------------------- login, reset, stage

    fun sync(player: Player) {
        val rubbed = LunarTalk.symbols(player)
        // Varbits 2432-2435 are the same bits of varp 824 as the first two dice of the Dream World (2399, 2400): hands off while he dreams.
        if (!between(player, LunarTalk.DREAM, LunarTalk.DEFEATED)) {
            SYMBOLS.forEach { (obj, symbol) -> player.setVarbit(symbol.varbit, if (obj in rubbed) 2 else 0) }
        }
        LunarTalk.PIECES.forEach { player.setVarbit(GIVEN.getValue(it.key), if (LunarTalk.given(player, it)) 1 else 0) }
        HEARD.forEach { (name, varbit) -> player.setVarbit(varbit, if (LunarTalk.flag(player, name)) 1 else 0) }
        player.setVarbit(BRAZIER_LIT, if (LunarTalk.flag(player, "brazier")) 1 else 0)
        placeJack(player)
    }

    /** Birds-Eye Jack is on no spawn list: the player's own copy stands aboard whichever ship he is on. */
    private fun placeJack(player: Player) {
        val old = player.attr[jackKey]
        val want =
            when {
                !between(player, LunarTalk.SAILED, LunarTalk.COMPLETE) -> null
                stage(player) >= LunarTalk.LUNAR_ISLE -> Tile(2140, 3899, 0)
                else -> Tile(2224, 3790, 0)
            }
        if (old != null && old.isSpawned() && old.tile == want) return
        removeJack(player)
        if (want == null) return
        val jack = Npc(player, Npcs.BIRDSEYE_JACK, want, player.world).apply { respawnOverride = false; walkRadius = 0 }
        player.world.spawn(jack)
        player.attr[jackKey] = jack
    }

    fun removeJack(player: Player) {
        player.attr[jackKey]?.let { if (it.isSpawned()) player.world.remove(it) }
        player.attr.remove(jackKey)
    }

    // ------------------------------------------------------------------------------------------- ships

    /** Opens a main-screen window and waits: only in a WEAK task or a conversation, a STANDARD task is paused by its own fade (N49). */
    private suspend fun QueueTask.fadeTo(tile: Tile, arrived: () -> Unit = {}) {
        player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.moveTo(tile) // NOT-QUEST-TRAVEL: every caller asks confirmQuestTravel first
        arrived()
        player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.closeMainInterface()
    }

    /**
     * A crossing picked in the middle of a conversation leaves when that conversation is over: its remaining lines are actions, and
     * any action breaks off the 7-second countdown (bot 23-12: "Your action was cancelled." and the boat never left).
     */
    fun ferryAfterTalk(player: Player, to: Route) { player.attr[departKey] = to }

    /** Around each transcript: [ferryAfterTalk]'s crossing starts here. */
    fun depart(player: Player) {
        val to = player.attr[departKey] ?: return
        player.attr.remove(departKey)
        ferry(player, to)
    }

    fun cancelDeparture(player: Player) = player.attr.remove(departKey)

    /**
     * Owner 2026-09-26/27: a Dangerous landing always asks first (interface 382), a safe one never. Its own task: the 7-second
     * countdown starts after the answer.
     */
    fun ferry(player: Player, route: Route) {
        if (!AreaState.isDangerous(route.landing)) return cross(player, route)
        player.queue(TaskPriority.WEAK) { if (DangerWarning.confirmQuestTravel(this, route.landing)) cross(player, route) }
    }

    /** An ordinary crossing: behind the Deadman 7-second transport rule. */
    private fun cross(player: Player, route: Route) {
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
            player.lockingQueue(TaskPriority.WEAK, lockState = LockState.FULL) { fadeTo(route.landing) }
        }
    }

    /** Inside a conversation: nothing else may move the player, and a broken off scene unlocks him. */
    private suspend fun scene(task: QueueTask, player: Player, run: suspend QueueTask.() -> Unit) {
        val before = player.lock
        player.lock = LockState.FULL
        task.terminateAction = { player.lock = LockState.NONE }
        task.run()
        task.terminateAction = null
        player.lock = before
    }

    suspend fun sailToCove(task: QueueTask, player: Player) {
        if (!DangerWarning.confirmQuestTravel(task, Route.COVE.landing)) return
        scene(task, player) {
            fadeTo(Route.COVE.landing) { if (stage(player) == LunarTalk.SEAL) LunarDiplomacy.moveOn(player, LunarTalk.SAILED) }
        }
    }

    suspend fun sailCircle(task: QueueTask, player: Player) =
        scene(task, player) {
            fadeTo(player.tile)
            player.message("The Lady Zay sails right round the island and back to the cove.")
            if (stage(player) == LunarTalk.SAILED) LunarDiplomacy.moveOn(player, LunarTalk.CIRCLED)
        }

    suspend fun sailToIsle(task: QueueTask, player: Player) {
        if (!DangerWarning.confirmQuestTravel(task, Route.LUNAR_ISLE.landing)) return
        scene(task, player) { fadeTo(Route.LUNAR_ISLE.landing) { LunarDiplomacy.moveOn(player, LunarTalk.LUNAR_ISLE) } }
    }

    /** The first walk into the Moon Clan's town. */
    fun enterTown(player: Player) {
        if (stage(player) != LunarTalk.LUNAR_ISLE) return
        LunarDiplomacy.moveOn(player, LunarTalk.TOWN)
        player.forceChat("Here goes nothing!")
    }

    // ------------------------------------------------------------------------------------------- the five symbols

    /** The lit emerald lantern on [obj]: a glimpse of the symbol, then the menu that rubs it out. */
    fun inspect(player: Player, obj: GameObject) {
        val symbol = SYMBOLS[obj.id] ?: return
        if (!between(player, LunarTalk.SYMBOLS, LunarTalk.LUNAR_ISLE) || obj.id in LunarTalk.symbols(player)) return player.message("Nothing interesting happens.")
        player.queue {
            scene(this, player) {
                player.faceTile(symbol.face ?: obj.tile)
                wait(1)
                player.animate(symbol.animation)
                wait(2)
                player.setVarbit(symbol.varbit, 1)
                wait(4)
                player.setVarbit(symbol.varbit, 0)
            }
            player.attr[LunarTalk.pendingSymbol] = obj.id
            LunarTalk.play(this, Npcs.CABIN_BOY, "pirates-cove-using-the-emerald-lantern-on-the-ship-s-scenery-if-the-scenery-has-a-symbol")
        }
    }

    fun rubbed(player: Player, symbol: Int) {
        player.animate(832)
        player.playSound(1699)
        SYMBOLS[symbol]?.let { player.setVarbit(it.varbit, 2) }
    }

    // ------------------------------------------------------------------------------------------- potion, kindling, clothes

    /** Herb and vial to the next vial; either herb may go in first. */
    val HERBS =
        listOf(
            Triple(Items.CLEAN_GUAM, Items.VIAL_OF_WATER_9086, Items.GUAM_VIAL),
            Triple(Items.CLEAN_MARRENTILL, Items.VIAL_OF_WATER_9086, Items.MARR_VIAL),
            Triple(Items.CLEAN_MARRENTILL, Items.GUAM_VIAL, Items.GUAMMARR_VIAL),
            Triple(Items.CLEAN_GUAM, Items.MARR_VIAL, Items.GUAMMARR_VIAL),
        )

    fun mix(player: Player, herb: Int, vial: Int) {
        val result = HERBS.first { it.first == herb && it.second == vial }.third
        if (stage(player) < LunarTalk.POTION_TASK || !swap(player, listOf(herb, vial), result)) return
        player.message("You mix the herb into the vial.")
        player.animate(363)
        player.playSound(2608)
        player.addXp(Skills.HERBLORE, 84.0)
    }

    fun addTooth(player: Player) {
        if (stage(player) >= LunarTalk.POTION_TASK) swap(player, listOf(Items.GROUND_TOOTH, Items.GUAMMARR_VIAL), Items.WAKING_SLEEP_VIAL)
    }

    fun fillVial(player: Player) {
        if (stage(player) < LunarTalk.POTION_TASK) return player.message("You have no reason to fill that vial yet.")
        if (!swap(player, listOf(Items.EMPTY_VIAL), Items.VIAL_OF_WATER_9086)) return
        player.filterableMessage("You fill the vial from the sink.")
        player.animate(832)
        player.playSound(2609)
    }

    /** The emerald lens in a filled, unlit bullseye lantern: the glass lens comes out (donor OilLights.plugin.js). */
    fun swapLens(player: Player) {
        if (!swap(player, listOf(Items.BULLSEYE_LANTERN_4548, Items.EMERALD_LENS), Items.EMERALD_LANTERN)) return
        giveOrDrop(player, Item(Items.LANTERN_LENS))
        player.filterableMessage("You replace the lantern lens with the emerald lens.")
    }

    fun soak(player: Player) {
        if (!between(player, LunarTalk.KINDLING_GIVEN, LunarTalk.COMPLETE) || !swap(player, listOf(Items.WAKING_SLEEP_VIAL, Items.KINDLING), Items.SOAKED_KINDLING)) return
        giveOrDrop(player, Item(Items.EMPTY_VIAL))
        player.message("You soak the kindling with the potion.")
    }

    private class Leather(val item: Int, val name: String, val xp: Double, val message: String)

    private val LEATHER =
        listOf(
            Leather(Items.LUNAR_TORSO, "Lunar Torso", 35.0, "You make a Lunar Torso."),
            Leather(Items.LUNAR_LEGS, "Lunar Trousers", 30.0, "You make some Lunar Trousers."),
            Leather(Items.LUNAR_GLOVES, "Lunar Gloves", 25.0, "You make some Lunar Gloves."),
            Leather(Items.LUNAR_BOOTS, "Lunar Boots", 25.0, "You make some Lunar Boots."),
        )

    fun sew(player: Player) {
        if (!between(player, LunarTalk.STAFF_GIVEN, LunarTalk.KINDLING_GIVEN)) return player.message("You are not ready to make lunar clothing yet.")
        if (!held(player, Items.NEEDLE) || !held(player, Items.THREAD)) return player.message("You need a needle and thread to craft lunar clothing.")
        player.queue {
            val piece = LEATHER.getOrNull(options(*LEATHER.map { it.name }.toTypedArray(), "Cancel", title = "Which item would you like to make?") - 1) ?: return@queue
            if (!held(player, Items.SUQAH_LEATHER)) return@queue
            player.animate(1249)
            wait(1)
            if (!held(player, Items.THREAD) || !swap(player, listOf(Items.SUQAH_LEATHER), piece.item)) return@queue
            player.inventory.remove(Items.THREAD)
            player.message(piece.message)
            player.addXp(Skills.CRAFTING, piece.xp)
        }
    }

    fun mineOre(player: Player, pickAnimation: Int?) {
        if (stage(player) < LunarTalk.STAFF_GIVEN) return player.message("You have no reason to mine this.")
        if (pickAnimation == null) return player.message("You need a pickaxe to mine the stalagmite.")
        if (player.inventory.isFull) return player.message("You need a free inventory space for the lunar ore.")
        player.queue {
            player.message("You swing your pick at the rock.")
            player.animate(pickAnimation)
            wait(3)
            player.animate(-1)
            if (player.inventory.add(Items.LUNAR_ORE).hasSucceeded()) player.message("You manage to mine some Lunar ore.")
        }
    }

    fun smelt(player: Player) {
        if (stage(player) < LunarTalk.STAFF_GIVEN) return player.message("You are not ready to work lunar ore yet.")
        player.queue {
            player.animate(3243)
            wait(3)
            if (!swap(player, listOf(Items.LUNAR_ORE), Items.LUNAR_BAR)) return@queue
            player.message("You retrieve a lunar bar from the furnace.")
            player.addXp(Skills.SMITHING, 6.2)
        }
    }

    fun smithHelm(player: Player) {
        if (!between(player, LunarTalk.STAFF_GIVEN, LunarTalk.KINDLING_GIVEN)) return player.message("Nothing interesting happens.")
        if (!held(player, Items.HAMMER)) return player.message("You need a hammer to work the lunar bar.")
        player.queue {
            if (options("Yes.", "No.", title = "Would you like to make a Lunar helm?") != 1) return@queue
            player.animate(898)
            player.playSound(2721)
            wait(2)
            if (!swap(player, listOf(Items.LUNAR_BAR), Items.LUNAR_HELM)) return@queue
            player.message("You hammer the Lunar bar and make a Lunar Helm.")
            player.addXp(Skills.SMITHING, 25.0)
        }
    }

    /** The altars in their order: air, fire, water, earth. */
    val STAFF_STEPS =
        listOf(
            Triple("Air", Items.DRAMEN_STAFF, Items.LUNAR_STAFF__PT1),
            Triple("Fire", Items.LUNAR_STAFF__PT1, Items.LUNAR_STAFF__PT2),
            Triple("Water", Items.LUNAR_STAFF__PT2, Items.LUNAR_STAFF__PT3),
            Triple("Earth", Items.LUNAR_STAFF__PT3, Items.LUNAR_STAFF),
        )

    fun imbue(player: Player, staff: Int, result: Int) {
        if (!between(player, LunarTalk.POTION_GIVEN, LunarTalk.KINDLING_GIVEN)) return player.message("Nothing interesting happens.")
        player.queue {
            player.animate(4406)
            player.playSound(98)
            wait(2)
            if (!swap(player, listOf(staff), result)) return@queue
            player.message("Your staff changed its properties.")
            if (result == Items.LUNAR_STAFF) player.message("You now have the Lunar staff!")
        }
    }

    private val RING_SPOT = Tile(2078, 3863, 0)

    fun atRing(tile: Tile) = tile.height == 0 && tile.isWithinRadius(RING_SPOT, 1)

    /** True when the spade was used on Selene's flowers. */
    fun dig(player: Player): Boolean {
        if (!atRing(player.tile) || !between(player, LunarTalk.STAFF_GIVEN, LunarTalk.KINDLING_GIVEN)) return false
        val ring = LunarTalk.PIECES.first { it.key == "ring" }
        if (held(player, ring.item) || LunarTalk.given(player, ring)) {
            player.message("You already have the lunar ring.")
            return true
        }
        player.animate(830)
        player.playSound(1470)
        player.queue { LunarTalk.play(this, Npcs.SELENE, "obtaining-the-lunar-clothing-digging-up-the-lunar-ring") }
        return true
    }

    /** Meteora's tiara: one Suqah in two has it, once she has asked for it (OSRS Wiki "A special tiara"; donor handleQuestItemDrop). */
    fun tiaraFalls(player: Player): Boolean =
        between(player, LunarTalk.STAFF_GIVEN, LunarTalk.KINDLING_GIVEN) && LunarTalk.flag(player, "meteora") &&
            !held(player, Items.A_SPECIAL_TIARA) && !held(player, Items.LUNAR_AMULET) && !LunarTalk.given(player, LunarTalk.PIECES.first { it.key == "amulet" })

    /** The Astral altar serves nobody before the quest is done; the bought Lunar unlock opens it too. */
    fun mayUseAltar(player: Player): Boolean = stage(player) >= LunarTalk.COMPLETE || player.attr[UnlockNpcRewards.LUNAR_MAGIC_UNLOCKED] == true

    // ------------------------------------------------------------------------------------------- the ceremonial brazier

    fun lightBrazier(player: Player) {
        when {
            stage(player) < LunarTalk.KINDLING_GIVEN -> player.message("You are not ready to take part in the Moon Clan ceremony yet.")
            LunarTalk.flag(player, "brazier") -> player.message("The brazier is already lit.")
            !held(player, Items.TINDERBOX_590) -> player.message("You need a tinderbox to light the brazier.")
            else ->
                player.queue {
                    wait(1)
                    LunarTalk.flag(player, "brazier", true)
                    player.setVarbit(BRAZIER_LIT, 1)
                    player.playSound(2597)
                    player.playSound(2596, delay = 15)
                }
        }
    }

    fun extinguish(player: Player) {
        LunarTalk.flag(player, "brazier", false)
        player.setVarbit(BRAZIER_LIT, 0)
    }

    fun kindlingOnBrazier(player: Player) {
        if (!between(player, LunarTalk.KINDLING_GIVEN, LunarTalk.COMPLETE)) return player.message("You are not ready to take part in the Moon Clan ceremony yet.")
        player.queue { LunarTalk.play(this, Npcs.ETHEREAL_MAN, "visiting-the-dream-world-using-soaked-kindling-on-the-brazier") }
    }

    /** The transcript's own step, after its warnings for an unlit brazier and missing clothes. */
    fun useKindling(player: Player) {
        when {
            !between(player, LunarTalk.KINDLING_GIVEN, LunarTalk.COMPLETE) -> return
            !LunarTalk.flag(player, "brazier") -> player.message("You need to light the brazier first.")
            !LunarTalk.wearsCeremonial(player) -> player.message("You need to wear all of the lunar ceremonial equipment and hold the lunar staff.")
            player.inventory.remove(Items.SOAKED_KINDLING).hasFailed() -> player.message("You need the soaked kindling.")
            else -> LunarDream.enter(player)
        }
    }
}
