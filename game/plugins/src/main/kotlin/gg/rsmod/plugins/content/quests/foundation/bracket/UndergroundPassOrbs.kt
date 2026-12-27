package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Flag
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Progress
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassCaves.hurt
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassCaves.show
import gg.rsmod.plugins.content.skills.agility.Render
import gg.rsmod.plugins.content.skills.agility.walkOverTile
import gg.rsmod.plugins.content.skills.agility.walkToTile

/** The orbs of light, the two wells, the unicorn, the paladins and the slaves (Darkan OrbsOfLight, LowerCavern, Unicorn, Paladins, Slaves). */
object UndergroundPassOrbs {
    /** A flat rock with a stalagmite on both sides: the only way on, and stepping on it hurts without a plank. */
    class RockTrap(val tile: Tile, val alongX: Boolean) {
        /** Passed or stepped on between [from] and [to]; a running player can jump over the strip in one cycle. */
        fun crosses(from: Tile, to: Tile): Boolean {
            val (line, fromLine, toLine) = if (alongX) Triple(tile.x, from.x, to.x) else Triple(tile.z, from.z, to.z)
            val offset = if (alongX) to.z - tile.z else to.x - tile.x
            if (offset !in -1..1 || kotlin.math.abs(fromLine - toLine) > 2 || fromLine == line) return false
            return toLine == line || (fromLine < line) != (toLine < line)
        }
    }

    class Orb(val item: Int, val tile: Tile, val flag: Flag)

    val ROCK_TRAPS =
        listOf(
            RockTrap(Tile(2393, 9676), true), RockTrap(Tile(2396, 9677), true), RockTrap(Tile(2401, 9675), true),
            RockTrap(Tile(2404, 9675), true), RockTrap(Tile(2406, 9719), true), RockTrap(Tile(2406, 9725), true),
            RockTrap(Tile(2408, 9674), true), RockTrap(Tile(2416, 9689), false), RockTrap(Tile(2418, 9681), false),
            RockTrap(Tile(2418, 9685), false),
        )

    val ROCK_AREAS =
        listOf(
            SimplePolygonArea(arrayOf(Tile(2388, 9670), Tile(2412, 9681))),
            SimplePolygonArea(arrayOf(Tile(2402, 9715), Tile(2411, 9729))),
            SimplePolygonArea(arrayOf(Tile(2413, 9678), Tile(2422, 9693))),
        )

    /** The first orb lies on a trap: it comes from searching the rock, never from the ground. */
    val TRAPPED_ORB = Orb(Items.ORB_OF_LIGHT, Tile(2382, 9668), Flag.ORB_1)
    val ORBS =
        listOf(
            TRAPPED_ORB,
            Orb(Items.ORB_OF_LIGHT_1482, Tile(2389, 9676), Flag.ORB_2),
            Orb(Items.ORB_OF_LIGHT_1483, Tile(2389, 9685), Flag.ORB_3),
            Orb(Items.ORB_OF_LIGHT_1484, Tile(2416, 9696), Flag.ORB_4),
        )
    private const val ORB_GROUND_CYCLES = 1000

    internal val FIRST_WELL = Tile(2415, 9672, 0)
    internal val BELOW_FIRST_WELL = Tile(2423, 9660, 0)
    val LAIR_ENTRY = Tile(2173, 4725, 1)
    internal val LAIR_RETURN = Tile(2369, 9718, 0)
    internal val LAIR_NORTH_STAIRS = Tile(2113, 4729, 1)
    internal val LAIR_SOUTH_STAIRS = Tile(2150, 4546, 1)
    internal val DWARF_CAVERN = Tile(2336, 9794, 0)
    internal val KALRAG_CAVERN = Tile(2305, 9915, 0)
    internal val LAST_CAVE_EXIT = Tile(2481, 9718, 0)

    internal val BOULDER_CRASH = Tile(2397, 9603, 0)
    private const val SMASHED_ROOM_OFFSET = -26

