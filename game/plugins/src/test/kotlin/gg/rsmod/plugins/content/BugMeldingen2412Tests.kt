package gg.rsmod.plugins.content

import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaves
import gg.rsmod.plugins.content.items.osrs.Dogsword
import gg.rsmod.plugins.content.mechanics.aggro.NpcHuntModes
import gg.rsmod.plugins.content.mechanics.music.Playlist
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.npcs.musicians.MusicianSongs
import gg.rsmod.plugins.content.objs.WebSlash
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The owner's ::bug reports of 24-12 (SPELER-20261224-4/6/12/13/17/23/25/27, DOGSWORD-DONATOR-2412). */
class BugMeldingen2412Tests {
    @Test
    fun `a failed Revenant Caves pillar jump hits 4 to 11, not ten times that`() {
        assertEquals(4, RevenantCaves.failDamage(0))
        assertEquals(11, RevenantCaves.failDamage(7))
        (0 until RevenantCaves.FAIL_DAMAGE.count()).forEach { assertTrue(RevenantCaves.failDamage(it) in 4..11) }
        assertEquals(11, RevenantCaves.failDamage(99))
    }

    @Test
    fun `every weapon with a slash style cuts a web - the two-handed Dogsword and the whip too`() {
        listOf(WeaponType.TWO_HANDED, WeaponType.WHIP, WeaponType.DAGGER, WeaponType.LONG_SWORD, WeaponType.AXE, WeaponType.SCYTHE)
            .forEach { assertTrue(it in WebSlash.SLASHING, "$it") }
        listOf(WeaponType.NONE, WeaponType.BOW, WeaponType.CROSSBOW, WeaponType.STAFF, WeaponType.HAMMER)
            .forEach { assertFalse(it in WebSlash.SLASHING, "$it") }
    }

    @Test
    fun `a web is cut with the chances of OSRS and never tires`() {
        assertEquals(20, WebSlash.weaponChance(WeaponType.DAGGER, 2))
        assertEquals(82, WebSlash.weaponChance(WeaponType.WHIP, 82))
        assertEquals(50, WebSlash.weaponChance(WeaponType.LONG_SWORD, 8))
        assertEquals(100, WebSlash.weaponChance(WeaponType.TWO_HANDED, 132))
        assertEquals(0, WebSlash.weaponChance(WeaponType.BOW, 90))
        assertEquals(0, WebSlash.weaponChance(WeaponType.SALAMANDER, 59))
    }

    @Test
    fun `the King Black Dragon hunts from 25 tiles, so it sees the lever arrival 21 tiles from its spawn`() {
        val table = NpcHuntModes.load(File("../../data/cfg/npcs/hunt-modes.json"))
        assertEquals(25, table.range(Npcs.KING_BLACK_DRAGON))
        assertEquals(25, NpcHuntModes.Table().range(Npcs.KING_BLACK_DRAGON))
    }

    @Test
    fun `an empty playlist that is switched on leaves the region music playing`() {
        val cleared = List(12) { Playlist.EMPTY_SLOT }
        assertFalse(Playlist.active(enabled = true, slots = cleared))
        assertFalse(Playlist.active(enabled = true, slots = List(12) { 0 }), "slots never written")
        assertFalse(Playlist.active(enabled = false, slots = listOf(5) + cleared.drop(1)))
        assertTrue(Playlist.active(enabled = true, slots = listOf(5) + cleared.drop(1)))
        assertEquals(listOf(5, 0, 9), Playlist.songs(listOf(5, 0, 9) + cleared.drop(3)), "track 0 in a filled playlist counts")
    }

    @Test
    fun `a playlist shorter than twelve songs wraps to its first song`() {
        val songs = listOf(5, 9, 2)
        assertEquals(9, Playlist.next(songs, 5))
        assertEquals(5, Playlist.next(songs, 2))
        assertEquals(5, Playlist.next(songs, 777), "a song outside the playlist starts it")
        assertEquals(5, Playlist.next(listOf(5), 5))
    }

    @Test
    fun `musicians play the cache's own rest tracks`() {
        assertEquals(656, MusicianSongs.SONGS[Npcs.GHOSTLY_PIPER])
        assertEquals(661, MusicianSongs.SONGS[Npcs.MUSICIAN_LUMBRIDGE])
        assertEquals(657, MusicianSongs.SONGS[8698])
        assertEquals(665, MusicianSongs.SONGS[Npcs.GOBLIN_MUSICIAN])
        assertEquals(null, MusicianSongs.SONGS[Npcs.BILL_BLAKEY], "no sourced track")
        assertTrue(MusicianSongs.SONGS.values.all { it in 656..665 })
    }

    @Test
    fun `every Revenant Caves revenant has an attack and a defend sound`() {
        val sounds = gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants.SOUNDS
        assertEquals(gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants.REVS.map { it.id }.toSet(), sounds.keys)
        sounds.values.forEach { assertTrue(it.attack > 0 && it.defend > 0) }
        assertEquals(912, sounds.getValue(Npcs.REVENANT_HELLHOUND_OSRS).attack, "donor Zenyte 7935.npc.json")
        assertEquals(698, sounds.getValue(Npcs.REVENANT_PYREFIEND_OSRS).defend, "donor Zenyte 7932.npc.json")
    }

    @Test
    fun `the Dogsword is a donator item - the Grand Exchange house never deals in it - and its special has a real sound`() {
        assertTrue(Dogsword.ITEM in StoreCatalogue.HOUSE_EXCLUDED)
        assertTrue(Dogsword.NOTE in StoreCatalogue.HOUSE_EXCLUDED)
        assertTrue(StoreCatalogue.ENTRIES.any { it.purchaseItem == Dogsword.ITEM && it.shop == StoreCatalogue.Shop.DONATOR })
        assertEquals(3865, Dogsword.SPECIAL_SOUND)
    }
}
