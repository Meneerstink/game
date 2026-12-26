package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.CURRENT_SHOP_ATTR
import gg.rsmod.game.model.attr.INTERACTING_NPC_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.catherby.HarryPetFish
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.diaries.Diaries.Tier
import gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget
import gg.rsmod.plugins.content.skills.thieving.pickpocketing.Pickpocketing
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import java.lang.ref.WeakReference
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * DIARIES-OSRS D7: the Kandarin, Western Provinces and Wilderness diaries. Every task has a unique id and the OSRS task totals; a tier
 * is claimed only in order and only once; a lost reward item comes back only when none of that diary's items is owned (no dupe).
 */
class DiariesTests {
    private val definitions = mockk<DefinitionSet>()
    private val world = mockk<World>(relaxed = true)
    private val attr = AttributeMap()
    private val inv = ItemContainer(definitions, INVENTORY_KEY)
    private val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
    private val bank = ItemContainer(definitions, BANK_KEY)
    private val player = mockk<Player>(relaxed = true).also { p ->
        every { p.world } returns world
        every { p.attr } returns attr
        every { p.inventory } returns inv
        every { p.equipment } returns equipment
        every { p.bank } returns bank
        every { p.username } returns "diarytest"
        every { world.definitions } returns definitions
        every { definitions.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
        every { p.skills } returns maxed
        every { p.combatLevel } returns 126
    }
    private val maxed = mockk<gg.rsmod.game.model.skill.SkillSet>().also { s ->
        every { s.getMaxLevel(any()) } returns 99
        every { s.getCurrentLevel(any()) } returns 99
    }
    private val headgear = intArrayOf(30001, 30002, 30003, 30004)

    init {
        DiaryRewards.ids = mapOf(Diary.KANDARIN to headgear, Diary.WESTERN to intArrayOf(30011, 30012, 30013, 30014), Diary.WILDERNESS to intArrayOf(30021, 30022, 30023, 30024),
            Diary.VARROCK to intArrayOf(30031, 30032, 30033, 30034), Diary.ARDOUGNE to intArrayOf(30041, 30042, 30043, 30044), Diary.FALADOR to intArrayOf(30051, 30052, 30053, 30054), Diary.LUMBRIDGE to intArrayOf(30061, 30062, 30063, 30064), Diary.KARAMJA to intArrayOf(30071, 30072, 30073, 30074), Diary.FREMENNIK to intArrayOf(30081, 30082, 30083, 30084), Diary.MORYTANIA to intArrayOf(30091, 30092, 30093, 30094), Diary.DESERT to intArrayOf(30101, 30102, 30103, 30104))
    }

    private fun completeTier(diary: Diary, tier: Tier) =
        Diaries.tasks(diary, tier).forEach { Diaries.adminSet(player, it.id, true) }

    @Test
    fun `every task id is unique and the totals are the OSRS ones`() {
        val ids = Diaries.TASKS.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "duplicate ids: ${ids.groupingBy { it }.eachCount().filter { it.value > 1 }.keys}")
        assertEquals(43, Diaries.totalCount(Diary.KANDARIN))
        assertEquals(44, Diaries.totalCount(Diary.WESTERN))
        assertEquals(40, Diaries.totalCount(Diary.WILDERNESS))
        assertEquals(42, Diaries.totalCount(Diary.VARROCK))
        assertEquals(listOf(14, 13, 10, 5), Tier.values().map { Diaries.totalCount(Diary.VARROCK, it) })
        assertEquals(listOf(10, 12, 12, 8), Tier.values().map { Diaries.totalCount(Diary.ARDOUGNE, it) })
        assertEquals(listOf(11, 14, 11, 6), Tier.values().map { Diaries.totalCount(Diary.FALADOR, it) })
        assertEquals(listOf(12, 12, 11, 6), Tier.values().map { Diaries.totalCount(Diary.LUMBRIDGE, it) })
        assertEquals(listOf(10, 19, 10, 5), Tier.values().map { Diaries.totalCount(Diary.KARAMJA, it) })
        assertEquals(listOf(10, 9, 9, 6), Tier.values().map { Diaries.totalCount(Diary.FREMENNIK, it) })
        assertEquals(listOf(11, 11, 10, 6), Tier.values().map { Diaries.totalCount(Diary.MORYTANIA, it) })
        assertEquals(listOf(11, 12, 10, 6), Tier.values().map { Diaries.totalCount(Diary.DESERT, it) })
        Diary.values().forEach { d -> Tier.values().forEach { t -> assertTrue(Diaries.totalCount(d, t) > 0, "$d $t has no tasks") } }
        // The panel shows the same totals for the three diaries that exist.
        DiaryUi.ROWS.forEachIndexed { i, (_, osrs) -> DiaryUi.diaryOfRow(i)?.let { assertEquals(osrs, Diaries.totalCount(it), "row $i") } }
    }

