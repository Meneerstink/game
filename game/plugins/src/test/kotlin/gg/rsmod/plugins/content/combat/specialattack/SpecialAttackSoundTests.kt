package gg.rsmod.plugins.content.combat.specialattack

import com.displee.cache.CacheLibrary
import gg.rsmod.plugins.api.cfg.Sfx
import java.io.File
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A12 (owner 2026-10-10 "dark bow spec maakt geen geluid"), ROOT_CAUSES class "a bulk port of a donor handler copies its
 * numbers and graphics but drops its sound calls": every special attack must be audible.
 *
 * Class rule, over EVERY `SpecialAttacks.register` / `registerInstant` block in every plugin script: the block sends a server
 * sound (playSound / soundToBystanders / AreaSound), or its animation carries a frame sound in the 667 cache (decoded here
 * from the production cache, so the client plays it itself), or it delegates to a function that sends one. The only
 * exceptions are the specials of BUGLIJST item N3 (still silent, open); that list may only shrink - an N3 entry that gets a
 * sound must be removed here, and a new silent special fails this test.
 */
class SpecialAttackSoundTests {
    private val sourceRoot = File("src/main/kotlin")
    private val productionCache = "../../data/cache"

    private val soundCall = Regex("""playSound\(|soundToBystanders\(|AreaSound\(""")

    private data class Block(
        val file: String,
        val text: String,
    ) {
        val header get() = text.lineSequence().take(2).joinToString(" ").replace(Regex("\\s+"), " ").take(120)
    }

    private sealed class Exemption(
        val file: String,
        val marker: String,
    ) {
        /** The animation's own cache frame sound makes the special audible (checked against the production cache). */
        class FrameSound(file: String, marker: String, val animation: Int) : Exemption(file, marker)

        /**
         * N3 (2026-10-23): the block's graphic plays a sequence with a frame sound (the client plays it with the spotanim), checked in
         * the production cache for every one of [graphics].
         */
        class GraphicSound(file: String, marker: String, vararg val graphics: Int) : Exemption(file, marker)

        /** The block delegates to code in [sourceFile] that contains [soundText]. */
        class Delegated(file: String, marker: String, val sourceFile: String, val soundText: String) : Exemption(file, marker)

        /** BUGLIJST N3 (open, 2026-10-14): no server sound and a silent animation - a separate item, not part of A12. */
        class OpenN3(file: String, marker: String) : Exemption(file, marker)
    }

    private val exemptions =
        listOf(
            Exemption.FrameSound("dragon_claws.plugin.kts", "Items.DRAGON_CLAWS)", 10961),
            Exemption.FrameSound("melee_specials.plugin.kts", "Items.DRAGON_SCIMITAR,", 12031),
            Exemption.FrameSound("instant_specials.plugin.kts", "Items.DRAGON_PICKAXE,", 12031),
            Exemption.FrameSound("melee_specials.plugin.kts", "Items.DRAGON_2H_SWORD)", 3157),
            Exemption.Delegated(
                "granite_maul.plugin.kts",
                "GraniteMaul.smash(",
                "gg/rsmod/plugins/content/items/osrs/GraniteMaul.kt",
                "playSound(Sfx.QUICKSMASH)",
            ),
            // N3 2026-10-23: these were listed silent, but their own cache data plays the sound - Shove: graphic 253's sequence 2039
            // (synth 5274); Noxious halberd: the special sequence' OSRS frame sounds; Power of Death: graphic 2319
            // (Staff of light, vorbis 7237) and the OSRS graphic 2982 (same sound, PowerOfDeathSoundTool tx-20261023-134211). Eclipse atlatl left the list 18-12 (ECLIPSE-SPECIAL-GELUID: playSound 2699).
            Exemption.GraphicSound("melee_specials.plugin.kts", "animate(1064", 253),
            Exemption.FrameSound("noxious_halberd.plugin.kts", "Items.NOXIOUS_HALBERD", 15463),
            Exemption.GraphicSound("staff_of_the_dead.plugin.kts", "StaffOfTheDead.POWER_OF_DEATH_ENERGY", 2319, 2982),
            // CoX 16-11: Shield Bash (Dinh's bulwark) - no sound in the Wiki 'List of sound IDs', the imported OSRS sequence 7511 is
            // silent (SeqSoundProbeTool SEQ_17695 SILENT). Open until an OSRS source is found (dossier COX.txt).
            Exemption.OpenN3("cox_weapon_specials.plugin.kts", "SpecialAttacks.register(50, bulwark"),
            // PROJECT48 DMM-ITEMS 23-11: Soulflame horn Entice - OSRS seq SOULFLAME_HORN_BLOW_03 12158 (local 17924, cfg/dmm2/ids.tsv)
            // carries YAMA_SOULFLAME_HORN_WHOOSH_01 + _FIRE_01 as frame sounds; the buff sound goes to each enticed player (SoulflameHorn).
            Exemption.FrameSound("soulflame_horn.plugin.kts", "SoulflameHorn.use(player)", 17924),
            // OSRS-ONTBREKEND-2012/03 Eye of Ayak Soul Rend: OSRS seq 12394 (local 17983, batch ayak-fx) carries its own frame sounds.
            Exemption.FrameSound("eye_of_ayak.plugin.kts", "PoweredStaves.SOUL_REND_ENERGY, OsrsRaidUpgrades.EYE_OF_AYAK", 17983),
            // SPELER-20261226-3 hand cannon Aimed Shot: 667 sequence 12174 (HandCannon.SPECIAL_ANIMATION) carries the shot (synth 7182) as frame sound.
            Exemption.FrameSound("hand_cannon.plugin.kts", "Items.HAND_CANNON)", 12174),
            // PROJECT48 Zorya's tome (GPT-B, live 23-11): the special is cast by ZoryaSpell.fire(special = true), which plays the
            // OSRS special sound (OSRS synth 12661 via cfg/dmm2/ids.tsv) to the caster and bystanders.
            Exemption.Delegated(
                "archive_weapons.plugin.kts",
                "ZoryaTome.SPECIAL_ENERGY",
                "gg/rsmod/plugins/content/combat/strategy/ZoryaSpell.kt",
                "player.playSound(sound)",
            ),
        )

