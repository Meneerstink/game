package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import java.lang.ref.WeakReference

/**
 * The fight steps of the short quests (owner 2026-09-26: "add fights to the short quest"). The step's npc sends the
 * player in; the foe is a real cache npc with its normal combat definition and drops, spawned for this player alone
 * ([Npc.owner]: only the owner sees and fights it, like the Restless Ghost's skeleton warlock) on the step's fight tile.
 * Killing it completes the step. It disappears when the player leaves (20 tiles), logs out, dies or the stage moves on;
 * speaking to the step's npc again brings it back. Deaths follow the normal death rules of the place.
 */
object QuestFights {
    private val FOE_QUEST = AttributeKey<Int>()
    private val FOE_STAGE = AttributeKey<Int>()
    private val FOE_POS = AttributeKey<Int>()
    private val ACTIVE_FOE = AttributeKey<WeakReference<Npc>>()
    private val NOT_ARRIVED = AttributeKey<Long>()

    /** QUESTS-VOLLEDIG/41: the player a world npc fights as his quest foe (a challenge step). */
    private val FOE_FOR = AttributeKey<WeakReference<Player>>()

    /** How close the player has to be to the fight tile for the foe to appear. */
    const val REACH = 15

    /** Beyond this distance from the foe the fight is abandoned. */
    const val LEASH = 20

    /** How many walkable tiles round the player a foe may appear on (a radius of about 12 on open ground). */
    const val NEAR_WALK = 600

    /**
     * How many steps on foot the foe's tile may be from the player for the fight to start: [REACH] tiles diagonally over open
     * ground are 30 steps north/east/south/west, plus a little for a corner.
     */
    const val NEAR_STEPS = 36

    /**
     * O23 (owner 22-11 'na vorm 3 gehaald'): a last form that only shows itself once the step is passed, keyed by the foe whose
     * kill passes it. OSRS Wiki, The Fremennik Trials: "You only need to defeat Koschei for the first 3 rounds" - his fourth form
     * (255 Hitpoints, 255 Defence) still rises with its shout, then leaves; it never attacks and its kill counts for nothing.
     */
    private val FINALE = mapOf(gg.rsmod.plugins.api.cfg.Npcs.KOSCHEI_THE_DEATHLESS_1292 to (gg.rsmod.plugins.api.cfg.Npcs.KOSCHEI_THE_DEATHLESS_1293 to "Now you face my final form!"))

    /** How long (ticks) a [FINALE] form stays before it leaves. */
    private const val FINALE_TICKS = 6

    fun active(player: Player): Npc? = player.attr[ACTIVE_FOE]?.get()?.takeIf { it.isSpawned() && it.isAlive() }

    /** Spawns the foe of [quest]'s fight step [stage] for [player]; false when it cannot (wrong place or no fight). */
    fun start(player: Player, quest: ShortQuest, stage: Int): Boolean {
        val fight = quest.steps.getOrNull(stage - 1)?.fight ?: return false
        if (active(player) != null) return true
        if (player.tile.height != fight.tile.height || !player.tile.isWithinRadius(fight.tile, REACH)) {
            player.message("${fight.subject} waits for you at ${quest.steps[stage - 1].place ?: "the quest location"}.")
            return false
        }
        // Still landing (teleport lock): the foe's first attack would be dropped and it would stand idle; the helper tick
        // starts the fight once the player is free (conform quests 2026-10-07, Song of the Elves armed Mourner).
        if (player.isLocked()) return false
        val world = player.world
        // QUESTS-VOLLEDIG/41 (hoofdchat 20: two Dads during the fight): a challenger that stands in the world (Dad 1125 in his
        // arena) fights the player himself, as in OSRS and Darkan-727 Dad.kt - no second, owned copy next to him.
        if (fight.challenge) {
            val own = worldFoe(player, fight.npc)
            if (own != null) {
                own.attr[FOE_QUEST] = quest.slot
                own.attr[FOE_STAGE] = stage
                own.attr[FOE_FOR] = WeakReference(player)
                player.attr[ACTIVE_FOE] = WeakReference(own)
                own.forceChat(fight.shout)
                player.message("<col=ef1020>${fight.subject} ${if (fight.level > 0) "(level ${fight.level}) " else ""}attacks! Dying here follows the normal death rules of this area.")
                own.attack(player)
                leash(player, quest, stage, own, fight)
                return true
            }
        }
        val at = spawnTile(player, fight.npc, fight.tile)
        // Not there yet on foot (Q14-DEMON-ONBEREIKBAAR): the foe comes when the player has walked round.
        if (!arrivedOnFoot(player, fight, at)) return false
        val foe = Npc(player, fight.npc, at, world)
        foe.respawnOverride = false
        foe.attr[FOE_QUEST] = quest.slot
        foe.attr[FOE_STAGE] = stage
        if (!world.spawn(foe)) return false
        player.attr[ACTIVE_FOE] = WeakReference(foe)
        hideWorldTwin(player, fight)
        foe.forceChat(fight.shout)
        player.message("<col=ef1020>${fight.subject} ${if (fight.level > 0) "(level ${fight.level}) " else ""}attacks! Dying here follows the normal death rules of this area.")
        foe.attack(player)
        leash(player, quest, stage, foe, fight)
        return true
    }