    @Test
    fun `DIARY-LIJST-OSRS bar piece as OSRS update_diary_entry - 1 + done x 34 over total, green when done, red to yellow by width`() {
        assertEquals(0, DiaryUi.fillWidth(0, 10))
        assertEquals(4, DiaryUi.fillWidth(1, 10))
        assertEquals(35, DiaryUi.fillWidth(10, 10))
        assertEquals(0x37B514, DiaryUi.fillColour(10, 10))
        // DIARY-TAAK-GELUID: OSRS area_tasks jingles (task / whole tier).
        assertEquals(listOf(254, 256, 255, 255), Tier.values().map { Diaries.jingle(it, false) })
        assertEquals(listOf(252, 251, 253, 253), Tier.values().map { Diaries.jingle(it, true) })
        assertEquals(0xD43500, DiaryUi.fillColour(1, 34))
        assertEquals(0xD1AC00, DiaryUi.fillColour(33, 34))
    }

    @Test
    fun `tiers are claimed in order, once, with the item and the lamp`() {
        assertNull(DiaryRewards.claimable(player, Diary.KANDARIN))
        completeTier(Diary.KANDARIN, Tier.MEDIUM)
        assertNull(DiaryRewards.claimable(player, Diary.KANDARIN), "medium done but easy not: nothing to claim")
        completeTier(Diary.KANDARIN, Tier.EASY)
        assertEquals(Tier.EASY, DiaryRewards.claimable(player, Diary.KANDARIN))
        DiaryRewards.claim(player, Diary.KANDARIN)
        assertEquals(1, inv.getItemCount(headgear[0]))
        assertEquals(1, inv.getItemCount(DiaryRewards.LAMPS[0]))
        assertEquals(Tier.MEDIUM, DiaryRewards.claimable(player, Diary.KANDARIN))
        DiaryRewards.claim(player, Diary.KANDARIN)
        assertEquals(2, Diaries.claimed(player, Diary.KANDARIN))
        assertTrue(Diaries.hasClaimed(player, Diary.KANDARIN, Tier.MEDIUM))
        assertFalse(Diaries.hasClaimed(player, Diary.KANDARIN, Tier.HARD))
        assertNull(DiaryRewards.claimable(player, Diary.KANDARIN), "hard not done")
        assertEquals("You have no rewards to claim.", DiaryRewards.claim(player, Diary.KANDARIN))
        assertEquals(1, inv.getItemCount(DiaryRewards.LAMPS[1]))
    }

    @Test
    fun `a full inventory claims nothing`() {
        completeTier(Diary.WILDERNESS, Tier.EASY)
        inv.add(995, 1)
        for (i in 0 until 26) inv.add(1000 + i * 2, 1)
        assertEquals(1, inv.freeSlotCount)
        DiaryRewards.claim(player, Diary.WILDERNESS)
        assertEquals(0, Diaries.claimed(player, Diary.WILDERNESS))
    }

    @Test
    fun `a lost item comes back only when none is owned - inventory, worn or banked`() {
        completeTier(Diary.KANDARIN, Tier.EASY)
        completeTier(Diary.KANDARIN, Tier.MEDIUM)
        DiaryRewards.claim(player, Diary.KANDARIN)
        DiaryRewards.claim(player, Diary.KANDARIN)
        DiaryRewards.reclaim(player, Diary.KANDARIN)
        assertEquals(2, inv.getItemCount(headgear[0]) + inv.getItemCount(headgear[1]), "owned: no extra copy")
        inv.remove(headgear[0], 1)
        bank.add(headgear[1], 1)
        inv.remove(headgear[1], 1)
        DiaryRewards.reclaim(player, Diary.KANDARIN)
        assertEquals(0, inv.getItemCount(headgear[1]), "banked: no extra copy")
        bank.remove(headgear[1], 1)
        DiaryRewards.reclaim(player, Diary.KANDARIN)
        assertEquals(1, inv.getItemCount(headgear[1]), "lost: the highest claimed tier comes back")
        DiaryRewards.reclaim(player, Diary.KANDARIN)
        assertEquals(1, inv.getItemCount(headgear[1]), "a second reclaim gives nothing")
    }

