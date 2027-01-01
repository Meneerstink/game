package gg.rsmod.plugins.content.items.store

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.store.StoreBoxes.Result
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** STORE-INHOUD-2912 (owner 29-12: "akkoord dit is een concept"): the boxes give what INHOUD.txt promises, once, and never nothing. */
class StoreBoxesTests {
    private val file = File("../../data/cfg/store/boxes.yml")
    private val config = assertNotNull(StoreBoxConfig.load(file), "boxes.yml is refused")

    init {
        val dir = "../../data/cfg/pets"
        Pets.load(File("$dir/pets.tsv"), File("$dir/pet_tiers.tsv"), File("$dir/pets_667.tsv"))
    }

    private class Has(
        val pets: (String) -> Boolean = { false },
        val items: (Int) -> Boolean = { false },
    ) : StoreBoxes.Owned {
        override fun pet(pet: String) = pets(pet)

        override fun item(item: Int) = items(item)
    }

    private fun name(id: Int) = BacklogBundleWorld.world.definitions.getNullable(ItemDef::class.java, id)?.name

    @Test
    fun `the config covers the two keys, three boxes and five lamps`() {
        assertEquals((StoreItems.KEYS + StoreItems.BOXES).toSet(), config.boxes.keys)
        assertEquals(StoreItems.LAMPS.toSet(), config.lamps.keys)
        config.boxes.values.forEach { assertEquals(StoreItems.ALL.getValue(it.item).first, it.name) }
        assertEquals(75, config.boxes.getValue(StoreItems.DEADMANS_FORTUNE_KEY).guarantee)
        (config.boxes.keys - StoreItems.DEADMANS_FORTUNE_KEY).forEach { assertEquals(25, config.boxes.getValue(it).guarantee) }
    }

    @Test
    fun `every prize is a real item that is not a bank note`() {
        val wrong = config.lists.flatMap { (list, entries) ->
            entries.flatten().filter { id ->
                val def = BacklogBundleWorld.world.definitions.getNullable(ItemDef::class.java, id)
                def == null || def.name.isBlank() || def.name == "null" || def.noted
            }.map { "$list $it ${name(it)}" }
        }
        assertEquals(emptyList(), wrong)
        assertTrue(config.lists.getValue("sigils").flatten().all { name(it)!!.startsWith("Sigil of") })
        assertEquals("Ruinous powers", name(Items.RUINOUS_POWERS))
        val forbidden = setOf("Thunder khopesh", "Trinket of advanced weaponry", "Trinket of fortuity (active)")
        assertTrue(config.lists.values.flatten().flatten().none { name(it) in forbidden })
    }

    @Test
    fun `every pet in the lists exists`() {
        val known = Pets.parseTable(File("../../data/cfg/pets/pets.tsv").readLines()).map { it.pet }.toSet()
        assertEquals(emptyList(), config.pets.values.flatten().filterNot { it in known })
    }

    @Test
    fun `the prizes come as often as the window says`() {
        config.boxes.values.forEach { box ->
            val random = Random(78)
            // Pots are counted by what the box drew, so give each prize its own marker: a pot's prizes are not the box's own.
            val counts = HashMap<String, Int>()
            repeat(DRAWS) {
                val prize = StoreBoxes.draw(config, box, 0, random, Has()).prize
                val key = box.prizes.firstOrNull { it === prize }?.name ?: config.pots.entries.first { (_, rows) -> rows.any { it === prize } }.key
                counts.merge(key, 1, Int::plus)
            }
            box.prizes.forEach { p -> assertEquals(p.chance / 100.0, (counts[p.pot ?: p.name] ?: 0) / DRAWS.toDouble(), 0.012, "${box.name}: ${p.name}") }
        }
    }

    @Test
    fun `the guarantee gives the jackpot, and only then`() {
        val key = config.boxes.getValue(StoreItems.DEADMAN_KEY)
        val random = Random(5)
        repeat(200) { assertTrue(StoreBoxes.draw(config, key, key.guarantee, random, Has()).prize.jackpot) }
        val before = (1..5_000).count { StoreBoxes.draw(config, key, key.guarantee - 1, random, Has()).prize.jackpot }
        assertTrue(before in 50..160, "one short of the guarantee is still 2 percent, was $before of 5000")
    }

