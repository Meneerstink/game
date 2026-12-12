package gg.rsmod.plugins.content.mechanics.music

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import io.mockk.*
import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.OsrsMusicImportTool
import java.io.File
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RegionMusicReplayTests {
    @Test fun `the Desert region uses the named 667 song with its local MIDI group`() {
        val root = File("../..")
        val yml = File(root, "data/cfg/music/music_by_region.yaml").readText().replace("\r\n", "\n")
        assertTrue("the_desert:\n  index: 120\n  areas:\n    - region: 12591\n    - region: 12847\n" in yml)

        val cache = CacheLibrary(File(root, "data/cache").canonicalPath)
        try {
            val names = OsrsMusicImportTool.decode(cache.data(17, 1345 ushr 8, 1345 and 255)!!)
            val groups = OsrsMusicImportTool.decode(cache.data(17, 1351 ushr 8, 1351 and 255)!!)
            assertEquals("The Desert", names.entries.getValue(120).decodeToString().trimEnd('\u0000'))
            assertEquals(79, ByteBuffer.wrap(groups.entries.getValue(120)).int)
            assertNotNull(cache.data(6, 79, 0))
        } finally {
            cache.close()
        }
    }

    @Test fun `all twelve ToA source squares keep their own song after its first playback ends`() {
        val world = mockk<World>(relaxed = true)
        val player = mockk<Player>()
        val map = mockk<InstancedMap>()
        every { player.world } returns world
        every { player.tile } returns Tile(6400, 256)
        every { world.instanceAllocator.getMap(any()) } returns map
        val service = RegionMusicService()
        val regions = listOf(16488, 17002, 17004, 17514, 17516, 16490, 16492, 18026, 18028, 17512, 18024, 17000)
        regions.forEachIndexed { index, region ->
            service.musicTrackList.add(RegionMusicService.MusicTrack("song$region", index,
                listOf(RegionMusicService.MusicTrackArea(region = region)), -1, 0))
        }
        for (region in regions) {
            every { map.sourceTile(player.tile) } returns Tile((region shr 8) * 64 + 8, (region and 255) * 64 + 8)
            repeat(3) { assertEquals(listOf("song$region"), service.tracksAt(player).map { it.name }) }
        }
        every { world.instanceAllocator.getMap(any()) } returns null
        every { player.tile } returns Tile(3200, 3200)
        service.musicTrackList.add(RegionMusicService.MusicTrack("outside", 99,
            listOf(RegionMusicService.MusicTrackArea(region = player.tile.regionId)), -1, 0))
        assertEquals(listOf("outside"), service.tracksAt(player).map { it.name })
    }

    @Test fun `reusing the Mimic source square does not select Box of Delights outside the arena`() {
        val world = mockk<World>(relaxed = true)
        val player = mockk<Player>()
        val map = mockk<InstancedMap>()
        val source = Tile(1040, 4112, 1)
        every { player.world } returns world
        every { player.tile } returns Tile(6400, 0, 1)
        every { world.instanceAllocator.getMap(player.tile) } returns map
        every { map.sourceTile(player.tile) } returns source
        val service = RegionMusicService()
        service.musicTrackList.add(RegionMusicService.MusicTrack("box_of_delights", 1032,
            listOf(RegionMusicService.MusicTrackArea(region = source.regionId)), -1, 0))

        assertTrue(service.tracksAt(player).isEmpty())
    }
}