    /** Every registration block in every plugin script, cut at the next registration in the same file. */
    private fun blocks(): List<Block> {
        val start = Regex("""SpecialAttacks\.register(Instant)?\(""")
        return sourceRoot.walkTopDown().filter { it.isFile && it.name.endsWith(".plugin.kts") }.flatMap { file ->
            val text = file.readText()
            val starts = start.findAll(text).map { it.range.first }.toList()
            starts.mapIndexed { i, s -> Block(file.name, text.substring(s, starts.getOrElse(i + 1) { text.length })) }
        }.toList()
    }

    private fun exemptionFor(block: Block) = exemptions.firstOrNull { it.file == block.file && it.marker in block.text }

    @Test
    fun `every special attack sends a sound, has an audible animation or is an open N3 entry`() {
        val all = blocks()
        assertTrue(all.size >= 40, "expected every special registration, found ${all.size}")
        val silent = all.filter { !soundCall.containsMatchIn(it.text) && exemptionFor(it) == null }
        assertTrue(silent.isEmpty(), "${silent.size} special attacks make no sound: ${silent.map { "${it.file}: ${it.header}" }}")
    }

    @Test
    fun `every exemption still matches a silent special - fixed N3 entries are removed from the list`() {
        val all = blocks()
        val stale =
            exemptions.filter { ex ->
                val block = all.firstOrNull { it.file == ex.file && ex.marker in it.text }
                block == null || soundCall.containsMatchIn(block.text)
            }
        assertTrue(stale.isEmpty(), "stale exemptions (no block, or the block now sends a sound): ${stale.map { "${it.file} ${it.marker}" }}")
    }

    @Test
    fun `exempted animations really carry a frame sound in the production cache and delegates really play one`() {
        val library = CacheLibrary(productionCache)
        try {
            val mute =
                exemptions.filterIsInstance<Exemption.FrameSound>().filter { ex ->
                    val data = library.data(20, ex.animation ushr 7, ex.animation and 0x7F)
                    data == null || frameSoundIds(data).isEmpty()
                }
            assertTrue(mute.isEmpty(), "animations without a frame sound: ${mute.map { "${it.file} ${it.animation}" }}")
            val muteGraphics =
                exemptions.filterIsInstance<Exemption.GraphicSound>().flatMap { ex -> ex.graphics.map { ex to it } }.filter { (_, graphic) ->
                    val seq = library.data(21, graphic ushr 8, graphic and 0xFF)?.let { spotSequence(it) } ?: -1
                    val data = if (seq >= 0) library.data(20, seq ushr 7, seq and 0x7F) else null
                    data == null || frameSoundIds(data).isEmpty()
                }
            assertTrue(muteGraphics.isEmpty(), "graphics without a frame sound: ${muteGraphics.map { "${it.first.file} ${it.second}" }}")
        } finally {
            library.close()
        }
        exemptions.filterIsInstance<Exemption.Delegated>().forEach { ex ->
            assertTrue(ex.soundText in File(sourceRoot, ex.sourceFile).readText(), "${ex.sourceFile} no longer contains ${ex.soundText}")
        }
    }