    @Test
    fun `somebody who has everything still gets a prize, and never a second of a kind`() {
        val all = Has(pets = { true }, items = { true })
        val random = Random(9)
        config.boxes.values.forEach { box ->
            repeat(5_000) {
                val drawn = StoreBoxes.draw(config, box, if (it % 2 == 0) box.guarantee else 0, random, all)
                assertFalse(drawn.prize.once, "${box.name} ${drawn.prize.name}")
                assertTrue(drawn.items.isNotEmpty() && drawn.items.all { i -> i.amount > 0 }, box.name)
                assertNull(drawn.pet)
            }
        }
    }

    @Test
    fun `the jackpot of the chest is a fighting pet he does not have, with a burden trinket`() {
        val pets = StoreBoxes.fightingPets().mapNotNull { it.variant?.pet }
        assertTrue(pets.size >= 25, "only ${pets.size} fighting pets")
        val chest = config.boxes.getValue(StoreItems.DEAD_COLD_CHEST)
        val drawn = StoreBoxes.draw(config, chest, chest.guarantee, Random(2), Has(pets = { it != pets.last() }))
        assertEquals(pets.last(), drawn.pet)
        assertTrue(name(drawn.items.single().id)!!.endsWith("burden trinket"))
        // All of them owned: no jackpot is left, so the guarantee draws like any other chest.
        assertFalse(StoreBoxes.draw(config, chest, chest.guarantee, Random(2), Has(pets = { true })).prize.jackpot)
    }

    @Test
    fun `opening takes one box, counts it and gives what was drawn`() {
        val p = BacklogBundleWorld.player()
        val random = Random(3)
        var dry = 0
        repeat(150) {
            p.inventory.removeAll()
            p.bank.removeAll()
            p.inventory[5] = Item(StoreItems.DEAD_RICH_CRATE)
            assertEquals(Result.OPENED, StoreBoxes.open(p, 5, random, config))
            assertEquals(0, p.inventory.getItemCount(StoreItems.DEAD_RICH_CRATE))
            // A pet walks along at once when nothing else does.
            assertTrue(p.inventory.rawItems.any { it != null } || Pets.hasFollower(p), "nothing came out")
            val now = StoreBoxes.dry(p, StoreItems.DEAD_RICH_CRATE)
            assertTrue(now == 0 || now == dry + 1)
            assertTrue(now <= 25)
            dry = now
        }
        assertEquals(0, StoreBoxes.dry(p, StoreItems.DEATH_CRATE), "each box counts for itself")
    }

    @Test
    fun `with a full backpack the prize goes to the bank, with no room at all the box stays shut`() {
        val p = BacklogBundleWorld.player()
        val slots = p.inventory.capacity
        for (i in 0 until slots) p.inventory[i] = Item(Items.BRONZE_DAGGER)
        p.inventory[0] = Item(StoreItems.DEATH_CRATE)
        val sets = StoreBoxes.roomNeeded(config)
        assertEquals(5, sets, "Battle-mage, Trickster and Vanguard (HANDIG-0101)")
        p.attr[StoreBoxes.DRY] = "${StoreItems.DEATH_CRATE}=25"
        assertEquals(Result.OPENED, StoreBoxes.open(p, 0, Random(1), config))
        assertTrue(p.bank.rawItems.count { it != null } >= 2, "one piece in the backpack, the rest of the set in the bank")
        assertEquals(0, StoreBoxes.dry(p, StoreItems.DEATH_CRATE))

        for (i in 0 until p.bank.capacity) p.bank[i] = Item(Items.BRONZE_DAGGER)
        p.inventory[0] = Item(StoreItems.DEATH_CRATE)
        assertEquals(Result.NO_ROOM, StoreBoxes.open(p, 0, Random(1), config))
        assertEquals(StoreItems.DEATH_CRATE, p.inventory[0]?.id)
        assertEquals(0, StoreBoxes.dry(p, StoreItems.DEATH_CRATE))
    }