    /**
     * QUESTS-VOLLEDIG/44: 17 fight steps (Elvarg, Melzar, the Khazard Warlord ...) have the same npc standing on the fight tile for
     * everyone. While [player] fights his own copy he does not see that one, so there is one foe, as in OSRS.
     */
    private fun hideWorldTwin(
        player: Player,
        fight: QuestFight,
    ) {
        val world = player.world
        val twin =
            world.npcs.firstOrNull {
                it.id == fight.npc && it.owner == null && it.isSpawned() && isTwinTile(it.spawnTile, fight.tile)
            } ?: return
        player.hiddenNpc = twin
        world.queue {
            while (player.isOnline && player.attr[ACTIVE_FOE] != null && player.tile.isWithinRadius(fight.tile, LEASH * 2)) wait(1)
            if (player.hiddenNpc === twin) player.hiddenNpc = null
        }
    }

    /** Whether a world npc that belongs on [spawn] is the one standing on the fight tile (not another one of a group). */
    fun isTwinTile(
        spawn: Tile,
        fight: Tile,
    ): Boolean = spawn.height == fight.height && spawn.isWithinRadius(fight, 2)

    /** The world npc [npcId] near [player] that nobody fights as a quest foe now; null when there is none. */
    private fun worldFoe(
        player: Player,
        npcId: Int,
    ): Npc? =
        player.world.npcs.firstOrNull {
            it.id == npcId && it.owner == null && it.isSpawned() && it.isAlive() && it.tile.height == player.tile.height &&
                it.tile.isWithinRadius(player.tile, REACH) && it.attr[FOE_FOR]?.get().let { p -> p == null || p == player || !p.isOnline }
        }

    /** The player [npc] fights as a quest foe ([owner][Npc.owner] or a world challenger); null for any other npc. */
    fun foeOf(npc: Npc): Player? = npc.owner as? Player ?: npc.attr[FOE_FOR]?.get()

    /** QUESTS-VOLLEDIG/41: a world challenger stops being [player]'s quest foe and stays where it is for everyone else. */
    private fun release(foe: Npc) {
        foe.attr.remove(FOE_QUEST)
        foe.attr.remove(FOE_STAGE)
        foe.attr.remove(FOE_FOR)
        foe.hitModifier = null
        foe.resetInteractions()
    }

    /**
     * QUESTS-VOLLEDIG/40: [player]'s foe gives up (Dad: "Stop! You win."): it stops being his foe without a kill - a world
     * challenger stays for everyone else, an owned copy goes. The caller completes the step.
     */
    fun yielded(
        player: Player,
        foe: Npc,
    ) {
        player.attr.remove(ACTIVE_FOE)
        if (foe.owner == null) release(foe) else if (foe.isSpawned()) player.world.remove(foe)
    }

