package gg.rsmod.plugins.content.bosses.giants

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.ForcedMovement
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossFight
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRecords
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.mechanics.hud.LootTracker
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.skills.woodcutting.AxeType

/**
 * The lairs of Obor (Edgeville Dungeon) and Bryophyta (Varrock Sewers), DONOR-2312-BAZEN-KLEIN, as OSRS has them since 25-06-2025:
 * the key opens the gate once and for good, every kill lets one key open the chest, and a click on the chest brings the giant back.
 * A lair is a private copy of the imported map square ([BossArena]); all tiles here are OSRS coordinates.
 */
object GiantLairs {
    class Lair(
        /** The arena, the boss's name in lower case and the prefix of the saved attributes. */
        val key: String,
        val boss: String,
        val npc: Int,
        val region: Int,
        val arena: BossArena,
        val arrival: Tile,
        val home: Tile,
        val keyOsrs: Int,
        val keyName: String,
        /** The chest's entry in the Drop Viewer and its name in the loot tracker. */
        val chestKey: String,
        val chestName: String,
        /** Where the Drop Viewer points: the gate on the real map. */
        val gate: Tile,
        val unlockText: String,
        val lootOnGround: Boolean,
        val create: (Player, InstancedMap) -> GiantFight,
    ) {
        val unlocked = AttributeKey<Boolean>(persistenceKey = "${key}_gate_unlocked")
        val opened = AttributeKey<Int>(persistenceKey = "${key}_chest_opened")
        val keyItem: Int? get() = BossIds.item(keyOsrs)
    }

    val OBOR =
        Lair("obor", "Obor", OborFight.NPC, 12441, BossArena("obor", 3072, 9792, 8, 8, exit = Tile(3095, 9832)), Tile(3092, 9815), Tile(3091, 9799),
            20754, "giant key", "obor_chest", "Chest (Obor's lair)", Tile(3095, 9832), "You use your key to unlock the gate.", lootOnGround = false,
        ) { who, map -> OborFight(who, map) }

    val BRYOPHYTA =
        Lair("bryophyta", "Bryophyta", BryophytaFight.NPC, 12955, BossArena("bryophyta", 3200, 9920, 8, 8, exit = Tile(3174, 9900)), Tile(3214, 9937),
            Tile(3220, 9933), 22374, "mossy key", "bryophyta_chest", "Chest (Bryophyta's lair)", Tile(3174, 9901),
            "Your key fits the gate, causing it to swing open.", lootOnGround = true,
        ) { who, map -> BryophytaFight(who, map) }

    val ALL by lazy { listOf(OBOR, BRYOPHYTA) }

    fun byChest(key: String): Lair? = ALL.firstOrNull { it.chestKey == key }
    fun byBoss(name: String): Lair? = ALL.firstOrNull { it.key == name.lowercase() }

    // OSRS locs. The gates on the real map are placed by the plugin; the others come with the map squares.
    val LOCS_OBOR_GATE = listOf(29486 to Tile(3095, 9833), 29487 to Tile(3095, 9832))
    val LOCS_OBOR_EXIT = listOf(29488, 29489)
    const val LOC_OBOR_ROCKS = 29491
    const val LOC_OBOR_CHEST = 56380
    const val LOC_BRYOPHYTA_GATE = 32534
    val BRYOPHYTA_GATE = Tile(3174, 9901)
    const val LOC_BRYOPHYTA_EXIT = 32535
    const val LOC_BRYOPHYTA_LOGS = 32536
    const val LOC_BRYOPHYTA_CHEST = 56378

    private const val ANIM_OPEN_CHEST = 536
    private const val ANIM_CLIMB_DOWN = 1148
    private const val ANIM_CLIMB_UP = 740

    // ------------------------------------------------------------------ in and out