    val BADGES =
        listOf(
            Triple(Npcs.SIR_JERRO, Items.PALADINS_BADGE, Flag.BADGE_1),
            Triple(Npcs.SIR_CARL, Items.PALADINS_BADGE_1489, Flag.BADGE_2),
            Triple(Npcs.SIR_HARRY, Items.PALADINS_BADGE_1490, Flag.BADGE_3),
        )

    // ---- the orbs -----------------------------------------------------------------------------------------------------------

    fun orbArea(orb: Orb) = SimplePolygonArea(arrayOf(orb.tile.transform(-14, -14), orb.tile.transform(14, 14)))

    /** Lays the orb down for this player alone while they still have to destroy it. */
    fun revealOrb(player: Player, orb: Orb) {
        if (UndergroundPass.progress(player) != Progress.ORBS || UndergroundPass.has(player, orb.flag) || UndergroundPass.owns(player, orb.item)) return
        val there =
            player.world.chunks.get(orb.tile.chunkCoords)?.getEntities<GroundItem>(EntityType.GROUND_ITEM)
                ?.any { it.item == orb.item && it.tile.sameAs(orb.tile) && it.isOwnedBy(player) } == true
        if (there) return
        player.world.spawn(
            GroundItem(orb.item, 1, orb.tile, player).also {
                it.publicCycles = Int.MAX_VALUE
                it.despawnCycles = ORB_GROUND_CYCLES
            },
        )
    }

    fun mayTakeOrb(player: Player, item: GroundItem): Boolean {
        val orb = ORBS.first { it.item == item.item }
        if (!item.tile.sameAs(orb.tile)) return true
        if (UndergroundPass.has(player, orb.flag) || UndergroundPass.owns(player, orb.item)) {
            player.message("You are already carrying this orb.")
            return false
        }
        if (orb !== TRAPPED_ORB) return true
        player.message("As you reach for the orb, you trigger the trap!")
        springRock(player)
        return false
    }

    private fun takeOrbFromGround(player: Player, orb: Orb) {
        player.world.chunks.get(orb.tile.chunkCoords)?.getEntities<GroundItem>(EntityType.GROUND_ITEM)
            ?.filter { it.item == orb.item && it.tile.sameAs(orb.tile) && it.isOwnedBy(player) }
            ?.toList()
            ?.forEach { player.world.remove(it) }
    }

    fun searchTrappedOrb(player: Player) {
        when {
            !UndergroundPass.reached(player, Progress.ORBS) -> player.message("You find nothing useful.")
            UndergroundPass.reached(player, Progress.UNICORN) || UndergroundPass.has(player, TRAPPED_ORB.flag) ->
                player.message("The orb that was hidden here has already been destroyed.")
            UndergroundPass.owns(player, TRAPPED_ORB.item) -> player.message("You already have the orb that was hidden here.")
            player.inventory.freeSlotCount == 0 -> player.message("You need some free inventory space to take the orb.")
            else -> {
                player.faceTile(TRAPPED_ORB.tile)
                player.animate(832)
                player.message("You try to disarm the trap...")
                if (!UndergroundPassCaves.success(player, Skills.THIEVING, 160, 300)) {
                    player.message("You accidentally trigger the trap!")
                    springRock(player)
                    return
                }
                takeOrbFromGround(player, TRAPPED_ORB)
                player.inventory.add(TRAPPED_ORB.item)
                player.message("You disarm the trap and take the orb. Behind you, the trap resets itself.")
            }
        }
    }

    fun burnOrb(player: Player, orb: Orb) {
        if (!player.inventory.remove(orb.item).hasSucceeded()) return
        player.animate(899)
        UndergroundPass.mark(player, orb.flag)
        player.message("The orb cracks and is consumed by the furnace.")
        if (UndergroundPass.progress(player) == Progress.ORBS && UndergroundPass.ORB_FLAGS.all { UndergroundPass.has(player, it) }) {
            player.message("With all four orbs destroyed, the magical barrier fades.")
            UndergroundPass.advance(player, Progress.UNICORN)
        }
    }

