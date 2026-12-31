package gg.rsmod.plugins.content.combat.attack

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.SpotAnimDef
import gg.rsmod.plugins.api.cfg.Npcs
import org.junit.AfterClass
import org.junit.BeforeClass
import java.nio.file.Files
import java.nio.file.Paths
import java.util.stream.Collectors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * RCV-005 shared npc attack model ([NpcAttacks], Void `Attack.kt` + `*.combat.toml`), proven against the real
 * rev-667 cache for every row, not against one boss.
 */
class NpcAttacksTests {
    @Test
    fun `every attack anim, gfx, projectile and sound id exists in the 667 cache`() {
        val failures = mutableListOf<String>()
        NpcAttacks.rows().forEach { row ->
            row.attacks.forEach { a ->
                val where = "npc ${row.id} (${row.voidKey}.${a.id})"
                listOf(a.anim, a.targetAnim, a.impactAnim).filter { it >= 0 }.forEach { id ->
                    if (definitions.getNullable(AnimDef::class.java, id) == null) failures += "$where: anim $id absent"
                }
                (a.gfx + a.targetGfx + a.impactGfx + a.missGfx).map { it.id }.forEach { id ->
                    if (definitions.getNullable(SpotAnimDef::class.java, id) == null) failures += "$where: gfx $id absent"
                }
                a.projectiles.filter { it.id >= 0 }.forEach { p ->
                    if (definitions.getNullable(SpotAnimDef::class.java, p.id) == null) failures += "$where: projectile ${p.id} absent"
                }
                (a.sounds + a.targetSounds + a.impactSounds + a.missSounds).map { it.id }.forEach { id ->
                    val data = store.data(SYNTH_SOUNDS_INDEX, id, 0)
                    if (data == null || data.isEmpty()) failures += "$where: sound $id absent"
                }
            }
        }
        assertTrue(failures.isEmpty(), "${failures.size} missing ids:\n" + failures.joinToString("\n"))
    }

    @Test
    fun `frost dragon dragonfire freezes like the KBD ice breath and no other attack changes`() {
        val kbdIce = NpcAttacks.rows().single { it.combatDef == "king_black_dragon" }.attacks.single { it.id == "ice" }.freeze
        assertEquals(kbdIce, gg.rsmod.plugins.content.combat.formula.DragonfireTable.FROST_DRAGON_FREEZE_TICKS)
        var frostFreezing = 0
        var icyBreaths = 0
        NpcAttacks.rows().forEach { row ->
            row.attacks.forEach { a ->
                val frostFire = row.combatDef == "frost_dragon" && a.hits.any { it.offense == "dragonfire" }
                val icyBreath = a.hits.any { it.offense == "icy_breath" }
                // Wyvern icy breath: OSRS Wiki "Dragonfire" 6.6 seconds = 11 ticks (replaces the Void table value).
                val expected = if (icyBreath) 11 else if (frostFire) kbdIce else a.freeze
                if (frostFire) frostFreezing++
                if (icyBreath) icyBreaths++
                assertEquals(expected, NpcAttacks.freezeTicks(row.combatDef, a), "npc ${row.id} ${row.combatDef}.${a.id}")
            }
        }
        assertEquals(5 * 2, frostFreezing, "five frost dragon rows (51, 11633-11636) x breath_swipe + dragonfire_ranged")
        assertEquals(4, icyBreaths, "skeletal wyverns 3068-3071 ice_breath")
        val source = Paths.get("src", "main", "kotlin", "gg", "rsmod", "plugins", "content", "combat", "attack", "NpcAttacks.kt").toFile().readText()
        assertTrue("DragonfireTable.blocksFreeze(combatDef, DragonfireFormula.protectionOf(target))" in source)
        assertTrue("WyvernIcyBreath.blocksFreeze(target)" in source && "WyvernIcyBreath.maxHit(target, h.max / 10.0)" in source)
    }

