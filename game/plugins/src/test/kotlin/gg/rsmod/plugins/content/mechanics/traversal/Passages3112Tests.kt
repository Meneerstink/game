package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.plugins.content.mechanics.doors.VoidDoors
import gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports
import gg.rsmod.plugins.content.objs.ContainerLocs
import gg.rsmod.plugins.content.quests.QuestList
import gg.rsmod.plugins.content.quests.QuestStatus.State
import gg.rsmod.plugins.testutil.RealMapWorld
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** SNELPLAN-3112 R3 against the real map: every new passage stands where the table says, has its option and ends on a free tile. */
class Passages3112Tests {
    private val world = RealMapWorld.world

    private fun rows(): List<ObjectTeleports.Entry> {
        ObjectTeleports.load(Paths.get("..", "..", "data", "cfg", "object-teleports", "batch-31.json"))
        return ObjectTeleports.all()
    }

    private fun placed(id: Int, tile: Tile): GameObject? {
        region(tile)
        return ObjectType.values.firstNotNullOfOrNull { type -> world.getObject(tile, type)?.takeIf { it.id == id } }
            ?: world.chunks.getOrCreate(tile).getEntities<GameObject>(tile, EntityType.STATIC_OBJECT).firstOrNull { it.id == id }
    }

    /** Loads the terrain and the locs of the region of [tile]. */
    private fun region(tile: Tile) {
        world.collision.canStep(tile, Direction.NORTH)
    }

    private fun free(tile: Tile) = Direction.NESW.any { world.collision.canStep(tile, it) }

    /** Rocks in the water, a doorstep: the player stands there although no step leads away (Darkan sets him on the same tile). */
    private val onTheRocks = setOf(Tile(3605, 3163, 0))

    @Test
    fun `every passage stands on the map and has its option`() {
        val all = rows()
        assertTrue(all.size >= 50, "${all.size} rows")
        val missing = all.filter { placed(it.id, Tile(it.tile!!.x, it.tile!!.z, it.tile!!.height)) == null }
        assertEquals(emptyList(), missing.map { "${it.id} ${it.tile}" })
        assertEquals(emptyList(), ObjectTeleports.retainValid { ObjectTeleports.optionsOf(world.definitions, it) }.map { "${it.id} ${it.option}" })
    }

    @Test
    fun `every passage ends on a tile a player can walk away from`() {
        val stuck =
            rows().filter { row ->
                val to = Tile(row.to!!.x, row.to!!.z, row.to!!.height)
                region(to)
                to !in onTheRocks && !free(to)
            }
        assertEquals(emptyList(), stuck.map { "${it.id} ${it.name} -> ${it.to}" })
    }

    /** Can a player who stands on [from] use the loc of [row]: a walk to a tile beside it, or within the distance it acts from. */
    private fun reaches(from: Tile, row: ObjectTeleports.Entry): Boolean {
        val at = Tile(row.tile!!.x, row.tile!!.z, row.tile!!.height)
        val loc = placed(row.id, at) ?: return false
        if (PassageForms.FROM_THE_ROCK[row.id]?.let { from.getDistance(at) <= it } == true) return true
        val def = world.definitions.get(ObjectDef::class.java, row.id)
        val (width, length) = if (loc.rot % 2 == 0) def.width to def.length else def.length to def.width
        return Landing.pocket(world.collision, from, limit = 400).any { tile ->
            val dx = maxOf(at.x - tile.x, tile.x - (at.x + width - 1), 0)
            val dz = maxOf(at.z - tile.z, tile.z - (at.z + length - 1), 0)
            dx + dz <= 1 && free(tile)
        }
    }

    /** In the game on 31-12 the boat to Meiyerditch left the player on a rock where neither the way on nor the way back could be reached. */
    @Test
    fun `who comes out of a passage can reach the way back`() {
        val mine = rows().map { it.id }.toSet()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val table = ObjectTeleports.all()
        val checked = HashSet<Int>()
        val stranded = ArrayList<String>()
        // Not 17959: it is climbed from the rock above the landing, where nobody can stand on this map.
        table.filter { it.tile != null && it.to != null && (it.id in mine - 17959 || it.id == 17960 || it.id == 17955) }.forEach { row ->
            val source = Tile(row.tile!!.x, row.tile!!.z, row.tile!!.height)
            if (placed(row.id, source) == null) return@forEach
            val landing = Tile(row.to!!.x, row.to!!.z, row.to!!.height)
            val back =
                table.filter { other ->
                    val at = other.tile?.let { Tile(it.x, it.z, it.height) } ?: return@filter false
                    val to = other.to?.let { Tile(it.x, it.z, it.height) } ?: return@filter false
                    at.height == landing.height && at.isWithinRadius(landing, 6) && to.height == source.height && to.isWithinRadius(source, 6) &&
                        placed(other.id, at) != null
                }
            if (back.isEmpty()) return@forEach
            checked += row.id
            if (back.none { reaches(landing, it) }) stranded += "${row.id} ${row.option} -> $landing, back by ${back.map { it.id }.distinct()}"
        }
        assertEquals(emptyList(), stranded.distinct())
        assertTrue(checked.containsAll(listOf(12945, 17679, 17960, 17955, 18122, 18124, 11046, 15203, 15193, 15763, 28494, 28495)), "checked $checked")
    }

