package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.plugins.content.quests.foundation.bracket.BracketQuests
import gg.rsmod.plugins.content.quests.foundation.bracket.GoblinDiplomacy
import gg.rsmod.plugins.content.quests.foundation.bracket.MurderMystery

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.game.tools.importer.AfkBasementMapTool
import gg.rsmod.game.tools.importer.QuestListCacheTool
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.items.osrs.OsrsQuestRequirements
import gg.rsmod.plugins.content.items.osrs.QuestStubs
import gg.rsmod.plugins.content.magic.Spellbooks
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import gg.rsmod.plugins.content.newplayer.AfkArea
import gg.rsmod.plugins.content.newplayer.NewPlayerConfig
import gg.rsmod.plugins.content.newplayer.SummoningKit
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The eight choice quests (ChoiceGroup): SHORT also holds Beneath Cursed Sands (N462), which every account plays and is no choice. */
private val CHOICE_QUESTS get() = FoundationQuests.OLD_SHORT.filter { it !== BeneathCursedSands }

/**
 * The new-player foundation (owner 2026-09-26): short quest progress and saving, the permanent quest choices, no way
 * round the unlocks, the quest list, the AFK area cap and the one-time Summoning start. Varps, varbits (real cache
 * definitions), skills and containers are real; the rest of the player is a relaxed mock.
 */
class NewPlayerFoundationTests {
    @Test
    fun `the helper sends players to the world start instead of the shared hall NPC`() {
        val player = Account(isNew = true).player
        gg.rsmod.plugins.content.quests.foundation.bracket.BracketQuests.setTestOpen(player, MurderMystery.slot, true)
        val starts = listOf(
            Triple(DesertTreasure, Npcs.ARCHAEOLOGIST, Tile(3178, 3043, 0)),
            Triple(LunarDiplomacy, Npcs.LOKAR_SEARUNNER, Tile(2620, 3687, 0)),
            Triple(MonkeyMadnessII, Npcs.KING_NARNODE_SHAREEN, Tile(2466, 3497, 0)),
            Triple(MurderMystery, Npcs.GUARD_812, Tile(2742, 3562, 0)),
        )
        for ((quest, npc, tile) in starts) {
            assertEquals(Triple(quest.startPlace, tile, npc), QuestHelperPanel.travelTarget(player, quest))
            assertTrue(FoundationQuests.canStartAt(quest, tile))
            assertFalse(FoundationQuests.canStartAt(quest, Tile(3156, 3492, 1)))
        }
        assertFalse(FoundationQuests.canStartAt(MurderMystery, Tile(2738, 3473, 0)))
    }

    /**
     * [cohort]: the quest cohort of a new account. Most tests here cover the Quest Guide rules of the "choice" accounts (made
     * before DMM-ARMAGEDDON, they keep those rules); null lets [QuestChoices.cohort] decide, as for an account made today.
     */
    private class Account(
        isNew: Boolean,
        varps: VarpSet = VarpSet((0..MAX_VARP).toSet()),
        cohort: String? = QuestChoices.CHOICE,
        combatLevel: Int = 3,
    ) {
        val attributes = AttributeMap()
        val skills = SkillSet(25)
        val inventory = ItemContainer(DEFINITIONS, INVENTORY_KEY)
        val bank = ItemContainer(DEFINITIONS, BANK_KEY)
        val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        val world = mockk<World>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        var xpCalls = 0
        var level = combatLevel

        init {
            if (isNew) attributes[NEW_ACCOUNT_ATTR] = true
            if (isNew && cohort != null) attributes[QuestChoices.COHORT] = cohort
            every { player.combatLevel } answers { level }
            every { world.definitions } returns DEFINITIONS
            every { player.world } returns world
            every { player.attr } returns attributes
            every { player.varps } returns varps
            every { player.skills } returns skills
            every { player.inventory } returns inventory
            every { player.bank } returns bank
            every { player.equipment } returns equipment
            every { player.containers } returns hashMapOf(INVENTORY_KEY to inventory, BANK_KEY to bank, EQUIPMENT_KEY to equipment)
            every { player.addXp(any(), any(), any(), any()) } answers {
                xpCalls++
                val skill = firstArg<Int>()
                skills.setBaseXp(skill, skills.getCurrentXp(skill) + secondArg<Double>())
            }
        }
    }

    // ------------------------------------------------------------------------------------ short quests

    @Test
    fun `every short quest stores its progress in its own quest varp and it survives a reload`() {
        FoundationQuests.OLD_SHORT.forEach { quest ->
            val account = Account(isNew = true)
            assertEquals(0, quest.stage(account.player), quest.name)
            // Beneath Cursed Sands (N462) is deliberately the shortest: Maisa, one fight, Maisa again (3 steps).
            assertTrue(quest.steps.size in (if (quest === BeneathCursedSands) 3..3 else if (quest.ownSteps) 3..7 else 4..7), "${quest.name}: 5-8 steps including the start (10-20 minutes, owner 2026-09-26)")
            for (stage in 1..quest.steps.size) {
                quest.setStage(account.player, stage)
                val journal = quest.getObjective(account.player, stage).objectives
                assertTrue(journal.containsAll(quest.steps[stage - 1].journal), "${quest.name} stage $stage shows its step")
                // "Logout": the serializer keeps every non-zero varp; a new session starts from exactly those.
                val saved = VarpSet((0..MAX_VARP).toSet()).also { copy -> account.player.varps.getAll().filter { it.state != 0 }.forEach { copy.setState(it.id, it.state) } }
                val reloaded = Account(isNew = false, varps = saved)
                assertEquals(stage, quest.stage(reloaded.player), "${quest.name} stage $stage after reload")
                assertFalse(quest.isFinished(reloaded.player))
            }
            assertTrue(FoundationRewards.complete(account.player, quest))
            assertTrue(quest.isFinished(account.player), quest.name)
            assertEquals(quest.completedValue, quest.stage(account.player))
            assertTrue(quest.getObjective(account.player, quest.completedValue).objectives.last().contains("QUEST COMPLETE"))
        }
    }

    @Test
    fun `the four 667 quests use the cache's own complete values`() {
        assertEquals(15, DesertTreasure.completedValue)
        assertEquals(190, LunarDiplomacy.completedValue)
        assertEquals(90, KingsRansom.completedValue)
        assertEquals(90, TempleAtSenntisten.completedValue)
        FoundationQuests.SHORT.forEach { assertTrue(it.completedValue > it.steps.size, "${it.name} complete value is above its steps") }
    }

    @Test
    fun `completing a quest pays its reward exactly once`() {
        val account = Account(isNew = true)
        assertTrue(FoundationRewards.complete(account.player, DragonSlayerII))
        val qp = account.player.getVarp(Varps.QUEST_POINTS)
        val calls = account.xpCalls
        // Quest Points are the completed quests of the list (QuestStatus): everything but the eight choice quests and Beneath Cursed Sands (2 points, N462), plus this one.
        assertEquals(gg.rsmod.plugins.content.quests.QuestStatus.MAX_POINTS - 28 + 5, qp)
        assertEquals(80_000.0, account.skills.getCurrentXp(Skills.SMITHING))
        assertTrue(account.attributes[UnlockNpcRewards.AVAS_ASSEMBLER_UNLOCKED] == true)
        assertEquals(4, FoundationRewards.pendingLamps(account.player).count { it.xp == 25_000 }, "Ellen: four 25,000 XP rewards")
        assertFalse(FoundationRewards.complete(account.player, DragonSlayerII))
        assertEquals(4, FoundationRewards.pendingLamps(account.player).size, "no second set of lamps")
        assertEquals(qp, account.player.getVarp(Varps.QUEST_POINTS))
        assertEquals(calls, account.xpCalls)
        assertEquals(80_000.0, account.skills.getCurrentXp(Skills.SMITHING))
    }

    @Test
    fun `quest lamps wait on the account and respect their level`() {
        val account = Account(isNew = true)
        FoundationRewards.complete(account.player, DesertTreasureII)
        val lamps = FoundationRewards.pendingLamps(account.player)
        assertEquals(3, lamps.size)
        lamps.forEach { assertEquals(100_000, it.xp); assertEquals(1, it.minLevel) } // owner 2026-09-26: no lamp levels
        assertEquals(1, account.inventory.getItemCount(Items.RING_OF_SHADOWS_UNCHARGED))
        FoundationRewards.setPendingLamps(account.player, lamps.drop(1))
        assertEquals(2, FoundationRewards.pendingLamps(account.player).size)
    }

    // ----------------------------------------------------------------------------------- choice groups

