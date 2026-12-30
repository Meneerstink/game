package gg.rsmod.plugins.content.activity.chompy

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.*
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.extra.BigChompyBirdHunting
import gg.rsmod.plugins.content.quests.foundation.extra.ExtraQuests
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.quests.tab.CollectionLogOsrsPages
import gg.rsmod.plugins.content.skills.summoning.Pets
import java.lang.ref.WeakReference

/**
 * DIARIES-OSRS 29-32: chompy bird hunting (OSRS Wiki "Chompy bird hunting", "Bloated toad", "Chompy bird", "Ogre bellows").
 * Donors: Zenyte content/chompy (hats, bow check, own bird) and 2009scape-530 feldip/quest/chompybird (bellows, toads, area, 6766/6767).
 *
 *  - Bellows are filled at the swamp bubbles, three loads each; a load blows up one swamp toad; three bloated toads at most.
 *  - A placed toad rolls every 25 ticks (15 seconds) for a bird, 20% each, and bursts after 100 ticks: 1-2 damage within one tile, never
 *    deadly. After its bird has come it rolls no more.
 *  - Western Provinces Diary: 25% (easy) / 50% (medium) for two birds, always two after elite; elite also rolls the Chompy chick at 1/500 on
 *    the kill and on the pluck.
 *  - A bird leaves after 60 seconds. Only the owner of the toad can shoot it, with an ogre bow or comp ogre bow.
 */
object ChompyHunting {
    const val BIRD = Npcs.CHOMPY_BIRD_1550
    const val CORPSE = Npcs.CHOMPY_BIRD
    val BELLOWS = listOf(Items.OGRE_BELLOWS, Items.OGRE_BELLOWS_1, Items.OGRE_BELLOWS_2, Items.OGRE_BELLOWS_3)
    val BOWS = setOf(Items.OGRE_BOW, Items.COMP_OGRE_BOW)

    const val MAX_TOADS = 3
    const val TOAD_LIFE = 100
    const val ROLL_EVERY = 25
    const val ROLL_CHANCE = 0.20
    const val BIRD_LIFE = 100
    const val CORPSE_LIFE = 100
    const val TOAD_RESPAWN = 34
    const val PLUCK_XP = 30.0
    const val PET = "Chompy chick"
    const val PET_RATE = 500
    const val LOG_KEY = "chompy_bird_hunting"
    const val LAST_REWARD_KILLS = 4_000
    const val LAST_REWARD_XP = 30_000.0

    val KILLS = AttributeKey<Int>(persistenceKey = "chompy_kills")
    private val OWNER = AttributeKey<WeakReference<Player>>()
    private val INFLATED = AttributeKey<Boolean>()

    class Hat(val item: Int, val title: String, val kills: Int, val feathers: String)

    val HATS = listOf(
        Hat(Items.CHOMPY_BIRD_HAT, "Ogre Bowman", 30, "1 Feather white"),
        Hat(Items.CHOMPY_BIRD_HAT_2979, "Bowman", 40, "1 Feather green"),
        Hat(Items.CHOMPY_BIRD_HAT_2980, "Ogre Yeoman", 50, "1 Feather red"),
        Hat(Items.CHOMPY_BIRD_HAT_2981, "Yeoman", 70, "1 Feather black"),
        Hat(Items.CHOMPY_BIRD_HAT_2982, "Ogre Marksman", 95, "1 Feather blue"),
        Hat(Items.CHOMPY_BIRD_HAT_2983, "Marksman", 125, "1 Feather yellow"),
        Hat(Items.CHOMPY_BIRD_HAT_2984, "Ogre Woodsman", 170, "3 Feather white"),
        Hat(Items.CHOMPY_BIRD_HAT_2985, "Woodsman", 225, "3 Feather green"),
        Hat(Items.CHOMPY_BIRD_HAT_2986, "Ogre Forester", 300, "3 Feather red"),
        Hat(Items.CHOMPY_BIRD_HAT_2987, "Forester", 400, "3 Feather black"),
        Hat(Items.CHOMPY_BIRD_HAT_2988, "Ogre Bowmaster", 550, "3 Feather blue"),
        Hat(Items.CHOMPY_BIRD_HAT_2989, "Bowmaster", 700, "3 Feather yellow"),
        Hat(Items.CHOMPY_BIRD_HAT_2990, "Ogre Expert", 1_000, "5 Feather white"),
        Hat(Items.CHOMPY_BIRD_HAT_2991, "Expert", 1_300, "5 Feather green"),
        Hat(Items.CHOMPY_BIRD_HAT_2992, "Ogre Dragon Archer", 1_700, "5 Feather red"),
        Hat(Items.CHOMPY_BIRD_HAT_2993, "Dragon Archer", 2_250, "5 Feather black"),
        Hat(Items.CHOMPY_BIRD_HAT_2994, "Expert Ogre Dragon Archer", 3_000, "5 Feather blue"),
        Hat(Items.CHOMPY_BIRD_HAT_2995, "Expert Dragon Archer", 4_000, "5 Feather yellow"),
    )

