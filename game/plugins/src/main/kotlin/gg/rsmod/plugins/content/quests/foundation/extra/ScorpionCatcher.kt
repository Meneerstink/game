package gg.rsmod.plugins.content.quests.foundation.extra

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.*
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.quests.foundation.*

/**
 * Quest flow reference: 2009scape-530 SCThormacDialogue, SCSeerDialogue, SCWallListener and
 * ScorpionCatcherUseListener. Darkan-727 independently confirms the Seer gates and return to Thormac.
 * The stages and cage IDs follow our saved varp and the OSRS Wiki's Scorpion cage variants.
 */
object ScorpionCatcher : ShortQuest(
    name = "Scorpion Catcher", startPoint = "Speak to Thormac atop the Sorcerer's Tower.",
    rewards = "1 Quest Point, 6,625 Strength XP, Thormac's mystic staff service.", pointReward = 1,
    questId = Varps.SCORPION_CATCHER_PROGRESS, slot = 93, completedValue = 6, usesVarbits = false,
    startNpc = Npcs.THORMAC, startNpcName = "Thormac", startPlace = "the top of the Sorcerer's Tower",
    startLocation = Tile(2702, 3406, 3),
) {
    override val ownSteps = true
    override val showStartedInList = true
    // The miniquest Barcrawl has no quest-list entry: it belongs to the Armageddon bracket 3-50, so it is completed for every account
    // (QuestBrackets.givesUnlisted, BARCRAWL 24-11). Prayer 31 stays the one real requirement.
    override val needs = QuestRequirements(skills = listOf(Skills.PRAYER to 31), quests = listOf("Alfred Grimhand's Barcrawl"))
    override val reward = QuestReward(Items.SCORPION_CAGE_463, xp = listOf(Skills.STRENGTH to 6_625.0),
        lines = listOf("6,625 Strength XP", "Thormac can enchant battlestaves for 40,000 coins"))

    /** Bit order Taverley / Outpost / Monastery, as the eight wiki cage versions. */
    val CAGES = listOf(456, 457, 460, 458, 462, 459, 461, 463)
    private const val TAVERLEY = Npcs.KHARID_SCORPION
    private const val OUTPOST = Npcs.KHARID_SCORPION_386
    private const val MONASTERY = Npcs.KHARID_SCORPION_387
    val SCORPIONS = mapOf(TAVERLEY to 1, OUTPOST to 2, MONASTERY to 4)
    private val catchOrder = listOf(TAVERLEY, MONASTERY, OUTPOST)
    val WALL = Tile(2875, 9798)
    private val outsideWall = Tile(2875, 9799)

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("My three rare Kharid scorpions have escaped.", "Will you help me catch them?")
        if (options("I'll find them.", "Not now.", title = "Start Scorpion Catcher?") != 1) return false
        chatNpc("Use the cage to catch them. Ask a Seer in", "Seers' Village where they have gone.")
        return stage(player) == 0 && giveCage(player)
    }

    override val steps = listOf(
        QuestStep(Npcs.SEER, listOf("Ask a Seer in Seers' Village about the scorpions."), listOf("The Seer told me where to find the first scorpion."),
            place = "Seers' Village", location = Tile(2709, 3485, 0),
            talk = {
                chatNpc("I can see one near spiders and two coffins.", "It went through a crack in the wall into", "a secret room in Taverley Dungeon.")
                true
            }),
        catchStep("Taverley Dungeon", outsideWall, "Search the old wall by the coffins, then use the cage on the scorpion."),
        catchStep("the Edgeville Monastery", Tile(3058, 3488, 1), "Use the cage on the scorpion upstairs in the monastery."),
        catchStep("the Barbarian Outpost", Tile(2552, 3570), "Use the cage on the scorpion inside the agility course."),
        QuestStep(Npcs.THORMAC, listOf("Bring the full scorpion cage to Thormac."), listOf("I returned all three scorpions to Thormac."),
            place = startPlace, location = startLocation,
            talk = {
                if (player.inventory.contains(Items.SCORPION_CAGE_463)) {
                    chatNpc("You found all three! Thank you.", "I can now enchant your elemental battlestaves.")
                }
                stage(player) == 5 && ExtraQuests.take(player, Items.SCORPION_CAGE_463)
            }),
    )

    private fun catchStep(place: String, location: Tile, text: String) = QuestStep(
        -1, listOf(text), listOf("I caught the scorpion at $place."), place = place, location = location,
        tip = "Use your scorpion cage on it. Picking it up stings for 3 Hitpoints.",
    )

    override fun onStepDone(player: Player, stage: Int) {
        // Keep the 667 progress varp in step with the saved foundation quest stage.
        // The shared reward writes the final value after the cage has been handed in.
        if (stage < steps.size) player.setVarp(questId, stage + 1)
    }

    private fun giveCage(p: Player): Boolean {
        if (CAGES.any { ExtraQuests.held(p, it) }) return true
        if (p.inventory.add(Items.SCORPION_CAGE, 1).completed != 1) {
            p.message("You need a free inventory slot for the scorpion cage.")
            return false
        }
        p.message("Thormac gives you a scorpion cage.")
        return true
    }

    fun reclaimCage(p: Player): Boolean {
        val stage = stage(p)
        if (stage !in 1 until completedValue || CAGES.any { ExtraQuests.held(p, it) }) return false
        if (!giveCage(p)) return false
        // OSRS: losing a cage loses its occupants. The Seer's information remains known.
        if (stage > 2) {
            p.setVarp(questId, 2)
            setStage(p, 2)
        }
        return true
    }

    fun wallLanding(p: Player): Tile? {
        val tile = p.tile
        if (tile.height != WALL.height || !tile.isWithinRadius(WALL, 1)) return null
        if (tile.z <= WALL.z) return outsideWall
        return WALL.takeIf { stage(p) in 2 until completedValue }
    }

    fun capture(p: Player, npc: Int, cage: Int, slot: Int): Boolean {
        if (stage(p) !in 2..4 || p.inventory[slot]?.id != cage) return false
        val bit = SCORPIONS[npc] ?: return false
        val mask = CAGES.indexOf(cage)
        if (mask < 0) return false
        if (mask and bit != 0) { p.message("You have already caught this scorpion."); return false }
        val caught = mask or bit
        p.inventory[slot] = Item(CAGES[caught])
        p.message("You catch the scorpion in the cage.")
        // Catching in any order is allowed. Skip already caught helper steps when their turn arrives.
        while (stage(p) in 2..4 && caught and SCORPIONS.getValue(catchOrder[stage(p) - 2]) != 0) {
            FoundationQuests.completeStep(p, this, stage(p))
        }
        return true
    }

    const val ENCHANT_COST = 40_000

    /** OSRS Wiki "Thormac": every battlestaff has a mystic form (AUDIT-2612: the six combination staves were missing). */
    val STAVES = listOf(Items.AIR_BATTLESTAFF to Items.MYSTIC_AIR_STAFF, Items.WATER_BATTLESTAFF to Items.MYSTIC_WATER_STAFF,
        Items.EARTH_BATTLESTAFF to Items.MYSTIC_EARTH_STAFF, Items.FIRE_BATTLESTAFF to Items.MYSTIC_FIRE_STAFF,
        Items.LAVA_BATTLESTAFF to Items.MYSTIC_LAVA_STAFF, Items.MUD_BATTLESTAFF to Items.MYSTIC_MUD_STAFF,
        Items.STEAM_BATTLESTAFF to Items.MYSTIC_STEAM_STAFF, Items.SMOKE_BATTLESTAFF to Items.MYSTIC_SMOKE_STAFF,
        Items.MIST_BATTLESTAFF to Items.MYSTIC_MIST_STAFF, Items.DUST_BATTLESTAFF to Items.MYSTIC_DUST_STAFF)

    /** OSRS Wiki "Mystic mist staff", products table: 40,000 coins, 30,000 with the hard and 20,000 with the elite Kandarin Diary. */
    fun enchantCost(hard: Boolean, elite: Boolean): Int = if (elite) 20_000 else if (hard) 30_000 else ENCHANT_COST

    suspend fun enchant(task: QueueTask) {
        if (!isFinished(task.player)) return
        val p = task.player
        val carried = STAVES.filter { p.inventory.contains(it.first) }
        if (carried.isEmpty()) { p.message("Bring the elemental battlestaff you want enchanted."); return }
        val cost = enchantCost(
            hard = Diaries.hasClaimed(p, Diaries.Diary.KANDARIN, Diaries.Tier.HARD),
            elite = Diaries.hasClaimed(p, Diaries.Diary.KANDARIN, Diaries.Tier.ELITE),
        )
        val names = carried.map { p.world.definitions.get(ItemDef::class.java, it.first).name + "." }
        val choice = task.options(*names.toTypedArray(), "No thanks.", title = "Enchant a battlestaff for ${"%,d".format(java.util.Locale.US, cost)} coins?")
        val pair = carried.getOrNull(choice - 1) ?: return
        if (!p.inventory.contains(pair.first)) return
        if (!ExtraQuests.take(p, Items.COINS_995, cost)) return
        p.inventory.remove(pair.first)
        p.inventory.add(pair.second, 1)
    }
}