    @Test
    fun `every row names its 667 npc`() {
        val failures =
            NpcAttacks.rows().mapNotNull { row ->
                val def = definitions.getNullable(NpcDef::class.java, row.id)
                if (def == null || def.name != row.name) "npc ${row.id} (${row.voidKey}): cache '${def?.name}' != '${row.name}'" else null
            }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun `Kalphite Queen attacks equal Void kalphite combat toml with the OSRS rules`() {
        val kq = assertNotNull(NpcAttacks.rowFor(Npcs.KALPHITE_QUEEN))
        val attacks = kq.attacks.associateBy { it.id }
        assertEquals(setOf("melee", "claws", "range", "magic"), attacks.keys)
        attacks.getValue("melee").let {
            assertEquals(6241, it.anim)
            assertEquals("stab" to 310, it.hits.single().let { h -> h.offense to h.max })
        }
        attacks.getValue("range").let {
            assertEquals(10, it.range)
            assertEquals(288, it.projectiles.single().id) // kaplhite_queen_spines
            // OSRS Wiki: "If there are players close to the person being targeted with this attack they will also be hit".
            assertEquals(Triple(null, 1, 1), Triple(it.multiTargetArea, it.multiTargetRadius, it.multiRadius))
            assertEquals(listOf("prayer" to 1), it.drains.map { d -> d.skill to d.max })
        }
        // OSRS Wiki: "Her Magic and Ranged attacks will always land as successful hits", both forms; magic "bounces from player to player".
        for (id in listOf(Npcs.KALPHITE_QUEEN, Npcs.KALPHITE_QUEEN_1160)) {
            NpcAttacks.rowFor(id)!!.attacks.forEach {
                assertEquals(it.id != "range" && it.id != "magic", it.hits.single().accuracyRoll, "$id ${it.id}")
                assertEquals(if (it.id == "magic") 1 else 0, it.chainRadius, "$id ${it.id}")
            }
        }
        attacks.getValue("magic").let {
            assertEquals(listOf(278), it.gfx.map { g -> g.id }) // lightning cast
            assertEquals(280, it.projectiles.single().id) // lightning travel
            assertEquals(listOf(281), it.impactGfx.map { g -> g.id }) // lightning impact
            assertEquals(16, it.sounds.single().radius)
        }
        assertEquals(10, NpcAttacks.rowFor(Npcs.KALPHITE_QUEEN)!!.attacks.maxOf { it.range })
    }

    @Test
    fun `hit delay converts client cycles to ticks like Void Hit kt`() {
        assertEquals(1, NpcAttacks.hitDelayTicks(0)) // Void 0 = this tick; earliest hit here is 1
        assertEquals(2, NpcAttacks.hitDelayTicks(30))
        assertEquals(3, NpcAttacks.hitDelayTicks(64))
        assertTrue(NpcAttacks.isMelee("typeless_crush"))
        assertFalse(NpcAttacks.isMelee("dragonfire"))
    }

    @Test
    fun `legacy generic post-attack poison placeholder is not used beside sourced attack impacts`() {
        val source = Paths.get("src", "main", "kotlin", "gg", "rsmod", "plugins", "content", "combat", "Combat.kt").toFile().readText()
        assertFalse(source.contains("random(10) < 4"), "unverified 40% poison/venom roll still present")
        assertTrue(source.contains("sourced attack-impact entry"), "the remaining legacy poison fields must stay explicitly gated")
        assertTrue(NpcAttacks.rows().flatMap { it.attacks }.any { it.poison > 0 }, "the sourced impact poison path must remain populated")
    }

    @Test
    fun `delayed shared attack impacts reject offline player targets`() {
        val source = Paths.get("src", "main", "kotlin", "gg", "rsmod", "plugins", "content", "combat", "attack", "NpcAttacks.kt").toFile().readText()
        assertTrue("if (target.isDead() || (target is Player && !target.isOnline)) return@queue" in source)
    }

    @Test
    fun `Kalphite Queen is no longer bound to the placeholder combat script`() {
        val binding =
            Paths.get("src", "main", "kotlin", "gg", "rsmod", "plugins", "content", "combat", "scripts", "combat_script_binding.plugin.kts")
        val text = String(Files.readAllBytes(binding))
        assertFalse(text.contains("on_npc_combat(*KalphiteQueenCombatScript.ids)"))
    }

    @Test
    fun `every attack condition in the table is ported or explicitly not ported yet`() {
        val sources =
            Files.walk(Paths.get("src", "main", "kotlin")).use { stream ->
                stream.filter { it.toString().endsWith(".kt") || it.toString().endsWith(".kts") }
                    .map { String(Files.readAllBytes(it)) }
                    .collect(Collectors.toList())
            }.joinToString("\n")
        val ported = Regex("""NpcAttacks\.condition\("([a-z_]+)"""").findAll(sources).map { it.groupValues[1] }.toSet()
        // Registered by no Void script, so Void's CombatApi.condition treats it as true.
        val voidUnregistered = setOf("no_attackers")
        // Void script conditions whose mechanics are not ported yet; their attacks are never selected.
        val notPortedYet =
            setOf(
                "has_food", "has_no_food", "has_druid_pouch", "has_no_druid_pouch", // Ghasts
                "weakened_nearby_monsters", // TzHaar healers
                "insulated", "not_insulated",
                "tormented_melee", "tormented_range", "tormented_magic", // TD script picks sections by name
            )
        val used = NpcAttacks.rows().flatMap { row -> row.attacks.map { it.condition } }.filter { it.isNotEmpty() }.toSet()
        val unaccounted = used - ported - voidUnregistered - notPortedYet
        assertTrue(unaccounted.isEmpty(), "attack conditions neither ported nor listed: $unaccounted")
    }

    @Test
    fun `bosses on the shared model are no longer bound to hand-written attack scripts`() {
        val root = Paths.get("src", "main", "kotlin", "gg", "rsmod", "plugins", "content")
        val binding = String(Files.readAllBytes(root.resolve(Paths.get("combat", "scripts", "combat_script_binding.plugin.kts"))))
        listOf(
            "KalphiteQueenCombatScript", "KingBlackDragonCombatScript", "DragonCombatScript", "DagannothKingsCombatScript",
            "ChaosElementalCombatScript", "MetalDragonCombatScript", "FrostDragonCombatScript", "SkeletalWyvernCombatScript",
            "SpinolypCombatScript", "AberrantSpectreCombatScript", "CockatriceCombatScript", "BansheeCombatScript", "BloodveldCombatScript",
        ).forEach { script -> assertFalse(binding.contains("on_npc_combat(*$script.ids)"), "$script is still bound") }
        val generals = String(Files.readAllBytes(root.resolve(Paths.get("areas", "godwars", "godwars_generals.plugin.kts"))))
        assertFalse(generals.contains("on_npc_combat("), "God Wars generals still bound to scripts")
    }

    @Test
    fun `attack animations are checked against each npc's rev-667 skeleton`() {
        var known = 0
        var total = 0
        val mismatches = mutableListOf<String>()
        NpcAttacks.rows().forEach { row ->
            row.attacks.filter { it.anim >= 0 }.forEach { a ->
                total++
                val npcSkeleton = AnimSkeletons.skeletonOfNpc(definitions, store, row.id)
                val animSkeleton = AnimSkeletons.skeletonOfAnim(definitions, store, a.anim)
                if (npcSkeleton >= 0 && animSkeleton >= 0) known++
                if (!AnimSkeletons.fits(definitions, store, row.id, a.anim)) {
                    mismatches += "${row.id} ${row.name} ${a.id}: anim ${a.anim} skeleton $animSkeleton != npc $npcSkeleton"
                }
            }
        }
        println("AnimSkeletons: $known/$total section anims with both skeletons known, ${mismatches.size} mismatches")
        mismatches.forEach { println("ANIM_MISMATCH $it") }
        assertTrue(known * 10 >= total * 9, "skeletons must be decodable for at least 90% of section anims ($known/$total)")
    }

    @Test
    fun `K'ril Tsutsaroth's 667 overrides animate his own skeleton`() {
        val kril = assertNotNull(NpcAttacks.rowFor(Npcs.KRIL_TSUTSAROTH))
        val wrong = kril.attacks.filter { !AnimSkeletons.fits(definitions, store, kril.id, it.anim) }.map { "${it.id}=${it.anim}" }
        assertTrue(wrong.isEmpty(), "K'ril attack anims not on his skeleton: $wrong")
        assertEquals(14963, kril.attacks.first { it.id == "melee" }.anim) // Novite KrilTsutsaroth.java:88
    }

    @Test
    fun `K'ril dies with the OSRS death animation on his own skeleton`() {
        // Matrix-4 CustomNPCs.java:84-93: K'ril 14961 -> OSRS 6949 GODWARS_ZAMORAK_DEATH (gameval AnimationID); 14964 is not in the 667 cache.
        val plugin = Paths.get("src", "main", "kotlin", "gg", "rsmod", "plugins", "content", "npcs", "definitions", "godwars", "kril_tsutsaroth.plugin.kts").toFile().readText()
        assertTrue(plugin.contains("death = 14961"), "K'ril definition uses death animation 14961")
        val skel = AnimSkeletons.skeletonOfAnim(definitions, store, 14961)
        assertTrue(skel != -1, "14961 is in the 667 cache")
        assertEquals(AnimSkeletons.skeletonOfNpc(definitions, store, Npcs.KRIL_TSUTSAROTH), skel, "14961 animates K'ril's 667 skeleton")
    }

    @Test
    fun `K'ril and Kree'arra hit like the OSRS Wiki`() {
        // OSRS Wiki K'ril Tsutsaroth: 2/3 melee, 1/3 magic; the slam replaces 1 in 9 melee hits (2/27) at 35-49; poisonous 16.
        val kril = assertNotNull(NpcAttacks.rowFor(Npcs.KRIL_TSUTSAROTH)).attacks.associateBy { it.id }
        val melee = listOf("melee", "melee_poison", "melee_slam", "melee_slam_poison").sumOf { kril.getValue(it).chance }
        val slam = kril.getValue("melee_slam").chance + kril.getValue("melee_slam_poison").chance
        val magic = kril.getValue("magic").chance
        assertEquals(9 * slam, melee, "slam = 1 in 9 melee attacks")
        assertEquals(2 * magic, melee, "melee 2/3, magic 1/3")
        listOf("melee_slam", "melee_slam_poison").forEach {
            assertEquals(350, kril.getValue(it).hits.single().min)
            assertEquals(490, kril.getValue(it).hits.single().max)
        }
        assertEquals(460, kril.getValue("melee").hits.single().max)
        assertEquals(300, kril.getValue("magic").hits.single().max)
        assertEquals(160, kril.getValue("melee_poison").poison) // tenths: starts at 16
        // OSRS Wiki Kree'arra: max hit 69 (Ranged), 21 (Magic), 25 (Melee).
        val kree = assertNotNull(NpcAttacks.rowFor(Npcs.KREEARRA)).attacks.associateBy { it.id }
        assertEquals(250, kree.getValue("melee").hits.single().max)
        assertEquals(690, kree.getValue("ranged").hits.single().max)
        assertEquals(210, kree.getValue("magic").hits.single().max)
    }

    @Test
    fun `Bree and Zakl'n Gritch play their GWD attack sound like Zenyte`() {
        // Zenyte godwars/npcs/Bree.java:31+39 SoundEffect(3841, 10, 0); ZaklNGritch.java:26+33 SoundEffect(3874, 10, 0).
        mapOf(6252 to 3841, 6206 to 3874).forEach { (npc, sound) ->
            val attack = assertNotNull(NpcAttacks.rowFor(npc)).attacks.single { it.id == "ranged" }
            val s = attack.sounds.single()
            assertEquals(sound, s.id, "npc $npc attack sound")
            assertEquals(10, s.radius, "npc $npc sound radius")
            assertEquals(0, s.delay, "npc $npc sound delay")
        }
    }

    @Test
    fun `npc definition clones inherit their base combat definition`() {
        assertEquals("frost_dragon", NpcAttacks.rowFor(Npcs.FROST_DRAGON)?.combatDef) // Void frost_dragon_5 clone, id 51
        assertEquals("tormented_demon", NpcAttacks.rowFor(8354)?.combatDef) // Void tormented_demon_range clone
    }

    @Test
    fun `Dagannoth Prime hits the players beside his target, Supreme those within three tiles`() {
        // OSRS Wiki "Dagannoth Prime": "hits in a 3x3 radius around his target"; "Dagannoth Supreme": "any player standing within the 6x6 area around his target".
        for ((id, radius) in mapOf(Npcs.DAGANNOTH_PRIME to 1, Npcs.DAGANNOTH_SUPREME to 3, Npcs.DAGANNOTH_REX to 0)) {
            assertEquals(radius to radius, NpcAttacks.rowFor(id)!!.attacks.single().let { it.multiTargetRadius to it.multiRadius }, "$id")
        }
    }

    @Test
    fun `Elvarg, spinolyps, wyverns, mithril dragons and Kree'arra attack as on the OSRS Wiki`() {
        fun attacks(id: Int) = NpcAttacks.rowFor(id)!!.attacks.associateBy { it.id }
        assertEquals(10, attacks(742).getValue("dragonfire").range, "Elvarg does not need to be within melee distance to use her dragonfire")
        // Mod Ash: "Both attacks roll the ranged accuracy against your ranged defence, but one deals magic damage and drains prayer".
        val spinolyp = attacks(2892)
        assertEquals(setOf("magic", "ranged"), spinolyp.keys)
        assertTrue(spinolyp.values.all { it.hits.single().defence == "range" })
        assertEquals(0 to 60, spinolyp.getValue("magic").poison to spinolyp.getValue("ranged").poison)
        assertEquals(listOf("prayer"), spinolyp.getValue("magic").drains.map { it.skill })
        assertEquals(7, attacks(3068).getValue("ice_breath").effectChanceProtected)
        // 60 % melee and 40 % magic beside it, else half ranged and half magic; a fifth of either becomes dragonfire.
        val mithril = NpcAttacks.rowFor(5363)!!.attacks
        fun share(near: Boolean) = mithril.filter { if (near) it.condition != "beyond_melee" else it.id != "melee" }.groupBy { it.id.removeSuffix("_far") }.mapValues { (_, v) -> v.sumOf { it.chance } }
        assertEquals(mapOf("melee" to 60, "dragonfire" to 8, "magic" to 32), share(near = true))
        assertEquals(mapOf("dragonfire" to 20, "magic" to 40, "range" to 40), share(near = false))
        assertEquals("untargeted", attacks(Npcs.KREEARRA).getValue("melee").condition)
    }

    @Test
    fun `Slayer monsters without the right equipment hit as on the OSRS Wiki`() {
        fun attacks(id: Int) = NpcAttacks.rowFor(id)!!.attacks.associateBy { it.id }
        fun sure(id: Int, section: String) = attacks(id).getValue(section).hits.single().let { if (it.accuracyRoll) -1 else it.max / 10 }
        assertEquals(6, sure(1612, "scream"), "banshee without earmuffs")
        assertEquals(16, sure(1624, "special"), "dust devil without a facemask always hits 16")
        assertEquals(11, sure(1620, "piercing_gaze"), "cockatrice without a mirror shield")
        assertEquals(14, sure(1604, "special"), "aberrant spectre without a nose peg always hits, also through protection prayers")
        assertEquals("damage", attacks(2850).getValue("disease").hits.single().offense, "fever spider without slayer gloves: 12.5% of the Hitpoints level")
        assertEquals("damage", attacks(4355).getValue("special").hits.single().offense, "cave horror without a witchwood icon: 10% of the Hitpoints level")
        assertTrue(attacks(1831).getValue("melee_poison").impactRegardless, "cave slimes poison regardless of whether they do damage")
        assertTrue(attacks(4527).values.all { it.range == 1 }, "a Suqah casts no spells out of melee range")
        assertEquals(listOf(6, 15, 8, 15), listOf("melee", "melee_uninsulated", "range", "range_uninsulated").map { attacks(3201).getValue(it).hits.single().max / 10 })
    }

    @Test
    fun `KBD breath effects as on the OSRS Wiki - 1 in 2 per landed breath, 1 in 8 with a shield or Protect from Magic`() {
        // OSRS Wiki "King Black Dragon/Strategies" (Mod Ash), TSPS-241 KingBlackDragon.plugin.js; every stat but Hitpoints drops by two.
        val kbd = NpcAttacks.rows().single { it.combatDef == "king_black_dragon" }.attacks.associateBy { it.id }
        assertEquals(mapOf("melee" to 30, "dragonfire" to 30, "toxic" to 10, "ice" to 10, "shock" to 10), kbd.mapValues { it.value.chance })
        assertEquals(80, kbd.getValue("toxic").poison) // poison(damage = 8, ...)
        listOf("toxic", "ice", "shock").forEach { assertEquals(2 to 8, kbd.getValue(it).let { a -> a.effectChance to a.effectChanceProtected }, it) }
        assertEquals(10, kbd.getValue("ice").freeze) // freeze(ticks = 10, ...)
        assertEquals(
            listOf("attack", "strength", "defence", "ranged", "magic", "prayer", "agility").associateWith { 2 },
            kbd.getValue("shock").drains.associate { it.skill to it.min },
        )
        assertTrue(kbd.getValue("shock").drains.all { it.chance == 1 && it.max == it.min })
        listOf("melee", "dragonfire").forEach { assertEquals(1, kbd.getValue(it).effectChance) }
        assertTrue(NpcAttacks.effectRolls(3) { 0 })
        assertFalse(NpcAttacks.effectRolls(3) { 1 })
        assertFalse(NpcAttacks.effectRolls(3) { 2 })
        assertTrue(NpcAttacks.effectRolls(1) { 2 })
    }

    companion object {
        private const val SYNTH_SOUNDS_INDEX = 4
        private val definitions = DefinitionSet()
        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun load() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            definitions.loadAll(store)
            val rows = NpcAttacks.load(Paths.get("..", "..", "data", "cfg", "npcs", "npc-attacks.json").toFile())
            assertTrue(rows > 1000, "the generated attack table must cover the Void roster")
        }

        @AfterClass
        @JvmStatic
        fun close() {
            store.close()
        }
    }
}