    fun enter(player: Player, lair: Lair, ready: Boolean) {
        val key = lair.keyItem
        if (!ready || key == null) {
            player.message("The gate is locked shut.")
            return
        }
        player.queue {
            if (player.attr[lair.unlocked] != true && !player.inventory.contains(key)) {
                player.message("The gate is locked shut.")
                return@queue
            }
            if (lair === OBOR && options("Yes.", "No.", title = "Enter Obor's Lair?") != 1) return@queue
            // Like every other way out of reach of other players.
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) { start(player, lair) }
        }
    }

    private fun start(player: Player, lair: Lair) {
        val key = lair.keyItem ?: return
        val unlocked = player.attr[lair.unlocked] == true
        if (!unlocked && !player.inventory.contains(key)) return
        if (BossFights.start(player, lair.arena, lair.arrival.x, lair.arrival.z, lair.create) == null) {
            player.message("The gate is stuck. Try again in a moment.")
            return
        }
        if (!unlocked) {
            player.attr[lair.unlocked] = true
            player.message(lair.unlockText)
        }
    }

    fun leave(player: Player, ask: Boolean) {
        val fight = BossFights.of(player) as? GiantFight ?: return
        player.queue {
            if (ask && options("Yes, I'm sure.", "No.", title = "Are you sure you want to leave?") != 1) return@queue
            BossFights.leave(player)
            if (fight.lair === BRYOPHYTA) player.message("Cautiously, you climb out of the damp cave.")
        }
    }

    /** The rocks between the gate and Obor's pit: over them in a straight line, whichever of the two rows was clicked. */
    fun climbRocks(player: Player, rocks: Tile) {
        if (player.tile.z == rocks.z) return
        val down = player.tile.z > rocks.z
        val step = if (down) -1 else 1
        val from = Tile(player.tile)
        var z = from.z + step
        var crossed = 0
        while (crossed < 3 && player.world.collision.isClipped(Tile(from.x, z, from.height))) {
            z += step
            crossed++
        }
        if (crossed == 0 || player.world.collision.isClipped(Tile(from.x, z, from.height))) return
        val to = Tile(from.x, z, from.height)
        player.queue(TaskPriority.STRONG) {
            player.animate(if (down) ANIM_CLIMB_DOWN else ANIM_CLIMB_UP)
            player.forceMove(this, ForcedMovement.of(from, to, clientDuration1 = 0, clientDuration2 = 90,
                directionAngle = (if (down) Direction.SOUTH else Direction.NORTH).angle, lockState = LockState.DELAY_ACTIONS))
            player.animate(-1)
            player.message(if (down) "You climb into the pit." else "You climb out of the pit.")
        }
    }

    // ------------------------------------------------------------------ the chest

    fun openChest(player: Player) {
        val fight = BossFights.of(player) as? GiantFight ?: return
        val lair = fight.lair
        if (fight.boss != null) {
            player.message("You can't open the chest while ${lair.boss} is still alive.")
            return
        }
        // With or without a key: the giant comes back.
        if (fight.callBack() && lair === BRYOPHYTA) player.message("You hear the leaves stir...")
        if (!fight.chestWaits) {
            player.message("You have already searched the chest.")
            return
        }
        val key = lair.keyItem ?: return
        if (!player.inventory.contains(key)) {
            player.message("You need a ${lair.keyName} to open the chest.")
            return
        }
        if (!player.inventory.remove(key, 1).hasSucceeded()) return
        fight.chestOpened()
        player.animate(ANIM_OPEN_CHEST)
        player.attr[lair.opened] = (player.attr[lair.opened] ?: 0) + 1
        val loot = DropTableFactory.getDrop(player, key, DropTableType.CHEST) ?: return
        loot.forEach { item ->
            val added = if (lair.lootOnGround) 0 else player.inventory.add(item.id, item.amount).completed
            if (added < item.amount) player.world.spawn(GroundItem(item.id, item.amount - added, player.tile, player))
        }
        CollectionLog.record(player, lair.chestKey, loot.map { it.id to it.amount })
        LootTracker.event(player, lair.chestName, loot)
        player.filterableMessage("You unlock the chest with your key.")
    }

    // ------------------------------------------------------------------ growthlings

    private val CUTTERS: Set<Int> by lazy { AxeType.values().map { it.item }.toSet() + Items.SECATEURS + Items.MAGIC_SECATEURS }

    fun isCutter(item: Int): Boolean = item in CUTTERS
    fun cutters(): Set<Int> = CUTTERS
    fun wearsCutter(player: Player): Boolean = CUTTERS.any { player.equipment.contains(it) }

    /** An axe or secateurs used on a growthling. */
    fun cut(player: Player, npc: Npc) {
        val fight = BossFights.of(npc) as? BryophytaFight ?: return
        if (fight.player !== player || !fight.alive(npc)) return
        if (!GiantRules.weakEnough(npc.getCurrentLifepoints())) {
            player.message("The growthling isn't weak enough yet.")
            return
        }
        fight.fell(npc)
    }

    fun takeAxe(player: Player) {
        if (player.inventory.contains(Items.BRONZE_HATCHET) || player.equipment.contains(Items.BRONZE_HATCHET)) {
            player.message("You already have an axe.")
            return
        }
        if (player.inventory.add(Items.BRONZE_HATCHET, 1).hasSucceeded()) player.message("You take an axe from the logs.")
        else player.message("You don't have enough inventory space.")
    }
}

/** What Obor and Bryophyta share: one giant at home, the chest his death unlocks and his return after a click on it. */
abstract class GiantFight(player: Player, val lair: GiantLairs.Lair, map: InstancedMap) : BossFight(player, lair.arena, map) {
    /** The giant, from his arrival until his body is gone. */
    var boss: Npc? = null
        private set
    protected var dying = false
    protected var nextAt = 0
    /** A kill whose chest has not been opened. */
    var chestWaits = false
        private set
    private var returnsAt = -1
    private var arrivedAt = 0

    init {
        arrive()
    }

    private fun arrive() {
        dying = false
        arrivedAt = tick
        nextAt = tick + GiantRules.ATTACK_TICKS
        boss = spawn(lair.npc, tile(lair.home.x, lair.home.z))
    }

    protected abstract fun fight(npc: Npc)

    override fun mayAttack(npc: Npc): Boolean = npc !== boss || !dying

    final override fun onTick() {
        if (boss == null && returnsAt in 0..tick) {
            returnsAt = -1
            chestWaits = false
            arrive()
        }
        val npc = boss ?: return
        if (dying || !alive(npc) || player.isDead()) return
        fight(npc)
    }

    override fun onNpcDeath(npc: Npc) {
        if (npc !== boss || dying) return
        dying = true
        chestWaits = true
        BossRecords.finish(player, arena.key, tick - arrivedAt)
    }

    /** His body has gone. */
    fun finish(npc: Npc) {
        release(npc)
        if (npc === boss) boss = null
    }

    /** Starts his return; false when he is already on his way. */
    fun callBack(): Boolean {
        if (boss != null || returnsAt >= 0) return false
        returnsAt = tick + GiantRules.RESPAWN_TICKS
        return true
    }

    fun chestOpened() { chestWaits = false }
}