    /** The foe leaves when its player goes (20 tiles), logs out, dies or the stage moves on; it comes back on return. */
    private fun leash(player: Player, quest: ShortQuest, stage: Int, foe: Npc, fight: QuestFight) {
        val world = player.world
        // A world task, never foe.queue: an npc runs only the head of its own queue, so this endless watcher sat in front of the
        // foe's combat loop and the foe never followed or hit (owner 2026-09-27: "dharok the wretched volgt niet").
        world.queue {
            while (foe.isSpawned() && foe.isAlive() && (foe.owner != null || foe.attr[FOE_FOR]?.get() == player)) {
                wait(5)
                val gone = !player.isOnline || player.isDead() || !player.tile.isWithinRadius(foe.tile, LEASH) || quest.stage(player) != stage
                if (gone && foe.isSpawned() && foe.isAlive()) {
                    if (foe.owner == null) release(foe) else world.remove(foe)
                    player.attr.remove(ACTIVE_FOE)
                    if (player.isOnline && !player.isDead()) player.message("${fight.subject} has fled. Return to ${quest.steps[stage - 1].place ?: "the quest location"} to face it again.")
                }
            }
        }
    }

    /**
     * Q14-DEMON-ONBEREIKBAAR (bot replay 21-11): [REACH] is a straight distance, so a fight started through a cave wall - after
     * Underground Pass' third demon the next step's Kalrag appeared in the cave behind the wall, 7 tiles away but 56 steps on foot;
     * it could not walk to the player ("no route") and stood there. A foe now appears only when the tile it would appear on is at
     * most [NEAR_STEPS] steps on foot from the player. A foe no tile fits (spawnTile's last resort, the fight tile itself) is not
     * held back. The answer for a tile the player stands on is remembered, so the helper tick does not search every tick.
     */
    private fun arrivedOnFoot(
        player: Player,
        fight: QuestFight,
        at: Tile,
    ): Boolean {
        val key = (fight.npc.toLong() shl 40) or (player.tile.x.toLong() shl 20) or (player.tile.z.toLong() shl 4) or player.tile.height.toLong()
        if (player.attr[NOT_ARRIVED] == key) return false
        val arrived = (if (fight.behindObstacle) fight.tile else at) in walkSteps(player, NEAR_STEPS) || (at == fight.tile && at !in Landing.pocket(player.world.collision, player.tile, NEAR_WALK))
        if (arrived) player.attr.remove(NOT_ARRIVED) else player.attr[NOT_ARRIVED] = key
        return arrived
    }

    /** The tiles within [limit] steps on foot (north/east/south/west) of [player]. */
    private fun walkSteps(
        player: Player,
        limit: Int,
    ): Set<Tile> {
        val collision = player.world.collision
        val seen = hashSetOf(player.tile)
        var ring = listOf(player.tile)
        repeat(limit) {
            val next = ArrayList<Tile>()
            for (tile in ring) for (dir in gg.rsmod.game.model.Direction.NESW) {
                if (!collision.canStep(tile, dir)) continue
                val to = tile.step(dir)
                if (seen.add(to)) next += to
            }
            if (next.isEmpty()) return seen
            ring = next
        }
        return seen
    }

    /** A kill of a quest foe by its owner completes the step: its items, then the next stage (or the quest). */
    fun onKilled(killer: Player, npc: Npc) {
        val slot = npc.attr[FOE_QUEST] ?: return
        val stage = npc.attr[FOE_STAGE] ?: return
        if (foeOf(npc) != killer) return
        if (npc.owner == null) {
            npc.attr.remove(FOE_FOR)
            npc.hitModifier = null
        }
        val quest = FoundationQuests.SHORT.firstOrNull { it.slot == slot } ?: return
        if (quest.stage(killer) != stage) return
        val fight = quest.steps[stage - 1].fight ?: return
        // A foe with a second form (Damis) or waves (Knight Waves): the next one comes, only the last kill counts.
        val pos = npc.attr[FOE_POS] ?: 0
        val next = fight.chain.getOrNull(pos) // by position: a chain may repeat an npc id (the five mudskippers 3422/3423)
        if (next != null) {
            val (second, shout) = next
            val world = killer.world
            val foe = Npc(killer, second, spawnTile(killer, second, if (fight.chainAtTile) fight.tile else npc.tile), world)
            foe.respawnOverride = false
            foe.attr[FOE_QUEST] = slot
            foe.attr[FOE_STAGE] = stage
            foe.attr[FOE_POS] = pos + 1
            if (world.spawn(foe)) {
                killer.attr[ACTIVE_FOE] = WeakReference(foe)
                if (shout.isNotEmpty()) foe.forceChat(shout)
                foe.attack(killer)
                leash(killer, quest, stage, foe, fight)
                return
            }
        }
        killer.attr.remove(ACTIVE_FOE)
        FINALE[npc.id]?.let { (last, shout) -> showFinale(killer, last, shout, npc.tile) }
        FoundationQuests.completeStep(killer, quest, stage)
    }