    @Test
    fun `journal reads like the OSRS scroll - header, tiers, done tasks struck through, requirements`() {
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>()
        every { player.skills } returns skills
        every { skills.getMaxLevel(any()) } returns 1
        every { skills.getMaxLevel(10) } returns 99 // Fishing
        every { skills.getCurrentLevel(any()) } returns 1
        val first = Diaries.tasks(Diary.KANDARIN, Tier.EASY).first()
        Diaries.adminSet(player, first.id, true)
        val lines = DiaryUi.journalLines(player, Diary.KANDARIN)
        assertEquals("<col=800000>Kandarin Tasks</col>", lines[0])
        assertEquals("<col=800000>Easy</col>", lines[2])
        assertTrue(lines[3].startsWith("<str>") && !lines[3].contains("("), lines[3])
        assertEquals(Tier.values().map { "<col=800000>${it.title}</col>" }, lines.filter { l -> Tier.values().any { l == "<col=800000>${it.title}</col>" } })
        assertTrue(lines.size <= DiaryUi.J.LINES)
        // A task with a skill requirement: met = struck through, missing = dark red.
        assertTrue(DiaryUi.requirement(player, "Fishing 16").startsWith("<str>Fishing 16"))
        assertTrue(DiaryUi.requirement(player, "Farming 13").startsWith("<col=800000>Farming 13"))
        assertEquals("<col=800000>Western Area Tasks</col>", DiaryUi.journalLines(player, Diary.WESTERN)[0])
        lines.forEach { assertTrue(it.replace(Regex("<[^>]*>"), "").length <= DiaryUi.JOURNAL_CHARS + 30, it) }
    }

    @Test
    fun `AUDIT-2612 the ore of a mining task lies in the area of the task`() {
        // Rocks as they stand in our map (audit 26-12): the Uzer mine, the mine under Jatizso, the mithril of the Mining Guild.
        assertTrue(DiaryTasks.NE_DESERT.has(Tile(3421, 3168)) && DiaryTasks.NE_DESERT.has(Tile(3400, 3153)))
        assertTrue(DiaryTasks.JATIZSO.has(Tile(2380, 10214)))
        assertTrue(DiaryTasks.MINING_GUILD.has(Tile(3046, 9733)))
        assertTrue(DiaryTasks.PORT_SARIM_CHURCH.has(Tile(2996, 3178)), "the altar of Port Sarim")
        assertTrue(Diaries.TASKS.none { it.id == "FAL_HA6" && it.text.contains("Runite") })
    }

    @Test
    fun `a task needs its OSRS requirement - boosted counts, it completes once the level is there`() {
        val task = Diaries.TASKS.first { it.req == "Agility 35" && it.trigger is Diaries.Trigger.Ev }
        val key = (task.trigger as Diaries.Trigger.Ev).key
        val low = mockk<gg.rsmod.game.model.skill.SkillSet>()
        every { player.skills } returns low
        every { low.getMaxLevel(any()) } returns 30
        every { low.getCurrentLevel(any()) } returns 30
        Diaries.event(player, key)
        assertFalse(Diaries.isDone(player, task.id))
        every { low.getCurrentLevel(16) } returns 35 // a boost to 35
        Diaries.event(player, key)
        assertTrue(Diaries.isDone(player, task.id))
    }

    @Test
    fun `PC-DIARY-DUBBEL-1712 a won novice game gives only the novice task, the Minigame teleport gives Western easy 7`() {
        val novice = Diaries.TASKS.single { it.diary == Diaries.Diary.WESTERN && it.tier == Diaries.Tier.EASY && it.text.startsWith("Complete a novice game") }
        val tele = Diaries.TASKS.single { it.diary == Diaries.Diary.WESTERN && it.tier == Diaries.Tier.EASY && it.text == "Teleport to Pest Control using the Minigame teleports." }
        assertTrue(tele.trigger is Diaries.Trigger.Ev, "OSRS task 7 is the Minigame teleport, not any arrival on the island")
        assertEquals("pest_control:novice", (novice.trigger as Diaries.Trigger.Ev).key)
        Diaries.event(player, "pest_control:novice")
        assertFalse(Diaries.isDone(player, tele.id))
        Diaries.event(player, "minigame_tele:pest control")
        assertTrue(Diaries.isDone(player, tele.id))
    }