    @Test
    fun `a choice completes that quest only and can never be made twice`() {
        val account = Account(isNew = true)
        assertEquals(QuestChoices.CHOICE, QuestChoices.cohort(account.player))
        assertEquals(QuestChoices.Result.CHOSEN, QuestChoices.choose(account.player, ChoiceGroup.MAGIC, LunarDiplomacy))
        assertTrue(LunarDiplomacy.isFinished(account.player))
        assertFalse(DesertTreasure.isFinished(account.player))
        assertFalse(DesertTreasureII.isFinished(account.player))
        assertEquals(LunarDiplomacy, QuestChoices.chosen(account.player, ChoiceGroup.MAGIC))
        val xp = account.skills.getCurrentXp(Skills.MAGIC)
        assertEquals(QuestChoices.Result.ALREADY_CHOSEN, QuestChoices.choose(account.player, ChoiceGroup.MAGIC, DesertTreasure))
        assertEquals(QuestChoices.Result.ALREADY_CHOSEN, QuestChoices.choose(account.player, ChoiceGroup.MAGIC, LunarDiplomacy))
        assertFalse(DesertTreasure.isFinished(account.player))
        assertEquals(xp, account.skills.getCurrentXp(Skills.MAGIC))
        assertTrue(QuestChoices.available(account.player, ChoiceGroup.MAGIC).isEmpty())
        // Another group is independent; a quest from another group is refused.
        assertEquals(QuestChoices.Result.NOT_IN_GROUP, QuestChoices.choose(account.player, ChoiceGroup.PRAYER, DragonSlayerII))
        assertEquals(QuestChoices.Result.CHOSEN, QuestChoices.choose(account.player, ChoiceGroup.PRAYER, KingsRansom))
        assertEquals(QuestChoices.Result.ALREADY_CHOSEN, QuestChoices.choose(account.player, ChoiceGroup.PRAYER, TempleAtSenntisten))
    }

    @Test
    fun `the choice is written before the reward so a replayed click cannot pay twice`() {
        val account = Account(isNew = true)
        QuestChoices.choose(account.player, ChoiceGroup.GEAR, MonkeyMadnessII)
        val slayer = account.skills.getCurrentXp(Skills.SLAYER)
        repeat(3) { QuestChoices.choose(account.player, ChoiceGroup.GEAR, MonkeyMadnessII) }
        assertEquals(slayer, account.skills.getCurrentXp(Skills.SLAYER))
        assertEquals(gg.rsmod.plugins.content.quests.QuestStatus.MAX_POINTS - 28 + 4, account.player.getVarp(Varps.QUEST_POINTS))
    }

    @Test
    fun `a quest finished by playing cannot also be the choice`() {
        val account = Account(isNew = true)
        FoundationRewards.complete(account.player, SongOfTheElves)
        assertEquals(QuestChoices.Result.ALREADY_COMPLETE, QuestChoices.choose(account.player, ChoiceGroup.GEAR, SongOfTheElves))
        assertFalse(SongOfTheElves in QuestChoices.available(account.player, ChoiceGroup.GEAR))
        assertEquals(QuestChoices.Result.CHOSEN, QuestChoices.choose(account.player, ChoiceGroup.GEAR, DragonSlayerII))
    }

    @Test
    fun `existing accounts keep every quest completed and get no choices`() {
        val legacy = Account(isNew = false)
        assertEquals(QuestChoices.LEGACY, QuestChoices.cohort(legacy.player))
        QuestChoices.applyLegacy(legacy.player)
        FoundationQuests.SHORT.forEach { assertTrue(it.isFinished(legacy.player), it.name); assertTrue(QuestChoices.unlockHeld(legacy.player, it), it.name) }
        ChoiceGroup.values().forEach { assertTrue(QuestChoices.available(legacy.player, it).isEmpty()) }
        assertEquals(QuestChoices.Result.LEGACY_ACCOUNT, QuestChoices.choose(legacy.player, ChoiceGroup.MAGIC, DesertTreasure))
        assertEquals(0.0, legacy.skills.getCurrentXp(Skills.MAGIC), "legacy completion pays no experience again")
        // The cohort is stored: a later login of the same account stays legacy even though nothing else changes.
        legacy.attributes[NEW_ACCOUNT_ATTR] = true
        assertEquals(QuestChoices.LEGACY, QuestChoices.cohort(legacy.player))
    }

    @Test
    fun `new accounts start with all eight choice quests open`() {
        val account = Account(isNew = true)
        CHOICE_QUESTS.forEach { assertFalse(it.isFinished(account.player), it.name); assertFalse(QuestChoices.unlockHeld(account.player, it), it.name) }
        assertEquals(8, ChoiceGroup.values().sumOf { it.quests.size })
        assertEquals(CHOICE_QUESTS.toSet(), ChoiceGroup.values().flatMap { it.quests }.toSet())
    }

    // ------------------------------------------------------------------------ DMM-ARMAGEDDON quest brackets

    private fun done(account: Account, name: String) = gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(account.player, name)

    /** Reaches the bracket of [level] the way the level-up plugin does it. */
    private fun levelTo(account: Account, level: Int) {
        account.level = level
        gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.onCombatLevelRaised(account.player)?.let { QuestBrackets.onBracketReached(account.player) }
    }

    // ------------------------------------------------------------------------ QUEST-LAMP (owner 22-12)

    private val brackets = gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets
    private val b51 = gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B51_70
    private val b71 = gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B71_90

    private fun held(account: Account, item: Int) = account.inventory.getItemCount(item) + account.bank.getItemCount(item)

    private fun lampAccount(level: Int): Account {
        val account = Account(isNew = true, cohort = null)
        brackets.recordAtLogin(account.player)
        levelTo(account, level)
        return account
    }

    @Test
    fun `a new bracket gives one lamp, a choice uses it up and a destroyed lamp only comes back at the tutor`() {
        val account = lampAccount(60)
        val player = account.player
        assertEquals(1, held(account, Items.QUEST_LAMP))
        assertEquals(0, StorylineLamps.giveNew(player), "a login gives no second lamp")
        account.inventory.remove(Items.QUEST_LAMP)
        assertEquals(0, StorylineLamps.giveNew(player), "a destroyed lamp does not come back by itself")
        assertEquals(1, StorylineLamps.giveMissing(player))
        assertEquals(0, StorylineLamps.giveMissing(player))
        // The Combat Brackets choice makes the same unlock and takes the lamp.
        assertEquals(QuestBrackets.Result.CHOSEN, QuestBrackets.choose(player, b51, 1))
        assertEquals(0, held(account, Items.QUEST_LAMP))
        // Two brackets at once with a full inventory: both lamps are in the bank.
        account.inventory.rawItems.indices.forEach { account.inventory[it] = gg.rsmod.game.model.item.Item(Items.SHADOW_SWORD) }
        levelTo(account, 100)
        assertEquals(2, account.bank.getItemCount(Items.QUEST_LAMP))
        assertEquals(0, account.inventory.getItemCount(Items.QUEST_LAMP))
    }

    @Test
    fun `an account from before the lamps gets one at login and an older account never does`() {
        val account = Account(isNew = true, cohort = null, combatLevel = 60)
        brackets.recordAtLogin(account.player)
        assertEquals(1, StorylineLamps.giveNew(account.player))
        val old = Account(isNew = false, combatLevel = 126)
        assertEquals(0, StorylineLamps.giveNew(old.player))
        assertTrue(TutorQuestItems.waiting(old.player).isEmpty())
        assertFalse(StorylineLamps.forSale(old.player, StorylineLamps.Lamp.ELF))
    }

    @Test
    fun `a bought lamp unlocks its own storyline next to the free choice`() {
        val account = lampAccount(60)
        val player = account.player
        val store = gg.rsmod.plugins.content.mechanics.deadman.SigilStore
        val points = gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Currency.DEADMAN.attr
        val elf = StorylineLamps.Lamp.ELF
        account.attributes[points] = elf.price - 1
        assertEquals(gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Result.NOT_ENOUGH_POINTS, store.buy(player, elf))
        account.attributes[points] = 20_000
        assertEquals(gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Result.NOT_REACHED, store.buy(player, StorylineLamps.Lamp.GNOME))
        assertEquals(gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Result.OK, store.buy(player, elf))
        assertEquals(20_000 - elf.price, account.attributes[points])
        assertEquals(gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Result.OUT_OF_STOCK, store.buy(player, elf), "its lamp is still in the bag")
        assertFalse(done(account, "Roving Elves"))
        assertEquals(QuestBrackets.Result.CHOSEN, StorylineLamps.rub(player, elf))
        assertEquals(0, held(account, elf.itemId))
        assertTrue(done(account, "Roving Elves"))
        assertFalse(done(account, "The Fremennik Isles"))
        assertEquals(gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Result.OUT_OF_STOCK, store.buy(player, elf))
        assertEquals(20_000 - elf.price, account.attributes[points])
        // The free choice is still there, for the other storyline only.
        assertEquals(1, held(account, Items.QUEST_LAMP))
        assertEquals(QuestBrackets.Result.ALREADY_UNLOCKED, QuestBrackets.choose(player, b51, 2))
        assertEquals(QuestBrackets.Result.CHOSEN, QuestBrackets.choose(player, b51, 1))
        assertTrue(done(account, "The Fremennik Isles"))
        assertTrue(done(account, "Roving Elves"))
        // Both storylines of a bracket bought: nothing left to choose, so its lamp goes too.
        levelTo(account, 80)
        assertEquals(1, held(account, Items.QUEST_LAMP))
        for (lamp in listOf(StorylineLamps.Lamp.GNOME, StorylineLamps.Lamp.MAHJARRAT_1)) {
            assertEquals(gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Result.OK, store.buy(player, lamp))
            assertEquals(QuestBrackets.Result.CHOSEN, StorylineLamps.rub(player, lamp))
        }
        assertTrue(QuestBrackets.openChoices(player).none { it.bracket == b71 })
        assertEquals(0, held(account, Items.QUEST_LAMP))
        assertEquals(0.0, account.skills.getCurrentXp(Skills.SLAYER), "no quest experience")
    }

