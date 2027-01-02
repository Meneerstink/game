package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.inputInt
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.sendRunEnergy
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.skills.ToolSwings
import gg.rsmod.plugins.content.skills.fishing.Harpoons
import kotlin.random.Random

/** Where one ammunition crate and its cannon stand; [looks] is the crate empty, with 8 and with 15 fish in it. */
class CrateSpec(
    val npc: Int, val at: Pair<Int, Int>, val looks: List<Int>, val cannoneer: Int, val cannoneerAt: Pair<Int, Int>,
    val cannon: Int, val cannonAt: Pair<Int, Int>, val muzzle: Pair<Int, Int>, val east: Boolean,
)

class TemporossCrate(val spec: CrateSpec, val npc: Npc?, val cannoneer: Npc?, var crateLoc: GameObject?, var cannonLoc: GameObject?) {
    val queue = ArrayDeque<Int>()
    var disabledUntil = -1
    var nextShot = 0
    var look = 0

    fun disabled(now: Int): Boolean = now < disabledUntil
}

/** A mast or totem pole. */
class TetherSpec(val area: String, val kind: String, val whole: Int, val broken: Int, val at: Pair<Int, Int>, val rotation: Int)

class TemporossTether(val spec: TetherSpec, var loc: GameObject?) {
    var broken = false
}

/** Everything in the cove people work with, after donor TSPS-241 `Spots`, `Cannons`, `Tethers`, `Shrine` and `Supplies`. */
class TemporossStations(private val fight: TemporossFight) {
    private val cove = fight.cove
    val crates = mutableListOf<TemporossCrate>()
    val tethers = mutableListOf<TemporossTether>()

    private class Spot(val npc: Npc?, val group: List<Pair<Int, Int>>, var site: Pair<Int, Int>, var moveAt: Int)

    private val spots = mutableListOf<Spot>()
    private var jumping: Spot? = null
    private var jumpingUntil = 0
    private var nextJumping = 0
    private val pools = mutableListOf<Npc>()
    private var poolsOpenAt = -1
    private var poolsOpen = false

    fun setUp() {
        for ((npc, sites) in listOf(SPOT_NORTH to NORTH_SITES, SPOT_SOUTH to SOUTH_SITES)) {
            for (site in sites.shuffled().take(2)) spots += Spot(cove.spawn(npc, site), sites, site, Random.nextInt(60, 121))
        }
        POOL_TILES.mapNotNullTo(pools) { cove.spawn(POOL_INACTIVE, it) }
        nextJumping = Random.nextInt(30, 61)
        for (spec in CRATES) {
            crates += TemporossCrate(spec, cove.spawn(spec.npc, spec.at), cove.spawn(spec.cannoneer, spec.cannoneerAt), cove.mapLoc(spec.at), cove.mapLoc(spec.cannonAt))
        }
        for (spec in TETHERS) tethers += TemporossTether(spec, cove.place(spec.whole, cove.tile(spec.at), spec.rotation))
    }

    fun tick() {
        val now = fight.ticks
        for (spot in spots) if (now >= spot.moveAt) move(spot)
        tickJumping(now)
        if (poolsOpenAt in 0..now) {
            poolsOpenAt = -1
            showPools(true)
        }
        for (crate in crates) {
            if (crate.disabledUntil in 0..now) {
                crate.disabledUntil = -1
                crate.cannonLoc = cove.replace(crate.cannonLoc, crate.spec.cannon)
            }
            if (fight.phase == TemporossFight.Phase.SURFACED && !crate.disabled(now) && crate.queue.isNotEmpty() && now >= crate.nextShot) {
                fire(crate, crate.queue.removeFirst())
                crate.nextShot = now + LOAD_TICKS
            }
            val look = if (crate.queue.size >= 15) 2 else if (crate.queue.size >= 8) 1 else 0
            if (look != crate.look) {
                crate.look = look
                crate.crateLoc = cove.replace(crate.crateLoc, crate.spec.looks[look])
            }
        }
        for (sailor in cove.sailors.values) if (sailor.tether != null && now > sailor.tetheredAt) BossIds.spot(ROPE_LOOP)?.let { sailor.player.graphic(it, ROPE_HEIGHT) }
    }

    fun onSubmerge() { poolsOpenAt = fight.ticks + 11 }

    fun onSurface() {
        poolsOpenAt = -1
        showPools(false)
    }

    fun onOver() = onSurface()

    // ---- the fishing spots ----

