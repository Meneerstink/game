package gg.rsmod.plugins.content.combat.audio

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.SynthSoundMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * RCV-005 NPC audio root cause: the shared NPC combat path had no audio data or dispatch, so only
 * npcs with a hand-written table or script made a sound. These tests prove the one shared table
 * (`data/cfg/npcs/combat-sounds.json`, generated from Void by `tools/npc-combat-sounds/generate.js`)
 * against the real rev-667 cache for every row, the Void dispatch rules for attack/defend/death, and
 * that no hand-written death block still plays a second sound for an npc the table covers.
 */
class NpcCombatAudioTests {
    private val tablePath = Paths.get("..", "..", "data", "cfg", "npcs", "combat-sounds.json").toFile()

    private fun loadReal() = NpcCombatAudio.load(tablePath)

    private fun loadRows(json: String) {
        val file = File.createTempFile("npc-combat-sounds", ".json").apply { deleteOnExit() }
        file.writeText(json)
        NpcCombatAudio.load(file)
    }

    /** PETS-AFVINKEN-3112: four battle pets fell with the human death sound (512), their own was registered after the creature rows were made. */
    @Test
    fun `what an npc registered itself wins from the row of its creature, whichever came first`() {
        val pet = 16071
        val other = 16073
        val creature = NpcCombatAudio.Row(name = "creature", attack = listOf(NpcCombatAudio.Sound(id = 511)), defend = 513, death = 512)
        loadRows("[]")
        try {
            NpcCombatAudio.creatureRowsForTest(mapOf(pet to creature, other to creature))
            NpcCombatAudio.register(NpcCombatAudio.Row(id = pet, name = "Crazy Gnome", death = 454))
            val row = assertNotNull(NpcCombatAudio.rowFor(pet))
            assertEquals(454, row.death, "his own")
            assertEquals(513, row.defend, "he has none: the creature's")
            assertEquals(listOf(511), row.attack.map { it.id })
            assertEquals(512, assertNotNull(NpcCombatAudio.rowFor(other)).death, "nothing registered")
        } finally {
            NpcCombatAudio.creatureRowsForTest(emptyMap())
            loadReal()
        }
    }