    @Test
    fun `half a tent door opens again beside its open partner`() {
        val flap = gg.rsmod.game.model.entity.DynamicObject(5889, 0, 2, Tile(2778, 3659, 0))
        val partner = gg.rsmod.game.model.entity.DynamicObject(5888, 0, 2, Tile(2778, 3660, 0))
        val pairs = VoidDoors.readPairs(Paths.get("..", "..", "data", "cfg", "doors", "void-door-pairs.json"))
        val plan =
            VoidDoors.plan(
                obj = flap,
                open = true,
                closedToOpened = pairs,
                openedToClosed = pairs.entries.associate { (shut, open) -> open to shut },
                objectAt = { tile, _ -> partner.takeIf { tile.sameAs(it.tile) } },
                defOf = { world.definitions.getNullable(ObjectDef::class.java, it) },
                inPlace = { it == 5889 || it == 5890 },
            )
        assertEquals(listOf(5890 to flap.tile), plan?.map { it.id to it.tile })
    }

    @Test
    fun `the boat to Meiyerditch, the rocks and the way back form a round trip`() {
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        fun go(id: Int, x: Int, z: Int, height: Int, option: String, from: Tile): Tile {
            val row = assertNotNull(ObjectTeleports.find(Tile(x, z, height), setOf(id), option, from), "$id $option")
            return ObjectTeleports.destination(row, from)
        }
        val shore = go(12945, 3522, 3169, 0, "Board", Tile(3525, 3170, 0))
        assertEquals(Tile(3605, 3163, 0), shore)
        val up = go(17679, 3604, 3163, 0, "Jump", shore)
        assertEquals(Tile(3601, 3163, 1), up)
        // The rock down stands on level 1 of the map; the shipped row also names level 0.
        val down = go(17960, 3602, 3163, 1, "Climb-down", up)
        assertEquals(shore, down, "beside the boat, not on the rock above it")
        assertEquals(Tile(3525, 3170, 0), go(17955, 3604, 3160, 0, "Board", down))
    }

    @Test
    fun `a crossing leads to the other side from both sides`() {
        rows()
        fun across(id: Int, tile: Tile, option: String, a: Tile, b: Tile) {
            assertEquals(b, ObjectTeleports.destination(ObjectTeleports.find(tile, setOf(id), option, a)!!, a), "$id from $a")
            assertEquals(a, ObjectTeleports.destination(ObjectTeleports.find(tile, setOf(id), option, b)!!, b), "$id from $b")
        }
        across(18129, Tile(3605, 3204, 1), "Walk-across", Tile(3605, 3203, 1), Tile(3605, 3206, 1))
        across(18136, Tile(3623, 3209, 1), "Walk-across", Tile(3623, 3207, 1), Tile(3623, 3210, 1))
        across(18125, Tile(3638, 3304, 0), "Walk-through", Tile(3638, 3304, 0), Tile(3638, 3305, 0))
        across(6878, Tile(2456, 3048, 0), "Climb-over", Tile(2455, 3048, 0), Tile(2457, 3048, 0))
        across(22119, Tile(3805, 2844, 0), "Open", Tile(3804, 2844, 0), Tile(3806, 2844, 0))
        across(4545, Tile(2516, 10003, 1), "Open", Tile(2516, 10002, 1), Tile(2516, 10003, 1))
        assertEquals(Tile(3291, 9197, 0), PassageForms.pitLanding(Tile(3291, 9193, 0), Tile(3291, 9194, 0)))
        assertEquals(Tile(3296, 9193, 0), PassageForms.pitLanding(Tile(3296, 9197, 0), Tile(3296, 9196, 0)))
        for (x in listOf(3291, 3292, 3295, 3296)) for (z in listOf(9193, 9197)) {
            region(Tile(x, z))
            assertTrue(free(Tile(x, z)), "bank $x,$z")
        }
        assertTrue(PassageForms.insideSewerGate(Tile(2656, 9714, 0), Tile(2655, 9714, 0)))
        assertFalse(PassageForms.insideSewerGate(Tile(2655, 9714, 0), Tile(2655, 9714, 0)))
    }