    @Test
    fun `an event finishes its task once and is saved`() {
        val task = Diaries.TASKS.first { it.trigger is Diaries.Trigger.Ev && (it.trigger as Diaries.Trigger.Ev).area == null }
        val key = (task.trigger as Diaries.Trigger.Ev).key
        Diaries.event(player, key)
        assertTrue(Diaries.isDone(player, task.id))
        val count = Diaries.doneCount(player, task.diary)
        Diaries.event(player, key)
        assertEquals(count, Diaries.doneCount(player, task.diary))
        assertTrue(attr[Diaries.DONE]!!.contains(task.id))
    }

    @Test
    fun `wilderness elite notes dragon bones only in the wilderness and only after claiming`() {
        val bones = listOf(gg.rsmod.game.model.item.Item(gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES, 1))
        val wildy = gg.rsmod.game.model.Tile(3100, 3900, 0)
        val lumbridge = gg.rsmod.game.model.Tile(3222, 3218, 0)
        assertEquals(gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES, DiaryItems.wildyDragonBones(player, wildy, bones)[0].id)
        Diaries.setClaimed(player, Diary.WILDERNESS, 4)
        assertEquals(gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES_NOTED, DiaryItems.wildyDragonBones(player, wildy, bones)[0].id)
        assertEquals(gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES, DiaryItems.wildyDragonBones(player, lumbridge, bones)[0].id)
        Diaries.setClaimed(player, Diary.WILDERNESS, 3)
        assertEquals(gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES, DiaryItems.wildyDragonBones(player, wildy, bones)[0].id)
    }

    @Test
    fun `camelot to seers needs both the kandarin hard claim and the choice`() {
        assertFalse(DiaryItems.camelotToSeers(player))
        attr[DiaryItems.CAMELOT_SEERS] = true
        assertFalse(DiaryItems.camelotToSeers(player))
        Diaries.setClaimed(player, Diary.KANDARIN, 3)
        assertTrue(DiaryItems.camelotToSeers(player))
        attr[DiaryItems.CAMELOT_SEERS] = false
        assertFalse(DiaryItems.camelotToSeers(player))
    }

    @Test
    fun `rogues chest gives nothing without the medium wilderness diary`() {
        Diaries.setClaimed(player, Diary.WILDERNESS, 1)
        repeat(50) { assertTrue(RoguesChest.roll(player).isEmpty()) }
    }

    @Test
    fun `headgear tier follows the reward item order`() {
        assertEquals(3, DiaryItems.tierOf(player, Diary.KANDARIN, headgear[2]))
        assertEquals(4, DiaryItems.tierOf(player, Diary.KANDARIN, headgear[3]))
        assertEquals(0, DiaryItems.tierOf(player, Diary.KANDARIN, 1))
    }

    @Test
    fun `varrock - 100 earth runes must come in one go, the palace altar task needs Smite`() {
        val task = Diaries.task("VAR_EL5")!!
        val gain = task.trigger as Diaries.Trigger.Gain
        assertTrue(gain.once && gain.count == 100, "elite 5 counts one craft of 100 or more")
        assertEquals("Varrock", Diary.VARROCK.title)
        assertTrue((Diaries.task("VAR_HA9")!!.trigger as Diaries.Trigger.PrayUp).cond != null)
    }

