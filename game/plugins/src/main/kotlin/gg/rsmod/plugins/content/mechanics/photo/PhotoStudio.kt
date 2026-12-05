package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR
import gg.rsmod.plugins.api.ext.closeModalInterface
import gg.rsmod.plugins.api.ext.inputInt
import gg.rsmod.plugins.api.ext.inputString
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.refreshBonuses
import gg.rsmod.plugins.api.ext.searchItemInput
import gg.rsmod.plugins.api.ext.sendOption
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.conformance.Bots
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.magic.Autocast
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.food.Foods
import gg.rsmod.plugins.content.mechanics.moderation.GearPresets
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers
import gg.rsmod.plugins.content.mechanics.prayer.RuinousPrayer

/** Temporary, owner-directed cast for photography on the test world. */
object PhotoStudio {
    const val PLAYER_OPTION = "Photo bot"
    const val PLAYER_OPTION_INDEX = 8
    private const val MAX_ACTORS = 7
    private const val RANGE = 15
    val upkeepTimer = TimerKey(persistenceKey = "photo_actor_upkeep")
    private val OWNER = AttributeKey<Player>()
    private val SCENE = AttributeKey<Scene>()
    private val ORDER = AttributeKey<Pawn>()
    private val PAUSED = AttributeKey<Boolean>()
    private val EAT_BELOW = AttributeKey<Int>()
    /** FOTOBOTS 05-12 (owner 'Live, alleen voor mij'): on the live world only the owner's own accounts may direct photo bots. */
    private val LIVE_DIRECTORS = setOf("anudd", "anudd2", "anudd22")
    private val names = listOf("Ashen Vale", "Mire Rowan", "Rook Ember", "Vera Flint", "Iris Gale", "Kestrel Oak", "Sable Wren")
    private val slots = EquipmentType.values

    internal class Scene(val director: Player) {
        val actors = mutableListOf<Client>()
        var placing: Client? = null
        /** Bots still waiting for a tile after "Place all bots"; the next one is offered after each click. */
        val placeQueue = ArrayDeque<Client>()

        val remaining: Int get() = MAX_ACTORS - actors.size

        fun add(actor: Client): Boolean {
            if (remaining <= 0) return false
            return actors.add(actor)
        }
    }

    fun ownerOf(pawn: Pawn): Player? = (pawn as? Player)?.attr?.get(OWNER)

    fun paired(first: Player, second: Player): Boolean {
        val owner = ownerOf(first) ?: return false
        return owner === ownerOf(second) && (first.attr[ORDER] === second || second.attr[ORDER] === first)
    }

    fun canAttack(attacker: Pawn, target: Pawn): Boolean {
        val from = ownerOf(attacker)
        val to = ownerOf(target)
        if (from == null && to == null) return true
        if (attacker === target || !near(attacker, target)) return false
        if (to != null && (!(target as Player).isOnline || target.attr[PAUSED] == true)) return false
        if (from == null) return attacker is Npc && (attacker.owner == null || attacker.owner === to)
        val actor = attacker as Player
        if (!actor.isOnline || actor.attr[PAUSED] == true) return false
        return when (target) {
            is Npc -> actor.attr[ORDER] === target && (target.owner == null || target.owner === from)
            is Player -> from === to && paired(actor, target)
            else -> false
        }
    }

    /** Use the engine's auto-retaliate timing, but make an incoming NPC hit an allowed scene order. */
    fun retaliate(actor: Player, attacker: Pawn): Boolean {
        val owner = ownerOf(actor) ?: return true
        if (actor.attr[PAUSED] == true || !near(actor, attacker)) return false
        if (attacker is Npc && (attacker.owner == null || attacker.owner === owner)) actor.attr[ORDER] = attacker
        return canAttack(actor, attacker)
    }

