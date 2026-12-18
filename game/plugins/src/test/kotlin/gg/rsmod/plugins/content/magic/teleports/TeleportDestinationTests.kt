package gg.rsmod.plugins.content.magic.teleports

import gg.rsmod.game.model.Area
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.testutil.RealMapWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Owner 2026-09-30 (bug report "I teleport to trollheim i end up bugged in this exact position", foto gg.png): the Trollheim
 * Teleport put the player on a rock where he could not step in any direction. Every teleport lands through [Landing]; checked on
 * the real map collision of the cache (terrain + locs, the same [gg.rsmod.game.fs.DefinitionSet.createRegion] the server runs).
 */
class TeleportDestinationTests {
    @Test
    fun `the spellbook areas really contain tiles inside scenery - a random tile is not a landing`() {
        // The owner's Trollheim teleport hit a rock (a pocket of one tile). HERC 18-12: the cache's map changed since 30-09, so the
        // rock is looked up around the old spot instead of hard-coding 2888,3675.
        assertTrue("no rock left around the old Trollheim spot", trollheimRock != null)
        val blocked = TeleportSpell.values().sumOf { spell -> tiles(spell.endArea).count { Landing.pocket(world.collision, it).size == 1 } }
        assertTrue("expected blocked tiles in the spell areas, found $blocked", blocked >= 1)
    }

    /** A one-tile pocket (scenery) near the 30-09 Trollheim rock. */
    private val trollheimRock: Tile? by lazy {
        (2878..2898).flatMap { x -> (3665..3685).map { z -> Tile(x, z) } }.sortedBy { maxOf(kotlin.math.abs(it.x - 2888), kotlin.math.abs(it.z - 3675)) }
            .firstOrNull { tile -> Landing.pocket(world.collision, tile).size == 1 && (-1..1).any { dx -> (-1..1).any { dz -> Landing.pocket(world.collision, Tile(tile.x + dx, tile.z + dz)).size == Landing.OPEN_GROUND } } }
    }

    @Test
    fun `every spellbook teleport lands on open ground`() {
        val random = Random(1)
        val bad =
            TeleportSpell.values().flatMap { spell ->
                (1..30).map { Landing.pick(world.collision, spell.endArea, random = random) }.distinct()
                    .filter { Landing.pocket(world.collision, it).size < Landing.OPEN_GROUND }
                    .map { "${spell.name} landed on ${it.x},${it.z} (pocket ${Landing.pocket(world.collision, it).size})" }
            }
        assertTrue("teleports that land where the player cannot walk away:" + bad.joinToString("; "), bad.isEmpty())
    }

    @Test
    fun `a fixed destination inside scenery lands on the nearest open ground`() {
        val rock = trollheimRock ?: error("no rock left around the old Trollheim spot")
        val landed = Landing.resolve(world.collision, rock)
        assertNotEquals(rock, landed)
        assertEquals(Landing.OPEN_GROUND, Landing.pocket(world.collision, landed).size)
        assertTrue("rock $rock landed $landed", landed.isWithinRadius(rock, Landing.SEARCH_RADIUS))
        // An open destination stays exactly where it is (the open ground the rock resolved to).
        assertEquals(landed, Landing.resolve(world.collision, landed))
    }