    /** A spot jumps to a free site of its group; whoever fished it has to click again. */
    private fun move(spot: Spot) {
        spot.moveAt = fight.ticks + Random.nextInt(60, 121)
        spot.site = spot.group.filter { site -> spots.none { it.site == site } && jumping?.site != site }.randomOrNull() ?: return
        spot.npc?.moveTo(cove.tile(spot.site))
    }

    private fun tickJumping(now: Int) {
        val spot = jumping
        if (spot != null && now >= jumpingUntil) {
            cove.remove(spot.npc)
            jumping = null
            nextJumping = now + Random.nextInt(30, 61)
        } else if (spot != null) {
            if (now % 2 == 0) cove.world.spawn(gg.rsmod.game.model.TileGraphic(cove.tile(spot.site), SPLASH, 0, 0))
        } else if (now >= nextJumping && fight.phase != TemporossFight.Phase.OVER) {
            val site = (NORTH_SITES + SOUTH_SITES).filter { at -> spots.none { it.site == at } }.random()
            jumping = Spot(cove.spawn(SPOT_JUMPING, site) ?: return, emptyList(), site, 0)
            jumpingUntil = now + 44
        }
    }

    private fun showPools(open: Boolean) {
        poolsOpen = open
        BossIds.npc(if (open) POOL else POOL_INACTIVE)?.let { id -> pools.forEach { it.setTransmogId(id) } }
    }

    /** The tool [player] would fish with, or null after telling him what he lacks. */
    private fun toolFor(player: Player): Tempoross.Tool? {
        if (player.skills.getCurrentLevel(Skills.FISHING) < Tempoross.FISHING_LEVEL) {
            player.message("You need a Fishing level of ${Tempoross.FISHING_LEVEL} to fish here.")
            return null
        }
        return Tempoross.toolOf(player) ?: null.also { player.message("You need a harpoon to fish here.") }
    }

    private fun harpoonAnimation(tool: Tempoross.Tool, start: Boolean): Int = if (!tool.bareHanded) tool.kind?.let { ToolSwings.harpoon(it.item) } ?: HARPOONING else if (start) BARE_START else BARE_LOOP

    fun fish(player: Player, npc: Npc) {
        untether(cove.sailors[player] ?: return)
        val tool = toolFor(player) ?: return
        val spot = (spots + listOfNotNull(jumping)).firstOrNull { it.npc === npc } ?: return
        val site = spot.site
        act(player) {
            if (player.inventory.isFull) return@act full(player)
            player.faceTile(npc.tile)
            player.filterableMessage("You start harpooning fish.")
            player.animate(harpoonAnimation(tool, start = true))
            while (true) {
                wait(HARPOON_TICKS)
                if (spot.site != site || !npc.isSpawned() || fight.won != null) break
                if (player.inventory.isFull) return@act full(player)
                val held = Tempoross.toolOf(player) ?: break
                player.animate(harpoonAnimation(held, start = false))
                val level = player.skills.getCurrentLevel(Skills.FISHING).coerceAtMost(99)
                if (Random.nextDouble() < Tempoross.catchChance(level, held.harpoon)) land(player, held, jumping = spot === jumping)
            }
        }
    }

    /** The tick after the catch that fills the inventory. */
    private suspend fun QueueTask.full(player: Player) {
        player.resetAnimation()
        player.playSound(2277)
        messageBox("You can't carry any more fish.")
    }

    private fun land(player: Player, tool: Tempoross.Tool, jumping: Boolean) {
        // A crystal harpoon finds a crystallised fish 1 in 3 times; an infernal one cooks 1 in 3, and here the fish is not lost (Wiki).
        fun raw(): Int {
            if (tool.kind != Harpoons.Kind.INFERNAL || Random.nextInt(3) != 0) return Tempoross.RAW
            Harpoons.useCharge(player, Harpoons.Kind.INFERNAL)
            player.addXp(Skills.COOKING, 5.0)
            return Tempoross.COOKED
        }
        val crystal = tool.kind == Harpoons.Kind.CRYSTAL
        player.inventory.add(if (crystal && Random.nextInt(3) == 0) Tempoross.CRYSTALLISED else raw())
        player.filterableMessage("You catch a harpoonfish!")
        fight.fishingXp(player, 0.01)
        if (tool.bareHanded) player.addXp(Skills.STRENGTH, 10.0)
        fight.addPoints(player, 5)
        if (crystal) Harpoons.useCharge(player, Harpoons.Kind.CRYSTAL)
        if (jumping && player.inventory.hasSpace && Random.nextBoolean()) {
            player.inventory.add(raw())
            player.filterableMessage("You manage to catch an extra harpoonfish as it jumps out of the water.")
            fight.addPoints(player, 5)
        }
    }