    @Test
    fun `a config with a mistake is refused`() {
        val text = file.readText()
        fun parse(changed: String) = StoreBoxConfig.parse(ObjectMapper(YAMLFactory()).readTree(changed))
        parse(text)
        assertFailsWith<IllegalArgumentException> { parse(text.replaceFirst("chance: 20", "chance: 21")) }
        assertFailsWith<IllegalArgumentException> { parse(text.replaceFirst("list: gear_10_17", "list: gear_1")) }
        assertFailsWith<IllegalArgumentException> { parse(text.replaceFirst("jackpot: true", "jakpot: true")) }
        assertFailsWith<IllegalArgumentException> { parse(text.replaceFirst("[50, 200000]", "[51, 200000]")) }
        assertNull(StoreBoxConfig.load(File("../../data/cfg/store/no-such-file.yml")))
    }

    @Test
    fun `the odds window lists every chance and the guarantee`() {
        val lines = StoreBoxes.odds(config, config.boxes.getValue(StoreItems.DEATH_CRATE), 7)
        assertTrue(lines.any { it.startsWith("3%") && it.endsWith("(jackpot)") })
        assertTrue("Guarantee: after 25 without a jackpot the next one is a jackpot." in lines && "You have opened 7 without one." in lines)
        config.pots.values.flatten().forEach { p -> assertTrue("${p.chance}%  ${p.name}" in lines, p.name) }
    }

    @Test
    fun `the lamps give the promised experience in the right skills`() {
        val poison = config.lamps.getValue(StoreItems.DEADMANS_POISON)
        val blood = config.lamps.getValue(StoreItems.DEADMANS_BLOOD)
        assertTrue(StoreLamps.allowed(poison, Skills.FISHING) && !StoreLamps.allowed(poison, Skills.ATTACK))
        assertTrue(StoreLamps.allowed(blood, Skills.PRAYER) && !StoreLamps.allowed(blood, Skills.SLAYER))
        val random = Random(4)
        listOf(poison, blood).forEach { assertEquals(400_000.0, StoreLamps.experience(it, 50, 0.0, random)) }

        val gold = config.lamps.getValue(StoreItems.DEADMANS_GOLD)
        val drawn = (1..DRAWS).map { StoreLamps.experience(gold, 50, 0.0, random)!!.toInt() }.groupingBy { it }.eachCount()
        assertEquals(setOf(200_000, 400_000, 800_000, 2_500_000), drawn.keys)
        gold.draw.forEach { (chance, xp) -> assertEquals(chance / 100.0, drawn.getValue(xp) / DRAWS.toDouble(), 0.012) }
        assertEquals(2_500_000, gold.broadcast)

        val brew = config.lamps.getValue(StoreItems.DEADMANS_BREW)
        assertEquals(SkillSet.getXpForLevel(91) - SkillSet.getXpForLevel(90), StoreLamps.experience(brew, 90, SkillSet.getXpForLevel(90), random))
        assertNull(StoreLamps.experience(brew, 91, SkillSet.getXpForLevel(91), random))
    }

    @Test
    fun `a diary lasts seven days, one page a day`() {
        val diary = config.lamps.getValue(StoreItems.DEADMANS_DIARY)
        assertEquals(7 to 75_000, diary.days to diary.xp)
        val p = BacklogBundleWorld.player()
        p.skills.setBaseLevel(Skills.FISHING, 50)
        p.inventory[3] = Item(StoreItems.DEADMANS_DIARY)
        val start = p.skills.getCurrentXp(Skills.FISHING)
        for (day in 1..7) {
            assertEquals(if (day == 1) null else 8 - day, p.inventory[3]?.attr?.get(ItemAttribute.CHARGES))
            repeat(2) { StoreLamps.confirm(p, StoreItems.DEADMANS_DIARY, Skills.FISHING, Random(1), day, config) }
            assertEquals(start + day * 75_000, p.skills.getCurrentXp(Skills.FISHING), "day $day")
        }
        assertNull(p.inventory[3], "the last page uses it up")
        StoreLamps.confirm(p, StoreItems.DEADMANS_DIARY, Skills.FISHING, Random(1), 8, config)
        assertEquals(start + 7 * 75_000, p.skills.getCurrentXp(Skills.FISHING))
    }

    private companion object {
        const val DRAWS = 40_000
    }
}