    @Test
    fun `the tutors hand over lost quest items again but Iban's staff and the crystal weapons once`() {
        val account = lampAccount(60)
        val player = account.player
        val first = TutorQuestItems.claim(player).map { it.item }
        assertTrue(Items.GHOSTSPEAK_AMULET in first && Items.MAGIC_SECATEURS in first)
        assertFalse(Items.IBANS_STAFF in first)
        assertTrue(TutorQuestItems.claim(player).isEmpty())
        account.inventory.remove(Items.GHOSTSPEAK_AMULET)
        assertEquals(listOf(Items.GHOSTSPEAK_AMULET), TutorQuestItems.claim(player).map { it.item })
        QuestBrackets.choose(player, b51, 2)
        val elf = listOf(Items.IBANS_STAFF, Items.CRYSTAL_BOW_OSRS, Items.CRYSTAL_SHIELD_FULL)
        assertEquals(elf, TutorQuestItems.claim(player).map { it.item })
        elf.forEach { account.inventory.remove(it); account.bank.remove(it) }
        assertTrue(TutorQuestItems.claim(player).isEmpty(), "only once")
        // What comes back for free pays a PvP killer nothing; a one-time item and an old account's own item still do.
        assertTrue(TutorQuestItems.freeAgain(player, Items.GHOSTSPEAK_AMULET))
        assertFalse(TutorQuestItems.freeAgain(player, Items.KERIS), "Contact! is not unlocked yet")
        assertFalse(TutorQuestItems.freeAgain(player, Items.CRYSTAL_SHIELD_FULL))
        assertFalse(TutorQuestItems.freeAgain(Account(isNew = false, combatLevel = 126).player, Items.GHOSTSPEAK_AMULET))
    }

    @Test
    fun `every quest item reclaim has a real quest and Ilfeen's price falls to a fifth`() {
        val names = FoundationQuests.SHORT.map { it.name }.toSet()
        QuestItemReclaim.OFFERS.forEach { offer ->
            kotlin.test.assertTrue(offer.quest in names || gg.rsmod.plugins.content.quests.foundation.TutorQuestItems.CLAIMS.any { it.quest == offer.quest }, offer.quest)
            kotlin.test.assertTrue(TutorQuestItems.CLAIMS.any { it.item == offer.item }, "tutors also hold ${offer.item}")
        }
        val ilfeen = gg.rsmod.plugins.content.items.osrs.IlfeenEnchanting
        kotlin.test.assertEquals(listOf(900_000, 720_000, 540_000, 360_000, 180_000, 180_000), (0..5).map(ilfeen::bowPrice))
        kotlin.test.assertEquals(listOf(750_000, 600_000, 450_000, 300_000, 150_000, 150_000), (0..5).map(ilfeen::shieldPrice))
    }

    @Test
    fun `the tutors are no supply of tradeable items and every lamp is a real untradeable item`() {
        val names = gg.rsmod.plugins.content.quests.QuestList.ENTRIES.map { it.name }.toSet()
        TutorQuestItems.CLAIMS.forEach { claim ->
            assertTrue(claim.quest in names, claim.quest)
            assertTrue(QuestBrackets.slot(claim.quest) in QuestBrackets.PHOTO_SLOTS, "${claim.quest} is never unlocked by a bracket")
            assertTrue(claim.once || claim.item !in TRADEABLE, "item ${claim.item} can be traded, so it must be a one-time claim")
        }
        assertEquals(TutorQuestItems.CLAIMS.size, TutorQuestItems.CLAIMS.map { it.key }.toSet().size)
        (StorylineLamps.Lamp.values().map { it.itemId } + Items.QUEST_LAMP).forEach { id ->
            assertFalse(id in TRADEABLE, "lamp $id")
            val menu = DEFINITIONS.get(ItemDef::class.java, id).inventoryMenu.toList()
            assertTrue("Rub" in menu && "Destroy" in menu, "lamp $id: $menu")
        }
        assertEquals("Mahjarrat 1 quest lamp", StorylineLamps.Lamp.MAHJARRAT_1.label)
        assertEquals(QuestBrackets.STEPS.flatMap { it.options }.map { it.label }.toSet(), StorylineLamps.MENU.keys)
        assertEquals(8, StorylineLamps.Lamp.values().map { it.storyline }.toSet().size)
        StorylineLamps.Lamp.values().forEach { assertEquals(it.label, DEFINITIONS.get(ItemDef::class.java, it.itemId).name) }
    }

    /** Ids items.yml calls tradeable. */
    private val TRADEABLE: Set<Int> by lazy {
        var id = -1
        val out = HashSet<Int>()
        val yml = listOf(Paths.get("..", "..", "data", "cfg", "items.yml"), Paths.get("data", "cfg", "items.yml"), Paths.get("..", "data", "cfg", "items.yml")).first { it.toFile().isFile }
        yml.toFile().forEachLine {
            if (it.startsWith("- id: ")) id = it.removePrefix("- id: ").trim().toInt()
            if (it.trim() == "tradeable: true") out += id
        }
        out
    }

    /** Owner 20-11-2026 "precies de foto": an account made today gets the quests of the photo per combat bracket. */
    @Test
    fun `a new account starts with only the first bracket's photo quests, the rest of the list stays completed`() {
        val account = Account(isNew = true, cohort = null)
        assertEquals(QuestChoices.ARMAGEDDON, QuestChoices.cohort(account.player))
        gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.recordAtLogin(account.player)
        assertTrue(done(account, "Ernest the Chicken"))
        assertTrue(done(account, "Fairy Tale II - Cure a Queen"))
        assertTrue(done(account, "Lost City"))
        assertFalse(done(account, "Plague City"))
        assertFalse(done(account, "Monkey Madness"))
        assertFalse(done(account, "Dragon Slayer"))
        assertFalse(done(account, "Recipe for Disaster"))
        assertFalse(done(account, "King's Ransom"))
        // A quest that is not on the photo keeps the server rule: completed.
        val other = gg.rsmod.plugins.content.quests.QuestList.ENTRIES.first { it.slot !in QuestBrackets.PHOTO_SLOTS && gg.rsmod.plugins.content.quests.QuestStatus.CHOICE_QUESTS[it.slot] == null && it.slot != gg.rsmod.plugins.content.areas.wilderness.MageArenaII.SLOT }
        assertTrue(gg.rsmod.plugins.content.quests.QuestStatus.state(account.player, other.slot) == gg.rsmod.plugins.content.quests.QuestStatus.State.COMPLETED, other.name)
        // A photo quest played for real counts, whatever the bracket.
        val plague = gg.rsmod.plugins.content.quests.QuestList.ENTRIES.first { it.name == "Plague City" }
        plague.progress.complete(account.player)
        assertTrue(done(account, "Plague City"))
    }

    @Test
    fun `the photo's choice quests are no Quest Guide choice for a new account, the others still are`() {
        val account = Account(isNew = true, cohort = null)
        assertEquals(listOf<ShortQuest>(DesertTreasureII), QuestChoices.available(account.player, ChoiceGroup.MAGIC))
        assertEquals(listOf<ShortQuest>(TempleAtSenntisten), QuestChoices.available(account.player, ChoiceGroup.PRAYER))
        assertEquals(listOf<ShortQuest>(SongOfTheElves), QuestChoices.available(account.player, ChoiceGroup.GEAR))
        assertEquals(QuestChoices.Result.VIA_BRACKET, QuestChoices.choose(account.player, ChoiceGroup.MAGIC, LunarDiplomacy))
        assertEquals(QuestChoices.Result.VIA_BRACKET, QuestChoices.choose(account.player, ChoiceGroup.PRAYER, KingsRansom))
        assertFalse(LunarDiplomacy.isFinished(account.player))
        assertEquals(QuestChoices.Result.CHOSEN, QuestChoices.choose(account.player, ChoiceGroup.MAGIC, DesertTreasureII))
    }