    @Test
    fun `the form a quest opens has the option of the table`() {
        val byId = rows().groupBy { it.id }
        val values = PassageForms.FORMS.associate { it.varbit to it.value } + PassageForms.ENAKHRA.values.associateWith { 1 }
        PassageForms.LOCS.forEach { (id, varbit) ->
            val def = world.definitions.get(ObjectDef::class.java, id)
            assertEquals(varbit, def.varbit, "varbit of $id")
            val value = values.getValue(varbit)
            val bits = world.definitions.get(VarbitDef::class.java, varbit)
            assertTrue(value < 1 shl (bits.endBit - bits.startBit + 1), "varbit $varbit holds $value")
            // As GameObject.getTransform picks it: an empty form is not replaced by the last one there, as the client does.
            val form = def.transforms!!.let { it[value.coerceAtMost(it.lastIndex)] }
            assertTrue(form > 0, "$id has no form at $value")
            val options = world.definitions.get(ObjectDef::class.java, form).options.map(ObjectTeleports::normalise)
            val wanted = byId[id]?.map { ObjectTeleports.normalise(it.option) }?.distinct() ?: listOf("enter")
            assertTrue(options.containsAll(wanted), "$id shows form $form with $options, the table wants $wanted")
        }
        // A row whose loc shows no such option to a new player needs a form above, or is driven by a quest's own progress varbit.
        val byQuestProgress = setOf(358, 1785, 2258) // Desert Treasure, Plague City (B5170PlagueCity sets it), Death to the Dorgeshuun
        val waiting =
            byId.keys.filter { id ->
                val def = world.definitions.get(ObjectDef::class.java, id)
                val first = def.transforms?.first() ?: return@filter false
                val shown = if (first < 0) emptyList() else world.definitions.get(ObjectDef::class.java, first).options.map(ObjectTeleports::normalise)
                def.varbit !in byQuestProgress && byId.getValue(id).any { ObjectTeleports.normalise(it.option) !in shown }
            }
        assertEquals(emptyList(), waiting.filter { it !in PassageForms.LOCS }, "locs that never show their option")
        PassageForms.FORMS.forEach { form -> assertTrue(QuestList.ENTRIES.any { it.name == form.quest }, form.quest) }
    }

    @Test
    fun `Meiyerditch opens with the start of the quest, the other passages after it`() {
        val boat = PassageForms.FORMS.first { it.varbit == 2587 }
        val rift = PassageForms.FORMS.first { it.varbit == 1766 }
        assertEquals(listOf(false, true, true), State.values().map { PassageForms.isOpen(boat, it) })
        assertEquals(listOf(false, false, true), State.values().map { PassageForms.isOpen(rift, it) })
    }

    @Test
    fun `each sand pile of Enakhra's Temple belongs to the entrance it comes out at`() {
        val rows = rows().associateBy { it.id }
        val boulder = PassageForms.LOCS.entries.filter { it.key in 11045..11048 }.associate { it.value to it.key }
        PassageForms.ENAKHRA.forEach { (sand, varbit) ->
            assertNotNull(placed(10950, sand), "sand pile at $sand")
            val landing = rows.getValue(boulder.getValue(varbit)).to!!
            assertTrue(sand.isWithinRadius(Tile(landing.x, landing.z, landing.height), 2), "$sand under ${boulder[varbit]}")
        }
    }

    @Test
    fun `doors and wardrobes that stand open can be shut and opened again`() {
        val pairs = VoidDoors.readPairs(Paths.get("..", "..", "data", "cfg", "doors", "void-door-pairs.json"))
        assertEquals(listOf(21342, 21343, 21401, 21402, 5890), listOf(21340, 21341, 21399, 21400, 5889).map { pairs[it] })
        val defs = world.definitions
        listOf(33963 to 37053, 2380 to 378).forEach { (shut, open) -> assertEquals(open, ContainerLocs.openForm(defs, shut)) }
        mapOf(37053 to 33963, 390 to 388, 5163 to 29400, 29399 to 29400, 32009 to 32010).forEach { (open, shut) ->
            assertEquals(shut, ContainerLocs.closedForm(defs, open), "shut form of $open")
        }
    }

    @Test
    fun `the chest of Gu'Tanoth has eight finds and rests three minutes`() {
        assertEquals(8, GutanothChest.FINDS.size)
        assertEquals(4, GutanothChest.FINDS.count { it.npc != -1 })
        GutanothChest.nextFind = 0
        assertTrue(GutanothChest.ready(0))
        GutanothChest.nextFind = 500 + GutanothChest.RESET_TICKS
        assertFalse(GutanothChest.ready(799))
        assertTrue(GutanothChest.ready(800))
        GutanothChest.nextFind = 0
    }
}