    @Test
    fun `slayer tower xp - 2,5 percent per claimed Morytania tier, every floor and the basement, nothing outside`() {
        every { player.tile } returns gg.rsmod.game.model.Tile(3420, 3550, 0)
        assertEquals(1.0, DiaryItems.slayerTowerFactor(player), 1e-12)
        Diaries.setClaimed(player, Diary.MORYTANIA, 4)
        assertEquals(1.1, DiaryItems.slayerTowerFactor(player), 1e-12)
        every { player.tile } returns gg.rsmod.game.model.Tile(3420, 3550, 2)
        assertEquals(1.1, DiaryItems.slayerTowerFactor(player), 1e-12)
        every { player.tile } returns gg.rsmod.game.model.Tile(3420, 9960, 0)
        assertEquals(1.1, DiaryItems.slayerTowerFactor(player), 1e-12)
        Diaries.setClaimed(player, Diary.MORYTANIA, 1)
        assertEquals(1.025, DiaryItems.slayerTowerFactor(player), 1e-12)
        every { player.tile } returns gg.rsmod.game.model.Tile(3492, 3472, 0) // Canifis
        assertEquals(1.0, DiaryItems.slayerTowerFactor(player), 1e-12)
    }

    @Test
    fun `AUDIT-2612 a burnt log counts although its experience comes ticks after it left the pack, only that log and only in the area`() {
        var at = Tile(2710, 3480, 0)
        every { player.tile } answers { at }
        nameItem(Items.MAPLE_LOGS, "Maple logs")
        nameItem(Items.LOGS, "Logs")
        val task = Diaries.TASKS.first { it.diary == Diary.KANDARIN && it.text == "Burn some Maple logs in Seers' Village." }
        Diaries.burned(player, Items.LOGS)
        assertFalse(Diaries.isDone(player, task.id))
        at = Tile(3222, 3222, 0)
        Diaries.burned(player, Items.MAPLE_LOGS)
        assertFalse(Diaries.isDone(player, task.id))
        at = Tile(2710, 3480, 0)
        Diaries.burned(player, Items.MAPLE_LOGS)
        assertTrue(Diaries.isDone(player, task.id))
    }

    @Test
    fun `AUDIT-2612 a shortcut that gives no experience tells the diary itself`() {
        val sources = java.io.File("src/main/kotlin/gg/rsmod/plugins/content").walk().filter { it.isFile && it.name != "DiaryTasks.kt" && it.path.contains(Regex("traversal|agility|diaries|objs|areas")) }
            .joinToString("\n") { it.readText() }
        fun keys(t: Diaries.Trigger): List<String> = when (t) {
            is Diaries.Trigger.Ev -> listOf(t.key)
            is Diaries.Trigger.Steps -> t.steps.flatMap(::keys)
            is Diaries.Trigger.All -> t.parts.flatMap(::keys)
            else -> emptyList()
        }
        val shortcuts = Diaries.TASKS.flatMap { keys(it.trigger) }.filter { it.startsWith("shortcut:") }.toSet()
        assertTrue("shortcut:obelisk grapple" in shortcuts && "shortcut:karamja grapple" in shortcuts)
        assertEquals(emptyList(), shortcuts.filter { "\"$it\"" !in sources })
    }

    @Test
    fun `AUDIT-2612 the Lletya elves count as an elf for the elite Western task`() {
        assertEquals("elf", Pickpocketing.diaryName(PickpocketTarget.Elf, "Goreu"))
        assertEquals("hero", Pickpocketing.diaryName(PickpocketTarget.Hero, "Hero"))
    }

    @Test
    fun `a steps task finished without its requirement starts over and completes when done again with the levels`() {
        // Falador medium 7: grapple up + jump off the north wall (the wall's own events, a grapple gives no xp); needs Strength 37 + Ranged 19,
        // which the events themselves do not enforce. Before D7 27-11 the full progress stayed and the task could never complete.
        val task = Diaries.TASKS.first { it.diary == Diary.FALADOR && it.tier == Tier.MEDIUM && it.text.startsWith("Grapple up") }
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>()
        val xp = DoubleArray(25)
        var str = 30
        every { player.skills } returns skills
        every { skills.maxSkills } returns 25
        every { skills.getCurrentXp(any()) } answers { xp[firstArg()] }
        every { skills.getMaxLevel(any()) } answers { if (firstArg<Int>() == 2) str else 99 }
        every { skills.getCurrentLevel(any()) } answers { if (firstArg<Int>() == 2) str else 99 }
        every { player.tile } returns gg.rsmod.game.model.Tile(3005, 3394, 1)
        fun wall() { Diaries.event(player, "shortcut:falador wall grapple"); Diaries.event(player, "shortcut:falador wall jump") }
        Diaries.tick(player) // first snapshot
        wall()
        assertFalse(Diaries.isDone(player, task.id), "Strength 30 < 37: the task must not count")
        str = 37
        wall()
        assertTrue(Diaries.isDone(player, task.id), "done again with the levels: the task completes")
    }