    @Test
    fun `a new bracket unlocks its quests and one storyline of the player's choice, without experience`() {
        val account = Account(isNew = true, cohort = null)
        gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.recordAtLogin(account.player)
        assertTrue(QuestBrackets.openChoices(account.player).isEmpty())
        assertEquals(QuestBrackets.Result.NOT_REACHED, QuestBrackets.choose(account.player, gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B51_70, 1))

        levelTo(account, 60)
        assertEquals(listOf(gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B51_70), QuestBrackets.openChoices(account.player).map { it.bracket })
        assertFalse(done(account, "The Fremennik Trials"))
        val magicXp = account.skills.getCurrentXp(Skills.MAGIC)
        assertEquals(QuestBrackets.Result.CHOSEN, QuestBrackets.choose(account.player, gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B51_70, 1))
        assertTrue(done(account, "The Fremennik Trials"))
        assertTrue(done(account, "The Fremennik Isles"))
        assertTrue(LunarDiplomacy.isFinished(account.player))
        assertTrue(QuestChoices.unlockHeld(account.player, LunarDiplomacy), "Lunar magic is unlocked")
        assertEquals(magicXp, account.skills.getCurrentXp(Skills.MAGIC), "no quest experience for an automatic unlock")
        assertFalse(done(account, "Plague City"), "the other storyline stays locked")
        assertEquals(QuestBrackets.Result.ALREADY_CHOSEN, QuestBrackets.choose(account.player, gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B51_70, 2))
        assertTrue(QuestBrackets.openChoices(account.player).isEmpty())

        // Two brackets at once (a big level jump): both storylines wait for a choice, the fixed lists unlock at once.
        levelTo(account, 120)
        assertEquals(3, QuestBrackets.openChoices(account.player).size)
        assertTrue(done(account, "Monkey Madness"))
        assertTrue(done(account, "Dragon Slayer"))
        assertTrue(done(account, "Recipe for Disaster"))
        assertTrue(KingsRansom.isFinished(account.player))
        assertTrue(QuestChoices.unlockHeld(account.player, KingsRansom))
        assertFalse(MonkeyMadnessII.isFinished(account.player))
        assertEquals(QuestBrackets.Result.CHOSEN, QuestBrackets.choose(account.player, gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B71_90, 1))
        assertTrue(MonkeyMadnessII.isFinished(account.player))
        assertEquals(0.0, account.skills.getCurrentXp(Skills.SLAYER))
        // A lower level never takes a bracket back.
        account.level = 40
        assertEquals(gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B111_PLUS, gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.of(account.player))
        assertTrue(done(account, "Dragon Slayer"))
    }

    @Test
    fun `the Culinaromancer's gloves follow the bracket's Recipe for Disaster subquests`() {
        val account = Account(isNew = true, cohort = null)
        gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.recordAtLogin(account.player)
        assertEquals(-1, QuestBrackets.rfdSubquests(account.player))
        assertTrue(QuestBrackets.gloveRefusal(account.player, 0) != null)
        levelTo(account, 60)
        assertEquals(6, QuestBrackets.rfdSubquests(account.player))
        // The quest is in progress at the stage that puts the Culinaromancer's Chest in the cellar (measured 20-11).
        assertEquals(QuestBrackets.RFD_CHEST_STAGE, account.player.getVarbit(QuestBrackets.RFD_VARBIT))
        assertEquals(
            gg.rsmod.plugins.content.quests.QuestStatus.State.IN_PROGRESS,
            gg.rsmod.plugins.content.quests.QuestStatus.state(account.player, QuestBrackets.slot("Recipe for Disaster")),
        )
        assertNull(QuestBrackets.gloveRefusal(account.player, 6))
        assertTrue(QuestBrackets.gloveRefusal(account.player, 7) != null)
        levelTo(account, 80)
        assertNull(QuestBrackets.gloveRefusal(account.player, 7))
        levelTo(account, 100)
        assertNull(QuestBrackets.gloveRefusal(account.player, 8))
        assertTrue(QuestBrackets.gloveRefusal(account.player, 9) != null, "barrows gloves need the whole quest")
        levelTo(account, 111)
        assertNull(QuestBrackets.gloveRefusal(account.player, 9))
    }

    @Test
    fun `existing accounts keep everything - legacy and choice accounts see no bracket locks`() {
        val legacy = Account(isNew = false)
        assertFalse(QuestBrackets.applies(legacy.player))
        assertTrue(done(legacy, "Plague City"))
        assertTrue(done(legacy, "Recipe for Disaster"))
        assertEquals(QuestBrackets.RFD_COMPLETE, QuestBrackets.rfdSubquests(legacy.player))
        val choice = Account(isNew = true)
        assertFalse(QuestBrackets.applies(choice.player))
        assertTrue(done(choice, "Monkey Madness"))
        assertTrue(QuestChoices.available(choice.player, ChoiceGroup.MAGIC).contains(LunarDiplomacy))
    }

    // ------------------------------------------------------------------------------------ no bypasses

    @Test
    fun `no unlock is available without the quest`() {
        val account = Account(isNew = true)
        account.skills.setBaseLevel(Skills.MAGIC, 99)
        account.skills.setBaseLevel(Skills.PRAYER, 99)
        account.skills.setBaseLevel(Skills.DEFENCE, 99)
        assertFalse(Spellbooks.select(account.player, gg.rsmod.plugins.api.Spellbook.ANCIENT))
        assertFalse(Spellbooks.select(account.player, gg.rsmod.plugins.api.Spellbook.LUNAR))
        AncientCurses.unlock(account.player)
        assertNotEquals(true, account.attributes[AncientCurses.UNLOCKED_ATTR], "the old coin ritual is gone")
        assertTrue(Prayers.knightWavesRefusal(account.player, Prayer.PIETY) != null)
        assertTrue(Prayers.knightWavesRefusal(account.player, Prayer.CHIVALRY) != null)
        assertFalse(QuestStubs.songOfTheElvesCompleted(account.player))
        assertTrue(OsrsQuestRequirements.wearRefusal(account.player, Items.MAGUS_RING) != null)
        assertTrue(OsrsQuestRequirements.wearRefusal(account.player, Items.HEAVY_BALLISTA) != null)
        assertFalse(OsrsQuestRequirements.canUpgradeSceptre(account.player))

        QuestChoices.choose(account.player, ChoiceGroup.PRAYER, KingsRansom)
        assertNull(Prayers.knightWavesRefusal(account.player, Prayer.PIETY))
        account.skills.setBaseLevel(Skills.DEFENCE, 69)
        assertTrue(Prayers.knightWavesRefusal(account.player, Prayer.PIETY)!!.contains("Defence level of 70"))
        assertNull(Prayers.knightWavesRefusal(account.player, Prayer.CHIVALRY))
    }