    fun fishPool(player: Player, npc: Npc) {
        untether(cove.sailors[player] ?: return)
        if (!poolsOpen || pools.none { it === npc }) return
        val tool = toolFor(player) ?: return
        act(player) {
            player.faceTile(npc.tile)
            player.filterableMessage("You start harpooning fish.")
            player.animate(harpoonAnimation(tool, start = true))
            while (true) {
                wait(POOL_TICKS)
                if (!poolsOpen || fight.phase != TemporossFight.Phase.SUBMERGED) break
                val held = Tempoross.toolOf(player) ?: tool
                player.animate(harpoonAnimation(held, start = false))
                scatter(player, held, npc.tile)
            }
        }
    }

    /** One scatter takes 8 to 12 essence (ten times that in the bar), and gives a little run energy back. */
    private fun scatter(player: Player, tool: Tempoross.Tool, at: Tile) {
        player.filterableMessage("The glowing fish scatter, shedding their magical scales.")
        cove.areaSound(4944, at, 11)
        fight.fishingXp(player, 0.11)
        fight.addPoints(player, 55)
        player.runEnergy = (player.runEnergy + 3).coerceAtMost(100.0)
        player.sendRunEnergy(player.runEnergy.toInt())
        if (tool.kind == Harpoons.Kind.CRYSTAL) Harpoons.useCharge(player, Harpoons.Kind.CRYSTAL)
        fight.damageEssence(Random.nextInt(8, 13) * 10)
    }

    // ---- cooking, loading and firing ----

    fun cook(player: Player, shrine: GameObject) {
        untether(cove.sailors[player] ?: return)
        if (!player.inventory.contains(Tempoross.RAW)) return player.message("You have no raw harpoonfish to cook.")
        act(player) {
            player.faceTile(shrine.tile.transform(1, 1))
            while (player.inventory.contains(Tempoross.RAW)) {
                player.animate(COOKING)
                player.playSound(2577)
                wait(COOK_TICKS)
                if (!player.inventory.remove(Tempoross.RAW).hasSucceeded()) break
                player.inventory.add(Tempoross.COOKED)
                player.message("You successfully cook a harpoonfish.")
                player.addXp(Skills.COOKING, 10.0)
                fight.addPoints(player, 10)
            }
        }
    }

    private class Ammo(val points: Int, val damage: Int, val graphic: Int, val xp: Double)

    fun load(player: Player, npc: Npc) {
        val sailor = cove.sailors[player] ?: return
        untether(sailor)
        val crate = crates.firstOrNull { it.npc === npc } ?: return
        when {
            fight.won != null -> return player.queue { messageBox("The cannons aren't needed anymore.") }
            nextFish(player) == null -> return player.message("You have no harpoonfish to load.")
            crate.disabled(fight.ticks) -> return player.message("The cannon is electrified; you can't load it right now.")
        }
        act(player) {
            player.faceTile(npc.tile)
            player.message("You start loading harpoonfish into the cannon.")
            while (true) {
                wait(1)
                if (fight.won != null || crate.disabled(fight.ticks)) break
                val fish = nextFish(player) ?: break
                val ammo = AMMO.getValue(fish)
                sailor.loading = crate
                sailor.loadedAt = fight.ticks
                player.animate(COOKING)
                player.playSound(BossIds.synth(4959) ?: 2577)
                player.inventory.remove(fish)
                crate.queue.addLast(fish)
                fight.fishingXp(player, ammo.xp)
                fight.addPoints(player, ammo.points)
                if (nextFish(player) == null) break
                wait(LOAD_TICKS - 1)
            }
            sailor.loading = null
        }
    }

    private fun nextFish(player: Player): Int? = player.inventory.firstOrNull { it != null && it.id in AMMO }?.id

    fun checkAmmo(player: Player, npc: Npc) {
        val stored = crates.firstOrNull { it.npc === npc }?.queue?.size ?: return
        player.message(if (stored == 0) "The crate is empty." else "The crate holds $stored harpoonfish waiting to be fired.")
    }

    private fun fire(crate: TemporossCrate, fish: Int) {
        val ammo = AMMO.getValue(fish)
        val muzzle = cove.tile(crate.spec.muzzle)
        val target = cove.tile(TemporossFight.BOSS_CENTRE)
        crate.cannoneer?.faceTile(cove.tile(crate.spec.cannonAt))
        cove.animateLoc(crate.cannonLoc, if (crate.spec.east) 8872 else 8871)
        cove.areaSound(4949, muzzle, 5)
        cove.areaSound(4945, muzzle, 5, 9)
        cove.projectile(ammo.graphic, muzzle, target, cycles = 100, startHeight = 57, endHeight = 90)
        cove.graphic(1838, target, 24, 100)
        fight.later(2) { fight.damageEnergy(ammo.damage) }
    }