    // ---- the flat rocks -----------------------------------------------------------------------------------------------------

    fun springRocks(player: Player, before: Tile) {
        if (ROCK_TRAPS.any { it.crosses(before, player.tile) }) springRock(player)
    }

    private fun springRock(player: Player) = player.hurt((player.getCurrentLifepoints() * 0.2).toInt().coerceAtLeast(1))

    fun searchRock(player: Player) {
        player.message("The rock appears to move slightly as you touch it...")
        player.message("It's a trap! You don't see any way to disarm it; perhaps you can cross over it.")
        springRock(player)
    }

    /** A plank over the flat rock, laid on the rock itself or on one of its stalagmites; the plank comes back along. */
    suspend fun QueueTask.crossWithPlank(obj: GameObject) {
        val trap = ROCK_TRAPS.minByOrNull { it.tile.getDistance(obj.tile) }?.takeIf { it.tile.isWithinRadius(obj.tile, 1) } ?: return
        val before = if (trap.alongX) player.tile.x < trap.tile.x else player.tile.z < trap.tile.z
        val step = if (before) 1 else -1
        val start = if (trap.alongX) trap.tile.transform(-step, 0) else trap.tile.transform(0, -step)
        val end = if (trap.alongX) trap.tile.transform(step, 0) else trap.tile.transform(0, step)
        val rotation = if (trap.alongX) 1 else 0
        walkToTile(player, start)
        player.faceTile(trap.tile)
        player.message("You place the plank across the flat rock...")
        show(player, Objs.PLANK_3231, trap.tile, rotation, type = 22)
        wait(1)
        walkOverTile(player, end, Render.ROPE_BALANCE)
        player.resetRenderAnimation()
        show(player, Objs.FLAT_ROCK, trap.tile, rotation, type = 22)
        player.message("...and quickly walk over.")
    }

    // ---- the wells, the doors and the stairs ---------------------------------------------------------------------------------

    fun climbDownFirstWell(player: Player) {
        if (!UndergroundPass.reached(player, Progress.UNICORN)) {
            player.message("Light from the four orbs seals the well.")
            return
        }
        player.moveTo(BELOW_FIRST_WELL) // NOT-QUEST-TRAVEL: inside the pass
    }

    fun climbUpFirstWell(player: Player) = player.moveTo(FIRST_WELL)

    fun offer(player: Player, item: Int, flag: Flag) {
        if (UndergroundPass.progress(player) != Progress.PALADINS) {
            player.message("Nothing interesting happens.")
            return
        }
        if (!player.inventory.remove(item).hasSucceeded()) return
        UndergroundPass.mark(player, flag)
        val name = if (flag == Flag.HORN) "unicorn horn" else "paladin's badge"
        player.message("The $name dissolves in the well, weakening the seal.")
        if (UndergroundPass.WELL_FLAGS.all { UndergroundPass.has(player, it) }) {
            player.message("The horn and three badges unlock the way into the lower cavern.")
            UndergroundPass.advance(player, Progress.DWARVES)
        }
    }

    fun searchSecondWell(player: Player) {
        if (UndergroundPass.reached(player, Progress.DWARVES)) {
            player.message("The offerings have broken the seal. The doors to the west are unlocked.")
        } else {
            player.message("The well is sealed by unicorn and paladin heraldry.")
        }
    }

    fun enterLair(player: Player) {
        if (!UndergroundPass.reached(player, Progress.DWARVES)) {
            player.message("The doors remain sealed. The well demands a unicorn horn and three paladin badges.")
            return
        }
        player.moveTo(LAIR_ENTRY) // NOT-QUEST-TRAVEL: inside the pass
    }

    fun leaveLair(player: Player) = player.moveTo(LAIR_RETURN)

    fun leaveLastCave(player: Player) = player.moveTo(LAST_CAVE_EXIT) // NOT-QUEST-TRAVEL: inside the pass