    /** The kill counts the four Western Provinces hat tasks ask for (DiaryTasks sends "chompy hat <kills>"). */
    val DIARY_KILLS = listOf(30, 125, 300, 1_000)

    fun kills(player: Player): Int = player.attr[KILLS] ?: 0

    fun rank(kills: Int): Hat? = HATS.lastOrNull { it.kills <= kills }

    /** The marshes and hills east and south of Gu'Tanoth (Zenyte BloatedToad polygon, as two boxes). */
    fun inOgreArea(tile: Tile): Boolean =
        tile.height == 0 && ((tile.x in 2471..2660 && tile.z in 2938..3010) || (tile.x in 2321..2435 && tile.z in 3010..3078))

    /** How often one toad brings two birds, by the claimed tiers of the Western Provinces Diary. */
    fun pairChance(claimedTiers: Int): Double = when (claimedTiers) {
        0 -> 0.0
        1 -> 0.25
        2, 3 -> 0.50
        else -> 1.0
    }

    // ------------------------------------------------------------------------------------------------------------ bellows and toads

    /** Fills every bellows that is not full, one per two ticks. */
    suspend fun fillBellows(task: QueueTask) {
        val p = task.player
        while (true) {
            val slot = (0 until p.inventory.capacity).firstOrNull { p.inventory[it]?.id in BELLOWS && p.inventory[it]?.id != Items.OGRE_BELLOWS_3 } ?: return
            p.animate(Anims.HUMANOID_1026)
            p.graphic(Gfx.GFX_241, 90)
            p.inventory[slot] = Item(Items.OGRE_BELLOWS_3)
            p.filterableMessage("You collect some gas from the swamp.")
            task.wait(2)
        }
    }

    suspend fun inflate(task: QueueTask, toad: Npc, bellows: Int) {
        val p = task.player
        val load = BELLOWS.indexOf(bellows)
        if (load <= 0 || toad.attr[INFLATED] == true) return
        if (p.inventory.getItemCount(Items.BLOATED_TOAD) >= MAX_TOADS) {
            p.message("You can only carry $MAX_TOADS bloated toads at a time.")
            return
        }
        // The emptied bellows keep their slot, so the toad needs one of its own.
        if (!p.inventory.hasSpace) {
            p.message("You don't have enough inventory space.")
            return
        }
        val slot = p.inventory.getItemIndex(bellows, skipAttrItems = false)
        if (slot < 0) return
        toad.attr[INFLATED] = true
        toad.stopMovement()
        p.faceTile(toad.tile)
        p.inventory[slot] = Item(BELLOWS[load - 1])
        p.animate(Anims.HUMANOID_1026)
        p.graphic(Gfx.GFX_241, 90)
        toad.animate(Anims.ANIM_1019)
        p.filterableMessage("You manage to catch the toad and inflate it with the swamp gas.")
        p.forceChat("Come here toady!")
        val world = p.world
        val home = Tile(toad.spawnTile)
        val radius = toad.walkRadius
        // The toad comes back on its own queue: the player can walk away or log out in between.
        world.queue {
            wait(2)
            world.remove(toad)
            wait(TOAD_RESPAWN)
            world.spawn(Npc(Npcs.SWAMP_TOAD, home, world).also { it.walkRadius = radius })
        }
        task.wait(2)
        if (p.inventory.add(Items.BLOATED_TOAD, 1).hasSucceeded()) p.filterableMessage("You add the bloated toad to your inventory.")
    }

