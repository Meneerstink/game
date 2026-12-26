package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.magic.teleportRefusal
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import gg.rsmod.plugins.content.skills.cooking.CookingData
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.skills.farming.data.SeedType
import gg.rsmod.plugins.content.skills.firemaking.FiremakingAction
import gg.rsmod.plugins.content.skills.firemaking.FiremakingData
import gg.rsmod.plugins.content.skills.fishing.Fish

/**
 * What a familiar does for its owner (owner 2026-12-26 "wegaan alles doen 1 tot 6", points 4-6 of the donor round). The 2011
 * Knowledge Base names every one of these in its "Other Abilities" column ([SummoningCatalogue]); numbers and texts are Void's.
 */
object FamiliarPerks {
    const val NOT_YOURS = "That's not your familiar."

    /** @param option the Interact choice; @param confirm asks first (Void and Darkan LavaTitan). */
    data class Teleport(val tile: Tile, val option: String = "Teleport", val confirm: Boolean = false)

    /** Void familiarTeleport calls; the graahk and the lava titan are the same tiles in 2009scape and Darkan. */
    val TELEPORTS: Map<SummoningPouchData, Teleport> =
        mapOf(
            SummoningPouchData.SPIRIT_GRAAHK to Teleport(Tile(2786, 3002)),
            SummoningPouchData.SPIRIT_KYATT to Teleport(Tile(2326, 3636)),
            SummoningPouchData.SPIRIT_LARUPIA to Teleport(Tile(2556, 2913)),
            SummoningPouchData.LAVA_TITAN to Teleport(Tile(3030, 3838), "Teleport to Lava Maze", confirm = true),
        )

    /** Interact on a familiar that can teleport: true when the player chose to talk, false when this handled (or closed) it. */
    suspend fun wantsToTalk(
        task: QueueTask,
        npc: Npc,
    ): Boolean {
        val teleport = pouchOf(npc)?.let { TELEPORTS[it] } ?: return true
        when (task.options("Chat", teleport.option)) {
            1 -> return true
            2 -> {}
            else -> return false
        }
        if (teleport.confirm &&
            task.options("Yes. I'm sure.", "Nevermind. That sounds dangerous.", title = "Are you sure you want to teleport here? It's very high wilderness.") != 1
        ) {
            return false
        }
        val player = task.player
        if (Familiar.current(player) !== npc) return false
        player.canTeleport(TeleportType.MODERN) {
            if (Familiar.current(player) === npc) player.teleport(teleport.tile, TeleportType.MODERN)
        }
        return false
    }

    const val SHIFTED = "Your void shifter teleports you to safety."
    private val VOID_OUTPOST = Tile(2657, 2639)

    fun belowShiftThreshold(
        current: Int,
        max: Int,
    ): Boolean = current > 0 && current * 10 < max

    /**
     * Void shifter: "if you are in combat and have less than 10% of your life points, it will teleport you to the Void Knight
     * Outpost" (Knowledge Base; Void VoidShifter.kt). It obeys every teleport restriction (Tele Block, Wilderness above 20,
     * activities), and in Deadman it is no way out of a fight with a player: not while skulled or just hit by one (ADAPTED, the
     * same people [DeadmanTimerGate] never lets teleport at once).
     */
    fun onHitTaken(player: Player) {
        if (!belowShiftThreshold(player.getCurrentLifepoints(), player.getMaximumLifepoints())) return
        if (Familiar.current(player)?.id != SummoningPouchData.VOID_SHIFTER.npc) return
        if (PvpSkull.isSkulled(player) || DeadmanTimerGate.recentlyHitByPlayer(player)) return
        if (player.teleportRefusal(TeleportType.SCROLL) != null) return
        player.clearHits()
        player.stopMovement()
        player.resetInteractions()
        player.moveTo(VOID_OUTPOST)
        Familiar.call(player)
        player.message(SHIFTED)
    }

    /**
     * Void familiarDefenceMultiplier: iron titan 10% and steel titan 15% harder to hit in melee, wolpertinger 5% with magic.
     * NERF-2612 (owner 2026-12-26 "overal de helft"): 5%, 7.5% and 2.5%, against monsters and players alike.
     */
    fun defenceMultiplier(
        pouch: SummoningPouchData?,
        magic: Boolean,
    ): Double =
        when (pouch) {
            SummoningPouchData.IRON_TITAN -> if (magic) 1.0 else 1.05
            SummoningPouchData.STEEL_TITAN -> if (magic) 1.0 else 1.075
            SummoningPouchData.WOLPERTINGER -> if (magic) 1.025 else 1.0
            else -> 1.0
        }