    /** The torrent hits: the cannon can't be loaded for a while and whoever was loading it is stunned until the stars are gone. */
    fun disable(crate: TemporossCrate) {
        crate.disabledUntil = fight.ticks + 24
        crate.cannonLoc = cove.replace(crate.cannonLoc, crate.spec.cannon + 4)
        for (sailor in cove.sailors.values) {
            if (sailor.loading !== crate || fight.ticks - sailor.loadedAt > 2) continue
            val player = sailor.player
            sailor.loading = null
            player.interruptQueues()
            player.message("The surge of lightning arcs from the cannon into you...")
            player.animate(STUNNED)
            player.graphic(STARS, ROPE_HEIGHT)
            player.stopMovement()
            player.attr[MOVEMENT_RESTRICTION_ATTR] = "You are stunned."
            sailor.stunnedUntil = fight.ticks + 8
            fight.later(8) { if (cove.sailors[player] === sailor && sailor.tether == null) player.attr.remove(MOVEMENT_RESTRICTION_ATTR) }
        }
    }

    // ---- masts and totem poles ----

    fun tether(player: Player, obj: GameObject) {
        val sailor = cove.sailors[player] ?: return
        val site = tethers.firstOrNull { it.loc?.tile == obj.tile } ?: return
        if (sailor.stunnedUntil > fight.ticks) return
        val held = sailor.tether
        untether(sailor)
        if (held === site || site.broken) return
        if (!Tempoross.canTether(player)) return player.message("You need a rope to tether yourself to the ${site.spec.kind}.")
        player.interruptQueues()
        player.stopMovement()
        player.faceTile(obj.tile)
        player.animate(TETHER)
        BossIds.spot(ROPE_ON)?.let { player.graphic(it, ROPE_HEIGHT) }
        player.playSound(1439, loops = 2)
        player.attr[MOVEMENT_RESTRICTION_ATTR] = "You must untether yourself to move away."
        sailor.tether = site
        sailor.tetheredAt = fight.ticks
        fight.later(2) { if (sailor.tether === site) player.message("You securely tether yourself to the ${site.spec.kind}.") }
    }

    fun untether(sailor: Sailor, quiet: Boolean = false) {
        val site = sailor.tether ?: return
        sailor.tether = null
        val player = sailor.player
        player.attr.remove(MOVEMENT_RESTRICTION_ATTR)
        if (quiet) return
        player.animate(PICK_UP)
        BossIds.spot(ROPE_OFF)?.let { player.graphic(it, ROPE_HEIGHT) }
        player.playSound(2247)
        fight.later(1) { if (player in cove) player.message("You untether yourself from the ${site.spec.kind}.") }
    }

    /** Every site rolls to break: 15% without a storm up to 25% in a full one (Wiki). */
    fun breakTethers(storm: Int) {
        val chance = (15 + 10.0 * storm / TemporossFight.STORM_MAX) / 100
        for (site in tethers) {
            if (site.broken || Random.nextDouble() >= chance) continue
            cove.sailors.values.filter { it.tether === site }.forEach { untether(it, quiet = true) }
            site.broken = true
            site.loc = cove.replace(site.loc, site.spec.broken)
            cove.areaSound(4954, cove.tile(site.spec.at), 10)
        }
    }

    fun repair(player: Player, obj: GameObject) {
        val site = tethers.firstOrNull { it.loc?.tile == obj.tile } ?: return
        untether(cove.sailors[player] ?: return)
        if (!site.broken) return
        if (!player.inventory.contains(Items.HAMMER)) return player.queue { messageBox("You need a hammer to repair the ${site.spec.kind}.") }
        act(player) {
            player.faceTile(obj.tile)
            player.animate(REPAIR)
            player.playSound(938)
            wait(2)
            if (!site.broken) return@act
            site.broken = false
            site.loc = cove.replace(site.loc, site.spec.whole)
            player.message("You repair the ${site.spec.kind}.")
            fight.addPoints(player, 40)
            player.addXp(Skills.CONSTRUCTION, 4.0 * player.skills.getMaxLevel(Skills.CONSTRUCTION))
        }
    }