    /** Spawns a [FINALE] form for [player] alone; it shouts, stands and leaves after [FINALE_TICKS]. */
    private fun showFinale(
        player: Player,
        id: Int,
        shout: String,
        near: Tile,
    ) {
        val world = player.world
        val form = Npc(player, id, spawnTile(player, id, near), world)
        form.respawnOverride = false
        if (!world.spawn(form)) return
        // Only shown: it can neither be attacked nor fight back (run 4 test: a clicked fourth Koschei swung back for its 6 ticks).
        form.lock = gg.rsmod.game.model.LockState.FULL_WITH_DAMAGE_IMMUNITY
        form.forceChat(shout)
        form.facePawn(player)
        world.queue {
            wait(FINALE_TICKS)
            if (form.isSpawned()) world.remove(form)
        }
    }

    /**
     * Where a foe of [player] appears (conform quests 2026-10-07): [wanted] when the player can walk to it and the foe would
     * not stand on the player, else the nearest such tile. King's Ransom's third knight appeared on the fight tile the player
     * stood on; stacked, player and knight stepped out and back every tick and never came orthogonally next to each other.
     * Song of the Elves' armed Mourner stood behind a wall of West Ardougne: "I can't reach that!".
     */
    fun spawnTile(player: Player, npcId: Int, wanted: Tile): Tile {
        val world = player.world
        val size = world.definitions.getNullable(NpcDef::class.java, npcId)?.size?.coerceAtLeast(1) ?: 1
        // A short walk only (breadth-first, nearest tiles first): with 2048 tiles a fight tile on the far side of a wall counted as
        // "reachable" round the building, and Song of the Elves' elf warrior stood outside Lletya's hall with no route to the
        // player inside (quests run 2026-10-10). Within NEAR_WALK tiles the foe always walks straight up to the player.
        val reachable = Landing.pocket(world.collision, player.tile, NEAR_WALK)
        fun fits(t: Tile): Boolean {
            for (dx in 0 until size) for (dz in 0 until size) {
                val f = Tile(t.x + dx, t.z + dz, t.height)
                if (f == player.tile || f !in reachable) return false
            }
            return true
        }
        if (fits(wanted)) return wanted
        return reachable.filter { it.height == wanted.height && fits(it) }.minByOrNull { it.getDistance(wanted) } ?: wanted
    }

    private fun questNpcName(quest: ShortQuest, stage: Int): String =
        FoundationQuests.NPC_NAMES[quest.steps[stage - 1].npc] ?: "the quest's contact"

    /** N211: puts [fight]'s summoning item in the inventory (bank as a fallback) when the player has none of it. */
    fun handTriggerItem(
        player: Player,
        fight: QuestFight,
    ) {
        val item = fight.trigger?.item ?: return
        if (player.inventory.contains(item) || player.bank.contains(item)) return
        if (!player.inventory.add(item, 1).hasSucceeded()) player.bank.add(item, 1)
    }

    /**
     * N211: [item] used on [obj] - when it is the trigger of the player's current fight step and he is at the fight, the foe
     * appears. Returns false when this use is not a summoning (the caller says "Nothing interesting happens").
     */
    fun trigger(
        player: Player,
        item: Int,
        obj: Int,
    ): Boolean {
        FoundationQuests.SHORT.forEach { quest ->
            val stage = quest.stage(player)
            val fight = quest.steps.getOrNull(stage - 1)?.fight ?: return@forEach
            val trigger = fight.trigger ?: return@forEach
            if (trigger.item != item || trigger.obj != obj) return@forEach
            if (active(player) != null) return true
            return start(player, quest, stage)
        }
        return false
    }
}