    @Test
    fun `HERC stap 6 the spells land on the live-OSRS tiles of RuneLite shortest-path`() {
        // Skretzo shortest-path transports/teleportation_spells.tsv (live OSRS tiles); every OSRS spell's area lies within 2 tiles
        // of that tile (Moonclan, Barbarian, Fishing Guild, Ghorrock 1-2 tiles off on the 667 map = left as they are).
        val osrs =
            mapOf(
                TeleportSpell.VARROCK to Tile(3213, 3424), TeleportSpell.LUMBRIDGE to Tile(3221, 3218), TeleportSpell.FALADOR to Tile(2964, 3378),
                TeleportSpell.CAMELOT to Tile(2757, 3479), TeleportSpell.ARDOUGNE to Tile(2662, 3305), TeleportSpell.WATCHTOWER to Tile(2546, 3112),
                TeleportSpell.TROLLHEIM to Tile(2890, 3679), TeleportSpell.PADDEWWA to Tile(3097, 9881), TeleportSpell.SENNTISTEN to Tile(3320, 3337),
                TeleportSpell.KHARYRLL to Tile(3494, 3473), TeleportSpell.LASSAR to Tile(3004, 3470), TeleportSpell.DAREEYAK to Tile(2968, 3696),
                TeleportSpell.CARRALLANGAR to Tile(3158, 3666), TeleportSpell.ANNAKARL to Tile(3288, 3888), TeleportSpell.MOONCLAN to Tile(2113, 3915),
                TeleportSpell.OURANIA to Tile(2468, 3246), TeleportSpell.WATERBIRTH to Tile(2546, 3755), TeleportSpell.BARBARIAN to Tile(2543, 3569),
                TeleportSpell.KHAZARD to Tile(2636, 3167), TeleportSpell.FISHING_GUILD to Tile(2613, 3391), TeleportSpell.CATHERBY to Tile(2801, 3449),
                TeleportSpell.ICE_PLATEAU to Tile(2975, 3938), TeleportSpell.GHORROCK to Tile(2976, 3875),
            )
        val off = osrs.filter { (spell, tile) -> distance(spell.endArea, tile) > 2 }.map { (spell, tile) -> "${spell.name} misses ${tile.x},${tile.z}" }
        assertTrue("spells off the OSRS tile: $off", off.isEmpty())
        // Ice Plateau is no longer a copy of the Ghorrock spot.
        assertTrue(TeleportSpell.ICE_PLATEAU.endArea.bottomLeftZ > TeleportSpell.GHORROCK.endArea.topRightZ + 50)
    }

    @Test
    fun `HERC stap 6 the Arceuus tablets land on open ground at the shortest-path tiles`() {
        val bad =
            listOf(Tile(3109, 3351), Tile(2979, 3510), Tile(3433, 3461), Tile(3548, 3529), Tile(2500, 3290), Tile(3797, 2866))
                .map { it to Landing.resolve(world.collision, it) }
                .filter { (tile, landed) -> Landing.pocket(world.collision, landed).size < Landing.OPEN_GROUND || !landed.isWithinRadius(tile, Landing.SEARCH_RADIUS) }
        assertTrue("tablet landings not on open ground: $bad", bad.isEmpty())
    }

    @Test
    fun `HERC stap 6 the moved jewellery teleports land on open ground`() {
        // RuneLite shortest-path teleportation_items.tsv: glory Edgeville, games Burthorpe, skills Fishing/Mining Guild, combat
        // Warriors' Guild, Ardougne cloak farm (were 5-7 tiles off; Mining Guild = inside the guild as in OSRS).
        val bad =
            listOf(Tile(3087, 3496), Tile(2899, 3553), Tile(2611, 3390), Tile(3049, 9763), Tile(2882, 3547), Tile(2665, 3374))
                .filter { Landing.pocket(world.collision, it).size < Landing.OPEN_GROUND }
        assertTrue("jewellery landings not on open ground: $bad", bad.isEmpty())
    }

    private fun distance(
        area: Area,
        tile: Tile,
    ): Int {
        val dx = maxOf(area.bottomLeftX - tile.x, 0, tile.x - area.topRightX)
        val dz = maxOf(area.bottomLeftZ - tile.z, 0, tile.z - area.topRightZ)
        return maxOf(dx, dz)
    }

    private fun tiles(area: Area) = (area.bottomLeftX..area.topRightX).flatMap { x -> (area.bottomLeftZ..area.topRightZ).map { z -> Tile(x, z, 0) } }

    private val world get() = RealMapWorld.world
}
