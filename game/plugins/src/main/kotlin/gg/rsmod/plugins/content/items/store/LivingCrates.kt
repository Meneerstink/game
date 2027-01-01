package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.optionText
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.combat.isAttacking
import gg.rsmod.plugins.content.combat.isBeingAttacked
import gg.rsmod.plugins.content.skills.summoning.Familiar
import kotlin.random.Random

/**
 * LEVENDE-CRATES-2912 (owner 29-12, his "hhahhahahahahhhaha" on the playable example and "ja" on three characters): a Store box that comes alive,
 * refuses, argues and only then opens. Texts, order, sounds and movements are those of team/dossiers/STORE-INHOUD-2912/LEVENDE-CRATES.txt.
 *
 * It never costs anything: the box stays in the backpack until [StoreBoxes.open] takes it, so walking away, a teleport, an attack or a logout just
 * ends the joke. The prize is drawn by that one call, as without the joke. For now only an admin sees it.
 */
object LivingCrates {
    enum class Try(val option: String) {
        KICK("Kick it."),
        NICELY("Ask nicely."),
        COIN("Offer it 1 coin."),
        ORDER("Tell it to open up."),
    }

    enum class Crate(
        val box: Int,
        val npc: Int,
        val greeting: String,
        val answers: Map<Try, String>,
        val givesUp: String,
    ) {
        RICH(
            StoreItems.DEAD_RICH_CRATE,
            16210,
            "Did you just TOUCH me? Do you have any idea what I cost?",
            mapOf(
                Try.KICK to "My grandmother was a bank booth. She kicked harder than you.",
                Try.NICELY to "Wow. You actually did it. No.",
                Try.COIN to "One coin? I burp bigger than that.",
                Try.ORDER to "I don't have legs. Why am I running?",
            ),
            "Fine. FINE! You're annoying. But I'm keeping my dignity.",
        ),
        DEATH(
            StoreItems.DEATH_CRATE,
            16211,
            "Hello friend. Put your hand inside. It's warm.",
            mapOf(
                Try.KICK to "Harder.",
                Try.NICELY to "Such good manners. I'll eat you last.",
                Try.COIN to "Keep it. You'll need it for the ferryman.",
                Try.ORDER to "I only open from the inside. Come in.",
            ),
            "Take the sword. We both know what you're going to do with it.",
        ),
        COLD(
            StoreItems.DEAD_COLD_CHEST,
            16212,
            "Shut the door! You're letting the heat in!",
            mapOf(
                Try.KICK to "Ten out of ten. Do it again.",
                Try.NICELY to "Zzz... go away... zzz.",
                Try.COIN to "What do I need money for? I'm a fridge.",
                Try.ORDER to "Come back when it's winter.",
            ),
            "All right. Take it and close the lid.",
        ),
    }

    fun of(box: Int): Crate? = Crate.values().firstOrNull { it.box == box }

    /** The boxes this account has met: the first of each kind always refuses twice. */
    private val MET = AttributeKey<String>(persistenceKey = "living_crates_met")
    private val OUT = AttributeKey<Npc>()
    private val LAST_OPENED = AttributeKey<Int>()

    /** Who opens one box after the other (within half a minute) is not stopped again. */
    private const val IN_A_ROW = 50
    private const val REFUSES_ONE_IN = 10
    private const val FIRST_REFUSALS = 2

    /** How often a box refuses: the [first] of its kind twice, after that one in ten, once. */
    fun refusals(
        first: Boolean,
        inARow: Boolean,
        random: Random,
    ): Int =
        when {
            first -> FIRST_REFUSALS
            inARow -> 0
            random.nextInt(REFUSES_ONE_IN) == 0 -> 1
            else -> 0
        }

    private fun met(player: Player) = player.attr[MET].orEmpty().split(';').mapNotNull { it.toIntOrNull() }.toSet()