    internal fun configureActor(actor: Client, director: Player) {
        actor.attr[OWNER] = director
        actor.attr[PHOTO_ACTOR_ATTR] = true
        actor.attr[NEVER_SAVE_ATTR] = true
        actor.attr[AncientCurses.UNLOCKED_ATTR] = true
        actor.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 0)
        // FOTOBOTS punt 08: eat below half Hitpoints by default, so a staged fight lasts long enough to photograph.
        actor.attr[EAT_BELOW] = actor.skills.getMaxLevel(Skills.CONSTITUTION) / 2
        actor.timers[upkeepTimer] = 1
    }

    internal fun setEatBelow(actor: Player, level: Int): Boolean {
        if (level !in 0..actor.skills.getMaxLevel(Skills.CONSTITUTION)) return false
        actor.attr[EAT_BELOW] = level
        return true
    }

    internal fun shouldEat(actor: Player): Boolean {
        val threshold = actor.attr[EAT_BELOW] ?: return false
        val lifepoints = actor.getCurrentLifepoints()
        return actor.isAlive() && lifepoints > 0 && lifepoints < threshold && Foods.canEat(actor, Food.SHARK)
    }

    fun upkeep(actor: Player) {
        if (ownerOf(actor) == null || !actor.isOnline) return
        if (shouldEat(actor)) Foods.eat(actor, Food.SHARK)
        actor.timers[upkeepTimer] = 1
    }

    fun isDirectedAttack(attacker: Pawn, target: Pawn): Boolean =
        ownerOf(attacker) != null && canAttack(attacker, target)

    private fun available(player: Player): Boolean =
        player is Client && ownerOf(player) == null &&
            (System.getProperty("rsps.testServer") == "true" || player.username.lowercase() in LIVE_DIRECTORS) &&
            player.world.privileges.isEligible(player.privilege, Privilege.ADMIN_POWER)

    fun login(player: Player) {
        if (available(player)) ClientHud.send(player, "photo|1")
    }

    fun logout(player: Player) {
        val scene = player.attr[SCENE] ?: return
        player.attr.remove(SCENE)
        scene.actors.toList().forEach { remove(scene, it) }
    }

    fun open(player: Player) {
        if (!available(player)) return
        val scene = player.attr[SCENE] ?: Scene(player).also { player.attr[SCENE] = it }
        scene.placing = null
        player.sendOption(PLAYER_OPTION, PLAYER_OPTION_INDEX)
        player.queue { studio(player, scene) }
    }

    /**
     * FOTOBOTS punt 13 (owner 05-12 'het paneel met echte knoppen is belangrijk'): one button of the client's Photo Studio panel,
     * sent as `hud photo <action> [args]`. Bot actions name the bot by its world index (from the roster).
     */
    fun panel(player: Player, args: List<String>) {
        if (!available(player)) return
        val scene = player.attr[SCENE] ?: Scene(player).also { player.attr[SCENE] = it }
        player.sendOption(PLAYER_OPTION, PLAYER_OPTION_INDEX)
        val action = args.getOrNull(0) ?: return
        when (action) {
            "spawn" -> {
                val want = (args.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, MAX_ACTORS)
                spawn(player, scene, minOf(want, scene.remaining))
            }
            "placeall" -> {
                scene.placeQueue.clear()
                scene.placeQueue.addAll(scene.actors)
                if (scene.actors.isEmpty()) player.message("Spawn a photo bot first.") else placeNext(player, scene)
            }
            "bring" -> bring(player, scene)
            "faceall" -> scene.actors.forEach { stopFight(it); it.faceTile(player.tile) }
            "stopall" -> { scene.actors.forEach { stopFight(it) }; player.message("All photo bots stopped.") }
            "clear" -> scene.actors.toList().forEach { remove(scene, it) }
            "roster" -> pushRoster(scene)
            "bot" -> {
                val index = args.getOrNull(1)?.toIntOrNull() ?: return
                val actor = scene.actors.firstOrNull { it.index == index } ?: return
                val rest = args.drop(2)
                when (rest.getOrNull(0)) {
                    "place" -> {
                        scene.placeQueue.clear()
                        scene.placing = actor
                        player.message("Click where you want ${actor.username} to stand.")
                    }
                    "face" -> { stopFight(actor); actor.faceTile(player.tile) }
                    "stop" -> { stopFight(actor); player.message("${actor.username} stopped.") }
                    "remove" -> remove(scene, actor)
                    "copy" -> {
                        slots.forEach { slot -> actor.equipment[slot.id] = player.equipment[slot.id]?.let(::Item) }
                        refreshGear(actor)
                    }
                    "preset" -> {
                        val presets = GearPresets.ALL.filter { it.worn.isNotEmpty() }
                        rest.getOrNull(1)?.toIntOrNull()?.let { presets.getOrNull(it) }?.let { GearPresets.apply(actor, it) }
                    }
                    "overhead" -> setOverhead(actor, rest.getOrNull(1)?.toIntOrNull() ?: -1, rest.getOrNull(2)?.toIntOrNull() ?: -1)
                    "eat" -> rest.getOrNull(1)?.toIntOrNull()?.let { if (!setEatBelow(actor, it)) player.message("Enter an HP level from 0 to ${actor.skills.getMaxLevel(Skills.CONSTITUTION)}.") }
                    "attack" -> { player.closeModalInterface(); player.queue { attackMenu(player, scene, actor) } }
                    "gear" -> { player.closeModalInterface(); player.queue { equipmentMenu(player, actor) } }
                    "search" -> {
                        val slot = slots.getOrNull(rest.getOrNull(1)?.toIntOrNull() ?: -1) ?: return
                        player.closeModalInterface()
                        player.queue { searchSlot(player, actor, slot) }
                    }
                    "unequip" -> {
                        val slot = slots.getOrNull(rest.getOrNull(1)?.toIntOrNull() ?: -1) ?: return
                        actor.equipment[slot.id] = null
                        refreshGear(actor)
                    }
                }
                pushRoster(scene)
            }
        }
    }

    /** Preset titles in panel order (`hud photo bot <i> preset <n>`). */
    fun presetTitles(): List<String> = GearPresets.ALL.filter { it.worn.isNotEmpty() }.map { it.title.substringBefore(" (") }

    fun clickActor(player: Player, target: Player, attack: Boolean): Boolean {
        if (!available(player) || ownerOf(target) !== player || target !is Client || !near(player, target)) return false
        val scene = player.attr[SCENE] ?: return false
        if (target !in scene.actors) return false
        scene.placing = null
        player.closeModalInterface()
        player.fullInterruption(movement = true, interactions = true, queue = true)
        player.queue {
            if (attack) attackMenu(player, scene, target) else actorMenu(player, scene, target)
        }
        return true
    }

    fun clickTile(player: Player, tile: Tile): Boolean {
        val scene = player.attr[SCENE] ?: return false
        val actor = scene.placing ?: return false
        if (!available(player) || actor !in scene.actors || !actor.isOnline) {
            scene.placing = null
            return false
        }
        val sameMap = player.world.instanceAllocator.getMap(player.tile) === player.world.instanceAllocator.getMap(tile)
        if (!sameMap || !player.tile.isWithinRadius(tile, RANGE) || !canStand(player, tile)) {
            player.message("Choose a walkable tile in your current room.")
            return true
        }
        scene.placing = null
        stopFight(actor)
        actor.teleportTo(tile)
        actor.attr.remove(PAUSED)
        actor.faceTile(player.tile)
        player.message("${actor.username} placed.")
        placeNext(player, scene)
        return true
    }

    /** Offers the next bot of a "Place all bots" round, skipping bots that left the scene. */
    private fun placeNext(player: Player, scene: Scene) {
        while (scene.placeQueue.isNotEmpty()) {
            val next = scene.placeQueue.removeFirst()
            if (next in scene.actors && next.isOnline) {
                scene.placing = next
                player.message("Click where ${next.username} should stand (${scene.placeQueue.size} more after this).")
                return
            }
        }
    }

    private suspend fun QueueTask.studio(player: Player, scene: Scene) {
        while (player.attr[SCENE] === scene) {
            val count = scene.actors.size
            when (options("Spawn bots ($count/$MAX_ACTORS)", "Select a bot", "Place all bots (click a tile each)", "Bring bots here",
                "All bots face me", "Stop all fights", "Remove all bots", "Close", title = "Photo Studio")) {
                1 -> spawnMenu(player, scene)
                2 -> {
                    if (scene.actors.isEmpty()) player.message("Spawn a photo bot first.")
                    else {
                        val actors = scene.actors.toList()
                        val pick = options(*actors.map { it.username }.toTypedArray(), title = "Select a photo bot")
                        actors.getOrNull(pick - 1)?.takeIf { it in scene.actors }?.let {
                            if (actorMenu(player, scene, it)) return
                        }
                    }
                }
                3 -> {
                    if (scene.actors.isEmpty()) player.message("Spawn a photo bot first.")
                    else {
                        scene.placeQueue.clear()
                        scene.placeQueue.addAll(scene.actors)
                        placeNext(player, scene)
                        return
                    }
                }
                4 -> bring(player, scene)
                5 -> scene.actors.forEach { stopFight(it); it.faceTile(player.tile) }
                6 -> { scene.actors.forEach { stopFight(it) }; player.message("All photo bots stopped.") }
                7 -> {
                    if (options("Remove all bots", "Keep them", title = "Clear the scene?") == 1) {
                        scene.actors.toList().forEach { remove(scene, it) }
                    }
                }
                else -> return
            }
        }
    }

    private suspend fun QueueTask.spawnMenu(player: Player, scene: Scene) {
        val room = scene.remaining
        if (room == 0) {
            player.message("The scene already has seven photo bots.")
            return
        }
        val pick = options(*(1..room).map { "Spawn $it" }.toTypedArray(), title = "How many photo bots?")
        if (pick !in 1..room) return
        spawn(player, scene, pick)
    }

    private fun spawn(player: Player, scene: Scene, pick: Int) {
        if (pick <= 0) {
            player.message("The scene already has seven photo bots.")
            return
        }
        val positions = availableTiles(player).filter { tile -> scene.actors.none { it.tile == tile } }
        val used = player.world.players.entries.filterNotNull().map { it.username.lowercase() }.toMutableSet()
        repeat(pick) { offset ->
            val index = scene.actors.size
            if (scene.remaining <= 0) return
            val base = names.firstOrNull { it.lowercase() !in used } ?: "Scene Cast"
            val name = generateSequence(0) { it + 1 }.map { if (it == 0) base else "Cast ${it + index}" }
                .first { used.add(it.lowercase()) }
            val tile = positions.getOrElse(offset) { player.tile }
            val actor = Bots.create(player.world, tile, name) {
                configureActor(it, player)
                val appearance = if (index % 2 == 0) Appearance.DEFAULT else Appearance.DEFAULT_FEMALE
                it.appearance = appearance.copy(looks = appearance.looks.copyOf(), colors = appearance.colors.copyOf())
            }
            scene.add(actor)
            val kit = GearPresets.ALL.filter { it.worn.isNotEmpty() }.getOrNull(index)
            if (kit != null) GearPresets.apply(actor, kit)
            actor.teleportTo(tile)
            actor.faceTile(player.tile)
        }
        pushRoster(scene)
        player.message("$pick photo bot(s) ready.")
    }

    private fun availableTiles(player: Player): List<Tile> {
        val origin = player.tile
        val map = player.world.instanceAllocator.getMap(origin)
        return (-2..2).flatMap { x -> (-2..2).map { z -> origin.transform(x, z, 0) } }
            .filter { it != origin && player.world.instanceAllocator.getMap(it) === map && canStand(player, it) }
            .sortedWith(compareBy({ it.getDistance(origin) }, { it.x }, { it.z }))
    }

    private fun canStand(player: Player, tile: Tile): Boolean =
        player.world.chunks.get(tile, createIfNeeded = false) != null &&
            Direction.NESW.any { player.world.collision.canStep(tile, it) }

    private fun bring(player: Player, scene: Scene) {
        val origin = player.tile
        val nearby = availableTiles(player)
        scene.actors.forEachIndexed { index, actor ->
            stopFight(actor)
            actor.teleportTo(nearby.getOrElse(index) { origin })
            actor.attr.remove(PAUSED)
            actor.faceTile(origin)
        }
    }

    /** True when the dialog was intentionally closed so the director can click a tile. */
    private suspend fun QueueTask.actorMenu(player: Player, scene: Scene, actor: Client): Boolean {
        while (actor in scene.actors && actor.isOnline) {
            when (options("Place on a tile", "Equipment", "Overhead prayer", "Attack", "Stop", "Eat below ${actor.attr[EAT_BELOW] ?: 0} HP", "Face me", "Remove bot", "Back",
                title = actor.username)) {
                1 -> {
                    scene.placeQueue.clear()
                    scene.placing = actor
                    player.message("Click where you want ${actor.username} to stand.")
                    return true
                }
                2 -> equipmentMenu(player, actor)
                3 -> prayerMenu(actor)
                4 -> { attackMenu(player, scene, actor); return false }
                5 -> { stopFight(actor); player.message("${actor.username} stopped."); return false }
                6 -> {
                    val level = inputInt("Eat below how many Hitpoints? (0 to disable)")
                    if (level >= 0 && !setEatBelow(actor, level)) {
                        player.message("Enter an HP level from 0 to ${actor.skills.getMaxLevel(Skills.CONSTITUTION)}.")
                    }
                }
                7 -> { stopFight(actor); actor.faceTile(player.tile); return false }
                8 -> { remove(scene, actor); return false }
                else -> return false
            }
        }
        return false
    }

    private suspend fun QueueTask.attackMenu(player: Player, scene: Scene, actor: Client) {
        if (actor !in scene.actors || !near(player, actor) || !actor.isAlive()) {
            player.message("Bring this bot into your scene first.")
            return
        }
        val targets = scene.actors.filter { it !== actor && it.isOnline && it.isAlive() && near(actor, it) }
            .map { "Attack ${it.username}" to it }
        val npcs = player.world.npcs.entries.filterNotNull().asSequence()
            .filter { it.isSpawned() && it.isAlive() && !it.invisible && it.lock.canBeAttacked() && near(actor, it) && near(player, it) }
            .filter { it.owner == null || it.owner === player }
            .filter { it.def.isAttackable() && it.combatDef.lifepoints != -1 }
            .sortedWith(compareBy({ it.tile.getDistance(actor.tile) }, { it.index }))
            .take(20).map { "Attack ${it.def.name} [${it.index}]" to it }.toList()
        val choices: List<Pair<String, Pawn>> = targets + npcs
        if (choices.isEmpty()) {
            player.message("There are no attackable targets near ${actor.username}.")
            return
        }
        val pick = options(*choices.map { it.first }.toTypedArray(), title = "Who should ${actor.username} attack?")
        val target = choices.getOrNull(pick - 1)?.second ?: return
        if (actor !in scene.actors || !near(player, actor) || !near(actor, target) || !target.isAlive() ||
            (target is Npc && !target.isSpawned()) || (target is Player && target !in scene.actors)) return
        if (actor.getCombatTarget() === target) return
        stopFight(actor)
        actor.attr.remove(PAUSED)
        if (target is Player) target.attr.remove(PAUSED)
        actor.attr[ORDER] = target
        if (!Combat.canEngage(actor, target)) {
            stop(actor)
            player.message("${actor.username} cannot attack that target.")
            return
        }
        actor.attack(target)
        if (actor.getCombatTarget() !== target) {
            stop(actor)
            player.message("${actor.username} could not start that fight.")
        }
    }

    private suspend fun QueueTask.equipmentMenu(player: Player, actor: Client) {
        while (actor.isOnline) {
            val labels = listOf("Copy my equipment", "Choose a preset") + slots.map { slot ->
                val item = actor.equipment[slot.id]?.getName(actor.world.definitions) ?: "Empty"
                "${slot.name.lowercase().replaceFirstChar { it.uppercase() }}: $item"
            } + "Back"
            when (val choice = options(*labels.toTypedArray(), title = "${actor.username}'s equipment")) {
                1 -> {
                    slots.forEach { slot -> actor.equipment[slot.id] = player.equipment[slot.id]?.let(::Item) }
                    refreshGear(actor)
                }
                2 -> {
                    val presets = GearPresets.ALL.filter { it.worn.isNotEmpty() }
                    val pick = options(*presets.map { it.title.substringBefore(" (") }.toTypedArray(), title = "Equipment preset")
                    presets.getOrNull(pick - 1)?.let { GearPresets.apply(actor, it) }
                }
                else -> {
                    val slot = slots.getOrNull(choice - 3) ?: return
                    when (options("Search item by name", "Search all equipment", "Unequip", "Back", title = slot.name)) {
                        1 -> {
                            val item = searchItemInput("Search for equipment")
                            if (item >= 0) equip(player, actor, slot, item)
                        }
                        2 -> searchSlot(player, actor, slot)
                        3 -> { actor.equipment[slot.id] = null; refreshGear(actor) }
                    }
                }
            }
        }
    }

    private suspend fun QueueTask.searchSlot(player: Player, actor: Client, slot: EquipmentType) {
        val name = inputString("Find an item for ${slot.name.lowercase()}").trim()
        if (name.length < 2) return
        val matches = actor.world.definitions.getAll(ItemDef::class.java).entries.asSequence()
            .mapNotNull { (id, value) -> (value as? ItemDef)?.let { id to it } }
            .filter { (_, def) -> def.equipSlot == slot.id && def.noteTemplateId <= 0 && def.name.contains(name, ignoreCase = true) }
            .sortedWith(compareBy({ !it.second.name.equals(name, ignoreCase = true) }, { it.second.name }, { it.first }))
            .take(30).toList()
        if (matches.isEmpty()) {
            player.message("No equipment in that slot matches '$name'.")
            return
        }
        val pick = options(*matches.map { (id, def) -> "${def.name} [$id]" }.toTypedArray(), title = "Select equipment")
        val item = matches.getOrNull(pick - 1) ?: return
        equip(player, actor, slot, item.first)
    }

    private fun equip(player: Player, actor: Client, slot: EquipmentType, id: Int) {
        if (!actor.isOnline) return
        val def = actor.world.definitions.getNullable(ItemDef::class.java, id) ?: return
        if (def.equipSlot != slot.id) {
            player.message("${def.name} cannot be worn in that slot.")
            return
        }
        val weapon = actor.equipment[EquipmentType.WEAPON.id]
        if (slot == EquipmentType.SHIELD && weapon?.getDef(actor.world.definitions)?.equipType == 5) {
            actor.equipment[EquipmentType.WEAPON.id] = null
        }
        if (slot == EquipmentType.WEAPON && def.equipType == 5) actor.equipment[EquipmentType.SHIELD.id] = null
        actor.equipment[slot.id] = Item(id, if (slot == EquipmentType.AMMO) 1000 else 1)
        refreshGear(actor)
    }

    private fun refreshGear(actor: Client) {
        actor.refreshBonuses()
        actor.addBlock(UpdateBlockType.APPEARANCE)
        Autocast.onWeaponChanged(actor)
    }

    private suspend fun QueueTask.prayerMenu(actor: Client) {
        val index = options("Normal prayers", "Ancient Curses", "Ruinous Prayers", "Turn overhead off", "Back", title = "Overhead prayer")
        if (index == 4) {
            Prayers.deactivateAll(actor)
            AncientCurses.deactivateAllCurses(actor)
            return
        }
        val book = PrayerBook.values().getOrNull(index - 1) ?: return
        val choices = when (book) {
            PrayerBook.NORMAL -> listOf("Protect from Melee", "Protect from Missiles", "Protect from Magic", "Smite", "Retribution")
            PrayerBook.ANCIENT -> listOf("Deflect Melee", "Deflect Missiles", "Deflect Magic", "Soul Split", "Wrath")
            PrayerBook.RUINOUS -> listOf("Dampen Melee", "Dampen Ranged", "Dampen Magic", "Purge", "Wrath")
        }
        setOverhead(actor, index - 1, options(*choices.toTypedArray(), title = "Select an overhead") - 1)
    }

    /** book: 0 normal, 1 curses, 2 ruinous (-1 = all off); pick: 0..4 = protect melee/missiles/magic, smite/soul split/purge, retribution/wrath. */
    internal fun setOverhead(actor: Client, bookIndex: Int, pick: Int) {
        if (!actor.isOnline) return
        if (bookIndex < 0) {
            Prayers.deactivateAll(actor)
            AncientCurses.deactivateAllCurses(actor)
            return
        }
        val book = PrayerBook.values().getOrNull(bookIndex) ?: return
        if (pick !in 0..4) return
        AncientCurses.setPhotoBook(actor, book)
        actor.setCurrentPrayerPoints(actor.skills.getMaxLevel(Skills.PRAYER))
        when (book) {
            PrayerBook.NORMAL -> Prayers.activate(actor, listOf(Prayer.PROTECT_FROM_MELEE, Prayer.PROTECT_FROM_MISSILES,
                Prayer.PROTECT_FROM_MAGIC, Prayer.SMITE, Prayer.RETRIBUTION)[pick])
            PrayerBook.ANCIENT -> AncientCurses.toggleCurse(actor, listOf(AncientCurse.DEFLECT_MELEE, AncientCurse.DEFLECT_MISSILES,
                AncientCurse.DEFLECT_MAGIC, AncientCurse.SOUL_SPLIT, AncientCurse.WRATH)[pick], playActivationVisual = false)
            PrayerBook.RUINOUS -> RuinousPowers.activate(actor, listOf(RuinousPrayer.DAMPEN_MELEE, RuinousPrayer.DAMPEN_RANGED,
                RuinousPrayer.DAMPEN_MAGIC, RuinousPrayer.PURGE, RuinousPrayer.WRATH)[pick], playSound = false)
        }
    }

    private fun near(first: Pawn, second: Pawn): Boolean =
        first.tile.isWithinRadius(second.tile, RANGE) &&
            first.world.instanceAllocator.getMap(first.tile) === first.world.instanceAllocator.getMap(second.tile)

    private fun stop(actor: Player) {
        actor.attr[PAUSED] = true
        actor.attr.remove(ORDER)
        if (actor.isAlive()) actor.fullInterruption(movement = true, interactions = true, animations = true, queue = true)
    }

    private fun stopFight(actor: Client) {
        val opponent = actor.getCombatTarget() as? Player
        if (opponent != null && paired(actor, opponent) && opponent.getCombatTarget() === actor) stop(opponent)
        stop(actor)
    }

    internal fun remove(scene: Scene, actor: Client) {
        if (scene.placing === actor) scene.placing = null
        scene.placeQueue.remove(actor)
        scene.actors.filter { it.getCombatTarget() === actor || it.attr[ORDER] === actor }.forEach { stop(it) }
        scene.actors.remove(actor)
        stop(actor)
        if (actor.isOnline) actor.handleLogout()
        pushRoster(scene)
    }

    private fun pushRoster(scene: Scene) {
        ClientHud.send(scene.director, "photoactors|${scene.actors.joinToString(",") { it.index.toString() }}")
        // Panel: one reset, then one short message per bot and per preset (a hud payload over ~240 chars is dropped whole).
        // Bot row: index:name:hp:maxhp:eatBelow:weapon (fields never hold ':' or '|').
        val defs = scene.director.world.definitions
        ClientHud.send(scene.director, "photoroster|")
        scene.actors.forEach { a ->
            val weapon = (a.equipment[EquipmentType.WEAPON.id]?.getName(defs) ?: "Unarmed").replace(Regex("[:;|]"), " ").take(40)
            ClientHud.send(scene.director,
                "photobot|${a.index}:${a.username}:${a.getCurrentLifepoints()}:${a.skills.getMaxLevel(Skills.CONSTITUTION)}:${a.attr[EAT_BELOW] ?: 0}:$weapon")
        }
        presetTitles().forEach { ClientHud.send(scene.director, "photopreset|" + it.replace(Regex("[:;|]"), " ").take(60)) }
    }
}