    /** Drop on a bloated toad: true when the bait was laid. */
    fun place(p: Player): Boolean {
        val stage = BigChompyBirdHunting.stage(p)
        val finished = BigChompyBirdHunting.isFinished(p)
        if (!inOgreArea(p.tile)) {
            p.message("You can only do this in the ogre areas of the Feldip Hills.")
            return false
        }
        if (!finished && stage < BigChompyBirdHunting.PLACE_TOAD) {
            p.queue { itemMessageBox("You're not sure where Rantz told you to place the bloated toad. You decide to wait and ask him where to place it.", Items.BLOATED_TOAD) }
            return false
        }
        if (!finished && stage in BigChompyBirdHunting.PLACE_TOAD..BigChompyBirdHunting.RANTZ_SHOOTS && !BigChompyBirdHunting.inClearing(p.tile)) {
            p.message("This is too far away for Rantz to shoot the chompy bird.")
            return false
        }
        if (!p.inventory.remove(Items.BLOATED_TOAD, 1).hasSucceeded()) return false
        p.animate(Anims.REACH_DOWN)
        p.message("You carefully place the bloated toad bait.")
        val toad = Npc(Npcs.BLOATED_TOAD, Tile(p.tile), p.world)
        toad.respawnOverride = false
        toad.walkRadius = 0
        own(toad, p)
        if (!p.world.spawn(toad)) return false
        if (!finished && stage == BigChompyBirdHunting.PLACE_TOAD) FoundationQuests.completeStep(p, BigChompyBirdHunting, stage)
        runToad(p.world, toad)
        return true
    }

    private fun runToad(world: World, toad: Npc) = world.queue {
        var birds = false
        for (tick in 1..TOAD_LIFE) {
            wait(1)
            if (!toad.isSpawned()) return@queue
            if (!birds && tick % ROLL_EVERY == 0 && world.randomDouble() < ROLL_CHANCE) {
                val owner = toad.attr[OWNER]?.get()?.takeIf { it.isOnline } ?: continue
                birds = spawnBirds(world, owner, toad)
            }
        }
        if (toad.isSpawned()) burst(world, toad)
    }