    @Test
    fun `Kandarin easy requires the Chandler purchase and a fish caught at Harry's aquarium`() {
        trackProductionAt(Tile(2831, 3445))
        Diaries.tick(player)
        nameItem(Items.CANDLE, "Candle")
        inv.add(Items.CANDLE)
        inv.add(Items.FISHBOWL_6670)
        Diaries.tick(player)
        assertFalse(Diaries.isDone(player, "KAN_EA2"))
        assertFalse(Diaries.isDone(player, "KAN_EA8"))

        Diaries.event(player, "chandler:buy-candle")
        assertTrue(Diaries.isDone(player, "KAN_EA2"))
        inv.add(Items.FISHBOWL_6669)
        HarryPetFish.fish(player)
        assertFalse(Diaries.isDone(player, "KAN_EA8"))
        assertEquals(1, inv.getItemCount(Items.FISHBOWL_6669))

        inv.add(Items.TINY_NET)
        HarryPetFish.fish(player)
        assertTrue(Diaries.isDone(player, "KAN_EA8"))
        assertEquals(0, inv.getItemCount(Items.FISHBOWL_6669))
        assertEquals(2, (Items.FISHBOWL_6670..Items.FISHBOWL_6672).sumOf { inv.getItemCount(it) })
        assertEquals(1, inv.getItemCount(Items.TINY_NET))
        HarryPetFish.fish(player)
        assertEquals(2, (Items.FISHBOWL_6670..Items.FISHBOWL_6672).sumOf { inv.getItemCount(it) })
    }

    @Test
    fun `Harry charges for the net only when the player gets one`() {
        every { definitions.get(ItemDef::class.java, Items.COINS_995) } returns ItemDef(Items.COINS_995).apply { stacks = true }
        inv.add(Items.FISHBOWL_6668)
        inv.add(Items.SEAWEED)
        assertTrue(HarryPetFish.addSeaweed(inv))
        assertFalse(HarryPetFish.addSeaweed(inv))
        assertEquals(1, inv.getItemCount(Items.FISHBOWL_6669))
        inv.add(Items.COINS_995, 9)
        assertFalse(HarryPetFish.buyNet(inv))
        assertEquals(9, inv.getItemCount(Items.COINS_995))
        inv.add(Items.COINS_995, 2)
        repeat(inv.freeSlotCount) { inv.add(Items.CANDLE) }
        assertFalse(HarryPetFish.buyNet(inv))
        assertEquals(11, inv.getItemCount(Items.COINS_995))
        assertEquals(0, inv.getItemCount(Items.TINY_NET))
        inv.remove(Items.CANDLE)
        assertTrue(HarryPetFish.buyNet(inv))
        assertEquals(1, inv.getItemCount(Items.COINS_995))
        assertEquals(1, inv.getItemCount(Items.TINY_NET))
    }

    @Test
    fun `Kandarin elite counts five separately caught and cooked sharks in order and only once`() {
        val task = Diaries.task("KAN_EL3")!!
        val xp = trackProductionAt(Tile(2845, 3430, 0))
        nameItem(Items.RAW_SHARK, "Raw shark")
        nameItem(Items.SHARK, "Shark")
        nameItem(Items.COOKING_GAUNTLETS, "Cooking gauntlets")
        equipment.add(Items.COOKING_GAUNTLETS)
        Diaries.tick(player)

        inv.add(Items.RAW_SHARK, 5)
        Diaries.tick(player)
        assertFalse(Diaries.progress(player).keys.any { it.startsWith(task.id) })
        repeat(5) {
            inv.add(Items.RAW_SHARK)
            xp[Skills.FISHING] += 110.0
            Diaries.tick(player)
        }
        assertEquals(1, Diaries.progress(player)[task.id])

        repeat(6) { i ->
            inv.remove(Items.RAW_SHARK)
            inv.add(Items.SHARK)
            xp[Skills.COOKING] += 210.0
            Diaries.tick(player)
            assertEquals(i >= 4, Diaries.isDone(player, task.id))
        }
        assertFalse(Diaries.progress(player).keys.any { it.startsWith(task.id) })
        assertEquals(1, Diaries.doneCount(player, Diary.KANDARIN, Tier.ELITE))
    }