    @Test
    fun `no main source outside the foundation writes a choice quest or its unlock`() {
        val root = File("src/main/kotlin/gg/rsmod/plugins")
        // QuestsSuite.kt and SystemsSuite.kt arm their own never-saved conformance bots; TeamAccountPresets.kt only runs for the
        // fixed team test accounts on the test server (TeamTestAccounts.isTeamAccount needs -Drsps.testServer=true, never saved).
        val allowed =
            setOf(
                "FoundationQuests.kt", "QuestChoices.kt", "FoundationRewards.kt", "ShortQuest.kt", "QuestsSuite.kt",
                // The full quest gives its own spellbook as its reward (was in FoundationQuests.kt).
                "LunarDiplomacy.kt",
                "SystemsSuite.kt", "TeamAccountPresets.kt",
                // ::prayerbook (ADMIN_POWER test command, N482) unlocks the Curses for the staff tester only.
                "commands.plugin.kts",
                // FOTOBOTS (Photo Studio, 04-12): the staff's photo actors are never-saved bots (NEVER_SAVE_ATTR) that may pray Curses.
                "PhotoStudio.kt",
            )
        val forbidden =
            listOf(
                "ANCIENT_MAGIC_UNLOCKED] = true", "LUNAR_MAGIC_UNLOCKED] = true", "UNLOCKED_ATTR] = true",
                "AVAS_ASSEMBLER_UNLOCKED] = true", "ANCIENT_RINGS_UNLOCKED] = true", "DESERT_TREASURE_II_UNLOCKED] = true",
                "DESERT_TREASURE_PROGRESS,", "LUNAR_DIPLOMACY_PROGRESS,", "KINGS_RANSOM_PROGRESS,", "THE_TEMPLE_AT_SENNTISTEN_PROGRESS,",
                "KNIGHT_WAVES_VARBIT,", "setVarbit(3909",
            )
        val offenders =
            root.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.name.endsWith(".kts")) && it.name !in allowed }
                .flatMap { file ->
                    file.readLines().filter { line -> !line.trimStart().startsWith("//") && !line.trimStart().startsWith("*") && forbidden.any { it in line } && ("set" in line || "] = true" in line) }
                        .map { "${file.name}: ${it.trim()}" }
                }.toList()
        assertTrue(offenders.isEmpty(), "unlock written outside the foundation:\n" + offenders.joinToString("\n"))
        val rewards = File("src/main/kotlin/gg/rsmod/plugins/content/unlocks/UnlockNpcRewards.kt").readText()
        listOf("fun unlockAncientMagic", "fun unlockLunarMagic", "fun giveAncientHymnal", "fun unlockAncientCurses", "fun completeDragonSlayerII", "fun completeDesertTreasureII", "fun unlockSummoning")
            .forEach { assertFalse(it in rewards, "$it must stay removed") }
        listOf("prayeraltar/prayer_altar.plugin.kts", "poh/player_house.plugin.kts").forEach {
            val file = root.walkTopDown().first { f -> f.path.replace('\\', '/').endsWith(it) }
            assertFalse("Unlock Ancient Curses" in file.readText(), "$it still sells the curses")
        }
    }

    // ------------------------------------------------------------------------------------ quest list

    @Test
    fun `the quest list has the ten OSRS quests and puts unfinished quests on top`() {
        assertTrue(QuestListCacheTool.plan(CACHE_PATH).isEmpty(), "QuestListCacheTool must be applied to the cache")
        assertEquals(mapOf(0 to 0, 1 to 1), QuestListCacheTool.PROGRESS_ORDER, "Not completed, Completed (quest list part 2)")
        // N415: Mage Arena II is a list entry too (a full earned miniquest, 2 stages).
        val listed = FoundationQuests.COMPLETED + gg.rsmod.plugins.content.areas.wilderness.MageArenaIIQuest
        // PROJECT48 Q41: Secrets of the North is a bracket mini-quest now; it keeps its list slot and varp, its steps are its own.
        // PROJECT48 X1-X6: the six quests that were not on this server are bracket mini-quests too (own steps, OSRS slot + varp).
        val played =
            listOf(
                    gg.rsmod.plugins.content.quests.foundation.bracket.SecretsOfTheNorth,
                    gg.rsmod.plugins.content.quests.foundation.bracket.FremennikExiles,
                    gg.rsmod.plugins.content.quests.foundation.bracket.ATasteOfHope,
                    gg.rsmod.plugins.content.quests.foundation.bracket.ANightAtTheTheatre,
                    gg.rsmod.plugins.content.quests.foundation.bracket.MakingFriendsWithMyArm,
                    gg.rsmod.plugins.content.quests.foundation.bracket.TheGeneralsShadow,
                    gg.rsmod.plugins.content.quests.foundation.bracket.HisFaithfulServants,
                )
        val slots = (FoundationQuests.OLD_SHORT.filter { !it.usesVarbits } + listed).map { it.slot }.toSet() + played.map { it.slot }
        assertEquals(QuestListCacheTool.QUESTS.map { it.slot }.toSet(), slots)
        QuestListCacheTool.QUESTS.forEach { entry ->
            val quest = (FoundationQuests.OLD_SHORT + listed + played).first { it.slot == entry.slot }
            assertEquals(entry.varp, quest.questId, entry.name)
            if (quest !in played) assertEquals(entry.complete, quest.stages, entry.name)
        }
        val account = Account(isNew = true)
        FoundationQuests.applyQuestListOrder(account.player)
        assertEquals(FoundationQuests.GROUP_BY_PROGRESS, account.player.getVarbit(FoundationQuests.QUEST_LIST_GROUPING_VARBIT))
        assertEquals(0, account.player.getVarbit(FoundationQuests.QUEST_LIST_DIRECTION_VARBIT))
        // Only once per account: a player who picks another grouping keeps it on the next login.
        account.player.setVarbit(FoundationQuests.QUEST_LIST_GROUPING_VARBIT, 2)
        FoundationQuests.applyQuestListOrder(account.player)
        assertEquals(2, account.player.getVarbit(FoundationQuests.QUEST_LIST_GROUPING_VARBIT))
        gg.rsmod.plugins.content.quests.QuestStatus.sync(account.player)
        FoundationQuests.COMPLETED.forEach { assertEquals(1, account.player.getVarp(it.questId), it.name) }
    }

    // --------------------------------------------------------------------------------------- AFK area

    @Test
    fun `AFK training stops exactly on level 55 and a level 55 skill cannot start`() {
        val config = NewPlayerConfig.DEFAULTS
        val account = Account(isNew = true)
        var ticks = 0
        while (AfkArea.train(account.player, Skills.MINING, config)) ticks++
        assertEquals(SkillSet.getXpForLevel(55), account.skills.getCurrentXp(Skills.MINING))
        assertEquals(55, account.skills.getMaxLevel(Skills.MINING))
        assertTrue(AfkArea.atCap(account.player, Skills.MINING, config))
        assertEquals(0.0, AfkArea.tickXp(account.player, Skills.MINING, config))
        assertFalse(AfkArea.train(account.player, Skills.MINING, config))
        assertEquals(SkillSet.getXpForLevel(55), account.skills.getCurrentXp(Skills.MINING))
        assertTrue(ticks > 1000, "training takes real time at the default rate")
        account.skills.setBaseLevel(Skills.COOKING, 70)
        assertTrue(AfkArea.atCap(account.player, Skills.COOKING, config))
        assertEquals(0.0, AfkArea.tickXp(account.player, Skills.COOKING, config))
    }

    // --------------------------------------------------------------------------------------- Summoning

    @Test
    fun `the Summoning start is handed out once and reaches level 55`() {
        val config = NewPlayerConfig.DEFAULTS
        val kit = SummoningKit.compute(config, SummoningKit.WOLF_WHISTLE_XP, SummoningKit.WOLF_WHISTLE_GOLD_CHARMS)
        // Infusing exactly the kit's pouches from 276 XP ends at level 55 or above.
        var xp = SummoningKit.WOLF_WHISTLE_XP
        kit.pouches.forEach { (pouch, count) -> repeat(count) { xp += pouch.creationExperience } } // raw: the relaxed mock has no rate (N92)
        assertTrue(SkillSet.getLevelForXp(xp) >= 55, "kit reaches level ${SkillSet.getLevelForXp(xp)}")
        kit.pouches.forEach { (pouch, count) ->
            val shardsNeeded = kit.pouches.entries.sumOf { it.key.shards * it.value }
            assertEquals(shardsNeeded, kit.items.first { it.first == Items.SPIRIT_SHARDS }.second)
            assertTrue(count > 0, pouch.name)
        }
        val account = Account(isNew = true)
        repeat(27) { account.inventory.add(Items.BRONZE_DAGGER) }
        assertTrue(SummoningKit.claim(account.player, config))
        assertTrue(account.attributes[UnlockNpcRewards.SUMMONING_REWARDED] == true)
        assertEquals(SummoningKit.WOLF_WHISTLE_XP, account.skills.getCurrentXp(Skills.SUMMONING))
        val shards = account.inventory.getItemCount(Items.SPIRIT_SHARDS) + account.bank.getItemCount(Items.SPIRIT_SHARDS)
        assertTrue(shards > 0)
        assertTrue(account.bank.getItemCount(Items.SPIRIT_SHARDS) > 0, "a full inventory sends the rest to the bank")
        assertFalse(SummoningKit.claim(account.player, config))
        assertEquals(shards, account.inventory.getItemCount(Items.SPIRIT_SHARDS) + account.bank.getItemCount(Items.SPIRIT_SHARDS))
    }

    @Test
    fun `every quest npc can be talked to and the basement stairs climb both ways`() {
        val npcs =
            FoundationQuests.SHORT.flatMap { quest -> listOf(quest.startNpc) + quest.steps.map { it.npc } }.toSet()
        // Achietties (796): the server's decoder reads his option list as garbage; quest_foundation.plugin.kts sets "Talk-to" at boot.
        // Bracket quests may have steps without an npc (fight/search steps use -1) - those have nobody to talk to.
        val missing = ArrayList<String>()
        npcs.filter { it > 0 && it != gg.rsmod.plugins.api.cfg.Npcs.ACHIETTIES }.forEach { id ->
            val def = DEFINITIONS.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, id)
            val options = def?.options?.filterNotNull()?.map { it.lowercase() } ?: emptyList()
            if (def == null || "talk-to" !in options) missing += "npc $id (${if (def == null) "no definition" else options.toString()})"
        }
        assertTrue(missing.isEmpty(), "quest npcs without Talk-to: $missing")
        val down = DEFINITIONS.get(gg.rsmod.game.fs.def.ObjectDef::class.java, AfkArea.HALL_STAIRS_DOWN).options.filterNotNull().map { it.lowercase() }
        val up = DEFINITIONS.get(gg.rsmod.game.fs.def.ObjectDef::class.java, AfkArea.BASEMENT_STAIRS_UP).options.filterNotNull().map { it.lowercase() }
        assertTrue("climb-down" in down, "$down")
        assertTrue("climb-up" in up, "$up")
    }

    /** Every fixed npc post: quest posts, bracket npcs, the plugins' spawns and the owner's world edits. */
    private fun npcPosts(): List<Pair<Int, gg.rsmod.game.model.Tile>> {
        val posts = ArrayList<Pair<Int, gg.rsmod.game.model.Tile>>()
        FoundationQuests.NPC_POSTS.forEach { posts += it.npc to it.tile }
        BracketQuests.NPCS.forEach { n -> n.tile?.let { posts += n.npc to it } }
        val ids = gg.rsmod.plugins.api.cfg.Npcs::class.java.declaredFields.filter { it.type == Int::class.javaPrimitiveType }.associate { it.isAccessible = true; it.name to it.getInt(null) }
        val line = Regex("""spawn_npc\(\s*(?:npc = )?(?:Npcs\.)?(\w+),\s*(?:x = )?(\d+),\s*(?:z = )?(\d+)(?:,\s*(?:height = )?([0-3])\b|[^()]*?height = ([0-3])\b)?""")
        File("src/main/kotlin").walkTopDown().filter { it.name.endsWith(".kts") }.forEach { f ->
            line.findAll(f.readText()).forEach { m ->
                val id = m.groupValues[1].toIntOrNull() ?: ids[m.groupValues[1]] ?: return@forEach
                val at = gg.rsmod.game.model.Tile(m.groupValues[2].toInt(), m.groupValues[3].toInt(), m.groupValues[4].toIntOrNull() ?: m.groupValues[5].toIntOrNull() ?: 0)
                posts += id to at
                // The 667 map's Rantz is a morph (8659 looks like 1010 for every player); he answers as 1010.
                if (id == 8659) posts += gg.rsmod.plugins.api.cfg.Npcs.RANTZ to at
            }
        }
        com.fasterxml.jackson.databind.ObjectMapper().readTree(File("../../data/world_edits.json")).let { if (it.isArray) it else it.first { c -> c.isArray } }.forEach { e ->
            val at = e["id"].asInt() to gg.rsmod.game.model.Tile(e["x"].asInt(), e["z"].asInt(), e["level"]?.asInt() ?: 0)
            when (e["op"].asText()) {
                "npc_spawn" -> posts += at
                "npc_remove" -> posts.remove(at)
            }
        }
        return posts
    }

    /** QUEST-LAMP 22-12: the Quest Helper points a talk step at its location, so the step's npc must stand there. */
    @Test
    fun `the quest helper points every talk step at the place where its npc stands`() {
        val posts = npcPosts().groupBy({ it.first }, { it.second })
        val wrong =
            FoundationQuests.HELPERS.flatMap { quest ->
                quest.steps.mapNotNull { step ->
                    val place = step.location ?: return@mapNotNull null
                    if (step.npc <= 0 || step.fight != null || step.search != null) return@mapNotNull null
                    val at = posts[step.npc] ?: return@mapNotNull null
                    // The Grand Exchange hall: its quest npcs stand on the first floor and the helper points at the stairs.
                    if (place == gg.rsmod.game.model.Tile(3162, 3489, 0) && at.any { it.height == 1 && it.isWithinRadius(gg.rsmod.game.model.Tile(3162, 3489, 1), 12) }) return@mapNotNull null
                    if (at.any { it.height == place.height && maxOf(Math.abs(it.x - place.x), Math.abs(it.z - place.z)) <= 8 }) null else "${quest.name}: npc ${step.npc} not at $place (${step.place}), stands at $at"
                }
            }.distinct()
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    @Test
    fun `the quest helper shows the ladder of a dungeon step`() {
        gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val tile = { x: Int, z: Int -> gg.rsmod.game.model.Tile(x, z, 0) }
        assertEquals(tile(2960, 3507), QuestHelper.entranceTo(tile(2980, 9871)) { true }, "Mudknuckles")
        assertEquals(tile(3315, 2797), QuestHelper.entranceTo(tile(3222, 9248)) { true }, "Maisa")
        assertEquals(null, QuestHelper.entranceTo(tile(2980, 9871)) { false }, "no way in")
    }

    /** SPELER-20261211-5: without the Quest Tutor every quest must really start at its npc: one post within 8 tiles of the start. */
    @Test
    fun `the start npc of every quest stands at its start place`() {
        val posts = npcPosts()
        val missing =
            FoundationQuests.SHORT.mapNotNull { quest ->
                val start = quest.startLocation ?: return@mapNotNull "${quest.name}: no start place"
                val near = posts.any { (id, t) -> id == quest.startNpc && maxOf(Math.abs(t.x - start.x), Math.abs(t.z - start.z)) <= 8 }
                if (near) null else "${quest.name}: ${quest.startNpcName} (${quest.startNpc}) not at $start, posts ${posts.filter { it.first == quest.startNpc }.map { it.second }}"
            }
        assertTrue(missing.isEmpty(), missing.joinToString("\n"))
    }

    @Test
    fun `every quest npc post and arrival tile is walkable floor on the real map`() {
        val library = CacheLibrary(CACHE_PATH)
        val keys = gg.rsmod.game.tools.importer.ModernRegionProbeTool.loadKeys(File("../../data/xteas/xteas.json"))
        val maps = library.index(5)
        val tiles =
            FoundationQuests.NPC_POSTS.map { "npc ${it.npc}" to it.tile } +
                FoundationQuests.SHORT.flatMap { q -> q.steps.mapNotNull { s -> s.location?.let { "${q.name} travel to ${s.place}" to it } } } +
                FoundationQuests.SHORT.flatMap { q -> q.steps.mapNotNull { s -> s.travel?.let { "${q.name} trip to ${s.place}" to it } } } +
                BracketQuests.NPCS.mapNotNull { n -> n.tile?.let { "bracket npc ${n.npc}" to it } } +
                FoundationQuests.SHORT.filter { it.ownSteps }.flatMap { q -> q.steps.flatMap { s -> listOfNotNull(s.fight?.tile?.let { "${q.name} fight" to it }, s.search?.tile?.let { "${q.name} search" to it }) } } +
                listOf("basement arrival" to AfkArea.BASEMENT_ARRIVAL)
        fun blockReason(tile: gg.rsmod.game.model.Tile): String? {
            val sx = tile.x shr 6
            val sz = tile.z shr 6
            val lx = tile.x and 63
            val lz = tile.z and 63
            val mapGroup = maps.archive("m${sx}_$sz") ?: return "no map square"
            val map = gg.rsmod.game.tools.importer.Rev667TileCodec.decode(library.data(5, mapGroup.id, 0)!!)
            val bridged = map.tiles[1][lx][lz].flags and 2 != 0
            val plane = if (bridged && tile.height < 3) tile.height + 1 else tile.height
            if (map.tiles[plane][lx][lz].flags and 1 != 0) return "blocked tile flag"
            val locGroup = maps.archive("l${sx}_$sz") ?: return null
            val key = keys[(sx shl 8) or sz]?.takeIf { k -> k.any { it != 0 } }
            val locs = gg.rsmod.game.tools.importer.Rev667LocCodec.decode(library.data(5, locGroup.id, 0, key)!!)
            locs.filter { it.plane == tile.height && it.type in 10..11 }.forEach { loc ->
                val def = DEFINITIONS.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, loc.id) ?: return@forEach
                if (!def.solid) return@forEach
                val w = if (loc.rotation and 1 == 1) def.length else def.width
                val d = if (loc.rotation and 1 == 1) def.width else def.length
                if (lx in loc.localX until loc.localX + w && lz in loc.localZ until loc.localZ + d) return "covered by loc ${loc.id} '${def.name}'"
            }
            return null
        }
        // 2026-11-19 (N640 red tests): the Head Menaphite Guard's tile sits under an unnamed, model-less imported necropolis loc (OSRS 44338 ->
        // 65562) that the cache def calls solid; the test server accepts a player there (tp 3355,2714 / 3356,2714 = standable), so it does not
        // block in the world (the fight itself was proven in the testclient/A9 of 07-11 after the plane-0 fix).
        // The Grand Tree: Charlie sits in his cell on the 2009scape/OSRS tile; the floor there is closed and he is spoken to through the bars.
        val serverStandable = setOf(gg.rsmod.game.model.Tile(3355, 2714, 0), gg.rsmod.plugins.content.quests.foundation.bracket.TheGrandTree.CHARLIES_CELL)
        val problems = mutableListOf<String>()
        tiles.forEach { (label, tile) ->
            if (tile in serverStandable) return@forEach
            val reason = blockReason(tile) ?: return@forEach
            val free =
                (1..4).asSequence().flatMap { r -> (-r..r).asSequence().flatMap { dx -> (-r..r).asSequence().map { dz -> gg.rsmod.game.model.Tile(tile.x + dx, tile.z + dz, tile.height) } } }
                    .firstOrNull { blockReason(it) == null }
            problems += "$label $tile: $reason (nearest free: $free)"
        }
        library.close()
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /** Every region spawn (spawns_*.plugin.kts) as file name, npc id and tile. */
    private fun regionSpawns(): List<Triple<String, Int, gg.rsmod.game.model.Tile>> {
        val constant = Regex("""Npcs\.(\w+)""")
        fun id(value: String): Int? =
            value.toIntOrNull() ?: constant.matchEntire(value)?.let { m ->
                runCatching { gg.rsmod.plugins.api.cfg.Npcs::class.java.getField(m.groupValues[1]).getInt(null) }.getOrNull()
            }
        val spawn = Regex("""spawn_npc\((.*?)\)""", RegexOption.DOT_MATCHES_ALL)
        fun field(body: String, key: String) = Regex("""$key\s*=\s*([\w.]+)""").find(body)?.groupValues?.get(1)
        return File("src/main/kotlin/gg/rsmod/plugins/content/areas/spawns").listFiles { f -> f.name.endsWith(".plugin.kts") }!!.flatMap { file ->
            spawn.findAll(file.readText()).mapNotNull { m ->
                val body = m.groupValues[1]
                val npc = field(body, "npc")?.let(::id) ?: return@mapNotNull null
                val x = field(body, "x")?.toIntOrNull() ?: return@mapNotNull null
                val z = field(body, "z")?.toIntOrNull() ?: return@mapNotNull null
                Triple(file.name, npc, gg.rsmod.game.model.Tile(x, z, field(body, "height")?.toIntOrNull() ?: 0))
            }.toList()
        }
    }

    /**
     * Quests run 2026-10-10: Daero's glider set the player down on APE_ATOLL - Garkor's own post, so they stood inside each
     * other. Quest travels land beside the npc (FoundationQuests.landing); a boat or glider trip that moves the player straight
     * to a place (`player.moveTo(PLACE)` in FoundationQuests.kt) must not use a tile an npc stands on.
     */
    @Test
    fun `no boat or glider trip lands on an npc`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/quests/foundation/FoundationQuests.kt").readText()
        val tiles = Regex("""private val (\w+) = Tile\((\d+), (\d+)(?:, (\d+))?\)""").findAll(source)
            .associate { it.groupValues[1] to gg.rsmod.game.model.Tile(it.groupValues[2].toInt(), it.groupValues[3].toInt(), it.groupValues[4].ifEmpty { "0" }.toInt()) }
        val moves = Regex("""player\.moveTo\((\w+)\)""").findAll(source).map { it.groupValues[1] }.toSet()
        assertTrue(moves.isNotEmpty(), "no direct quest moves found - the test reads the wrong file")
        val taken = regionSpawns().map { (file, npc, at) -> at to "npc $npc ($file)" } + FoundationQuests.NPC_POSTS.map { it.tile to "quest post ${it.npc}" }
        val problems = moves.flatMap { name -> val tile = tiles[name] ?: return@flatMap listOf("$name: no tile"); taken.filter { it.first == tile }.map { "$name $tile: ${it.second}" } }
        assertTrue(problems.isEmpty(), problems.joinToString("; "))
    }

    /**
     * Quests run 2026-10-10: Lunar Diplomacy landed the player on a wild suqah's own spawn tile; after the quest suqah the wild
     * one kept him in combat and "Take me to the Grand Exchange hall" failed. No aggressive world npc spawns within its hunt
     * range (5, data/cfg/npcs/hunt-modes.json) of a quest landing or fight tile.
     */
    @Test
    fun `no aggressive world npc spawns on a quest landing`() {
        val aggressive = com.google.gson.JsonParser().parse(File("../../data/cfg/npcs/combat-defs.json").readText()).asJsonArray
            .map { it.asJsonObject }.filter { it.get("aggressive")?.asBoolean == true }.map { it.get("id").asInt }.toSet()
        val tiles =
            FoundationQuests.SHORT.flatMap { q ->
                q.steps.flatMap { s -> listOfNotNull(s.location?.let { "${q.name} travel to ${s.place}" to it }, s.fight?.let { "${q.name} fight ${it.name}" to it.tile }) }
            }.distinctBy { it.second }
        val problems = mutableListOf<String>()
        regionSpawns().forEach { (file, npc, at) ->
            if (npc !in aggressive) return@forEach
            tiles.forEach { (label, tile) ->
                if (tile.height == at.height && Math.max(Math.abs(tile.x - at.x), Math.abs(tile.z - at.z)) <= 5) problems += "$label $tile: aggressive npc $npc spawns at $at ($file)"
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /**
     * Quests run 2026-10-10: the world's own Eblis (1922, a multinpc showing Eblis), Lokar (413) and Elena (335) stood a tile
     * from the quests' posted ones - two of each, one wandering (and Edmond in East Ardougne). Every npc a quest sends the
     * player to is the only npc of its name within 20 tiles of that place: one region spawn (spawns_*.plugin.kts, multinpc
     * forms included) or one quest post.
     */
    @Test
    fun `no world spawn doubles a quest npc post`() {
        val npcDef = { id: Int -> DEFINITIONS.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, id) }
        fun names(id: Int): Set<String> {
            val def = npcDef(id) ?: return emptySet()
            val forms = def.transforms?.filter { it >= 0 }?.mapNotNull { npcDef(it)?.name } ?: emptyList()
            return (forms + def.name).filter { it.isNotBlank() && it != "null" }.toSet()
        }
        // Every npc a quest sends the player to, where it sends him: the posts, the start npcs and every step npc at its place
        // (Song of the Elves: Edmond 714 in East Ardougne and a 3213 multinpc showing Edmond in his garden).
        val wanted =
            FoundationQuests.NPC_POSTS.map { it.npc to it.tile } +
                FoundationQuests.SHORT.flatMap { q ->
                    listOfNotNull(q.startLocation?.let { q.startNpc to it }) + q.steps.mapNotNull { s -> s.location?.takeIf { s.fight == null }?.let { s.npc to it } }
                }
        val spawns = regionSpawns()
        val problems = mutableListOf<String>()
        wanted.distinct().forEach { (questNpc, place) ->
            // Scorpion Catcher accepts any Seer; Seers' Village intentionally has several with the same name.
            if (questNpc == gg.rsmod.plugins.api.cfg.Npcs.SEER) return@forEach
            val name = npcDef(questNpc)?.name ?: return@forEach
            val near = spawns.filter { (_, npc, at) -> at.height == place.height && Math.abs(place.x - at.x) <= 20 && Math.abs(place.z - at.z) <= 20 && name in names(npc) }
            val posted = FoundationQuests.NPC_POSTS.count { it.npc == questNpc && it.tile.height == place.height && Math.abs(place.x - it.tile.x) <= 20 && Math.abs(place.z - it.tile.z) <= 20 }
            if (near.size + posted > 1) problems += "'$name' near $place: ${near.map { (f, n, t) -> "$n at ${t.x},${t.z} ($f)" } + List(posted) { "quest post" }}"
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /**
     * Owner 2026-10-10: each short quest recommends the OSRS / RuneScape Wiki "Recommended" level (journal, Quest Helper side
     * panel and overlay); the Quest Tutor warns exactly the players below it. The Temple at Senntisten has none on either wiki.
     */
    @Test
    fun `recommended levels are the wiki values`() {
        val expected =
            mapOf(
                DesertTreasure to "combat level 70+", LunarDiplomacy to "combat level 50+", TempleAtSenntisten to null,
                KingsRansom to "65 Attack, Strength and Defence", DesertTreasureII to "combat level 100+",
                DragonSlayerII to "combat level 100+", SongOfTheElves to "combat level 95+", MonkeyMadnessII to "combat level 90+",
            )
        assertEquals(CHOICE_QUESTS.toSet(), expected.keys)
        expected.forEach { (quest, text) ->
            assertEquals(text, quest.recommendation?.text, quest.name)
            assertEquals(text?.let { "Recommended: $it" }, quest.recommendedLine(), quest.name)
        }
        val skills = SkillSet(maxSkills = 25)
        val player = mockk<Player>(relaxed = true)
        every { player.skills } returns skills
        every { player.combatLevel } returns 69
        assertTrue(DesertTreasure.trainingAdvice(player) != null, "combat 69 is warned for Desert Treasure (70)")
        every { player.combatLevel } returns 70
        assertNull(DesertTreasure.trainingAdvice(player), "combat 70 is not warned for Desert Treasure")
        assertNull(TempleAtSenntisten.trainingAdvice(player), "no recommendation, no warning")
        assertTrue(KingsRansom.trainingAdvice(player) != null, "level 1 Attack/Strength/Defence is warned for King's Ransom")
        listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE).forEach { skills.setBaseLevel(it, 65) }
        assertNull(KingsRansom.trainingAdvice(player), "65 Attack, Strength and Defence is not warned")
    }

    /**
     * Quests run 2026-10-10: a new account's quest list did not show Desert Treasure, Lunar Diplomacy, King's Ransom or The
     * Temple at Senntisten at all - clientscript 2162 hides a not-started quest whose requirements (2149: struct params
     * 859-898) are not met, and the server lets anyone start them. Every choice quest's struct carries no start requirement
     * (QuestStartRequirementTool) and every choice slot is one of the tool's slots.
     */
    @Test
    fun `every choice quest is listed for a new player`() {
        val choiceSlots = CHOICE_QUESTS.map { it.slot }.toSet()
        assertEquals(choiceSlots, gg.rsmod.game.tools.importer.QuestStartRequirementTool.CHOICE_SLOTS.toSet())
        assertTrue(gg.rsmod.game.tools.importer.QuestStartRequirementTool.plan(CACHE_PATH).isEmpty(), "QuestStartRequirementTool must be applied to the cache")
    }

    /**
     * Owner 22-12 ("onze questhelper gelijk maken aan osrs runelite quest helper"): every quest of the helper has its type,
     * difficulty and place in the orders; every item belongs to a step that exists; and the pieces of a long text come back whole.
     */
    @Test
    fun `every quest helper quest has its RuneLite facts and items on real steps`() {
        val names = FoundationQuests.HELPERS.map { it.name }.toSet()
        assertEquals(names, QuestHelperInfo.QUESTS.keys)
        assertTrue(names.containsAll(QuestHelperInfo.ITEMS.keys), "${QuestHelperInfo.ITEMS.keys - names}")
        assertTrue(names.containsAll(QuestHelperInfo.OLD_REWARDS.keys), "${QuestHelperInfo.OLD_REWARDS.keys - names}")
        FoundationQuests.HELPERS.forEach { quest ->
            QuestHelperInfo.ITEMS[quest.name].orEmpty().forEach { assertTrue(it.step in 0..quest.steps.size, "${quest.name}: item on step ${it.step}") }
            quest.steps.forEach { step ->
                val text = QuestHelperPanel.clean(step.journal.joinToString(" "))
                val parts = QuestHelperPanel.parts(text, 150)
                assertEquals(text, parts.joinToString(""))
                assertTrue(parts.all { it.length <= 150 && it == it.trim() }, "${quest.name}: $parts")
            }
        }
    }

    /**
     * Quests run 2026-10-10: Damis's OSRS table drops the Diamond of Shadow while the step hands it out too - two diamonds,
     * one on the ground. A fight step's own quest items come from the step only, never from its foes' drop tables.
     */
    @Test
    fun `no quest foe drops the item its step hands out`() {
        val tables = com.google.gson.JsonParser().parse(File("../../data/cfg/npcs/drop-tables.json").readText()).asJsonArray
            .map { it.asJsonObject }.associateBy { it.get("id").asInt }
        val problems = mutableListOf<String>()
        // DROPS-OSRS-DIFF-REST2 (18-12, lead ok): foes whose OSRS drop table really has the step's item (OSRS Wiki dropsline 16-12):
        // Ice Queen 795 -> Ice gloves 1580 'Always' (Heroes' Quest), Gorak 4418/6218 -> Gorak claws 9016 1/3 (Gorak#Gems + #Full, Fairy Tale II).
        val osrsDrops = setOf(795 to 1580, 4418 to 9016, 6218 to 9016)
        FoundationQuests.SHORT.forEach { quest ->
            quest.steps.forEach { step ->
                val fight = step.fight ?: return@forEach
                val handed = step.gives.map { it.first }.toSet()
                (listOf(fight.npc) + fight.chain.map { it.first }).forEach { foe ->
                    val table = tables[foe] ?: return@forEach
                    listOf("guaranteed", "main", "tertiary").forEach { part ->
                        table.getAsJsonArray(part)?.forEach { e ->
                            val item = e.asJsonObject.get("item")?.asInt
                            if (item != null && item in handed && (foe to item) !in osrsDrops) problems += "${quest.name}: foe $foe drops item $item ($part) that the step hands out"
                        }
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `every short quest has fights against real npcs with their real combat levels`() {
        val defs = com.google.gson.JsonParser().parse(File("../../data/cfg/npcs/combat-defs.json").readText()).asJsonArray
            .map { it.asJsonObject }.associateBy { it.get("id").asInt }
        FoundationQuests.SHORT.forEach { quest ->
            val fights = quest.steps.mapNotNull { it.fight }
            val expectedFights = when {
                quest == DesertTreasure -> 4 // Dessous, Kamil, Damis and Fareed.
                quest == GoblinDiplomacy -> 0
                quest == LunarDiplomacy -> 0 // No step fight: "Me" stands in the dream (LunarDream.kt), the suqahs are ordinary spawns.
                quest.ownSteps -> fights.size
                else -> fights.size.coerceIn(1, 2)
            }
            assertEquals(expectedFights, fights.size, "${quest.name} fights")
            // PROJECT48 Q41 + X1-X6: the imported OSRS foes of Secrets of the North and of the six X quests get their combat definition
            // from secrets_of_the_north.plugin.kts / x_quests.plugin.kts (set_combat_def, wiki stats), not from combat-defs.json; the
            // OSRS level is in the cache.
            val ownDefs =
                gg.rsmod.plugins.content.quests.foundation.bracket.SotnFoes.ids.toSet() +
                    gg.rsmod.plugins.content.quests.foundation.bracket.XFoes.ids.toSet()
            fights.flatMap { it.chain }.forEach { (npc, _) -> assertTrue(defs[npc] != null || npc in ownDefs, "${quest.name}: chained foe $npc has a combat definition") }
            fights.forEach { fight ->
                val def = defs[fight.npc]
                assertTrue(def != null || fight.npc in ownDefs, "${quest.name}: npc ${fight.npc} has a combat definition")
                if (def != null) assertEquals(fight.level, def.get("combat_level").asInt, "${quest.name}: journal level matches the npc")
                fight.secondForm?.let { assertTrue(defs[it] != null || it in ownDefs, "${quest.name}: second form $it has a combat definition") }
                val step = quest.steps.first { it.fight == fight }
                // Merlin's Crystal first sends the player to Lancelot; Mordred is a later part of the same step.
                // Regicide first leads to the tracks; the guard waits further west along them.
                // Roving Elves first leads to the gravestone; the guardian waits in the tomb below. The Fremennik Trials: Thorvald first, Koschei below his ladder.
                val laterPart = quest == gg.rsmod.plugins.content.quests.foundation.bracket.MerlinsCrystal || quest == gg.rsmod.plugins.content.quests.foundation.bracket.Regicide ||
                    quest == gg.rsmod.plugins.content.quests.foundation.bracket.RovingElves || quest == gg.rsmod.plugins.content.quests.foundation.bracket.FremennikTrials ||
                    quest == gg.rsmod.plugins.content.quests.foundation.bracket.FremennikIsles // the cave mouth; the king is deep inside
                if (!laterPart) assertEquals(fight.tile, step.location, "${quest.name}: the fight tile is the step's travel tile (walkability-checked)")
                assertTrue(step.journal.joinToString(" ").contains("level ${fight.level}"), "${quest.name}: journal shows the level")
            }
        }
    }

    @Test
    fun `a fight kill completes its step with the step's items`() {
        val account = Account(isNew = true)
        // Desert Treasure: each of the four warriors' kills hands out his diamond.
        DesertTreasure.steps.forEachIndexed { index, step ->
            if (step.fight == null) return@forEachIndexed
            val fightStage = index + 1
            DesertTreasure.setStage(account.player, fightStage)
            FoundationQuests.completeStep(account.player, DesertTreasure, fightStage)
            assertEquals(fightStage + 1, DesertTreasure.stage(account.player))
        }
        listOf(Items.BLOOD_DIAMOND, Items.ICE_DIAMOND, Items.SMOKE_DIAMOND, Items.SHADOW_DIAMOND).forEach { assertEquals(1, account.inventory.getItemCount(it)) }
        // Owner 2026-10-09: after every kill the quest offers the trip to the next step (the way home from the boss), so every
        // fight step is followed by a step with a place and a location (no quest ends on a fight).
        FoundationQuests.SHORT.forEach { quest ->
            quest.steps.forEachIndexed { index, step ->
                if (step.fight == null) return@forEachIndexed
                val next = quest.steps.getOrNull(index + 1)
                assertTrue(next?.location != null && next.place != null, "${quest.name} step ${index + 1}: no trip on after the kill")
            }
        }
    }

    // ------------------------------------------------------------------------------------------ config

    @Test
    fun `new_player yml ships the documented defaults`() {
        assertEquals(NewPlayerConfig.DEFAULTS, NewPlayerConfig.load(File("../../data/cfg/new_player.yml")))
    }

    companion object {
        private const val MAX_VARP = 8000
        private val SKILL_BY_NAME =
            mapOf(
                "Cooking" to Skills.COOKING, "Firemaking" to Skills.FIREMAKING, "Fishing" to Skills.FISHING, "Herblore" to Skills.HERBLORE,
                "Woodcutting" to Skills.WOODCUTTING, "Fletching" to Skills.FLETCHING, "Crafting" to Skills.CRAFTING, "Smithing" to Skills.SMITHING,
                "Mining" to Skills.MINING, "Construction" to Skills.CONSTRUCTION, "Runecrafting" to Skills.RUNECRAFTING, "Thieving" to Skills.THIEVING,
                "Agility" to Skills.AGILITY, "Farming" to Skills.FARMING, "Hunter" to Skills.HUNTER,
            )
        private val CACHE_PATH = Paths.get("..", "..", "data", "cache").toFile().toString()
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(CACHE_PATH))
            assertNotEquals(DEFINITIONS.getCount(ItemDef::class.java), 0)
        }
    }
}