    fun burst(world: World, toad: Npc) {
        val tile = Tile(toad.tile)
        world.spawn(TileGraphic(tile, Gfx.GFX_240, 0))
        world.remove(toad)
        world.players.forEach { p ->
            if (p.tile.height == tile.height && p.tile.isWithinRadius(tile, 1)) {
                // "This damage cannot kill players."
                val damage = minOf(1 + world.random(1), p.getCurrentLifepoints() - 1)
                p.message("You're hit by bits of exploding toad!")
                if (damage > 0) p.hit(damage)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------------------- the bird

    private fun spawnBirds(world: World, owner: Player, toad: Npc): Boolean {
        val finished = BigChompyBirdHunting.isFinished(owner)
        val two = finished && world.randomDouble() < pairChance(Diaries.claimed(owner, Diary.WESTERN))
        val spots = landingSpots(world, toad.tile)
        if (spots.isEmpty()) return false
        repeat(if (two) 2 else 1) { spawnBird(world, owner, toad, spots[it % spots.size]) }
        return true
    }

    private fun landingSpots(world: World, around: Tile): List<Tile> =
        (-4..4).flatMap { dx -> (-4..4).map { dz -> around.transform(dx, dz) } }
            .filter { !it.isWithinRadius(around, 1) && !world.collision.isClipped(it) }
            .shuffled()

    fun spawnBird(world: World, owner: Player, toad: Npc, at: Tile): Npc {
        val bird = Npc(BIRD, at, world)
        bird.respawnOverride = false
        bird.walkRadius = 0
        own(bird, owner)
        world.spawn(bird)
        bird.animate(Anims.ANIM_6766)
        bird.forceChat("Sqwirk!")
        world.queue { runBird(this, world, owner, bird, toad) }
        return bird
    }

    private suspend fun runBird(task: QueueTask, world: World, owner: Player, bird: Npc, toad: Npc) {
        val forRantz = !BigChompyBirdHunting.isFinished(owner) && BigChompyBirdHunting.stage(owner) == BigChompyBirdHunting.RANTZ_SHOOTS
        var life = BIRD_LIFE
        var health = bird.getCurrentLifepoints()
        task.wait(2)
        while (life-- > 0) {
            if (!bird.isSpawned() || bird.isDead()) return
            if (!owner.isOnline) break
            val now = bird.getCurrentLifepoints()
            when {
                now < health -> {
                    // Backing away from the shooter; it never fights back (max hit 0, on_npc_combat is empty).
                    bird.forceChat("Screech!")
                    val step = bird.tile.transform(world.random(-2..2), world.random(-2..2))
                    if (!world.collision.isClipped(step)) bird.walkTo(step)
                }
                toad.isSpawned() && !bird.tile.isWithinRadius(toad.tile, 1) -> bird.walkTo(toad.tile)
                toad.isSpawned() -> {
                    bird.stopMovement()
                    bird.faceTile(toad.tile)
                    bird.forceChat("Sqwark!")
                    toad.forceChat("!!Croak!!")
                    task.wait(1)
                    if (bird.isSpawned() && !bird.isDead()) {
                        bird.forceChat("Gobble!")
                        if (toad.isSpawned()) world.remove(toad)
                    }
                    if (forRantz) { rantzShoots(task, world, owner, bird); return }
                    bird.walkRadius = 5
                }
            }
            health = now
            task.wait(1)
        }
        if (forRantz) rantzShoots(task, world, owner, bird) else flyAway(task, world, bird)
    }

    /** The quest: Rantz misses the first bird, and the player asks for the bow (OSRS Transcript:Big Chompy Bird Hunting). */
    private suspend fun rantzShoots(task: QueueTask, world: World, owner: Player, bird: Npc) {
        val rantz = world.npcs.firstOrNull { it.getTransform(owner) == Npcs.RANTZ && it.tile.isWithinRadius(bird.tile, 40) }
        rantz?.forceChat("Hey, dere's da chompy, I's gonna shoot it.")
        owner.message("Rantz: Hey, dere's da chompy, I's gonna shoot it.")
        task.wait(3)
        owner.message("Rantz keeps missing the chompy bird...")
        task.wait(2)
        rantz?.forceChat("Grrr...de'ese arrows are rubbish.")
        owner.message("Rantz: Grrr...de'ese arrows are rubbish.")
        flyAway(task, world, bird)
        if (owner.isOnline && BigChompyBirdHunting.stage(owner) == BigChompyBirdHunting.RANTZ_SHOOTS) {
            FoundationQuests.completeStep(owner, BigChompyBirdHunting, BigChompyBirdHunting.RANTZ_SHOOTS)
        }
    }

    private suspend fun flyAway(task: QueueTask, world: World, bird: Npc) {
        if (!bird.isSpawned() || bird.isDead()) return
        bird.stopMovement()
        bird.animate(Anims.ANIM_6767)
        task.wait(2)
        if (bird.isSpawned() && !bird.isDead()) world.remove(bird)
    }

    fun ownerOf(npc: Npc): Player? = npc.attr[OWNER]?.get()

    internal fun own(npc: Npc, player: Player) { npc.attr[OWNER] = WeakReference(player) }

    /** Why [attacker] may not shoot [bird], or null when he may. */
    fun refusal(attacker: Player, bird: Npc): String? = when {
        ownerOf(bird) !== attacker -> "This is not your Chompy Bird to shoot."
        attacker.getEquipment(EquipmentType.WEAPON)?.id !in BOWS -> "You need an ogre bow or a comp ogre bow to hunt chompy birds."
        else -> null
    }

    fun mayAttack(attacker: Pawn, target: Pawn): Boolean {
        if (target !is Npc || target.id != BIRD) return true
        if (attacker !is Player) return false
        val refusal = refusal(attacker, target) ?: return true
        attacker.message(refusal)
        return false
    }

    /** One more notch: chompy and jubbly birds count alike. */
    fun countKill(p: Player) {
        val kills = kills(p) + 1
        p.attr[KILLS] = kills
        p.filterableMessage("You scratch a notch on your bow for the chompy bird kill.")
        if (kills == LAST_REWARD_KILLS) {
            p.addXp(Skills.RANGED, LAST_REWARD_XP)
            p.message("*** Congratulations! 4000 Chompies! *** You're an Expert Dragon Archer!")
            p.message("You've been awarded ranged experience for your relentless pursuit of chompies!")
        }
    }

    /** The dead bird stays behind for its killer to pluck. */
    fun died(killer: Player, bird: Npc) {
        countKill(killer)
        rollPet(killer)
        val world = killer.world
        val corpse = Npc(CORPSE, Tile(bird.tile), world)
        corpse.respawnOverride = false
        corpse.walkRadius = 0
        own(corpse, killer)
        if (!world.spawn(corpse)) return
        world.queue {
            wait(CORPSE_LIFE)
            if (corpse.isSpawned()) world.remove(corpse)
        }
    }

    suspend fun pluck(task: QueueTask, corpse: Npc) {
        val p = task.player
        if (!corpse.isSpawned()) return
        if (ownerOf(corpse) !== p) {
            p.message("This is not your Chompy Bird to pluck.")
            return
        }
        p.message("You start plucking the chompy bird.")
        p.animate(Anims.REACH_DOWN)
        task.wait(2)
        if (!corpse.isSpawned()) return
        val tile = Tile(corpse.tile)
        p.world.remove(corpse)
        p.addXp(Skills.HUNTER, PLUCK_XP)
        val loot = DropTableFactory.getDrop(p, BIRD).orEmpty()
        val (feathers, rest) = loot.partition { it.id == Items.FEATHER }
        DropTableFactory.giveDrop(p.world, p, BIRD, tile, rest)
        feathers.forEach { item ->
            val left = item.amount - p.inventory.add(item).completed
            if (left > 0) p.world.spawn(GroundItem(item.id, left, tile, p))
        }
        rollPet(p)
    }

    /** OSRS Wiki Chompy chick: only with the elite diary claimed, 1/500 when killed and again when plucked. */
    fun rollPet(p: Player) {
        if (Diaries.claimed(p, Diary.WESTERN) >= 4 && p.world.random(PET_RATE - 1) == 0) Pets.award(p, PET)
    }

    // -------------------------------------------------------------------------------------------------------------- bow, hats, chest

    fun checkKills(p: Player) {
        if (!BigChompyBirdHunting.isFinished(p) && kills(p) == 0) {
            p.message("You've scratched up no kills yet! You've got to complete the quest first!")
            return
        }
        val kills = kills(p)
        p.message("You've scratched up a total of ${"%,d".format(kills)} chompy bird ${if (kills == 1) "kill" else "kills"} so far!")
        rank(kills)?.let { p.message("~ You're ${if (it.title.first() in "AEIOU") "an" else "a"} ${it.title}! ~") }
    }

    fun hasBow(p: Player): Boolean = BOWS.any { p.inventory.contains(it) || p.equipment.contains(it) }

    /** The hats [p] shot enough birds for and does not have (a dropped hat can be claimed again). */
    fun claimable(p: Player): List<Hat> = kills(p).let { kills -> HATS.filter { it.kills <= kills && !ExtraQuests.held(p, it.item) } }

    fun claim(p: Player, hat: Hat): Boolean {
        if (hat !in claimable(p) || !p.inventory.add(hat.item, 1).hasSucceeded()) return false
        runCatching { CollectionLog.record(p, LOG_KEY, listOf(hat.item to 1)) }
        DIARY_KILLS.filter { it <= kills(p) }.forEach { Diaries.event(p, "chompy hat $it") }
        return true
    }

    /** The rock on Rantz's chest: it can be too heavy (2009scape-530 ChompyBird: one in two, a point of Strength lost). */
    suspend fun unlockChest(task: QueueTask, chest: GameObject) {
        val p = task.player
        p.message("You strain to lift the rock off the chest.")
        p.forceChat("Humph!")
        task.wait(2)
        if (p.world.random(1) == 0) {
            p.message("But it's just too heavy for you.")
            p.message("The experience has left you feeling temporarily weakened.")
            p.skills.setCurrentLevel(Skills.STRENGTH, maxOf(1, p.skills.getCurrentLevel(Skills.STRENGTH) - 1))
            return
        }
        p.message("You managed to lift the huge rock off the chest.")
        p.forceChat("I guess this is what an ogre would call a locked chest.")
        p.world.spawnTemporaryObject(DynamicObject(Objs.UNLOCKED_OGRE_CHEST, chest.type, chest.rot, chest.tile), 100, DynamicObject(chest))
    }

    suspend fun searchChest(task: QueueTask) {
        val p = task.player
        if (p.inventory.add(Items.OGRE_BELLOWS, 1).hasSucceeded()) task.itemMessageBox("You take a pair of bellows.", Items.OGRE_BELLOWS)
        else task.itemMessageBox("Rantz stores ogre bellows in here, but you don't have space to hold any.", Items.OGRE_BELLOWS)
    }

    // ------------------------------------------------------------------------------------------------------------------ ogre arrows

    const val FLETCH_LEVEL = 5
    const val ARROWS_PER_SET = 6

    /** Chisel on wolf bones: 2-6 tips a bone, 2.5 Fletching and Crafting experience a tip (OSRS Wiki Wolfbone arrowtips). */
    suspend fun carveTips(task: QueueTask, amount: Int) {
        val p = task.player
        repeat(amount) {
            if (!p.inventory.contains(Items.CHISEL) || !p.inventory.contains(Items.WOLF_BONES)) return
            task.wait(2)
            if (!p.inventory.remove(Items.WOLF_BONES, 1).hasSucceeded()) return
            val tips = p.world.random(2..6)
            val left = tips - p.inventory.add(Items.WOLFBONE_ARROWTIPS, tips).completed
            if (left > 0) p.world.spawn(GroundItem(Items.WOLFBONE_ARROWTIPS, left, p.tile, p))
            p.addXp(Skills.FLETCHING, tips * 2.5)
            p.addXp(Skills.CRAFTING, tips * 2.5)
        }
    }

    /** Tips on flighted ogre arrows: six at a time, 1 Fletching experience an arrow (OSRS Wiki Ogre arrow). */
    suspend fun makeArrows(task: QueueTask, sets: Int) {
        val p = task.player
        repeat(sets) {
            if (p.inventory.getItemCount(Items.WOLFBONE_ARROWTIPS) == 0 || p.inventory.getItemCount(Items.FLIGHTED_OGRE_ARROW) == 0) return
            task.wait(2)
            val count = minOf(ARROWS_PER_SET, p.inventory.getItemCount(Items.WOLFBONE_ARROWTIPS), p.inventory.getItemCount(Items.FLIGHTED_OGRE_ARROW))
            if (count == 0) return
            if (!p.inventory.contains(Items.OGRE_ARROW) && !p.inventory.hasSpace &&
                count < p.inventory.getItemCount(Items.WOLFBONE_ARROWTIPS) && count < p.inventory.getItemCount(Items.FLIGHTED_OGRE_ARROW)
            ) {
                p.message("You don't have enough inventory space.")
                return
            }
            if (!p.inventory.remove(Items.WOLFBONE_ARROWTIPS, count, assureFullRemoval = true).hasSucceeded()) return
            if (!p.inventory.remove(Items.FLIGHTED_OGRE_ARROW, count, assureFullRemoval = true).hasSucceeded()) {
                p.inventory.add(Items.WOLFBONE_ARROWTIPS, count)
                return
            }
            p.inventory.add(Items.OGRE_ARROW, count)
            BigChompyBirdHunting.madeArrows(p, count)
            p.addXp(Skills.FLETCHING, count.toDouble())
            p.filterableMessage("You make $count ogre arrows.")
        }
    }

    /** The message why [p] cannot make tips or ogre arrows yet, or null. */
    fun fletchRefusal(p: Player): String? = when {
        !BigChompyBirdHunting.isFinished(p) && BigChompyBirdHunting.stage(p) == 0 -> "You must have started Big Chompy Bird Hunting to make these."
        p.skills.getCurrentLevel(Skills.FLETCHING) < FLETCH_LEVEL -> "You need a Fletching level of $FLETCH_LEVEL to make these."
        else -> null
    }
}