    @Test
    fun `Western logs and Kandarin coal require their producing skill`() {
        fun produce(id: Int, name: String, skill: Int, key: String, tile: Tile) {
            nameItem(id, name)
            val xp = trackProductionAt(tile)
            Diaries.tick(player)
            inv.add(id)
            Diaries.tick(player)
            assertNull(Diaries.progress(player)[key], key)
            assertFalse(Diaries.isDone(player, key), key)

            inv.add(id)
            xp[skill] += 50.0
            Diaries.tick(player)
        }
        produce(Items.LOGS, "Logs", Skills.WOODCUTTING, "WES_EA5", Tile(2450, 3470, 0))
        assertTrue(Diaries.isDone(player, "WES_EA5"))
        produce(Items.COAL, "Coal", Skills.MINING, "KAN_ME14", Tile(2590, 3480, 0))
        assertTrue(Diaries.isDone(player, "KAN_ME14"))
    }

    @Test
    fun `the four Western hat tasks follow the kills behind the claimed Chompy bird hat (OSRS)`() {
        val tasks = mapOf(30 to "WES_EA6", 125 to "WES_ME8", 300 to "WES_HA9", 1_000 to "WES_EL6")
        for ((kills, id) in tasks) {
            assertFalse(Diaries.isDone(player, id), id)
            Diaries.event(player, "chompy hat $kills")
            assertTrue(Diaries.isDone(player, id), id)
        }
    }

    private fun trackProductionAt(tile: Tile): DoubleArray {
        val xp = DoubleArray(25)
        every { player.tile } returns tile
        every { player.skills } returns maxed
        every { maxed.maxSkills } returns xp.size
        every { maxed.getCurrentXp(any()) } answers { xp[firstArg()] }
        return xp
    }

    private fun nameItem(id: Int, name: String) {
        every { definitions.get(ItemDef::class.java, id) } returns ItemDef(id).apply { this.name = name }
    }

    @Test
    fun `Varrock shop task counts once when Thessalias shop opens after talking or trading`() {
        val at = Tile(3205, 3418, 0)
        trackProductionAt(at)
        val thessalia = mockk<Npc>(relaxed = true)
        every { thessalia.tile } returns at
        every { thessalia.def.name } returns "Thessalia"
        attr[INTERACTING_NPC_ATTR] = WeakReference(thessalia)
        Diaries.tick(player)
        assertFalse(Diaries.isDone(player, "VAR_EA1"))

        val shop = mockk<Shop>()
        attr[CURRENT_SHOP_ATTR] = shop
        every { shop.name } returns "Thessalia's Fine Clothes"
        every { player.interfaces.isVisible(620) } returns false
        Diaries.tick(player)
        assertFalse(Diaries.isDone(player, "VAR_EA1"))

        every { player.interfaces.isVisible(620) } returns true
        Diaries.tick(player)
        assertTrue(Diaries.isDone(player, "VAR_EA1"))
        Diaries.tick(player)
        assertEquals(1, Diaries.doneCount(player, Diary.VARROCK, Tier.EASY))
    }

    @Test
    fun `Falador Hairdresser counts once after a haircut or shave`() =
        assertServiceCredit("FAL_EA4", "Hairdresser", Tile(2944, 3379, 0), "hairdresser:cut")

    @Test
    fun `Lumbridge Hans counts once when he tells the player their age`() =
        assertServiceCredit("LUM_EA5", "Hans", Tile(3219, 3227, 0), "hans:age")

    @Test
    fun `Morytania Sbott counts once after tanning a hide`() =
        assertServiceCredit("MOR_EA5", "Sbott", Tile(3490, 3503, 0), "sbott:tan")

    @Test
    fun `Fremennik Yrsa counts once when her shop opens`() =
        assertShopCredit("FRE_EA2", "Yrsa", Tile(2625, 3675, 0), "Yrsa's Accoutrements")

    private fun greet(npcName: String, tile: Tile) {
        trackProductionAt(tile)
        val npc = mockk<Npc>(relaxed = true)
        every { npc.tile } returns tile
        every { npc.def.name } returns npcName
        attr[INTERACTING_NPC_ATTR] = WeakReference(npc)
        Diaries.tick(player)
    }

