package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * NERF-2612: every figure the owner chose on 2026-12-26, typed over from his answers and not read from the code. A figure that changes
 * needs a new decision of his; docs/guides/SUMMONING.md (the server guide) must say the same.
 */
class FamiliarNerfTests {
    /** Familiar to max hit on monsters / on players. */
    private val decided: Map<SummoningPouchData, Pair<Int, Int>> =
        buildMap {
            fun put(
                monsters: Int,
                players: Int,
                names: String,
            ) = names.trim().split(Regex("\\s+")).forEach { check(put(SummoningPouchData.valueOf(it), monsters to players) == null) { it } }
            put(15, 11, "STEEL_TITAN")
            put(10, 7, "IRON_TITAN")
            put(9, 2, "ABYSSAL_TITAN")
            put(9, 6, "WOLPERTINGER")
            put(8, 5, "GEYSER_TITAN RUNE_MINOTAUR")
            put(7, 4, "SWAMP_TITAN LAVA_TITAN FIRE_TITAN ICE_TITAN MOSS_TITAN ADAMANT_MINOTAUR PHOENIX")
            put(6, 3, "SMOKE_DEVIL PACK_YAK UNICORN_STALLION PRAYING_MANTIS OBSIDIAN_GOLEM SPIRIT_DAGANNOTH")
            put(
                5, 3,
                "MITHRIL_MINOTAUR HYDRA STRANGER_PLANT GIANT_ENT FORGE_REGENT TALON_BEAST GRANITE_LOBSTER BARKER_TOAD WAR_TORTOISE BUNYIP " +
                    "RAVENOUS_LOCUST ARCTIC_BEAR",
            )
            put(
                4, 2,
                "KARAMTHULHU_OVERLORD ABYSSAL_LURKER SPIRIT_COBRA SPIRIT_TERRORBIRD ABYSSAL_PARASITE SPIRIT_JELLY STEEL_MINOTAUR IRON_MINOTAUR " +
                    "BRONZE_MINOTAUR SPIRIT_GRAAHK SPIRIT_KYATT SPIRIT_LARUPIA SPIRIT_SCORPION EVIL_TURNIP SPIRIT_COCKATRICE SPIRIT_GUTHATRICE " +
                    "SPIRIT_SARATRICE SPIRIT_ZAMATRICE SPIRIT_PENGATRICE SPIRIT_CORAXATRICE SPIRIT_VULATRICE PYRELORD BLOATED_LEECH SPIRIT_TZ_KIH " +
                    "ALBINO_RAT SPIRIT_KALPHITE BULL_ANT",
            )
            put(
                3, 1,
                "SPIRIT_WOLF DREADFOWL SPIRIT_SPIDER THORNY_SNAIL GRANITE_CRAB SPIRIT_MOSQUITO DESERT_WYRM COMPOST_MOUND GIANT_CHINCHOMPA " +
                    "VAMPYRE_BAT HONEY_BADGER VOID_RAVAGER VOID_SHIFTER VOID_SPINNER VOID_TORCHER",
            )
        }

    private val fighters get() = SummoningCombatDefinitions.executableCombatValues

    private fun definition(pouch: SummoningPouchData) = SummoningCombatDefinitions.getByNpc(pouch.npc)!!

    @Test
    fun `every familiar hits as hard as he decided, on monsters and on players`() {
        assertEquals(decided.toSortedMap(), fighters.associate { it.pouch to (it.maxHit / 10 to it.maxHitPlayers / 10) }.toSortedMap())
        val player = mockk<Player>(relaxed = true)
        val monster = mockk<Npc>(relaxed = true)
        fighters.forEach {
            assertEquals(decided.getValue(it.pouch).first * 10, FamiliarCombat.maxHitAgainst(it, monster), it.pouch.name)
            assertEquals(decided.getValue(it.pouch).second * 10, FamiliarCombat.maxHitAgainst(it, player), it.pouch.name)
        }
    }

    @Test
    fun `every familiar attacks once in seven ticks and has four hundred hitpoints at most`() {
        assertEquals(setOf(7), fighters.map { it.attackSpeed }.toSet())
        assertEquals(4000, fighters.maxOf { it.hitpoints })
        // The two that had a tenth and a half of their neighbours, on his "fix alles".
        assertEquals(3550, definition(SummoningPouchData.BUNYIP).hitpoints)
        assertEquals(definition(SummoningPouchData.VOID_RAVAGER).hitpoints, definition(SummoningPouchData.VOID_SPINNER).hitpoints)
        // Lower ones stayed as they were.
        assertEquals(150, definition(SummoningPouchData.SPIRIT_WOLF).hitpoints)
        assertEquals(4000, definition(SummoningPouchData.STEEL_TITAN).hitpoints)
    }