    @Test
    fun `every row names its 667 npc and every sound id exists in the synth sound index`() {
        assertTrue(loadReal() > 0)
        val failures = mutableListOf<String>()
        NpcCombatAudio.rows().forEach { row ->
            val def = definitions.getNullable(NpcDef::class.java, row.id)
            if (def == null || def.name != row.name) failures += "npc ${row.id} (${row.voidKey}): cache name '${def?.name}' != '${row.name}'"
            val ids = row.attack.map { it.id } + listOf(row.defend, row.death).filter { it >= 0 }
            ids.forEach { id ->
                val data = store.data(SYNTH_SOUNDS_INDEX, id, 0)
                if (data == null || data.isEmpty()) failures += "npc ${row.id} (${row.voidKey}): sound $id absent from the cache"
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun `creature and human fallback cues exist in the 667 sound cache`() {
        val ids = CreatureSounds.cues().flatMap { listOf(it.attack, it.hit, it.death) } +
            CreatureSounds.HUMAN_SWING.values + listOf(505, 506, 512, 513)
        val missing = ids.filter { it >= 0 }.distinct().filter { store.data(SYNTH_SOUNDS_INDEX, it, 0)?.isNotEmpty() != true }
        assertTrue(missing.isEmpty(), "Missing synth sounds: $missing")
    }

    @Test
    fun `table rows follow the Void dispatch rules`() {
        loadReal()
        val failures = mutableListOf<String>()
        NpcCombatAudio.rows().forEach { row ->
            row.attack.forEach { s ->
                if (s.on != "npc" && s.on != "target") failures += "${row.id}: on=${s.on}"
                if (s.radius !in 0..15) failures += "${row.id}: radius ${s.radius}"
                // Void Attack.kt: an attacker sound without a radius is Character.sound, a no-op for an npc.
                if (s.on == "npc" && s.radius <= 0) failures += "${row.id}: npc sound without radius"
            }
            if (row.attackBlocked != null && row.attack.isNotEmpty()) failures += "${row.id}: blocked row carries an attack sound"
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun `God Wars bodyguards and the King Black Dragon match Void`() {
        loadReal()
        // Void bandos.combat.toml: [sergeant_strongstack] goblin_defend/goblin_death, melee target_sound goblin_attack.
        NpcCombatAudio.rowFor(Npcs.SERGEANT_STRONGSTACK)!!.let {
            assertEquals(listOf(469 to "target"), it.attack.map { s -> s.id to s.on })
            assertEquals(472, it.defend)
            assertEquals(471, it.death)
        }
        // [sergeant_steelwill] magic target_sound sergeant_steelwill_attack (direct, not area);
        // death_sound sergeant_steelwill_death has no id in any Void sounds.toml, so none is sent.
        NpcCombatAudio.rowFor(Npcs.SERGEANT_STEELWILL)!!.let {
            assertEquals(listOf(Triple(3870, 0, "target")), it.attack.map { s -> Triple(s.id, s.radius, s.on) })
            assertEquals(3874, it.defend)
            assertEquals(-1, it.death)
        }
        // [king_black_dragon]: several attack sections with different sounds -> its script owns attack audio.
        NpcCombatAudio.rowFor(Npcs.KING_BLACK_DRAGON)!!.let {
            assertTrue(it.attack.isEmpty())
            assertNotNull(it.attackBlocked)
            assertEquals(410, it.defend)
            assertEquals(409, it.death)
        }
    }

    private class Fixture(npcId: Int) {
        val world = mockk<World>(relaxed = true)
        val npc = mockk<Npc>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        val sounds = mutableListOf<Int>()
        val areas = mutableListOf<AreaSound>()

        init {
            every { npc.id } returns npcId
            every { npc.world } returns world
            every { npc.attr } returns AttributeMap()
            every { npc.tile } returns Tile(3200, 3200, 0)
            every { player.world } returns world
            every { player.tile } returns Tile(3201, 3200, 0)
            every { world.spawn(any<AreaSound>()) } answers { areas += firstArg<AreaSound>() }
            every { player.write(*varargAll<Message> { m -> (m as? SynthSoundMessage)?.let { sounds += it.sound }; true }) } just Runs
        }
    }

    private val dispatchRows =
        """
        [
         {"id": 1, "attack": [{"id": 469, "radius": 0, "on": "target"}], "defend": 472, "death": 471},
         {"id": 2, "attack": [{"id": 3877, "radius": 10, "on": "npc"}], "defend": -1, "death": -1}
        ]
        """.trimIndent()

    @Test
    fun `attack sound reaches the player target once per tick`() {
        loadRows(dispatchRows)
        val f = Fixture(npcId = 1)
        every { f.world.currentCycle } returns 7
        NpcCombatAudio.onAttack(f.npc, f.player)
        NpcCombatAudio.onAttack(f.npc, f.player) // second hit of the same attack in the same tick
        assertEquals(listOf(469), f.sounds)

        every { f.world.currentCycle } returns 8
        NpcCombatAudio.onAttack(f.npc, f.player)
        assertEquals(listOf(469, 469), f.sounds)
    }

    @Test
    fun `an npc sound with a radius is an area sound at the npc`() {
        loadRows(dispatchRows)
        val f = Fixture(npcId = 2)
        NpcCombatAudio.onAttack(f.npc, f.player)
        assertEquals(1, f.areas.size)
        assertEquals(3877, f.areas[0].id)
        assertEquals(10, f.areas[0].radius)
        assertEquals(Tile(3200, 3200, 0), f.areas[0].tile)
        assertTrue(f.sounds.isEmpty())
    }

    @Test
    fun `defend reaches only an attacking player and death reaches the killer`() {
        loadRows(dispatchRows)
        val f = Fixture(npcId = 1)
        NpcCombatAudio.onDefend(f.player, f.npc)
        NpcCombatAudio.onDefend(mockk<Npc>(relaxed = true), f.npc) // npc attacker: Void Character.sound is a no-op
        NpcCombatAudio.onDeath(f.player, f.npc)
        assertEquals(listOf(472, 471), f.sounds)
        assertTrue(NpcCombatAudio.hasDeathSound(1))
        assertTrue(!NpcCombatAudio.hasDeathSound(2))
        assertNull(NpcCombatAudio.rowFor(3))
    }

    private fun combatDef(
        attack: Int,
        block: Int,
        death: List<Int>,
    ) = mockk<gg.rsmod.game.model.combat.NpcCombatDef>(relaxed = true).also {
        every { it.attackAnimation } returns attack
        every { it.blockAnimation } returns block
        every { it.deathAnimation } returns death
    }

    /**
     * BOSSES-BARROWS-GWD/21: Bree (6252) and Zakl'n Gritch (6206) shot silently (attack: []). Donor Zenyte godwars/npcs
     * Bree.java:31 SoundEffect(3841, 10, 0) and ZaklNGritch.java:26 SoundEffect(3874, 10, 0), sent at the npc with radius 10.
     * OSRS synths 3841/3874 differ from our 667 ones, so batch gwd-minion-attack-sfx imports them as 11127/11128.
     * Their attack animations (7009, 7033) carry no audible frame sound, so the table cue is not skipped.
     */
    @Test
    fun `bree and zakln gritch shoot with the Zenyte God Wars attack sounds`() {
        loadReal()
        assertEquals(listOf(Triple(11127, 10, "npc")), NpcCombatAudio.rowFor(6252)!!.attack.map { Triple(it.id, it.radius, it.on) })
        assertEquals(listOf(Triple(11128, 10, "npc")), NpcCombatAudio.rowFor(6206)!!.attack.map { Triple(it.id, it.radius, it.on) })
        listOf(7009, 7033).forEach { anim ->
            assertTrue(definitions.getNullable(AnimDef::class.java, anim)?.hasAudibleFrameSounds != true, "anim $anim has frame sounds")
        }
        val tool = File("../src/main/kotlin/gg/rsmod/game/tools/importer/OsrsFxImportTool.kt").readText()
        assertTrue("\"gwd-minion-attack-sfx\" to listOf(3841, 3874)" in tool)
    }

    /** BOSSES-BARROWS-GWD 21: Tstanon Karlak (greater demon, animation 64) had no row and swung silently. */
    @Test
    fun `tstanon karlak sounds like the greater demons`() {
        loadReal()
        val tstanon = NpcCombatAudio.rowFor(6204)!!
        val greater = NpcCombatAudio.rowFor(4698)!!
        assertEquals(greater.attack.map { it.id to it.on }, tstanon.attack.map { it.id to it.on })
        assertEquals(greater.defend, tstanon.defend)
        assertEquals(greater.death, tstanon.death)
    }

    /**
     * NPC-GELUID-GATEN (nachtrun 04-12): Kolodion's five forms (OSRS Wiki Kolodion: man, ogre, giant ice spider, large ghost,
     * black demon) block and die like that creature; his attack sound is the god spell's own impact sound (npc-attacks.json).
     * The Underground Pass demons sound like the greater demons (same rig, attack animation 64).
     */
    @Test
    fun `kolodion forms block and die like their creature and the underground pass demons like greater demons`() {
        loadReal()
        val creature = mapOf(15222 to 1, 15223 to 115, 15224 to 59, 15225 to 103, 15226 to 84, 907 to 1, 911 to 84)
        creature.forEach { (form, like) ->
            val row = NpcCombatAudio.rowFor(form)!!
            val ref = NpcCombatAudio.rowFor(like)!!
            assertEquals(ref.defend, row.defend, "defend of Kolodion $form")
            assertEquals(ref.death, row.death, "death of Kolodion $form")
            assertTrue(row.attack.isEmpty(), "Kolodion $form attacks with the god spell's impact sound only")
        }
        // RuneLite gameval SoundEffectID: DEMON_ATTACK, DEMON_HIT and DEMON_DEATH.
        listOf(Npcs.OTHAINIAN, Npcs.DOOMION, Npcs.HOLTHION).forEach { id ->
            val row = assertNotNull(NpcCombatAudio.rowFor(id), "combat sounds for npc $id")
            assertEquals(listOf(400 to "target"), row.attack.map { it.id to it.on }, "attack of npc $id")
            assertEquals(404, row.defend, "defend of npc $id")
            assertEquals(403, row.death, "death of npc $id")
        }
    }

    @Test
    fun `Kolodion's demon forms play the three god spell sounds on hit or splash`() {
        NpcAttacks.load(tablePath.resolveSibling("npc-attacks.json"))
        // RuneLite gameval SoundEffectID gives the separate impact and failed spell sounds.
        val spellSounds = mapOf(
            "saradomin_strike" to (listOf(1659) to listOf(1656)),
            "claws_of_guthix" to (listOf(1653) to listOf(1652)),
            "flames_of_zamorak" to (listOf(1655) to listOf(1654))
        )
        for (id in listOf(Npcs.KOLODION_911, 15226)) {
            val row = assertNotNull(NpcAttacks.rowFor(id), "god spell attacks for npc $id")
            assertEquals(spellSounds.keys, row.attacks.map { it.id }.toSet(), "spells of npc $id")
            for (attack in row.attacks) {
                val actual = attack.impactSounds.map { it.id } to attack.missSounds.map { it.id }
                assertEquals(spellSounds.getValue(attack.id), actual, "${attack.id} sounds for npc $id")
            }
        }
    }

    @Test
    fun `an npc id without a row takes the row of the same creature only when every row agrees`() {
        // Sound audit 2026-09-29: 40 Goblin ids, 57 Vyrewatch ids ... - the donors name only some versions of a creature.
        loadRows(
            """
            [
             {"id": 1, "name": "Goblin", "attack": [{"id": 469, "radius": 0, "on": "target"}], "defend": 472, "death": 471},
             {"id": 5, "name": "Goblin", "attack": [{"id": 469, "radius": 0, "on": "target"}], "defend": 472, "death": 471},
             {"id": 7, "name": "Guard", "attack": [{"id": 2500, "radius": 0, "on": "target"}], "defend": 513, "death": 512},
             {"id": 8, "name": "Guard", "attack": [{"id": 2501, "radius": 0, "on": "target"}], "defend": 513, "death": 512}
            ]
            """.trimIndent(),
        )
        val world = mockk<World>(relaxed = true)
        val goblin = combatDef(6184, 6183, listOf(6182))
        val guard = combatDef(390, 424, listOf(836))
        val names = mapOf(1 to "Goblin", 5 to "Goblin", 100 to "Goblin", 101 to "Goblin", 102 to "Hobgoblin", 103 to "Goblin", 7 to "Guard", 8 to "Guard", 200 to "Guard")
        every { world.plugins.allNpcCombatDefs() } returns
            mapOf(1 to goblin, 5 to goblin, 100 to goblin, 101 to combatDef(6184, 6183, listOf(9999)), 102 to goblin, 103 to goblin, 7 to guard, 8 to guard, 200 to guard)
        every { world.definitions.get(NpcDef::class.java, any()) } answers {
            val id = secondArg<Int>()
            mockk<NpcDef>(relaxed = true).also { every { it.name } returns names.getValue(id) }
        }
        // 103 has a hand-written death block with its own sound: the family gives it no second death sound.
        NpcCombatAudio.loadDeathByScript(File.createTempFile("death-scripts", ".json").apply { deleteOnExit(); writeText("""{"ids":[103]}""") })
        assertEquals(4, NpcCombatAudio.resolveFamilies(world))
        NpcCombatAudio.loadDeathByScript(File.createTempFile("death-scripts", ".json").apply { deleteOnExit(); writeText("""{"ids":[]}""") })
        assertEquals(472, NpcCombatAudio.rowFor(103)?.defend)
        assertEquals(-1, NpcCombatAudio.rowFor(103)?.death)
        assertEquals(472, NpcCombatAudio.rowFor(100)?.defend) // same name, same animations
        assertEquals(471, NpcCombatAudio.rowFor(100)?.death)
        assertEquals(listOf(469), NpcCombatAudio.rowFor(101)?.attack?.map { it.id }) // other animations: two agreeing Goblin donors
        assertNull(NpcCombatAudio.rowFor(102)) // other name, no family donor (the mock cache supplies no fallback sounds)
        // The Guard rows disagree on the attack sound: no guess for it, only the slots they share.
        NpcCombatAudio.rowFor(200)!!.let {
            assertTrue(it.attack.isEmpty())
            assertEquals(513, it.defend)
            assertEquals(512, it.death)
        }
    }

    @Test
    fun `creature audio fills an empty attack while keeping the existing hit and death sounds`() {
        loadRows("""[{"id":13990,"name":"Mountain troll","defend":849,"death":867},{"id":13991,"attack_blocked":"script"}]""")
        val f = Fixture(npcId = 13990)
        val def = combatDef(123, 124, listOf(125))
        every { f.world.plugins.allNpcCombatDefs() } returns (13990..13993).associateWith { def }
        every { f.world.plugins.hasNpcCombatPlugin(any()) } answers { firstArg<Int>() == 13992 }
        every { f.world.definitions.getNullable(AnimDef::class.java, any()) } returns null
        every { f.world.definitions.get(NpcDef::class.java, any()) } answers {
            val npcName = if (secondArg<Int>() == 13993) "Wolf" else "Mountain troll"
            mockk<NpcDef> { every { name } returns npcName }
        }
        every { f.world.soundExists(any()) } returns true
        NpcCombatAudio.resolveFamilies(f.world)
        val row = assertNotNull(NpcCombatAudio.rowFor(13990))
        assertEquals(listOf(861), row.attack.map { it.id })
        assertEquals(849, row.defend)
        assertEquals(867, row.death)
        assertTrue(NpcCombatAudio.rowFor(13991)!!.attack.isEmpty())
        assertTrue(NpcCombatAudio.rowFor(13992)!!.attack.isEmpty())
        assertEquals(911, NpcCombatAudio.rowFor(13993)?.death)
    }

    @Test
    fun `a radius-0 frame sound on an npc animation is sent to the player when the table has no cue`() {
        // The client plays a radius-0 frame sound only for the local player's own animation (rev-667 Static431).
        loadRows("[]")
        val f = Fixture(npcId = 34)
        val punch = mockk<AnimDef>(relaxed = true)
        every { punch.hasFrameSounds } returns true
        every { punch.hasAudibleFrameSounds } returns false
        every { punch.firstFrameSound } returns 4282
        every { f.world.definitions.getNullable(AnimDef::class.java, 422) } returns punch
        every { f.npc.combatDef } returns combatDef(422, 422, listOf(836))
        every { f.world.currentCycle } returns 3
        NpcCombatAudio.onAttack(f.npc, f.player, 422)
        NpcCombatAudio.onAttack(f.npc, f.player, 422) // once per tick
        NpcCombatAudio.onDefend(f.player, f.npc)
        assertEquals(listOf(4282, 4282), f.sounds)
    }

    @Test
    fun `death uses a silent frame cue for a 667 npc without a scripted death sound`() {
        loadRows("[]")
        val death = mockk<AnimDef> {
            every { hasFrameSounds } returns true
            every { hasAudibleFrameSounds } returns false
            every { firstFrameSound } returns 866
        }
        for (id in listOf(34, 14000)) {
            val f = Fixture(npcId = id)
            every { f.world.definitions.getNullable(AnimDef::class.java, 836) } returns death
            every { f.npc.combatDef } returns combatDef(422, 422, listOf(836))
            NpcCombatAudio.onDeath(f.player, f.npc)
            assertEquals(if (id < 14000) listOf(866) else emptyList(), f.sounds)
        }
    }

    private fun npcConst(name: String): Int? = runCatching { Npcs::class.java.getField(name).getInt(null) }.getOrNull()

    private fun resolve(
        text: String,
        expr: String,
        depth: Int = 0,
    ): List<Int>? {
        val e = expr.trim().removePrefix("*")
        if (depth > 6 || e.isEmpty()) return null
        if (e.contains('+')) return e.split('+').map { resolve(text, it, depth + 1) ?: return null }.flatten()
        e.toIntOrNull()?.let { return listOf(it) }
        if (e.startsWith("Npcs.")) return npcConst(e.removePrefix("Npcs."))?.let { listOf(it) }
        Regex("""^intArrayOf\(([\s\S]*)\)$""").find(e)?.let { m ->
            return m.groupValues[1].split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { resolve(text, it, depth + 1) ?: return null }.flatten()
        }
        if (Regex("^[A-Za-z_][A-Za-z0-9_]*$").matches(e)) {
            val decls = Regex("""\bva[lr] $e\s*=\s*(intArrayOf\([\s\S]*?\)|[^\n]+)""").findAll(text).toList()
            if (decls.size != 1) return null
            return resolve(text, decls[0].groupValues[1], depth + 1)
        }
        return null
    }

    @Test
    fun `no hand-written death block plays a second sound for an npc the shared table covers`() {
        loadReal()
        val content = File("src/main/kotlin/gg/rsmod/plugins/content")
        val block = Regex("""on_npc_(?:pre_)?death\(([^)]*)\)\s*\{([\s\S]*?)\n}""")
        val failures = mutableListOf<String>()
        content.walk().filter { it.isFile && it.name.endsWith(".kts") }.forEach { file ->
            val text = file.readText()
            block.findAll(text).forEach { m ->
                val body = m.groupValues[2]
                if (!body.contains("playSound(") || body.contains("hasDeathSound")) return@forEach
                val ids = resolve(text, m.groupValues[1].split(',').joinToString("+"))
                if (ids == null) {
                    failures += "${file.name}: unresolvable death block (${m.groupValues[1]}) plays a sound without NpcCombatAudio.hasDeathSound"
                } else {
                    val covered = ids.filter { NpcCombatAudio.hasDeathSound(it) }
                    if (covered.isNotEmpty()) failures += "${file.name}: death sound also played by the shared table for $covered"
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun `night run 26-12 - the gap file fills only empty sound slots`() {
        NpcCombatAudio.load(File("../../data/cfg/npcs/combat-sounds.json"))
        assertTrue(NpcCombatAudio.loadGaps(File("../../data/cfg/npcs/combat-sound-gaps.json")) > 200)
        val troll = NpcCombatAudio.rowFor(5521)!!
        assertEquals(listOf(861), troll.attack.map { it.id })
        assertEquals(849, troll.defend, "the table's own ice troll sound stays")
        assertEquals(866, troll.death)
        val archer = NpcCombatAudio.rowFor(7923)!!
        assertEquals(listOf(2700), archer.attack.map { it.id })
        assertEquals(923, archer.defend)
        assertEquals(922, archer.death)
        assertEquals(513, NpcCombatAudio.rowFor(1)!!.defend, "Man is untouched")
    }

    @Test
    fun `STILLE-MONSTERS-0101 - the monsters of the Catacombs sound as the same kind does elsewhere`() {
        NpcCombatAudio.load(File("../../data/cfg/npcs/combat-sounds.json"))
        NpcCombatAudio.loadGaps(File("../../data/cfg/npcs/combat-sound-gaps.json"))
        fun attack(id: Int) = NpcCombatAudio.rowFor(id)!!.attack.map { it.id }
        listOf(15438, 15439, 15440).forEach { assertEquals(attack(83), attack(it), "greater demon $it") }
        listOf(15444, 15445).forEach { assertEquals(attack(110), attack(it), "fire giant $it") }
        assertEquals(attack(49), attack(15449), "hellhound")
        assertEquals(attack(1604), attack(15472), "spectre")
        assertEquals(NpcCombatAudio.rowFor(116)!!.death, NpcCombatAudio.rowFor(15463)!!.death, "cyclops")
        assertEquals(NpcCombatAudio.rowFor(53)!!.death, NpcCombatAudio.rowFor(15467)!!.death, "red dragon")
    }

    companion object {
        private const val SYNTH_SOUNDS_INDEX = 4
        private val definitions = DefinitionSet()
        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            definitions.loadAll(store)
        }

        @AfterClass
        @JvmStatic
        fun closeCache() {
            store.close()
        }
    }
}