    /** Option Open of a box in the backpack. */
    fun open(
        player: Player,
        slot: Int,
        random: Random = Random.Default,
    ) {
        val box = player.inventory[slot]?.id ?: return
        val crate = of(box)
        if (player.attr[OUT]?.isSpawned() == true) return
        val now = player.world.currentCycle
        val inARow = player.attr[LAST_OPENED]?.let { now - it in 0 until IN_A_ROW } == true
        val refusals = if (crate == null || !mayLive(player, crate)) 0 else refusals(box !in met(player), inARow, random)
        if (crate == null || refusals == 0) {
            openNow(player, slot)
            return
        }
        player.queue(TaskPriority.WEAK) { joke(this, crate, refusals) }
    }

    private fun openNow(
        player: Player,
        slot: Int,
    ): StoreBoxes.Drawn? {
        var drawn: StoreBoxes.Drawn? = null
        val result = StoreBoxes.open(player, slot) { drawn = it }
        if (result == StoreBoxes.Result.OPENED) player.attr[LAST_OPENED] = player.world.currentCycle
        StoreChests.report(player, result)
        return drawn
    }

    /** No joke in a fight, in the Wilderness, without room for the prize or without a place for the box to stand. */
    private fun mayLive(
        player: Player,
        crate: Crate,
    ): Boolean {
        val config = StoreBoxConfig.current ?: return false
        return player.world.privileges.isEligible(player.privilege, Privilege.ADMIN_POWER) &&
            player.world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, crate.npc)?.name == StoreItems.ALL.getValue(crate.box).first &&
            !player.isAttacking() && !player.isBeingAttacked() && player.tile.getWildernessLevel() == 0 &&
            StoreBoxes.hasRoom(player, config) && !Familiar.placementTile(player, crate.npc).sameAs(player.tile)
    }

    private suspend fun joke(
        it: QueueTask,
        crate: Crate,
        refusals: Int,
    ) {
        val player = it.player
        val world = player.world
        val name = StoreItems.ALL.getValue(crate.box).first
        player.message("You try to open the $name.")
        player.playSound(LOCKED)
        it.wait(2)
        player.message("It opens its eyes.")
        player.playSound(CREAK)
        val npc = Npc(player, crate.npc, Familiar.placementTile(player, crate.npc), world)
        npc.respawns = false
        npc.walkRadius = 0
        // Everybody may laugh along; only the owner hears it in his chat box.
        npc.publicOwner = true
        if (!world.spawn(npc)) return
        player.attr[OUT] = npc
        it.terminateCleanup = { remove(player, npc) }
        try {
            player.playSound(APPEAR)
            player.facePawn(npc)
            npc.facePawn(player)
            player.forceChat("WHAT THE...")
            it.wait(2)
            say(it, crate, crate.greeting)
            val left = Try.values().filter { t -> t != Try.COIN || player.inventory.contains(Items.COINS_995) }.toMutableList()
            for (round in 1..refusals) {
                val chosen = it.optionText(left.map { t -> t.option }, title = "What do you do?") ?: return
                val attempt = Try.values().first { t -> t.option == chosen }
                left -= attempt
                refuse(it, crate, npc, attempt)
            }
            say(it, crate, crate.givesUp)
            player.attr[MET] = (met(player) + crate.box).sorted().joinToString(";")
            val slot = player.inventory.rawItems.indexOfFirst { item: Item? -> item?.id == crate.box }
            if (slot < 0) return
            player.playSound(CREAK)
            npc.animate(OPENS)
            it.wait(2)
            val drawn = openNow(player, slot) ?: return
            if (drawn.prize.jackpot) {
                player.playSound(JACKPOT)
                player.forceChat("NO WAY!!")
                if (crate == Crate.RICH) npc.forceChat("My bow... MY BOW!")
            }
            // The movement ends with the box folding away (four ticks); still standing there after it, he would pop up again.
            it.wait(2)
            remove(player, npc)
            if (crate == Crate.RICH) say(it, crate, "Tell the others I was rich.")
            if (crate == Crate.COLD && drawn.pet != null) say(it, crate, "Fine, take the pet. It keeps licking me anyway.")
            player.playSound(APPEAR)
        } finally {
            remove(player, npc)
        }
    }

    private fun remove(
        player: Player,
        npc: Npc,
    ) {
        if (npc.isSpawned()) npc.world.remove(npc)
        if (player.attr[OUT] === npc) player.attr.remove(OUT)
    }

    private suspend fun say(
        it: QueueTask,
        crate: Crate,
        line: String,
    ) = it.chatNpc(line, npc = crate.npc, title = StoreItems.ALL.getValue(crate.box).first, animationOverride = -1)

    private suspend fun refuse(
        it: QueueTask,
        crate: Crate,
        npc: Npc,
        attempt: Try,
    ) {
        val player = it.player
        val rich = crate == Crate.RICH
        when (attempt) {
            Try.KICK -> {
                if (rich) player.forceChat("Open up, you ugly box!")
                it.wait(1)
                player.playSound(KICK_SOUND)
                player.animate(KICK)
                it.wait(2)
                // The Dead Rich Crate slaps back with its tongue; on the ice of the Dead Cold Chest he only hurts himself.
                if (rich) {
                    npc.animate(SLAP)
                    player.playSound(BITE)
                    it.wait(1)
                }
                if (crate != Crate.DEATH) hurt(player)
            }
            Try.NICELY -> if (rich) {
                player.forceChat("Pretty please?")
                it.wait(3)
                player.playSound(LAUGH)
                npc.forceChat("HA HA HA HA!")
                it.wait(3)
                say(it, crate, "'Pretty please'? Say it louder. The Grand Exchange didn't hear you.")
                player.forceChat("PRETTY PLEASE!!")
                it.wait(3)
            }
            Try.COIN -> {
                player.forceChat("Here, one coin.")
                player.playSound(COINS)
                it.wait(2)
                if (rich) {
                    npc.animate(SPIT)
                    it.wait(1)
                    player.playSound(BURP)
                    hurt(player)
                    player.message("The crate spits your coin back at your head.")
                }
            }
            Try.ORDER -> if (rich) {
                say(it, crate, "No thanks. I'm full.")
                player.playSound(APPEAR)
                player.forceChat("Hey! Get back here!")
                run(it, npc)
            }
        }
        it.wait(1)
        say(it, crate, crate.answers.getValue(attempt))
    }

    /** A hit of 0: it never costs anything. */
    private fun hurt(player: Player) {
        player.animate(HURT)
        player.playSound(OUCH)
        player.hit(damage = 0)
        player.forceChat("OW!")
    }

    /** One round over the tiles around him and back to its place. */
    private suspend fun run(
        it: QueueTask,
        npc: Npc,
    ) {
        val player = it.player
        val home = Tile(npc.tile)
        npc.stopMovement()
        listOf(1 to 1, 1 to -1, -1 to -1, -1 to 1).map { (x, z) -> player.tile.transform(x, z) }.sortedBy { corner -> corner.getDistance(home) }.let { corners ->
            for (corner in corners) {
                npc.walkTo(corner)
                it.wait(2)
            }
        }
        npc.walkTo(home)
        it.wait(3)
        npc.facePawn(player)
    }

    // The Mimic's own movements: a slap with the tongue, a spit and the lid that flies open.
    private const val SLAP = 15404
    private const val SPIT = 15405
    private const val OPENS = 15406
    private const val KICK = 423
    private const val HURT = 424

    // Sound effects by their OSRS number, as in the example the owner heard.
    private const val LOCKED = 2402
    private const val CREAK = 5515
    private const val APPEAR = 2307
    private const val KICK_SOUND = 1406
    private const val BITE = 769
    private const val OUCH = 518
    private const val LAUGH = 1192
    private const val BURP = 2135
    private const val COINS = 2303
    private const val JACKPOT = 5439
}