    @Test
    fun `the lava titan's extra hit is five on monsters and four on players, the kyatt's triple hit only for monsters`() {
        val player = mockk<Player>(relaxed = true)
        val monster = mockk<Npc>(relaxed = true)
        assertEquals(50, FamiliarCombat.lavaExtraHit(definition(SummoningPouchData.LAVA_TITAN), monster))
        assertEquals(40, FamiliarCombat.lavaExtraHit(definition(SummoningPouchData.LAVA_TITAN), player))
        assertEquals(3, FamiliarCombat.pounceFactor(monster))
        assertEquals(1, FamiliarCombat.pounceFactor(player))
    }

    @Test
    fun `the special moves hit as hard as he decided`() {
        val expected =
            mapOf(
                "STEEL_OF_LEGENDS" to 12, "IRON_WITHIN" to 10, "BOIL" to 12, "RUNE_BULL_RUSH" to 12, "RISH_FROM_THE_ASHES" to 12, "TOAD_BARK" to 12,
                "ADAMANT_BULL_RUSH" to 10, "SPIKE_SHOT" to 8, "MITHRIL_BULL_RUSH" to 8, "EBON_THUNDER" to 7, "ARCTIC_BLAST" to 6, "DISSOLVE" to 6,
                "RENDING" to 6, "POISONOUS_BLAST" to 6, "STEEL_BULL_RUSH" to 6, "VAMPIRE_TOUCH" to 6, "EXPLODE" to 6, "SWAMP_PLAGUE" to 5,
                "DEADLY_CLAW" to 5, "ACORN_MISSILE" to 5, "MANTIS_STRIKE" to 5, "CRUSHING_CLAW" to 5, "EVIL_FLAMES" to 5, "PETRIFYING_GAZE" to 5,
                "IRON_BULL_RUSH" to 5, "ELECTRIC_LASH" to 5, "INFERNO" to 4, "DOOMSPHERE" to 4, "ABYSSAL_DRAIN" to 4, "BRONZE_BULL_RUSH" to 4,
                "SLIME_SPRAY" to 4, "DUST_CLOUD" to 4, "SANDSTORM" to 4, "FIREBALL_ASSAULT" to 3, "DREADFOWL_STRIKE" to 3,
            )
        assertEquals(expected.toSortedMap(), SummoningSpecialMoves.MAX_HITS.entries.associate { it.key.name.removeSuffix("_SCROLL") to it.value / 10 }.toSortedMap())
    }

    @Test
    fun `the phoenix's rebirth hurts more the more it had lost, twelve at most`() {
        assertEquals(0.0, SummoningSpecialMoves.rebirthMaxHit(0))
        assertEquals(50.0, SummoningSpecialMoves.rebirthMaxHit(20))
        assertEquals(120.0, SummoningSpecialMoves.rebirthMaxHit(48))
        assertEquals(120.0, SummoningSpecialMoves.rebirthMaxHit(400))
    }

    @Test
    fun `the follower panel says what the special moves really do`() {
        SummoningSpecialMoves.MAX_HITS.forEach { (scroll, ledger) ->
            val text = SummoningSpecialMoveText[scroll]!!.description
            assertTrue(Regex("\\b${ledger / 10}\\b").containsMatchIn(text), "${scroll.name}: '$text' does not say ${ledger / 10}")
        }
        // Nothing left on the 2011 life-point scale (ten times ours).
        SummoningScrollData.values().mapNotNull { SummoningSpecialMoveText[it] }.forEach {
            assertFalse(Regex("\\d{2,} (damage|life points)").findAll(it.description).any { m -> m.value.takeWhile(Char::isDigit).toInt() > 12 }, it.description)
        }
        assertEquals("Heals up to 8% of your life points", SummoningSpecialMoveText[SummoningScrollData.HEALING_AURA_SCROLL]!!.description)
    }

    @Test
    fun `beasts of burden carry what he decided and lose nothing that is in them already`() {
        val expected =
            mapOf(
                SummoningPouchData.THORNY_SNAIL to 3, SummoningPouchData.SPIRIT_KALPHITE to 6, SummoningPouchData.BULL_ANT to 7,
                SummoningPouchData.SPIRIT_TERRORBIRD to 10, SummoningPouchData.ABYSSAL_PARASITE to 7, SummoningPouchData.ABYSSAL_LURKER to 12,
                SummoningPouchData.WAR_TORTOISE to 14, SummoningPouchData.ABYSSAL_TITAN to 20, SummoningPouchData.PACK_YAK to 20,
            )
        assertEquals(expected, expected.keys.associateWith { BeastOfBurden.storageFor(it)!!.slots })
        // The size of the saved containers before the nerf: smaller would lose items or break a login.
        val saved =
            mapOf(SummoningPouchData.BULL_ANT to 9, SummoningPouchData.SPIRIT_TERRORBIRD to 12, SummoningPouchData.WAR_TORTOISE to 18, SummoningPouchData.PACK_YAK to 30)
        assertEquals(saved, saved.keys.associateWith { BeastOfBurden.storageFor(it)!!.key.capacity })
        // A burden trinket carries as much as the familiar it is named after.
        val twins =
            mapOf(
                BurdenTrinkets.Tier.KALPHITE to SummoningPouchData.SPIRIT_KALPHITE, BurdenTrinkets.Tier.BULL_ANT to SummoningPouchData.BULL_ANT,
                BurdenTrinkets.Tier.TERRORBIRD to SummoningPouchData.SPIRIT_TERRORBIRD, BurdenTrinkets.Tier.TORTOISE to SummoningPouchData.WAR_TORTOISE,
                BurdenTrinkets.Tier.PACK_YAK to SummoningPouchData.PACK_YAK,
            )
        twins.forEach { (tier, pouch) -> assertEquals(BeastOfBurden.storageFor(pouch)!!.slots, tier.slots, tier.name) }
    }

