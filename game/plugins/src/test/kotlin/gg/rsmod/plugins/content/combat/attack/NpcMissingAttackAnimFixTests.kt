package gg.rsmod.plugins.content.combat.attack

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * NPC-ZONDER-ANIMATIE-1312: npc's die sloegen zonder beweging kregen hun aanval/blok/dood-animatie uit de Darkan-727
 * combatdefs (zelfde npc-id's, data/npcs/combatdefs). Elke ingevulde animatie moet het skelet van die npc bewegen.
 */
class NpcMissingAttackAnimFixTests {

    @Test
    fun `fixed npcs have an attack animation that animates their own skeleton`() {
        val text = File(DEFS).readText()
        val problems = mutableListOf<String>()
        FIXED.forEach { id ->
            val start = Regex("""\n  \{\s*"id": $id,""").find(text)?.range?.first ?: -1
            val block = if (start < 0) null else text.substring(start, text.indexOf("\n  }", start))
            if (block == null) {
                problems.add("$id: geen combat-def")
                return@forEach
            }
            val npcSkeleton = AnimSkeletons.skeletonOfNpc(definitions, store, id)
            listOf("attack_anim", "block_anim", "death_anim").forEach { key ->
                // UITERLIJK-667 (28-12): what the player sees - the Desert Lizards fight with their OSRS sequences and show the 667 ones.
                val anim = gg.rsmod.game.model.LookAnims.of(id, Regex(""""$key": (-?\d+)""").find(block)?.groupValues?.get(1)?.toInt() ?: -1)
                if (key == "attack_anim" && anim < 0) problems.add("$id: geen attack_anim")
                if (anim >= 0) {
                    val skel = AnimSkeletons.skeletonOfAnim(definitions, store, anim)
                    if (skel != npcSkeleton) problems.add("$id $key $anim: skelet $skel, npc $npcSkeleton")
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `shadows fight with sequences of the shade they turn into`() {
        val text = File(DEFS).readText()
        val problems = mutableListOf<String>()
        gg.rsmod.plugins.content.npcs.definitions.undeads.MortonShadows.SHADE_OF.forEach { (shadow, shade) ->
            val start = Regex("""\n  \{\s*"id": $shadow,""").find(text)!!.range.first
            val block = text.substring(start, text.indexOf("\n  }", start))
            val shadeSkeleton = AnimSkeletons.skeletonOfNpc(definitions, store, shade)
            listOf("attack_anim", "block_anim", "death_anim").forEach { key ->
                val anim = Regex(""""$key": (-?\d+)""").find(block)!!.groupValues[1].toInt()
                val skel = AnimSkeletons.skeletonOfAnim(definitions, store, anim)
                if (anim < 0 || skel != shadeSkeleton) problems.add("$shadow $key $anim: skelet $skel, shade $shade $shadeSkeleton")
            }
            val rise = AnimSkeletons.skeletonOfAnim(definitions, store, gg.rsmod.plugins.content.npcs.definitions.undeads.MortonShadows.ANIM_RISE)
            if (rise != shadeSkeleton) problems.add("rise $rise != shade $shadeSkeleton")
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    companion object {
        private val DEFS = Paths.get("..", "..", "data", "cfg", "npcs", "combat-defs.json").toFile().toString()
        private val FIXED = listOf(
            1121, 1196, 1197, 6771, 7610, 7611, 7612, 14339,
            14084, 14086, 14088, 14090, 14092, 14094, 14096, 14098,
            // 02: broer-npc met dezelfde naam/familie (Vyrewatch 14084, Vampyre Juvinate 3521, Khazard Guard 255), skelet gecontroleerd
            14120, 14121, 14122, 14123, 14124, 14125, 14126, 14127, 14128, 14129,
            14130, 14131, 14132, 14133, 14134, 14135, 14136, 14137, 14138, 14139, 14100,
            7613, 7622, 7623, 7624, 7625, 14072, 7528,
            // 03/04 (nacht 18-12): Fight Arena Bouncer/ogre (Darkan combatdefs), Desert Lizard OSRS import, Gull (gameval bird seqs), Shades block 1286
            270, 7521, 7522, 15200, 15201, 15202, 1400, 1241, 1244, 1246, 1248, 1250,
            // 05 (nacht 18-12): Black chinchompa, OSRS seqs 5185/5183 imported on its skeleton 3495 (batch black-chinchompa-seqs)
            15379,
            // OGRE-374-ANIMS (nacht 18-12): GWD-ogre 374 had skeleton-3474 seqs, now Darkan ogre_(58) 2100/8578/8576
            374,
        )
        private val definitions = DefinitionSet()
        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun load() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            definitions.loadAll(store)
        }

        @AfterClass
        @JvmStatic
        fun close() {
            store.close()
        }
    }
}