    fun descend(player: Player, stairs: Tile) {
        if (stairs.x == 2112) {
            player.moveTo(KALRAG_CAVERN) // NOT-QUEST-TRAVEL: inside the pass
        } else {
            player.moveTo(DWARF_CAVERN)
            UndergroundPass.warnAboutDwarves(player)
        }
    }

    fun ascend(player: Player, stairs: Tile) = player.moveTo(if (stairs.x == 2304) LAIR_NORTH_STAIRS else LAIR_SOUTH_STAIRS) // NOT-QUEST-TRAVEL: inside the pass

    // ---- the unicorn --------------------------------------------------------------------------------------------------------

    private fun unicornDead(player: Player) = UndergroundPass.has(player, Flag.UNICORN_DEAD) || UndergroundPass.reached(player, Progress.PALADINS)

    fun touchBoulder(player: Player) {
        player.message(if (unicornDead(player)) "The boulder has already crashed through the cage." else "It's too heavy to move with just your hands.")
    }

    fun searchUnicornCage(player: Player) {
        if (!UndergroundPass.reached(player, Progress.UNICORN)) {
            player.message("You find nothing useful.")
            return
        }
        player.animate(832)
        if (UndergroundPass.giveUnique(player, Items.PIECE_OF_RAILING)) {
            player.message("You find a broken piece of railing lying on the floor. You take it.")
        } else {
            player.message("You search the cage but find nothing.")
        }
    }

    /** The boulder rolls down onto the cage; the smashed room is the same room 26 tiles west. */
    fun leverBoulder(player: Player, boulder: Npc) {
        if (!UndergroundPass.reached(player, Progress.UNICORN)) {
            player.message("You have not yet found a safe route to the boulder.")
            return
        }
        if (unicornDead(player)) {
            player.message("The boulder has already crashed through the cage.")
            return
        }
        val start = Tile(boulder.spawnTile)
        player.stopMovement()
        player.lockingQueue(lockState = LockState.FULL) {
            player.message("You use the railing as leverage to dislodge the boulder...")
            boulder.animate(6)
            boulder.walkTo(BOULDER_CRASH, MovementQueue.StepType.FORCED_RUN, detectCollision = false)
            wait(4)
            player.message("You hear a loud crash as the boulder reaches the bottom.")
            UndergroundPass.mark(player, Flag.UNICORN_DEAD)
            wait(1)
            player.moveTo(player.tile.transform(SMASHED_ROOM_OFFSET, 0)) // NOT-QUEST-TRAVEL: inside the pass
            boulder.stopMovement()
            boulder.moveTo(start)
        }
    }

    fun searchSmashedCage(player: Player) {
        if (!unicornDead(player)) {
            player.message("The unicorn is still alive. You cannot safely reach the horn.")
            return
        }
        player.animate(832)
        val needed = UndergroundPass.progress(player)?.let { it <= Progress.PALADINS } == true && !UndergroundPass.has(player, Flag.HORN)
        if (!needed || !UndergroundPass.giveUnique(player, Items.UNICORN_HORN_1487)) {
            player.message("You search the smashed cage but find nothing.")
            return
        }
        player.message("You search the smashed cage and take the unicorn's horn.")
        UndergroundPass.advance(player, Progress.PALADINS)
    }

    // ---- the paladins and the slaves ----------------------------------------------------------------------------------------

    suspend fun QueueTask.talkToPaladin() {
        val started = UndergroundPass.progress(player) != null
        if (!started || UndergroundPass.has(player, Flag.PALADIN_FOOD)) {
            chatNpc("The well ahead is sealed. Three crests seem to form its key.", facialExpression = FacialExpression.THINKING)
            return
        }
        chatNpc("A traveller! We are knights of Ardougne, sent to investigate this cursed place.")
        chatPlayer("King Lathas sent me to find a route through.")
        chatNpc("Then take some of our food. Keep your strength up.", facialExpression = FacialExpression.CALM_TALK)
        if (UndergroundPass.has(player, Flag.PALADIN_FOOD)) return
        UndergroundPass.mark(player, Flag.PALADIN_FOOD)
        FoundationRewards.grant(player, Items.BREAD, 2)
        FoundationRewards.grant(player, Items.MEAT_PIE, 2)
        FoundationRewards.grant(player, Items.STEW, 1)
        FoundationRewards.grant(player, Items.PRAYER_POTION_2, 1)
        FoundationRewards.grant(player, Items.ATTACK_POTION_2, 1)
    }