    @Test
    fun `soul split heals five percent on players and twenty percent on monsters without losing the remainder`() {
        val attacker = mockk<Player>(relaxed = true)
        every { attacker.attr } returns AttributeMap()
        val player = mockk<Player>(relaxed = true)
        val monster = mockk<Npc>(relaxed = true)
        assertEquals(5, (1..20).sumOf { AncientCurses.soulSplitHeal(attacker, player, 5) })
        assertEquals(20, (1..20).sumOf { AncientCurses.soulSplitHeal(attacker, monster, 5) })
        assertEquals(listOf(0, 0, 0, 0, 1), (1..5).map { AncientCurses.soulSplitHeal(attacker, monster, 1) })
        assertEquals(0, AncientCurses.soulSplitHeal(attacker, player, 0))
    }

    @Test
    fun `famine costs a third of the special points, healing aura heals eight percent`() {
        assertEquals(20, SummoningScrollData.FAMINE_SCROLL.specialPoints)
        assertEquals(8, Math.ceil(99 * SummoningSpecialMoves.HEALING_AURA_SHARE).toInt())
    }

    /** The guide is what the wiki and the server guide are written from. */
    @Test
    fun `the summoning guide has the figures of the code`() {
        val guide = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "docs/guides/SUMMONING.md") }.first { it.isFile }.readText()
        val rows =
            guide.lines().filter { it.startsWith("| ") }.map { line -> line.trim('|').split("|").map { it.trim() } }.groupBy { it.first() }

        fun name(pouch: SummoningPouchData) = if (pouch == SummoningPouchData.SPIRIT_TZ_KIH) "Spirit Tz-Kih" else pouch.name.split("_").joinToString(" ") { it.lowercase() }.replaceFirstChar { it.uppercase() }
        fighters.forEach {
            val row = rows[name(it.pouch)]?.first() ?: error("${it.pouch} is not in the guide")
            val players = if (FamiliarCombat.drainsPrayer(it.pouch)) "${it.maxHitPlayers / 10} Prayer" else "${it.maxHitPlayers / 10}"
            val hits = if (BeastOfBurden.storageFor(it.pouch)?.withdrawOnly == false) listOf("never attacks", "never attacks") else listOf("${it.maxHit / 10}", players)
            assertEquals(listOf("${it.pouch.level}", "${it.hitpoints / 10}") + hits, listOf(row[1], row[3], row[5], row[6]), it.pouch.name)
        }
        SummoningScrollData.values().forEach { scroll ->
            val text = SummoningSpecialMoveText[scroll]!!
            assertTrue("| ${text.move} |" in guide && "| ${scroll.specialPoints} | ${text.description}" in guide, "${text.move}: '${text.description}' is not in the guide")
        }
        BarrowsPets.Brother.values().forEach { assertTrue("| ${it.petName} | ${it.maxHit} | ${it.maxHitPlayers} |" in guide, it.petName) }
        val combatRows =
            guide.substringAfter("### Battle pet combat stats").substringBefore("\n## ")
                .lineSequence().filter { it.startsWith("| ") }.drop(2)
                .map { line -> line.trim('|').split('|').map(String::trim) }.toList()
        assertEquals(FightingPet.ALL.map { it.petName }.sorted(), combatRows.map { it.first() }.sorted())
        for (row in combatRows) {
            val pet = FightingPet.named(row.first())!!
            val stats = pet.stats
            val (skill, level) = when (pet.style) {
                gg.rsmod.game.model.combat.StyleType.MAGIC -> "Magic" to stats.magic
                gg.rsmod.game.model.combat.StyleType.RANGED -> "Ranged" to stats.ranged
                else -> "Attack" to stats.attack
            }
            val numbers = listOf(level, stats.accuracy, stats.defence, stats.defenceStab, stats.defenceSlash, stats.defenceCrush, stats.defenceMagic, stats.defenceRanged)
            assertEquals(listOf(skill) + numbers.map(Int::toString), row.drop(1), pet.petName)
        }
    }
}