    fun defenceMultiplier(
        player: Player,
        magic: Boolean,
    ): Double = defenceMultiplier(Familiar.current(player)?.let { pouchOf(it) }, magic)

    /** Knowledge Base, beaver: "Fletcher - counts as a knife for Fletching purposes". */
    fun actsAsKnife(player: Player): Boolean = Familiar.current(player)?.id == SummoningPouchData.BEAVER.npc

    /** The beaver gnaws the log (Void beaver_multichop) when its owner has no knife. */
    fun gnaw(player: Player) {
        Familiar.current(player)?.animate(7722)
    }

    fun pouchOf(npc: Npc): SummoningPouchData? = SummoningPouchData.values.firstOrNull { it.npc == npc.id }

    /** The clicked familiar when it is the player's own, else the refusal. */
    fun own(
        player: Player,
        npc: Npc,
    ): Boolean {
        if (Familiar.current(player) === npc) return true
        player.message(NOT_YOURS)
        return false
    }

    // --- items used on a familiar --------------------------------------------------------------

    /** Amulets the geyser titan recharges, plain and trimmed, to four charges (Void GeyserTitan: as the Fountain of Heroes). */
    val GLORIES: Map<Int, Int> =
        listOf(Items.AMULET_OF_GLORY, Items.AMULET_OF_GLORY_1, Items.AMULET_OF_GLORY_2, Items.AMULET_OF_GLORY_3).associateWith { Items.AMULET_OF_GLORY_4 } +
            listOf(Items.AMULET_OF_GLORY_T, Items.AMULET_OF_GLORY_T1, Items.AMULET_OF_GLORY_T2, Items.AMULET_OF_GLORY_T3).associateWith { Items.AMULET_OF_GLORY_T4 }

    private fun swap(
        player: Player,
        slot: Int,
        from: Int,
        to: Int,
    ): Boolean {
        val held = if (player.inventory[slot]?.id == from) slot else player.inventory.getItemIndex(from, false)
        if (held < 0 || !player.inventory.remove(from, 1, assureFullRemoval = true, beginSlot = held).hasSucceeded()) return false
        return player.inventory.add(to, 1, assureFullInsertion = true, beginSlot = held).hasSucceeded()
    }

    fun recharge(
        player: Player,
        slot: Int,
        glory: Int,
    ) {
        if (swap(player, slot, glory, GLORIES[glory] ?: return)) {
            player.filterableMessage("You feel a power emanating from the geyser titan as it recharges your amulet.")
        }
    }

    fun fillBowl(
        player: Player,
        slot: Int,
    ) {
        if (swap(player, slot, Items.BOWL, Items.BOWL_OF_HOT_WATER)) {
            player.filterableMessage("You hold the bowl up to the geyser titan and it fills with boiling water.")
        }
    }

    /** raw fish -> what its cooked fish heals. */
    val BUNYIP_FISH: Map<Int, Int> by lazy {
        val fish = Fish.values().map { it.id }.toSet()
        CookingData.values().filter { it.raw in fish }.mapNotNull { data ->
            Food.values().firstOrNull { it.item == data.cooked }?.hitpoints?.takeIf { it > 0 }?.let { data.raw to it }
        }.toMap()
    }

