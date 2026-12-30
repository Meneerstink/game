package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.skills.agility.Render
import gg.rsmod.plugins.content.skills.agility.walkOverTile
import gg.rsmod.plugins.content.skills.agility.walkToTile
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Flag
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Progress
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassCaves.hurt
import java.util.concurrent.ThreadLocalRandom

/** The dwarves, Kardia and her cat, the four parts of the doll and Iban's temple (Darkan Dwarves, KardiaHouse, Kardia, IbanDoll, IbanTemple, IbanFollowers). */
object UndergroundPassIban {
    private const val FOOD_PRICE = 75
    private const val SPIKES = 87
    private const val ROCKFALL = 60
    private const val TEMPLE_RADIUS = 9

    internal val DOVE_CAGE = Tile(2134, 4702, 1)
    internal val TEMPLE_ENTRANCE = Tile(2142, 4648, 1)
    internal val DEFEAT_EXIT = Tile(2479, 9607, 0)
    private val EFFECT_TILES =
        listOf(
            Tile(2135, 4644, 1), Tile(2135, 4650, 1), Tile(2137, 4646, 1), Tile(2137, 4649, 1), Tile(2139, 4644, 1),
            Tile(2139, 4648, 1), Tile(2141, 4646, 1), Tile(2141, 4650, 1), Tile(2143, 4647, 1),
        )

    private val AMULETS =
        mapOf(
            Npcs.OTHAINIAN to Items.AMULET_OF_OTHANIAN,
            Npcs.DOOMION to Items.AMULET_OF_DOOMION,
            Npcs.HOLTHION to Items.AMULET_OF_HOLTHION,
        )

    /** The quest item that carries each part of Iban; Kalrag's blood has none, it goes straight onto the doll. */
    val DOLL_PARTS =
        mapOf(
            Items.IBANS_DOVE to Flag.CONSCIENCE,
            Items.IBANS_ASHES to Flag.FLESH,
            Items.IBANS_SHADOW to Flag.SHADOW,
        )

    private val THREATS =
        listOf(
            "Begone from my temple!", "Fool!", "I'll swallow your soul!", "You belong in the slave pits!", "You will die, frail mortal.",
            "You dare to defy me?!?", "Who dares desecrate my temple!", "I am the great Iban, I cannot die!",
        )

    val ibanTimer = TimerKey()

    private fun has(player: Player, flag: Flag) = UndergroundPass.has(player, flag)

    private fun nearest(player: Player, id: Int): Npc? =
        player.world.npcs.firstOrNull { it.id == id && it.tile.height == player.tile.height && it.tile.isWithinRadius(player.tile, 15) }

    // ---- the dwarves --------------------------------------------------------------------------------------------------------

