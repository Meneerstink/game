package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR
import gg.rsmod.plugins.content.inter.attack.AttackTab
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PhotoStudioTests {
    @Test
    fun `FOTOTOOL2-1812 the search never finds removed items`() {
        fun def(id: Int) = ItemDef(id).apply { equipSlot = EquipmentType.HEAD.id }
        assertTrue(PhotoStudio.findable(def(Items.RUNE_FULL_HELM), EquipmentType.HEAD))
        assertFalse(PhotoStudio.findable(def(Items.RUNE_FULL_HELM), EquipmentType.CHEST))
        assertFalse(PhotoStudio.findable(def(Items.PERNIX_COWL), EquipmentType.HEAD))
        assertFalse(PhotoStudio.findable(def(Items.CORRUPT_DRAGON_MED_HELM), EquipmentType.HEAD))
    }

    @Test
    fun `his own combat level for a photo is only what is seen`() {
        val player = client()
        every { player.combatLevel } returns 126
        every { player.photoCombatLevel } returns 45
        assertEquals(45, gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.hudCombatLevel(player), "the HUD shows it")
        assertEquals(gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B111_PLUS, gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.of(player), "no rule reads it")
        every { player.photoCombatLevel } returns null
        assertEquals(126, gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.hudCombatLevel(player), "a new login has none")
    }

    @Test
    fun `twenty-two actors fit and removal clears placement and frees a slot`() {
        val scene = PhotoStudio.Scene(client())
        val cast = List(PhotoStudio.MAX_ACTORS + 1) { client() }
        cast.take(PhotoStudio.MAX_ACTORS).forEach { assertTrue(scene.add(it)) }
        assertFalse(scene.add(cast.last()))
        scene.placing = cast.first()

        PhotoStudio.remove(scene, cast.first())

        assertNull(scene.placing)
        verify(exactly = 1) { cast.first().handleLogout() }
        assertTrue(scene.add(cast.last()))
        assertEquals(PhotoStudio.MAX_ACTORS, scene.actors.size)
    }

    @Test
    fun `FOTOSTUDIO-DMM-DRUKTE every tier has cheap mid and high gear and 22 names`() {
        assertEquals(22, PhotoStudio.MAX_ACTORS)
        assertTrue(PhotoCrowd.NAMES.distinct().size >= PhotoStudio.MAX_ACTORS && PhotoCrowd.NAMES.all { PhotoStudio.cleanName(it) == it })
        PhotoCrowd.Tier.values().forEach { tier ->
            PhotoCrowd.Budget.values().forEach { budget -> assertTrue(PhotoCrowd.KITS.getValue(tier).getValue(budget).isNotEmpty(), "$tier $budget") }
        }
        assertEquals(listOf(1, 20, 42, 70, 99), PhotoCrowd.Tier.values().map { it.defence })
        val random = kotlin.random.Random(7)
        val tiers = List(500) { PhotoCrowd.pickTier("mix", random) }.toSet()
        assertEquals(PhotoCrowd.Tier.values().toSet(), tiers)
        assertSame(PhotoCrowd.Tier.VOID, PhotoCrowd.pickTier("void"))
        assertSame(PhotoCrowd.Budget.HIGH, PhotoCrowd.pickBudget("high"))
    }

    @Test
    fun `new actor retaliates by default and cannot save`() {
        val director = client()
        val actor = client()

        PhotoStudio.configureActor(actor, director)

        assertSame(director, PhotoStudio.ownerOf(actor))
        assertTrue(actor.attr[PHOTO_ACTOR_ATTR] == true)
        assertTrue(actor.attr[NEVER_SAVE_ATTR] == true)
        verify { actor.varps.setState(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 0) }
    }

    @Test
    fun `food uses displayed HP strictly below the threshold and respects delay`() {
        val actor = client()
        every { actor.skills.getMaxLevel(Skills.CONSTITUTION) } returns 99
        every { actor.getCurrentLifepoints() } returns 51
        assertFalse(PhotoStudio.shouldEat(actor))
        assertFalse(PhotoStudio.setEatBelow(actor, 100))
        assertTrue(PhotoStudio.setEatBelow(actor, 50))

        every { actor.getCurrentLifepoints() } returns 50
        assertFalse(PhotoStudio.shouldEat(actor))
        every { actor.getCurrentLifepoints() } returns 49
        assertTrue(PhotoStudio.shouldEat(actor))
        actor.timers[FOOD_DELAY] = 3
        assertFalse(PhotoStudio.shouldEat(actor))
        actor.timers.remove(FOOD_DELAY)
        assertTrue(PhotoStudio.setEatBelow(actor, 0))
        assertFalse(PhotoStudio.shouldEat(actor))
    }

    @Test
    fun `owner 18-12 a bot wears an Ankou Legendary Look with its skin and gets its own kits back`() {
        val actor = client()
        var appearance = gg.rsmod.game.model.Appearance.DEFAULT.copy(looks = intArrayOf(0, 10, 18, 26, 33, 36, 42), colors = IntArray(11))
        every { actor.appearance } answers { appearance }
        every { actor.appearance = any() } answers { appearance = firstArg() }

        PhotoStudio.setLegendaryLook(actor, 0)

        val toxic = gg.rsmod.game.model.LegendaryLooks.LOOKS[0]
        assertEquals(toxic.index, gg.rsmod.game.model.LegendaryLooks.lookOf(appearance.looks, false)?.index)
        assertEquals(toxic.skin, appearance.colors[5])
        PhotoStudio.setLegendaryLook(actor, -1)
        assertEquals(listOf(0, 10, 18, 26, 33, 36, 42), appearance.looks.toList())
    }

    @Test
    fun `FOTOTOOL2-1812 bot names are cleaned to 12 safe characters and every boss has a key`() {
        assertEquals("Zezima", PhotoStudio.cleanName("  Zezima  "))
        assertEquals("BadName", PhotoStudio.cleanName("Bad|<Name>"))
        assertEquals("Bad Name", PhotoStudio.cleanName("Bad <|> Name"))
        assertEquals("Abcdefghijkl", PhotoStudio.cleanName("Abcdefghijklmnop"))
        assertNull(PhotoStudio.cleanName("|||"))
        assertNull(PhotoStudio.cleanName("1234"))
        assertEquals(PhotoBosses.ALL.size, PhotoBosses.ALL.map { it.key }.distinct().size)
        assertTrue(PhotoBosses.ALL.map { it.key }.containsAll(listOf("bandos", "armadyl", "saradomin", "zamorak", "nex", "corp", "kq", "olm", "wardens")))
    }

    private fun client(): Client = mockk<Client>(relaxed = true).also { client ->
        every { client.attr } returns AttributeMap()
        every { client.timers } returns TimerMap()
        every { client.isOnline } returns true
        every { client.isAlive() } returns true
    }

    @Test
    fun `FOTOTOOL3-1912 the panel emotes are emote tab names with their own animation`() {
        val panelEmotes = listOf("YES", "NO", "BOW", "ANGRY", "THINK", "WAVE", "SHRUG", "CHEER", "BECKON", "LAUGH", "JUMP_FOR_JOY", "DANCE",
            "JIG", "SPIN", "HEADBANG", "CRY", "BLOW_KISS", "PANIC", "RASPBERRY", "CLAP", "SALUTE", "ZOMBIE_DANCE", "SCARED", "AIR_GUITAR",
            "DRAMATIC_POINT", "FAINT", "FREEZE")
        panelEmotes.forEach { assertTrue(PhotoStudio.emoteOf(it) != null, it) }
        assertEquals(gg.rsmod.plugins.content.inter.emotes.Emote.WAVE, PhotoStudio.emoteOf("wave"))
        assertNull(PhotoStudio.emoteOf("SKILLCAPE"))
        assertNull(PhotoStudio.emoteOf("nope"))
        assertNull(PhotoStudio.emoteOf(null))
    }

    @Test
    fun `FOTOTOOL4-2512 every formation keeps two empty tiles between all bots`() {
        for (shape in listOf("line", "rows", "circle", "wedge", "square")) for (count in 1..PhotoStudio.MAX_ACTORS) {
            val spots = PhotoStudio.formationOffsets(shape, count)
            assertEquals(count, spots.size, "$shape $count")
            for (i in spots.indices) for (j in 0 until i) {
                val gap = maxOf(Math.abs(spots[i].first - spots[j].first), Math.abs(spots[i].second - spots[j].second))
                assertTrue(gap >= PhotoStudio.SPACING, "$shape with $count bots: $i and $j are $gap apart")
            }
        }
    }

    @Test
    fun `FOTOTOOL4-2512 twenty-two bots fit around the director in the open with two empty tiles between them`() {
        val origin = gg.rsmod.game.model.Tile(3200, 3200, 0)
        val open = (-13..13).flatMap { x -> (-13..13).map { z -> origin.transform(x, z, 0) } }.sortedBy { it.getDistance(origin) }
        val spots = PhotoStudio.spaced(open, listOf(origin), PhotoStudio.MAX_ACTORS)
        assertEquals(PhotoStudio.MAX_ACTORS, spots.size)
        val all = spots + origin
        for (a in all) for (b in all) if (a != b) assertFalse(a.isWithinRadius(b, 2), "$a and $b")
    }

    @Test
    fun `FOTOTOOL4-2512 a photo bot casts its own spell and only a fighting familiar joins in`() {
        val director = client()
        val actor = client()
        val target = client()
        assertNull(PhotoStudio.spellFor(actor, target))
        PhotoStudio.configureActor(actor, director)
        assertNull(PhotoStudio.spellFor(actor, target))
        every { actor.world.definitions.get(VarbitDef::class.java, any()) } returns VarbitDef(0)
        PhotoStudio.setSpell(actor, "ICE_BARRAGE")
        assertEquals(gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.ICE_BARRAGE, PhotoStudio.spellFor(actor, target))
        PhotoStudio.setSpell(actor, "off")
        assertNull(PhotoStudio.spellFor(actor, target))
        assertTrue(PhotoStudio.SPELLS.none { it.name.startsWith("WEAK_") || it.name.startsWith("WARLOCK") })
        assertTrue(PhotoStudio.SPELLS.size > 40)

        assertTrue(PhotoStudio.fights(gg.rsmod.plugins.content.skills.summoning.SummoningPouchData.STEEL_TITAN.npc))
        assertFalse(PhotoStudio.fights(gg.rsmod.plugins.content.skills.summoning.SummoningPouchData.PACK_YAK.npc))
        assertFalse(PhotoStudio.fights(1))
    }

    @Test
    fun `FOTO-SCENES-2512 a skilling bot only works at the real thing`() {
        val willow = gg.rsmod.plugins.content.skills.woodcutting.TreeType.WILLOW.objectIds.first()
        val rock = gg.rsmod.plugins.content.skills.mining.RockType.objects.first()
        fun at(skill: PhotoSkills.Skill, id: Int, name: String, vararg options: String?) = PhotoSkills.animationsFor(skill, id, name, options.toList())
        assertTrue(at(PhotoSkills.Skill.WOODCUTTING, willow, "Willow", "Chop down", null).isNotEmpty())
        assertTrue(at(PhotoSkills.Skill.WOODCUTTING, 1, "Tree stump", "Chop down").isEmpty())
        assertTrue(at(PhotoSkills.Skill.MINING, rock, "Rocks", "Mine", "Prospect").isNotEmpty())
        assertTrue(at(PhotoSkills.Skill.MINING, 1, "Rocks", "Mine").isEmpty(), "no empty rocks")
        assertEquals(listOf(gg.rsmod.plugins.api.cfg.Anims.COOK_FIRE), at(PhotoSkills.Skill.COOKING, 2732, "Fire"))
        assertEquals(listOf(gg.rsmod.plugins.api.cfg.Anims.COOK_RANGE), at(PhotoSkills.Skill.COOKING, 114, "Range", "Cook-at"))
        assertEquals(listOf(gg.rsmod.plugins.api.cfg.Anims.SMITH_ANVIL), at(PhotoSkills.Skill.SMITHING, 2783, "Anvil", "Smith"))
        assertTrue(at(PhotoSkills.Skill.SMELTING, 2783, "Anvil", "Smith").isEmpty())
        PhotoSkills.Skill.values().filter { !it.needsSpot }.forEach { assertTrue(PhotoSkills.loose(it).isNotEmpty(), it.key) }
        PhotoSkills.Skill.values().forEach { assertSame(it, PhotoSkills.skill(it.key)) }
        assertNull(PhotoSkills.skill("off"))
    }

    @Test
    fun `FOTO-SCENES-2512 workers spread over the spots with empty tiles between them and never stand in the water`() {
        val origin = gg.rsmod.game.model.Tile(3200, 3200, 0)
        // Land south of z 3205, three fishing spots in the water along the edge.
        val open = (-13..13).flatMap { x -> (-13..4).map { z -> origin.transform(x, z, 0) } }.toSet()
        val spots = listOf(-6, 0, 6).map { PhotoSkills.Spot(origin.transform(it, 5, 0), 1, 1, listOf(621)) }
        val taken = mutableListOf(origin)
        val busy = mutableMapOf<gg.rsmod.game.model.Tile, Int>()
        repeat(3) {
            val place = PhotoSkills.place(spots, open, taken, busy, origin, PhotoStudio.SPACING)!!
            assertTrue(place.stand in open)
            assertEquals(1, place.stand.getDistance(place.spot.tile))
            assertTrue(taken.none { other -> other.isWithinRadius(place.stand, PhotoStudio.SPACING - 1) })
            taken += place.stand
            busy.merge(place.spot.tile, 1, Int::plus)
        }
        assertEquals(3, busy.size, "one worker per spot first")
        assertNull(PhotoSkills.place(spots, open, taken, busy, origin, PhotoStudio.SPACING), "every side is taken")
        // A tree of two by two tiles has eight sides.
        assertEquals(8, PhotoSkills.Spot(origin, 2, 2, listOf(867)).sides().distinct().size)
    }

    /** FOTO-SCENES2-2512: the scene file is checked as it goes live: every action, prayer, spell, animation and person in it exists. */
    @Test
    fun `every ready-made scene can start`() {
        val book = PhotoScenes.book(java.io.File("../../data/cfg/photo-scenes.txt"))
        assertTrue(book.scenes.size >= 30, "${book.scenes.size} scenes")
        assertEquals(book.scenes.size, book.scenes.map { it.key }.distinct().size)
        book.scenes.forEach { scene ->
            val key = scene.key
            assertTrue(key.matches(Regex("[a-z0-9]+")), key)
            assertTrue(scene.at != null || PhotoBosses.ALL.any { it.key == scene.boss }, "$key: a place")
            assertTrue(scene.cast.size in 1..PhotoStudio.MAX_ACTORS && scene.label.isNotBlank() && scene.text.isNotBlank(), key)
            assertTrue(scene.talk.isNotEmpty(), "$key: somebody talks")
            scene.talk.forEach { line ->
                assertTrue(line.bot in 0..scene.cast.size, "$key: line of bot ${line.bot}")
                if (line.bot > 0) assertEquals(line.text, PhotoDirector.clean(line.text), key)
                line.gesture?.takeIf { it.isNotEmpty() }?.let { assertTrue(PhotoStudio.emoteOf(it) != null, "$key: gesture $it") }
            }
            scene.cast.forEachIndexed { i, part ->
                val who = "$key bot ${i + 1}"
                assertTrue(maxOf(Math.abs(part.dx - scene.me.first), Math.abs(part.dz - scene.me.second)) <= 14, "$who is too far from the director")
                part["kit"]?.split(':')?.let { kit ->
                    assertTrue(kit[0] == "none" || PhotoCrowd.tier(kit[0]) != null, "$who tier ${kit[0]}")
                    kit.getOrNull(1)?.let { assertTrue(PhotoCrowd.budget(it) != null, "$who budget $it") }
                }
                part["spell"]?.let { name -> assertTrue(PhotoStudio.SPELLS.any { it.name == name }, "$who spell $name") }
                part["name"]?.let { assertEquals(it, PhotoStudio.cleanName(it), who) }
                part["wear"]?.split(',')?.map { it.trim() }?.filter { it.startsWith("@") }?.forEach { assertTrue(it.drop(1) in book.outfits, "$who outfit $it") }
                val order = part["do"]?.split(' ') ?: return@forEachIndexed
                when (order[0]) {
                    "fight" -> if (order[1].startsWith("#")) assertTrue(order[1].drop(1).toInt() in 1..scene.cast.size && order[1] != "#${i + 1}", who)
                    "skill" -> assertTrue(PhotoSkills.skill(order[1]) != null, "$who skill ${order[1]}")
                    "emote" -> order[1].split(',').forEach { assertTrue(PhotoStudio.emoteOf(it) != null, "$who emote $it") }
                    "fall" -> assertEquals(1, order.size, who)
                    "run", "path" -> assertTrue(order.size >= 5 && order.size % 2 == 1 && order.drop(1).all { it.toIntOrNull() != null }, "$who route $order")
                    "act" -> assertTrue(order[1] in PhotoDirector.ACTS, "$who act ${order[1]}")
                    "anim" -> assertTrue(order[1].toInt() > 0, who)
                    "walk" -> assertTrue(order.getOrNull(1)?.toIntOrNull() != 0, who)
                    else -> kotlin.test.fail("$who: unknown do ${order[0]}")
                }
            }
        }
        assertNull(book.scenes.firstOrNull { it.key == "nope" })
    }

    /** FOTO-ACTEREN-2612: no emote without a break, hands that fit the words, ammunition that fits the weapon. */
    @Test
    fun `the cast acts like people`() {
        val wave = gg.rsmod.plugins.content.inter.emotes.Emote.WAVE
        val clap = gg.rsmod.plugins.content.inter.emotes.Emote.CLAP
        repeat(20) { assertEquals(clap, PhotoActing.pick(listOf(wave, clap), wave)) }
        assertEquals(wave, PhotoActing.pick(listOf(wave), wave))
        assertTrue(PhotoActing.pauseAfter(wave) >= 6)
        assertEquals(gg.rsmod.plugins.content.inter.emotes.Emote.LAUGH, PhotoActing.gesture("they brought TORVA lol"))
        assertNull(PhotoActing.gesture("cabbages are safe right"))
        assertEquals(4740, PhotoActing.ammo(arrayOf(4740), 11212), "Karil's crossbow gets its own bolts")
        assertEquals(892, PhotoActing.ammo(arrayOf(882, 892), 892), "what fits stays")
        val line = PhotoScenes.parse(listOf("[a]", "at=1 1", "bot=0 0", "say=0 1 told you {LAUGH}", "say=1 1 hm {}", "say=2 1 gz")).scenes[0].talk
        assertEquals(listOf("told you", "hm", "gz"), line.map { it.text })
        assertEquals(listOf("LAUGH", "", null), line.map { it.gesture })
    }

    @Test
    fun `his own lines are read one by one and get time to be read`() {
        val lines = PhotoDirector.lines(listOf("2 Anyone selling a whip?", "1: no", "nonsense", "3", "99 too many", "3 <col=ff0000>red|"))
        assertEquals(listOf(2, 1, 3), lines.map { it.bot })
        assertEquals(listOf("Anyone selling a whip?", "no", "col=ff0000red"), lines.map { it.text })
        assertTrue(lines.zipWithNext().all { (a, b) -> b.second - a.second >= 2.4 })
    }

    @Test
    fun `a forced drop tells everybody but gives nothing`() {
        val winner = client().also { every { it.username } returns "Hollow Pike" }
        val lines = PhotoDirector.dropMessages(client(), listOf(winner), "Elysian spirit shield", 1, lootShare = true, random = kotlin.random.Random(1))
        assertTrue(lines.all { it.bot == 0 }, "nobody else is there to cheer")
        assertTrue(lines[0].text.contains("Hollow Pike received a drop: Elysian spirit shield"))
        assertTrue(lines.any { it.text.contains("received: 1 Elysian spirit shield") })
        verify(exactly = 0) { winner.inventory }
    }

    @Test
    fun `FOTO-BETER-2612 a scene remembers skull, keys, spell and overhead next to the gear`() {
        val kept = mapOf("skull" to "red", "keys" to "3", "pray" to "7", "spell" to "ICE_BARRAGE", "specials" to "0", "casting" to "1", "pet" to "-1")
        val line = PhotoWardrobe.line("4151,-1,20", kept)
        assertEquals(listOf(4151, -1, 20) to kept, PhotoWardrobe.parse(line))
        assertEquals(listOf(4151, -1) to emptyMap(), PhotoWardrobe.parse("4151,-1"), "a line from before has only the gear")
        val attrs = AttributeMap()
        val actor = client().also { every { it.attr } returns attrs }
        every { actor.world.definitions.get(VarbitDef::class.java, any()) } returns VarbitDef(0)
        PhotoStudio.setSpell(actor, "ICE_BARRAGE")
        val now = PhotoStudio.extras(actor)
        assertEquals("ICE_BARRAGE", now["spell"])
        assertEquals("off", now["skull"])
        assertNull(now["pray"], "the scene's own overhead stays when he chose none")
    }

    /** Owner 1-1-2027: one save button and a name; what stood in the old numbered slots stays. */
    @Test
    fun `saves go by name and the old slots stay in the list`() {
        val before = PhotoStudio.savesDir
        val dir = java.nio.file.Files.createTempDirectory("photosaves").toFile()
        try {
            PhotoStudio.savesDir = dir
            val bot = (0..10).joinToString("|") { "" } + "|Zezima|1,1,1\n"
            for (name in listOf("jan_d-set-My team 2", "jan_d-set-ape", "jan_d-1", "jan_d-bot10", "jan_d-scene-corp", "piet-set-Other")) java.io.File(dir, "$name.txt").writeText(bot)
            val saves = PhotoStudio.saves("Jan D")
            assertEquals(listOf("ape", "My team 2", "Old slot 1", "Zezima (old bot slot 10)"), saves.map { it.label })
            assertTrue(saves.none { ' ' in it.key || ':' in it.label })
            assertEquals("set-My+team+2", saves[1].key)
        } finally {
            PhotoStudio.savesDir = before
            dir.deleteRecursively()
        }
        assertEquals("My team-2", PhotoStudio.saveName("  ../My   team-2|: "))
        assertEquals("", PhotoStudio.saveName("../"))
    }
}