    /** Void Bunyip: one water rune up to what the cooked fish heals (Void's life points are ten times ours). */
    fun transmuteFish(
        player: Player,
        bunyip: Npc,
        fish: Int,
    ) {
        val heals = BUNYIP_FISH[fish] ?: return
        if (!player.inventory.remove(fish, 1, assureFullRemoval = true).hasSucceeded()) return
        player.inventory.add(Items.WATER_RUNE, player.world.random(1..heals))
        player.animate(2779)
        player.world.spawn(player.createProjectile(bunyip, 1435, ProjectileType.MAGIC))
        val name = player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, fish).name.lowercase()
        player.filterableMessage("Your bunyip transmutes the $name into some water runes.")
    }

    /** Void GiantEnt: four in nine an earth rune, else a nature rune. */
    fun transmuteEssence(player: Player) {
        if (!player.inventory.remove(Items.PURE_ESSENCE, 1, assureFullRemoval = true).hasSucceeded()) return
        player.inventory.add(if (player.world.random(0 until 9) < 4) Items.EARTH_RUNE else Items.NATURE_RUNE, 1)
        player.filterableMessage("Your giant ent transmutes the essence into a rune.")
    }

    /** Void familiarActsAsHarpoon: with the ibis or the granite lobster out the owner fishes without a harpoon. */
    fun actsAsHarpoon(player: Player): Boolean =
        Familiar.current(player)?.id.let { it == SummoningPouchData.IBIS.npc || it == SummoningPouchData.GRANITE_LOBSTER.npc }

    /** 2009scape CompostMoundNPC: a bucket scoops compost out of the mound, which hurts it for 2 (Knowledge Base: "20 damage"). */
    fun fillBucket(
        player: Player,
        mound: Npc,
        slot: Int,
    ) {
        if (!player.inventory.remove(Items.BUCKET, 1, assureFullRemoval = true, beginSlot = slot).hasSucceeded()) return
        player.inventory.add(Items.COMPOST, 1, beginSlot = slot)
        player.animate(895)
        mound.animate(7775)
        mound.hit(damage = 2)
    }

    /**
     * The extra harvest of a familiar in percent, and whether it doubles the experience. Knowledge Base: giant ent "Increased yield when
     * harvesting Farming fruit trees, belladonna and cacti" (Lunagang: 50%), wolpertinger "Double experience and yield when harvesting berries".
     */
    fun extraHarvest(
        pouch: SummoningPouchData?,
        type: SeedType,
    ): Int =
        when {
            pouch == SummoningPouchData.GIANT_ENT && type in setOf(SeedType.FruitTree, SeedType.Belladonna, SeedType.Cactus) -> 50
            pouch == SummoningPouchData.WOLPERTINGER && type == SeedType.Bush -> 100
            else -> 0
        }

    fun extraHarvest(
        player: Player,
        type: SeedType,
    ): Int = extraHarvest(Familiar.current(player)?.let { npc -> SummoningPouchData.values.firstOrNull { it.npc == npc.id } }, type)

    private val TOAD_LOADED = AttributeKey<Boolean>()

    /** Void and Darkan BarkerToad: the cannonball its right-click "Cannon" shoots ([FamiliarAbilities]). */
    fun loadToad(
        player: Player,
        toad: Npc,
    ) {
        if (toadLoaded(toad)) {
            player.message("Your toad is already loaded.")
            return
        }
        if (!player.inventory.remove(Items.CANNONBALL, 1, assureFullRemoval = true).hasSucceeded()) return
        toad.attr[TOAD_LOADED] = true
        toad.animate(7704)
        toad.graphic(1400)
        FamiliarAudio.play(player, 4321) // lore_barker_toad_swallow_cannonball
        player.filterableMessage("You load the cannonball into the toad's gaping mouth.")
    }

    fun toadLoaded(toad: Npc): Boolean = toad.attr[TOAD_LOADED] == true

    fun unloadToad(toad: Npc) {
        toad.attr.remove(TOAD_LOADED)
    }

    /** Void Pyrelord: the pyrelord and the forge regent light logs where they stand, for the fire's experience plus 10. */
    val FIRE_ANIMATIONS = mapOf(SummoningPouchData.PYRELORD to 8085, SummoningPouchData.FORGE_REGENT to 7871)

    suspend fun lightLogs(
        task: QueueTask,
        familiar: Npc,
        data: FiremakingData,
    ) {
        val player = task.player
        val world = player.world
        val animation = pouchOf(familiar)?.let { FIRE_ANIMATIONS[it] } ?: return
        val definition = world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, data.raw)
        if (player.skills.getCurrentLevel(Skills.FIREMAKING) < data.levelRequired) {
            player.message("You need a Firemaking level of ${data.levelRequired} to burn ${definition.name.lowercase()}.")
            return
        }
        val tile = Tile(familiar.tile)

        fun blocked() =
            world.getObject(tile, type = ObjectType.INTERACTABLE) != null || world.getObject(tile, type = ObjectType.DIAGONAL_INTERACTABLE) != null
        if (blocked() || FiremakingAction.isWithinBankArea(player)) {
            player.message("You can't light a fire here.")
            return
        }
        if (!player.inventory.remove(data.raw, 1, assureFullRemoval = true).hasSucceeded()) return
        val logs = GroundItem(data.raw, 1, tile, player)
        world.spawn(logs)
        familiar.animate(animation)
        task.wait(2)
        if (!world.isSpawned(logs) || blocked()) return // picked up, or someone else's fire came first: the logs stay on the ground
        val fire = DynamicObject(Objs.FIRE_2732, 10, 0, tile)
        world.queue {
            world.remove(logs)
            world.spawn(fire)
            wait(data.life ?: (100..200).random())
            world.remove(fire)
            world.spawn(GroundItem(Items.ASHES, 1, fire.tile, player))
        }
        player.playSound(Sfx.FIRE_LIT)
        player.addXp(Skills.FIREMAKING, data.experience + 10.0, checkBrawlingGloves = true)
        gg.rsmod.plugins.content.diaries.Diaries.burned(player, data.raw)
        player.filterableMessage("The ${familiar.name.lowercase()} breathes fire and the logs begin to burn.")
    }
}
