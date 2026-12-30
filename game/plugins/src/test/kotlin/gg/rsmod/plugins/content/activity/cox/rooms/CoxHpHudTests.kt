package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.content.activity.cox.CoxDirection
import gg.rsmod.plugins.content.activity.cox.CoxLaidRoom
import gg.rsmod.plugins.content.activity.cox.CoxLayout
import gg.rsmod.plugins.content.activity.cox.CoxRaid
import gg.rsmod.plugins.content.mechanics.hud.BossHpHud
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * HERCONTROLE-COX/24: the OSRS boss HP HUD (interface 303) in the Chambers. Titles = npc param 510 of the OSRS cache; OSRS video
 * 595L4MEheXc: the bar follows the boss the player attacked last and goes during Vasa's special and the Vanguards' shuffle.
 */
class CoxHpHudTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(relaxed = true), world, "test")
        .also { every { it.map.area.contains(any<Tile>()) } returns true }
    private fun laid(r: gg.rsmod.plugins.content.activity.cox.CoxRoom) = CoxLaidRoom(r, 0, 0, CoxDirection.NORTH, 0)
    private fun player(name: String) = mockk<Player>(relaxed = true).also { every { it.username } returns name; every { it.tile } returns Tile(3200, 3200) }

    /** A live boss with the room's real hit hook. */
    private fun boss(room: CoxRoom, osrs: Int): Npc {
        val npc = mockk<Npc>(relaxed = true)
        var hook: ((Hit) -> Unit)? = null
        every { npc.isSpawned() } returns true; every { npc.isDead() } returns false
        every { npc.getCurrentLifepoints() } returns 180; every { npc.getMaximumLifepoints() } returns 250
        every { npc.equipmentBonuses } returns IntArray(18)
        every { npc.hitModifier = any() } answers { hook = firstArg() }
        every { npc.hitModifier } answers { hook }
        room.configure(npc, osrs)
        return npc
    }

    private fun hit(p: Player, npc: Npc, damage: Int = 0) =
        npc.hitModifier!!(Hit.Builder().addHit(damage, 0).build().also { it.source = p })

    private fun state(room: CoxRoom, field: String, name: String) {
        val f = room.javaClass.getDeclaredField(field).apply { isAccessible = true }
        f.set(room, f.type.enumConstants.first { (it as Enum<*>).name == name })
    }

    /** Audit 30-12, OSRS Wiki "Thrall": its damage counts as its summoner's. A battle pet used to cost its owner raid points. */
    @Test fun `the damage of a pet gives its owner the raid points, and the bar stays on his own target`() {
        val room = OlmRoom(raid, laid(gg.rsmod.plugins.content.activity.cox.CoxRoom.VASA_NISTIRIO))
        val left = boss(room, 7555); val right = boss(room, 7553); val a = player("a")
        val pet = mockk<Npc>(relaxed = true)
        every { pet.attr } returns gg.rsmod.game.model.attr.AttributeMap().also { it[gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR] = java.lang.ref.WeakReference(a) }
        fun points() = raid.totalPoints()
        hit(a, left)
        val before = points()
        right.hitModifier!!(Hit.Builder().addHit(20, 0).build().also { it.source = pet; it.sourceCombatClass = gg.rsmod.game.model.combat.CombatClass.MELEE })
        kotlin.test.assertTrue(points() > before, "no points for the pet's 20 damage")
        assertEquals("Great Olm - Left Hand", room.hpHud(a)!!.name)
    }

    @Test fun `every raider sees the boss he attacked last, also after a miss, and nobody else does`() {
        val room = OlmRoom(raid, laid(gg.rsmod.plugins.content.activity.cox.CoxRoom.VASA_NISTIRIO))
        val left = boss(room, 7555); val right = boss(room, 7553); val head = boss(room, 7554)
        val a = player("a"); val b = player("b")
        assertNull(room.hpHud(a), "no bar before the first attack")
        hit(a, left)
        val bar = assertNotNull(room.hpHud(a))
        assertEquals(Triple("Great Olm - Left Hand", 180, 250), Triple(bar.name, bar.hp, bar.max))
        assertNull(room.hpHud(b))
        hit(a, right); hit(b, head)
        assertEquals("Great Olm - Right Hand", room.hpHud(a)!!.name)
        assertEquals("Great Olm - Head", room.hpHud(b)!!.name)
        every { right.isDead() } returns true
        assertNull(room.hpHud(a), "BossHpHud itself keeps the empty bar a moment")
    }

    @Test fun `monsters without an OSRS HUD name never get a bar`() {
        val room = VespulaRoom(raid, 0, laid(gg.rsmod.plugins.content.activity.cox.CoxRoom.VESPULA))
        val p = player("a")
        hit(p, boss(room, 7530)); assertNull(room.hpHud(p), "Vespula has no param 510")
        val portal = boss(room, 7533)
        hit(p, portal); hit(p, boss(room, 7530))
        assertEquals("Abyssal Portal", room.hpHud(p)!!.name, "the bar stays on the last HUD boss")
    }

    @Test fun `the bar goes during Vasa's special and comes back while he siphons`() {
        val room = VasaRoom(raid, 0, laid(gg.rsmod.plugins.content.activity.cox.CoxRoom.VASA_NISTIRIO))
        val vasa = boss(room, 7566); val p = player("a")
        VasaRoom::class.java.getDeclaredField("vasa").apply { isAccessible = true }.set(room, vasa)
        state(room, "state", "WALKING"); hit(p, vasa)
        assertEquals("Vasa Nistirio", room.hpHud(p)!!.name)
        state(room, "state", "SPECIAL"); assertNull(room.hpHud(p))
        state(room, "state", "SIPHONING"); assertNotNull(room.hpHud(p))
    }

    @Test fun `the bar goes while the Vanguards change places`() {
        val room = VanguardsRoom(raid, 0, laid(gg.rsmod.plugins.content.activity.cox.CoxRoom.VANGUARD))
        val melee = boss(room, 7527); val p = player("a")
        state(room, "stage", "FIGHTING"); hit(p, melee)
        assertEquals("Vanguard - Melee", room.hpHud(p)!!.name)
        state(room, "stage", "SHUFFLING"); assertNull(room.hpHud(p))
    }

    @Test fun `the Vanguards bar marks the other two and the balance limit`() {
        val room = VanguardsRoom(raid, 0, laid(gg.rsmod.plugins.content.activity.cox.CoxRoom.VANGUARD))
        val all = listOf(7527, 7528, 7529).map { boss(room, it) }; val p = player("a")
        listOf(94, 118, 125).forEachIndexed { i, hp -> every { all[i].getCurrentLifepoints() } returns hp; every { all[i].getMaximumLifepoints() } returns 180 }
        @Suppress("UNCHECKED_CAST")
        (VanguardsRoom::class.java.getDeclaredField("vanguards").apply { isAccessible = true }.get(room) as MutableList<Npc>) += all
        state(room, "stage", "FIGHTING"); hit(p, all[0])
        // OSRS video 595L4MEheXc 11:02: melee 94, the others 118 and 125 -> brackets 53 (measured 52) and 125.
        assertEquals(BossHpHud.Marks(53, 125, 118, 125), room.hpHud(p)!!.marks)
        every { all[1].getCurrentLifepoints() } returns 43; every { all[2].getCurrentLifepoints() } returns 59 // 12:12
        assertEquals(BossHpHud.Marks(1, 59, 43, 59), room.hpHud(p)!!.marks)
        every { all[1].isDead() } returns true
        assertEquals(BossHpHud.Marks(1, 59, 59, -1), room.hpHud(p)!!.marks, "a dead one has no line")
        assertEquals(60, VanguardsRoom.balanceLimit(180, 5))
    }
}