    private fun assertServiceCredit(taskId: String, npcName: String, tile: Tile, event: String) {
        greet(npcName, tile)
        assertFalse(Diaries.isDone(player, taskId))
        assertOneCredit(taskId) { Diaries.event(player, event) }
    }

    private fun assertShopCredit(taskId: String, npcName: String, tile: Tile, shopName: String) {
        greet(npcName, tile)
        assertFalse(Diaries.isDone(player, taskId))
        val shop = mockk<Shop>()
        every { shop.name } returns shopName
        attr[CURRENT_SHOP_ATTR] = shop
        every { player.interfaces.isVisible(620) } returns false
        Diaries.tick(player)
        assertFalse(Diaries.isDone(player, taskId))

        assertOneCredit(taskId) {
            every { player.interfaces.isVisible(620) } returns true
            Diaries.tick(player)
            every { player.interfaces.isVisible(620) } returns false
            Diaries.tick(player)
        }
    }

    private fun assertOneCredit(taskId: String, performService: () -> Unit) {
        val task = Diaries.TASKS.first { it.id == taskId }
        val before = Diaries.doneCount(player, task.diary, task.tier)
        performService()
        assertTrue(Diaries.isDone(player, taskId))
        assertEquals(before + 1, Diaries.doneCount(player, task.diary, task.tier))
        performService()
        assertEquals(before + 1, Diaries.doneCount(player, task.diary, task.tier))
    }

    @Test
    fun `DIARY-MELDING-TELEPORT - a staff command move is no 'Teleport to Falador', a real jump still is`() {
        val task = Diaries.TASKS.first { it.diary == Diary.FALADOR && it.tier == Tier.MEDIUM && it.text.startsWith("Teleport to Falador") }
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>()
        every { player.skills } returns skills
        every { skills.maxSkills } returns 25
        every { skills.getCurrentXp(any()) } returns 0.0
        every { skills.getMaxLevel(any()) } returns 99
        every { skills.getCurrentLevel(any()) } returns 99
        var at = gg.rsmod.game.model.Tile(3222, 3218, 0)
        every { player.tile } answers { at }
        Diaries.tick(player) // first snapshot in Lumbridge
        at = gg.rsmod.game.model.Tile(2965, 3380, 0)
        Diaries.staffMoved(player) // ::tele / tp
        Diaries.tick(player)
        assertFalse(Diaries.isDone(player, task.id), "a ::tele into Falador must not count as a teleport")
        at = gg.rsmod.game.model.Tile(3222, 3218, 0)
        Diaries.tick(player)
        at = gg.rsmod.game.model.Tile(2965, 3380, 0)
        Diaries.tick(player)
        assertTrue(Diaries.isDone(player, task.id), "a real jump into the landing area still counts")
    }

    @Test
    fun `DIARY-MELDING-TELEPORT-02 - a 'Cast the spell' task counts only the spell, not a tablet or ring to the same spot`() {
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>()
        every { player.skills } returns skills
        every { skills.maxSkills } returns 25
        every { skills.getCurrentXp(any()) } returns 0.0
        every { skills.getMaxLevel(any()) } returns 99
        every { skills.getCurrentLevel(any()) } returns 99
        for ((diary, start, spot, key) in listOf(
            listOf(Diary.VARROCK, "Cast the teleport to Varrock", gg.rsmod.game.model.Tile(3212, 3424, 0), "tele:spell:varrock"),
            listOf(Diary.ARDOUGNE, "Cast the Ardougne Teleport", gg.rsmod.game.model.Tile(2662, 3305, 0), "tele:spell:ardougne"),
            listOf(Diary.LUMBRIDGE, "Cast the Teleport to Lumbridge", gg.rsmod.game.model.Tile(3222, 3218, 0), "tele:spell:lumbridge"),
        )) {
            val task = Diaries.TASKS.first { it.diary == diary && it.text.startsWith(start as String) }
            var at = gg.rsmod.game.model.Tile(3094, 3491, 0)
            every { player.tile } answers { at }
            Diaries.tick(player)
            at = spot as gg.rsmod.game.model.Tile
            Diaries.tick(player) // a tablet / ring / other jump to the same spot
            assertFalse(Diaries.isDone(player, task.id), "$start: a jump without the spell must not count")
            Diaries.event(player, key as String)
            assertTrue(Diaries.isDone(player, task.id), "$start: the spell itself counts")
        }
    }
}