    fun paladinKilled(killer: Player, paladin: Npc) {
        val (_, badge, flag) = BADGES.firstOrNull { it.first == paladin.id } ?: return
        val now = UndergroundPass.progress(killer) ?: return
        if (now > Progress.PALADINS || UndergroundPass.has(killer, flag) || UndergroundPass.owns(killer, badge)) return
        killer.world.spawn(GroundItem(badge, 1, paladin.tile, killer))
    }

    val SLAVES = listOf(Npcs.SLAVE, Npcs.SLAVE_980, Npcs.SLAVE_981, Npcs.SLAVE_982, Npcs.SLAVE_983, Npcs.SLAVE_984, Npcs.SLAVE_985)

    suspend fun QueueTask.talkToSlave(id: Int) {
        val worried = FacialExpression.WORRIED
        when (SLAVES.indexOf(id)) {
            0 -> {
                chatPlayer("Hello.")
                chatNpc("Eating me... they keep eating me! Eating me from the inside! Please stop them! I can feel them wriggling around inside me right now...", facialExpression = worried)
            }
            1 -> {
                chatPlayer("Hi.")
                chatNpc("Blood, blood... never enough blood to go round. When I lift up my arm like this, it all pours back into my body.", facialExpression = worried)
                chatNpc("I hope it remembers to go back inside my arm. And don't even ask me about my legs...", facialExpression = worried)
                chatNpc("Blood is important. We must offer it to Zamorak every day. I just hope I don't run out!", facialExpression = worried)
            }
            2 -> {
                chatPlayer("Hello, are you okay?")
                chatNpc("Oh yes, you're a fine one. Nice red cheeks, shiny hair.")
                chatNpc("Let's see now, some potatoes, some cabbage... Maybe half a clove of garlic...", facialExpression = FacialExpression.THINKING)
                chatNpc("Yes, I think you'd make a fine soup. You don't mind, do you?")
                chatPlayer("Actually, I do.")
                chatNpc("You're welcome to have some with me, of course...")
            }
            3 -> {
                chatPlayer("Hello there.")
                chatNpc("Mwaarrr fnnntchh. Gbpp dng sktd delp?")
                chatPlayer("Pardon?")
                chatNpc("Kjp lar falut: Gbpp dng sktd delp?")
                chatPlayer("Sorry, I don't under...")
                chatNpc("Mwaarrr fnnntchh. Gbpp dng sktd delp? GBPP DNG SKTD DELP!")
            }
            4 -> {
                chatPlayer("Hello...")
                chatNpc("Kill the villagers, burn them all... every last one! I want nothing to survive...", facialExpression = worried)
                chatPlayer("You're ill!")
                chatNpc("What's that? You've never smelt it before? Well, let's just say that it's an acquired taste...")
            }
            5 -> {
                chatPlayer("Hello.")
                chatNpc("Danger, everywhere danger! But not from man nor beast! This is the danger that is inside you.", facialExpression = worried)
                chatNpc("Bring it out, nurture it, cherish it. Then strangle it before it takes hold of your very being. Don't say I didn't warn you.", facialExpression = worried)
            }
            else -> {
                chatPlayer("Hello.")
                chatNpc("What's that... Is that a dagger I see before me? Why should I bear the slings and arrows of outrageous fortune?", facialExpression = FacialExpression.THINKING)
                chatNpc("For what is a man but this quintessence of dust? And so I say goodnight, sweet prince. The rest is silence.", facialExpression = FacialExpression.THINKING)
            }
        }
    }
}