    suspend fun QueueTask.talkToNiloof() {
        val now = UndergroundPass.progress(player)
        if (now == Progress.DWARVES || now == Progress.DOLL && !has(player, Flag.NILOOF_FOOD)) {
            chatNpc("Back away! Back away! ...Wait. You're human!", facialExpression = FacialExpression.WORRIED)
            chatPlayer("That's right, I'm on a quest for King Lathas. We need to find a way through these caverns.")
            chatNpc("Ha ha, listen up. We came here as miners decades ago, unaware of the evil that lurked here. There's no way through while Iban still rules. He controls the gateway, the only way to the other side.")
            chatPlayer("What gateway?")
            chatNpc("It once stood as the 'Well of Voyage', a gateway to the West. Now Iban has moulded it into a pit of the damned, a portal to Zamorak's darkest realms.", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Only once Iban is destroyed can the well be restored.", facialExpression = FacialExpression.SAD)
            chatPlayer("But how?")
            chatNpc("If I knew, I would have slain him already. Seek out the witch, his guide, his only confidante. Only she knows how to rid us of Iban.", facialExpression = FacialExpression.SAD)
            chatNpc("She lives on the platforms above. We dare not go there. Here, take some food to aid your journey.", facialExpression = FacialExpression.CALM_TALK)
            if (!has(player, Flag.NILOOF_FOOD)) {
                UndergroundPass.mark(player, Flag.NILOOF_FOOD)
                FoundationRewards.grant(player, Items.MEAT_PIE, 2)
                FoundationRewards.grant(player, Items.MEAT_PIZZA, 1)
                player.message("Niloof gives you some food.")
            }
            UndergroundPass.advance(player, Progress.DOLL)
            chatPlayer("Thanks Niloof, take care.")
            chatNpc("You too.")
        } else {
            chatPlayer("Hello Niloof.")
            chatNpc("So you still live. Not many survive down here.", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Don't stay too long, traveller. You must go above and find the witch Kardia. She holds the secret to Iban's destruction.", facialExpression = FacialExpression.SAD)
        }
        if (UndergroundPass.progress(player) != null && has(player, Flag.CAT) && !UndergroundPass.owns(player, Items.HISTORY_OF_IBAN)) {
            chatNpc("You have lost Kardia's book. Take this replacement and keep it safe.", facialExpression = FacialExpression.CALM_TALK)
            UndergroundPass.giveUnique(player, Items.HISTORY_OF_IBAN)
        }
    }

    suspend fun QueueTask.talkToKlank() {
        chatNpc("Those cages near the temple are vicious things. You'll want stout gloves before putting your hands inside.", facialExpression = FacialExpression.CALM_TALK)
        if (UndergroundPass.owns(player, Items.KLANKS_GAUNTLETS)) return
        chatNpc("Here, take my spare pair.")
        UndergroundPass.giveUnique(player, Items.KLANKS_GAUNTLETS)
    }

    suspend fun QueueTask.talkToKamen() {
        val kamen = player.getInteractingNpc()
        player.message("He looks a little drunk.")
        kamen.forceChat("Hic!")
        chatPlayer("Hi there, you okay?")
        chatNpc("Ooooh, my head... I'm fried.")
        chatPlayer("What's wrong?")
        chatNpc("Too much of this home brew, my friend. We make it from plant roots, but it blows your head off.")
        chatNpc("You don't wanna put it near any naked flames. Want some?")
        if (options("Okay then.", "No thanks.") == 1) {
            chatPlayer("Okay then.")
            chatNpc("Here you go... Hic!")
            player.forceChat("Aaarrgghh!")
            player.hit(5)
            player.skills.decrementCurrentLevel(Skills.AGILITY, 3, capped = false)
            player.message("The dwarf kindly gives you some food to help you recover from the ghastly drink.")
            kamenFood(player)
            chatNpc("Ha ha! I warned you, it's strong stuff. Have a good meal; it may sober you up a bit.")
            return
        }
        chatPlayer("No thanks.")
        chatNpc("Your losh... Hic! Well, maybe a good meal? I could part with some food for a few coins.")
        if (options("Okay then.", "No thanks.") != 1) {
            chatPlayer("No thanks.")
            chatNpc("Well, come back any time.")
            return
        }
        chatPlayer("Okay then.")
        chatNpc("$FOOD_PRICE coins pleashe.")
        if (player.inventory.getItemCount(Items.COINS_995) < FOOD_PRICE) {
            chatPlayer("Oh dear, I haven't enough money...")
            chatNpc("Sorry, I can't just give it away to anyone that walks past.", facialExpression = FacialExpression.SAD)
            return
        }
        if (!player.inventory.remove(Items.COINS_995, FOOD_PRICE, assureFullRemoval = true).hasSucceeded()) return
        kamenFood(player)
        chatNpc("Thanks... Eat well.")
    }

    private fun kamenFood(player: Player) = listOf(Items.STEW, Items.BREAD, Items.MEAT_PIE).forEach { FoundationRewards.grant(player, it, 1) }

    // ---- Kardia, the witch --------------------------------------------------------------------------------------------------

    fun pickUpCat(player: Player) {
        if (has(player, Flag.CAT) || !UndergroundPass.reached(player, Progress.DWARVES)) {
            player.message("The cat won't let you come near.")
        } else if (UndergroundPass.giveUnique(player, Items.WITCHS_CAT)) {
            player.message("The cat allows you to pick it up.")
        } else {
            player.message("You are already carrying the witch's cat.")
        }
    }

    suspend fun QueueTask.talkToKardia() {
        if (!has(player, Flag.CAT)) {
            chatNpc("Go away! I have no time for strangers while my cat is missing.", facialExpression = FacialExpression.WORRIED)
            return
        }
        chatNpc("You found her! My poor little cat.")
        chatPlayer("She was wandering outside.")
        chatNpc("You may look through my chest as a reward.")
    }

    fun returnCat(player: Player) {
        if (has(player, Flag.CAT) || !player.inventory.remove(Items.WITCHS_CAT).hasSucceeded()) return
        UndergroundPass.mark(player, Flag.CAT)
        player.message("You place the cat by the door, knock and hide around the corner...")
        player.message("The witch takes the cat inside.")
    }

    fun knock(player: Player) {
        player.message("You knock on the door...")
        if (!has(player, Flag.CAT) && player.inventory.contains(Items.WITCHS_CAT)) returnCat(player) else player.message("There is no reply.")
    }

    suspend fun QueueTask.openKardiasDoor(door: GameObject) {
        // The house is one tile west of the door: whoever is inside can always leave.
        if (has(player, Flag.CAT) || player.tile.x <= door.tile.x && player.tile.x < 2158) {
            player.message("The witch is busy talking to the cat.")
            DoorCrossing.enter(this, player, door, openedId = door.id)
            return
        }
        player.message("You reach to open the door...")
        chatNpc("Get away... Far away from here!", npc = Npcs.KARDIA, facialExpression = FacialExpression.WORRIED)
        player.message("The witch raises her hands above her...")
        nearest(player, Npcs.KARDIA)?.forceChat("Ha ha... die mortal!")
        player.hurt((player.getCurrentLifepoints() * 0.25).toInt().coerceAtLeast(1))
    }

    fun lookThroughWindow(player: Player) {
        if (has(player, Flag.CAT)) {
            player.message("The witch is busy playing with her cat...")
            return
        }
        player.message("Inside you see a witch, she appears to be looking for something.")
        nearest(player, Npcs.KARDIA)?.forceChat("Here kitty, kitty!")
    }

    fun openKardiasChest(player: Player) {
        when {
            !has(player, Flag.CAT) -> player.message("Kardia stops you from opening the chest.")
            UndergroundPass.reached(player, Progress.LATHAS) -> player.message("You find nothing else of use in the chest.")
            !has(player, Flag.CHEST_LOOTED) -> {
                UndergroundPass.mark(player, Flag.CHEST_LOOTED)
                UndergroundPass.giveUnique(player, Items.DOLL_OF_IBAN)
                UndergroundPass.giveUnique(player, Items.HISTORY_OF_IBAN)
                FoundationRewards.grant(player, Items.RESTORE_POTION_3, 1)
                FoundationRewards.grant(player, Items.SUPER_ATTACK_3, 1)
                player.message("You search the chest and take Kardia's supplies.")
                UndergroundPass.advance(player, Progress.DOLL)
            }
            UndergroundPass.giveUnique(player, Items.DOLL_OF_IBAN) -> player.message("You find another Doll of Iban in the chest.")
            else -> player.message("You find nothing else of use in the chest.")
        }
    }

    // ---- the doll -----------------------------------------------------------------------------------------------------------

    fun searchDoll(player: Player) {
        player.message("You carefully search the doll...")
        if (has(player, Flag.BLOOD)) player.message("Blood has been smeared onto the doll.")
        if (has(player, Flag.CONSCIENCE)) player.message("Crushed bones have been spread onto the doll.")
        if (has(player, Flag.FLESH)) player.message("Burnt ash has been smeared onto the doll.")
        if (has(player, Flag.SHADOW)) player.message("A dark liquid has been poured over the doll.")
        player.message("The doll is made from old wood and cloth.")
    }

    fun bindPart(player: Player, part: Int) {
        val flag = DOLL_PARTS.getValue(part)
        if (has(player, flag)) {
            player.message("That part of Iban's spirit is already bound to the doll.")
            return
        }
        if (!player.inventory.contains(Items.DOLL_OF_IBAN) || !player.inventory.remove(part).hasSucceeded()) return
        player.message("The item dissolves and becomes part of the Doll of Iban.")
        UndergroundPass.markDoll(player, flag)
    }

    fun followerKilled(killer: Player, npc: Npc) {
        val now = UndergroundPass.progress(killer) ?: return
        if (now >= Progress.LATHAS) return
        AMULETS[npc.id]?.let { amulet ->
            if (!has(killer, Flag.SHADOW) && !has(killer, Flag.SHADOW_RELEASED)) UndergroundPass.giveUnique(killer, amulet)
        }
        if (npc.id != Npcs.KALRAG) return
        killer.message("Kalrag slumps to the floor...")
        if (has(killer, Flag.BLOOD) || !killer.inventory.contains(Items.DOLL_OF_IBAN)) return
        killer.message("Kalrag's blood soaks into the doll.")
        UndergroundPass.markDoll(killer, Flag.BLOOD)
    }

    fun openShadowChest(player: Player) {
        if (has(player, Flag.SHADOW_RELEASED)) {
            if (!has(player, Flag.SHADOW) && UndergroundPass.giveUnique(player, Items.IBANS_SHADOW)) {
                player.message("A trace of Iban's shadow gathers in the chest once more.")
            } else {
                player.message("The chest is empty.")
            }
            return
        }
        if (!AMULETS.values.all { player.inventory.contains(it) }) {
            player.message("Three amulet-shaped hollows are set into the chest.")
            return
        }
        AMULETS.values.forEach { player.inventory.remove(it) }
        UndergroundPass.mark(player, Flag.SHADOW_RELEASED)
        UndergroundPass.giveUnique(player, Items.IBANS_SHADOW)
        player.message("The amulets fuse together and the chest releases Iban's shadow.")
    }

    fun searchCage(player: Player, cage: GameObject) {
        player.faceTile(cage.tile)
        player.animate(832)
        if (player.getEquipment(EquipmentType.GLOVES)?.id == Items.KLANKS_GAUNTLETS) {
            player.message("The soulless being bites into your arm, but Klank's gauntlets protect you.")
        } else {
            player.message("The soulless being bites into your unprotected arm.")
            player.forceChat("Aaarrgghh!")
            player.hit(12)
        }
        val needed = UndergroundPass.progress(player)?.let { it < Progress.LATHAS } == true && !has(player, Flag.CONSCIENCE)
        if (cage.id == Objs.CAGE_3351 && cage.tile.sameAs(DOVE_CAGE) && needed && UndergroundPass.giveUnique(player, Items.IBANS_DOVE)) {
            player.message("You search through the bottom of the cage and find Iban's dove.")
        } else {
            player.message("You search through the bottom of the cage but find nothing.")
        }
    }

    // ---- Iban's tomb --------------------------------------------------------------------------------------------------------

    fun fillBucket(player: Player) {
        if (!player.inventory.remove(Items.BUCKET).hasSucceeded()) return
        player.inventory.add(Items.DWARF_BREW)
        player.message("You fill the bucket with dwarf brew.")
    }

    fun pourBrew(player: Player) {
        if (has(player, Flag.TOMB_BREW)) {
            player.message("The tomb is already soaked in dwarf brew.")
            return
        }
        if (!player.inventory.remove(Items.DWARF_BREW).hasSucceeded()) return
        player.inventory.add(Items.BUCKET)
        UndergroundPass.mark(player, Flag.TOMB_BREW)
        player.message("You pour the strong alcohol over the tomb.")
    }

    fun lightTomb(player: Player, tomb: Tile) {
        if (has(player, Flag.TOMB_LIT)) {
            player.message("The tomb has already been scorched.")
            return
        }
        if (!has(player, Flag.TOMB_BREW)) {
            player.message("There is nothing on the tomb to light.")
            return
        }
        player.lockingQueue(lockState = LockState.FULL) {
            player.faceTile(tomb)
            player.animate(733)
            player.message("The brew ignites!")
            UndergroundPass.mark(player, Flag.TOMB_LIT)
            player.world.spawn(TileGraphic(tomb, 453, 0))
            wait(5)
            takeAshes(player)
        }
    }

    private fun takeAshes(player: Player) {
        when {
            has(player, Flag.FLESH) || UndergroundPass.owns(player, Items.IBANS_ASHES) -> player.message("You have already taken a sample of Iban's ashes.")
            player.inventory.freeSlotCount == 0 -> player.message("You find the charred ashes of Iban's corpse, but you don't have room to take any.")
            else -> {
                player.inventory.add(Items.IBANS_ASHES)
                player.message("You find the charred ashes of Iban's corpse.")
            }
        }
    }

    fun searchTomb(player: Player, tomb: Tile) {
        if (has(player, Flag.TOMB_LIT)) {
            takeAshes(player)
            return
        }
        player.lockingQueue(lockState = LockState.FULL) {
            player.faceTile(tomb)
            player.animate(832)
            player.message("You try opening the tomb.")
            wait(1)
            player.message("The lid won't open. A voice whispers: 'Leave me be!'")
            wait(1)
            player.forceChat("Aaarrgghhh!")
            player.hit(10)
        }
    }

    // ---- the temple ---------------------------------------------------------------------------------------------------------

    fun isDisguised(player: Player): Boolean =
        player.getEquipment(EquipmentType.CHEST)?.id == Items.ZAMORAK_ROBE_1035 &&
            player.getEquipment(EquipmentType.LEGS)?.id == Items.ZAMORAK_ROBE &&
            player.equipment.occupiedSlotCount == 2

    internal fun templeDoorSides(door: Tile): Pair<Tile, Tile> = door.transform(-1, 0) to door.transform(2, 0)

    suspend fun QueueTask.openTempleDoor(door: GameObject) {
        if (player.tile.x >= door.tile.x) {
            if (Regicide.started(player)) {
                player.moveTo(RegicideWorld.WELL_EAST) // NOT-QUEST-TRAVEL: inside the pass
                return
            }
            if (UndergroundPass.reached(player, Progress.LATHAS)) {
                player.message("The temple has collapsed. There is nothing left to do here.")
                return
            }
            if (!isDisguised(player)) {
                player.message("You must wear only a Zamorak robe top and bottom to enter Iban's temple.")
                return
            }
            UndergroundPass.mark(player, Flag.SEEN_TEMPLE)
        }
        // The temple doors are two-tile blocks (type 10, x 2143-2144), no walls: DoorCrossing looked for a side inside the block and
        // answered "I can't reach that!", so nobody could enter. Walk straight through from one free side to the other.
        val (inside, outside) = templeDoorSides(door.tile)
        val (start, end) = if (player.tile.x > door.tile.x) outside to inside else inside to outside
        walkToTile(player, start)
        walkOverTile(player, end, Render.NONE)
    }

    suspend fun QueueTask.talkToDisciple() {
        val disciple = player.getInteractingNpc()
        chatPlayer("Hi.")
        if (!isDisguised(player)) {
            chatNpc("An impostor... Die, scum!", facialExpression = FacialExpression.WORRIED)
            disciple.attack(player)
            return
        }
        when (ThreadLocalRandom.current().nextInt(4)) {
            0 -> chatNpc("Iban is our father, our guide... Soon he will rule all life.", facialExpression = FacialExpression.CALM_TALK)
            1 -> {
                chatNpc("Som Molica Aniul Demonte.", facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Pardon?")
            }
            2 -> {
                chatNpc("Hail the great one, my lord Iban. I die for you again and again.", facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Is that possible?")
                chatNpc("Under Iban anything is possible. Death is only the beginning.", facialExpression = FacialExpression.CALM_TALK)
            }
            else -> chatNpc("Succumb to the might of Iban, the ruler of this world.", facialExpression = FacialExpression.CALM_TALK)
        }
    }

    private fun inDanger(player: Player, iban: Npc): Boolean =
        !player.isDead() && player.tile.height == iban.tile.height && UndergroundPass.progress(player) == Progress.TEMPLE &&
            player.inventory.contains(Items.DOLL_OF_IBAN) && player.tile.isWithinRadius(iban.tile, TEMPLE_RADIUS)

    /** Every cycle: spikes from the temple floor, a threat now and then and Iban's magic at whoever brings the finished doll. */
    fun ibanPulse(iban: Npc) {
        iban.timers[ibanTimer] = 1
        val cycle = iban.world.currentCycle
        if (cycle % 3 != 0 && cycle % 4 != 0) return
        val visitors =
            iban.world.players.entries.filterNotNull().filter {
                it.tile.height == iban.tile.height && it.tile.isWithinRadius(iban.tile, 14) &&
                    (UndergroundPass.progress(it) == Progress.DOLL || UndergroundPass.progress(it) == Progress.TEMPLE)
            }
        if (visitors.isEmpty()) return
        val random = ThreadLocalRandom.current()
        if (cycle % 3 == 0) EFFECT_TILES.shuffled().take(random.nextInt(2, 5)).forEach { iban.world.spawn(TileGraphic(it, SPIKES, 0)) }
        if (cycle % 20 == 0) iban.forceChat(THREATS.random())
        if (cycle % 4 != 0) return
        visitors.filter { inDanger(it, iban) }.forEach { player ->
            val distance = player.tile.getDistance(iban.tile)
            val chance = if (distance <= 3) 4 else if (distance <= 5) 2 else 1
            if (random.nextInt(chance) == 0) castSpikes(iban, player)
        }
    }

    private fun castSpikes(iban: Npc, player: Player) {
        val impact = Tile(player.tile)
        iban.world.spawn(TileGraphic(impact, SPIKES, 0))
        iban.world.queue {
            wait(2)
            // Whoever kept moving is no longer on the marked tile.
            if (!inDanger(player, iban) || !player.tile.sameAs(impact) || player.isLocked()) return@queue
            player.hit(ThreadLocalRandom.current().nextInt(10, 16))
            player.message("Iban's magic hurls you back to the temple entrance.")
            player.moveTo(TEMPLE_ENTRANCE) // NOT-QUEST-TRAVEL: inside the pass
        }
    }

    fun throwDoll(player: Player) {
        val now = UndergroundPass.progress(player)
        if (UndergroundPass.reached(player, Progress.LATHAS)) {
            player.message("Iban has already been destroyed.")
            return
        }
        if (now != Progress.TEMPLE) {
            player.message("The doll is incomplete. It has no power over Iban yet.")
            return
        }
        if (!player.inventory.remove(Items.DOLL_OF_IBAN).hasSucceeded()) return
        player.message("You cast the doll into the Well of Voyage.")
        // The progress and the staff come first: a disconnect during the collapse may not cost either.
        UndergroundPass.advance(player, Progress.LATHAS)
        UndergroundPass.giveUnique(player, Items.IBANS_STAFF)
        FoundationRewards.grant(player, Items.DEATH_RUNE, 15)
        FoundationRewards.grant(player, Items.FIRE_RUNE, 30)
        val iban = nearest(player, Npcs.LORD_IBAN)
        player.lockingQueue(lockState = LockState.FULL) {
            iban?.forceChat("What's happening? It's dark here... so dark!")
            wait(2)
            iban?.forceChat("I'm falling into the dark, what have you done?")
            player.message("Iban falls to his knees, clutching his throat...")
            wait(2)
            iban?.forceChat("Noooooooo!")
            wait(2)
            player.message("Iban slumps motionless to the floor. A roar comes from the pit of the damned.")
            player.message("Amongst Iban's remains you find his staff and some runes.")
            for (wave in 0 until 3) {
                EFFECT_TILES.filterIndexed { index, _ -> index % 3 == wave }.forEach { player.world.spawn(TileGraphic(it, ROCKFALL, 0)) }
                wait(1)
            }
            player.message("Suddenly rocks crash to the floor as the ground begins to shake...")
            wait(2)
            player.message("The temple walls begin to collapse and you are thrown from the platform.")
            wait(2)
            player.moveTo(DEFEAT_EXIT) // NOT-QUEST-TRAVEL: inside the pass
        }
    }
}
