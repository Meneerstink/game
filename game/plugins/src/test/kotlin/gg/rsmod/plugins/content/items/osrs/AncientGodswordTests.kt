package gg.rsmod.plugins.content.items.osrs

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.combine.CombinationData
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** OSRS-IMPORT batch "ancientgs" (tx-20260913-234640): Ancient godsword, hilt, creation and Blood Sacrifice against the wiki. */
class AncientGodswordTests {
    @Test
    fun `the godsword and hilt match the item pages`() {
        val root = ObjectMapper(YAMLFactory()).readTree(Paths.get("..", "..", "data", "cfg", "items.yml").toFile())
        val yml = root.filter { it.path("id").asInt() in Items.ANCIENT_GODSWORD..Items.ANCIENT_HILT_NOTED }.associateBy { it.path("id").asInt() }
        val eq = yml.getValue(Items.ANCIENT_GODSWORD).path("equipment")
        assertEquals(listOf(0, 132, 80), listOf("attack_stab", "attack_slash", "attack_crush").map { eq.path(it).asInt() })
        assertEquals(132, eq.path("melee_strength").asInt())
        assertEquals(8, eq.path("prayer").asInt())
        assertEquals(6, eq.path("attack_speed").asInt())
        assertEquals(5, eq.path("equip_type").asInt(), "two-handed")
        assertEquals(7, eq.path("weapon_type").asInt())
        assertEquals(mapOf(0 to 75), eq.path("skill_reqs").associate { it.path("skill").asInt() to it.path("level").asInt() })
        assertTrue(yml.getValue(Items.ANCIENT_HILT).path("equipment").isNull)
    }

    @Test
    fun `the hilt attaches to the godsword blade and dismantling gives it back`() {
        val combination = CombinationData.ANCIENT_GODSWORD
        assertEquals(setOf(Items.ANCIENT_HILT, Items.GODSWORD_BLADE), combination.items.toSet())
        assertEquals(Items.ANCIENT_GODSWORD, combination.resultItem)
        val dismantle = File("src/main/kotlin/gg/rsmod/plugins/content/items/godsword.plugin.kts").readText()
        assertTrue("Items.ANCIENT_GODSWORD to Items.ANCIENT_HILT" in dismantle)
    }

    @Test
    fun `Blood Sacrifice constants and heal caps follow the wiki`() {
        assertEquals(50, AncientGodsword.SPECIAL_ENERGY)
        assertEquals(2.0, AncientGodsword.SPECIAL_ACCURACY)
        assertEquals(8, AncientGodsword.MARK_TICKS)
        assertEquals(5, AncientGodsword.ESCAPE_DISTANCE)
        assertEquals(25, AncientGodsword.SACRIFICE_DAMAGE)
        assertEquals(25, AncientGodsword.heal(targetMaxHitpoints = 255, targetIsPlayer = false, dealt = 25), "NPC cap 25")
        assertEquals(14, AncientGodsword.heal(targetMaxHitpoints = 99, targetIsPlayer = false, dealt = 25), "floor(15% of 99) = 14, below the NPC cap")
        assertEquals(14, AncientGodsword.heal(targetMaxHitpoints = 99, targetIsPlayer = true, dealt = 25), "wiki: capped at 14 for players since max hitpoints is 99")
        assertEquals(10, AncientGodsword.heal(targetMaxHitpoints = 255, targetIsPlayer = false, dealt = 10), "wiki: only healed for the damage done by the sacrifice")
        assertEquals(14, AncientGodsword.heal(targetMaxHitpoints = 99, targetIsPlayer = true, dealt = 20), "damage done above 15% still heals at most 15%")
        assertEquals(0, AncientGodsword.heal(targetMaxHitpoints = 99, targetIsPlayer = true, dealt = 0))
        val script = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/ancient_godsword.plugin.kts").readText()
        assertTrue("SpecialAttacks.register(AncientGodsword.SPECIAL_ENERGY, Items.ANCIENT_GODSWORD)" in script)
        assertTrue("wait(AncientGodsword.MARK_TICKS)" in script && "if (!landHit) return@register" in script)
    }

    @Test
    fun `only the imported OSRS swing sound plays even when sacrifice hits a player`() {
        val script = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/ancient_godsword.plugin.kts").readText()
        assertEquals(1, Regex("\\.playSound\\(").findAll(script).count(), "one swing cue, no extra cue for attacker or player victim")
        assertTrue("player.playSound(gg.rsmod.plugins.content.items.osrs.OsrsSfx.GODWARS_GODSWORD_SPECIAL_ATTACK)" in script)
        assertTrue(script.indexOf(".playSound(") < script.indexOf("if (!landHit)"), "a miss still plays the special cue")
        assertTrue(".playSound(" !in script.substringAfter("wait(AncientGodsword.MARK_TICKS)"), "the delayed damage and heal stay silent")
    }

    /** DONATOR-WAPENS-CHECK/12: the sacrifice hit shows the OSRS blood streams (SpotanimID SPELL_BLOOD_SIPHON_IMPACT 2003) on the target. */
    @Test
    fun `the sacrifice shows the OSRS blood streams on the target for the Ancient godsword and the dogsword`() {
        assertEquals(3531, OsrsGfx.SPELL_BLOOD_SIPHON_IMPACT)
        for (name in listOf("ancient_godsword", "dogsword")) {
            val script = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/$name.plugin.kts").readText()
            val delayed = script.substringAfter("MARK_TICKS)")
            val gfx = delayed.indexOf("victim.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.SPELL_BLOOD_SIPHON_IMPACT)")
            assertTrue(gfx > 0 && gfx < delayed.indexOf("victim.hit("), "$name: blood streams after the escape check, with the sacrifice hit")
            assertTrue(delayed.indexOf("return@queue") < gfx, "$name: no blood streams when the target escaped")
        }
    }

    /** DONATOR-WAPENS-CHECK/13: a landed special tints the target red for exactly the 8 ticks of the mark; a miss does not. */
    @Test
    fun `the mark tints the target red for the length of the mark`() {
        assertEquals(Dogsword.MARK_TICKS, AncientGodsword.MARK_TICKS)
        assertEquals(240, AncientGodsword.MARK_TINT_CYCLES)
        assertEquals(0, AncientGodsword.MARK_TINT_HUE, "hue 0 = red")
        for (name in listOf("ancient_godsword", "dogsword")) {
            val script = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/$name.plugin.kts").readText()
            val tint = script.indexOf("AncientGodsword.markTint(victim)")
            assertTrue(tint > script.indexOf("if (!landHit) return@register"), "$name: tint only after a landed hit")
            assertTrue(tint < script.indexOf("MARK_TICKS)"), "$name: tint when the mark starts, not at the sacrifice")
        }
    }

    @Test
    fun `delayed Blood Sacrifice rejects offline victim and attacker`() {
        val script = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/ancient_godsword.plugin.kts").readText()
        assertTrue("victim is Player && !victim.isOnline" in script)
        assertTrue("!attacker.isOnline" in script)
        assertTrue(script.indexOf("isOnline") < script.indexOf("victim.hit"))
    }
}