    companion object {
        const val SPOT_NORTH = 10565
        const val SPOT_SOUTH = 10568
        const val SPOT_JUMPING = 10569
        const val POOL_INACTIVE = 10570
        const val POOL = 10571
        const val SHRINE = 41236

        val NORTH_SITES = listOf(3037 to 2868, 3038 to 2868, 3048 to 2873, 3051 to 2866, 3051 to 2867)
        val SOUTH_SITES = listOf(3036 to 2835, 3037 to 2835, 3046 to 2826, 3046 to 2827, 3048 to 2829)
        val POOL_TILES = listOf(3046 to 2843, 3046 to 2853)

        val CRATES = listOf(
            CrateSpec(10576, 3038 to 2850, listOf(40968, 40972, 40976), 10599, 3039 to 2850, 41238, 3038 to 2851, 3040 to 2851, east = false),
            CrateSpec(10577, 3038 to 2848, listOf(40969, 40973, 40977), 10600, 3039 to 2848, 41239, 3038 to 2846, 3040 to 2847, east = false),
            CrateSpec(10578, 3056 to 2850, listOf(40970, 40974, 40978), 10601, 3055 to 2850, 41240, 3054 to 2851, 3054 to 2851, east = true),
            CrateSpec(10579, 3056 to 2848, listOf(40971, 40975, 40979), 10602, 3055 to 2848, 41241, 3054 to 2846, 3054 to 2847, east = true),
        )

        /** In the order of the HUD's compass: north, west, east, south. */
        val TETHERS = listOf(
            TetherSpec("north", "totem pole", 41233, 41010, 3044 to 2867, 0),
            TetherSpec("west", "mast", 40999, 40996, 3036 to 2849, 2),
            TetherSpec("east", "mast", 40999, 40997, 3058 to 2849, 0),
            TetherSpec("south", "totem pole", 41233, 41011, 3043 to 2833, 0),
        )

        private val AMMO = mapOf(
            Tempoross.COOKED to Ammo(65, 150, 525, 0.1),
            Tempoross.CRYSTALLISED to Ammo(20, 100, 1837, 0.12),
            Tempoross.RAW to Ammo(20, 100, 528, 0.1),
        )

        private const val HARPOON_TICKS = 3
        private const val POOL_TICKS = 4
        private const val COOK_TICKS = 3
        private const val LOAD_TICKS = 2

        // The same in both caches.
        private const val HARPOONING = 618
        private const val BARE_START = 6703
        private const val BARE_LOOP = 6704
        private const val COOKING = 896
        private const val TETHER = 3705
        const val PICK_UP = 832
        private const val REPAIR = 3676
        private const val STUNNED = 848
        private const val STARS = 245
        private const val SPLASH = 3

        private const val ROPE_ON = 1844
        private const val ROPE_LOOP = 1845
        private const val ROPE_OFF = 1846
        private const val ROPE_HEIGHT = 124

        /** One job at a time: any other click or step breaks it off. */
        internal fun act(player: Player, work: suspend QueueTask.() -> Unit) {
            player.interruptQueues()
            player.queue {
                work()
                player.resetAnimation()
            }
        }

        // ---- the supply crates and the pumps (also the one in Unkah) ----

        class Supply(val loc: Int, val item: Int, val one: String, val many: String)

        val SUPPLIES = listOf(
            Supply(40964, Items.HAMMER, "Hammer", "Hammers"), Supply(40965, Items.ROPE, "Rope", "Ropes"),
            Supply(40966, Items.BUCKET, "Bucket", "Buckets"), Supply(40967, Items.HARPOON, "Harpoon", "Harpoons"),
        )

        fun take(player: Player, supply: Supply, amount: Int) {
            Tempoross.untether(player)
            val room = amount.coerceAtMost(player.inventory.freeSlotCount)
            if (room <= 0) return player.message("You don't have enough inventory space.")
            player.animate(PICK_UP)
            player.playSound(2582)
            player.inventory.add(supply.item, room)
            player.message(if (room == 1) "You take a ${supply.one} from the crate." else "You take some ${supply.many} from the crate.")
        }

        fun takeSome(player: Player, supply: Supply) = player.queue {
            val amount = inputInt("How many would you like to take?")
            if (amount > 0) take(player, supply, amount)
        }

        fun pump(player: Player, pump: GameObject) {
            Tempoross.untether(player)
            if (!player.inventory.contains(Items.BUCKET)) return player.message("You need a bucket to fill with water.")
            act(player) {
                player.faceTile(pump.tile)
                while (player.inventory.remove(Items.BUCKET).hasSucceeded()) {
                    player.animate(PICK_UP)
                    player.playSound(BossIds.synth(4950) ?: 2582)
                    player.inventory.add(Items.BUCKET_OF_WATER)
                    player.message("You fill the bucket with water.")
                    wait(1)
                }
            }
        }
    }
}