    // ---- Dark bow (A12): OSRS Wiki "Dark bow" sound table + Void DarkBow.kt structure ----

    private val darkBow: String
        get() {
            val script = File(sourceRoot, "gg/rsmod/plugins/content/combat/specialattack/weapons/ranged_specials.plugin.kts").readText()
            val start = script.indexOf("SpecialAttacks.register(55, *DARK_BOWS)")
            assertTrue(start >= 0, "dark bow registration missing")
            return script.substring(start, script.indexOf("SpecialAttacks.register(", start + 10))
        }

    @Test
    fun `dark bow sound ids are the OSRS Wiki ones`() {
        assertEquals(3733, Sfx.DARKBOW_DRAGON_ATTACK) // Descent of Dragons launch
        assertEquals(3736, Sfx.DARKBOW_SHADOW_ATTACK) // Descent of Darkness launch
        assertEquals(3737, Sfx.DARKBOW_SHADOW_IMPACT) // impact of both specials
    }

    @Test
    fun `the dark bow special launches with the dragon or darkness sound, only after the two-arrow check`() {
        val block = darkBow
        val pick = "if (dragon) Sfx.DARKBOW_DRAGON_ATTACK else Sfx.DARKBOW_SHADOW_ATTACK"
        assertTrue(pick in block, "launch sound must pick 3733 (dragon arrows) / 3736 (other arrows)")
        val failed = block.indexOf("specialFailed()")
        assertTrue(failed >= 0 && block.indexOf(pick) > failed, "a failed special (fewer than 2 arrows) must stay silent")
        assertTrue("player.playSound(launch)" in block && "player.soundToBystanders(launch)" in block, "shooter + bystanders hear the launch")
        assertTrue("DARKBOW_DOUBLEFIRE" !in block, "3731 doublefire is the NORMAL attack sound (OSRS Wiki), not the special")
    }

    @Test
    fun `every dark bow special arrow plays the impact sound when it lands`() {
        val block = darkBow
        val shot = block.substringAfter("rangedShot(").substringBefore("victim.graphic(impact")
        assertTrue("onHit = { impactSound() }" in shot, "the impact sound runs in rangedShot's onHit (at landing), once per arrow")
        val impact = block.substringAfter("val impactSound = {").substringBefore("\n    }")
        assertTrue("player.playSound(Sfx.DARKBOW_SHADOW_IMPACT)" in impact, "shooter hears 3737")
        assertTrue("AreaSound(" in impact && "victim.tile" in impact && "Sfx.DARKBOW_SHADOW_IMPACT" in impact, "victim + bystanders hear 3737")
        assertTrue("excluded = player" in impact, "the shooter must not hear the impact twice")
    }

    /** The sequence of a 667 spotanim (opcode 2 after the model opcode 1), or -1. */
    private fun spotSequence(bytes: ByteArray): Int {
        val buf = ByteBuffer.wrap(bytes)
        while (buf.hasRemaining()) {
            when (buf.get().toInt() and 0xFF) {
                1 -> buf.short
                2 -> return buf.short.toInt() and 0xFFFF
                else -> return -1
            }
        }
        return -1
    }

    /** Opcode 13 of the 667 sequence definition: per-frame sound effects (same decode as SeqEmbeddedSoundProbeTests). */
    private fun frameSoundIds(bytes: ByteArray): List<Int> {
        val buf = ByteBuffer.wrap(bytes)
        val sounds = mutableListOf<Int>()
        fun u8() = buf.get().toInt() and 0xFF
        fun u16() = buf.short.toInt() and 0xFFFF
        fun u24() = (u8() shl 16) or (u8() shl 8) or u8()
        while (buf.hasRemaining()) {
            when (val op = u8()) {
                0 -> return sounds
                1 -> {
                    val frames = u16()
                    repeat(3 * frames) { u16() } // frame ids, then the two delay/frame tables
                }
                2 -> u16()
                3 -> repeat(u8()) { u8() }
                4, 14, 15, 16, 18 -> {}
                5, 8, 9, 10, 11, 17 -> u8()
                6, 7 -> u16()
                12 -> {
                    val n = u8()
                    repeat(2 * n) { u16() }
                }
                13 ->
                    repeat(u16()) {
                        val size = u8()
                        if (size > 0) {
                            sounds += u24() shr 8
                            repeat(size - 1) { u16() }
                        }
                    }
                19 -> {
                    u8()
                    u8()
                }
                20 -> {
                    u8()
                    u16()
                    u16()
                }
                249 ->
                    repeat(u8()) {
                        val string = u8() == 1
                        u24()
                        if (string) while (buf.get().toInt() != 0) {} else buf.int
                    }
                else -> error("unknown seq opcode $op")
            }
        }
        return sounds
    }
}
