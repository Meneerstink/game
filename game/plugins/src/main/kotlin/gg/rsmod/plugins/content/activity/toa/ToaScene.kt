package gg.rsmod.plugins.content.activity.toa

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.activity.toa.core.ToaLoot
import gg.rsmod.plugins.content.activity.toa.core.ToaLootItems
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message

/** Instance-owned scenery. All coordinates below are OSRS sources, translated only by ToaMap.instance. */
class ToaScene(private val raid: ToaRaid) {
    private val placed = hashMapOf<Tile, Int>()
    private var spirit: Npc? = null
    private var osmumten: Npc? = null
    private var wardensOsmumten: Npc? = null
    private val pathOsmumten = hashMapOf<ToaPath, Npc>()
    private val corpses = mutableListOf<Npc>()

    init {
        ToaMultilocs.placeRaid(raid)
        vault(purple = false)
    }

    /**
     * The burial chamber: sarcophagus 46220, barrier 46221 and tile glow 46222 (cache2686 square 14672) are multilocs on varbit 14373 ->
     * *_closed / *_closed_rare (loc.sym 44825/44826, 44938/44939, 44996/44997). The 667 import drops multiloc tables, so the variants
     * are placed here: white flames, or purple for the whole party when a unique was rolled (Wiki ToA Rewards: "the flames around
     * Osmumten's sarcophagus will glow purple rather than white"). The opening itself: [openSarcophagus].
     * Every member sees purple (one scene for the party).
     */
    fun vault(purple: Boolean) {
        for ((normal, rare, at) in VAULT) {
            val id = ToaIds.loc(if (purple) rare else normal) ?: continue
            at.forEach { (tile, shape, rotation) -> raid.world.spawn(DynamicObject(id, shape, rotation, ToaMap.instance(raid.map, tile))) }
        }
    }

    private fun place(id: Int?, source: Tile, rotation: Int) {
        if (id == null || placed[source] == id) return
        raid.world.spawn(DynamicObject(id, 10, rotation, ToaMap.instance(raid.map, source)))
        placed[source] = id
    }

    fun refresh() {
        for (door in DOORS) {
            val source = when {
                door.path in raid.progress.completedPaths -> door.sourceId + 2
                // N613 17-11: OSRS (Kaoz Entry guide 439 s raid start + 1085 s between paths) shows the path symbol (TOA_NEXUS_*_DOOR,
                // 2 models: door + symbol) on every open door while no path is active; _UNSELECTED (door model only) is for the
                // other doors while a path IS active. Before: no active path -> all UNSELECTED = no symbols in the Nexus.
                raid.progress.activePath == null || raid.progress.activePath == door.path -> door.sourceId
                else -> door.sourceId + 1
            }
            place(ToaIds.loc(source), door.tile, door.rotation)
        }
        place(if (raid.progress.wardensUnlocked) ToaIds.loc(46168) else ToaLocs.WARDENS, WARDENS_DOOR, 2)
        if (raid.progress.completedPaths.size == 2 || raid.progress.completedPaths.size == 4) {
            val spiritId = ToaNpcs.TOA_MIDRAIDLOOT_TRADER.localId
            if (spirit == null && spiritId != null) spirit = Npc(spiritId, ToaMap.instance(raid.map, SPIRIT), raid.world)
                .also { if (!raid.world.spawn(it)) return@also; it.respawns = false; it.walkRadius = 0 }
            place(ToaIds.loc(49583), DEPOSIT_POT, 0)
        } else {
            spirit?.let { raid.world.remove(it) }; spirit = null
            placed.remove(DEPOSIT_POT)?.let { raid.world.remove(DynamicObject(it, 10, 0, ToaMap.instance(raid.map, DEPOSIT_POT))) }
        }
        // cache2686 2/9/11830-11834 toa_osmumten_<boss>: varbit13836 20-24 shows Osmumten 11689 (Talk-to/Proceed) in the boss room
        // once its demi-boss is dead (LlemonDuck toa plugin QuickProceedSwaps: TOA_OSMUMTEN_VIS 'post-demi-boss').
        val bossOsmumten = ToaNpcs.TOA_OSMUMTEN_VIS.localId
        for (path in raid.progress.completedPaths) {
            if (bossOsmumten == null || path in pathOsmumten) continue
            val tile = BOSS_OSMUMTEN[path] ?: continue
            pathOsmumten[path] = Npc(bossOsmumten, ToaMap.instance(raid.map, tile), raid.world)
                .also { raid.world.spawn(it); it.respawns = false; it.walkRadius = 0 }
        }
        // cache2686 11690 toa_osmumten_wardens_vis (ops Talk-to / Begin): stands in the walled Wardens entry corridor; speaking to him
        // starts the fight (Strategies 1423, ToaRaid.readyForWardens). ONZEKER T26: exact spawn tile unpublished - corridor south end.
        val wardensOsmumtenId = ToaNpcs.TOA_OSMUMTEN_WARDENS_VIS.localId
        if (raid.progress.wardensUnlocked && wardensOsmumten == null && wardensOsmumtenId != null) {
            wardensOsmumten = Npc(wardensOsmumtenId, ToaMap.instance(raid.map, WARDENS_OSMUMTEN), raid.world)
                .also { raid.world.spawn(it); it.respawns = false; it.walkRadius = 0 }
        }
        if (raid.progress.finished) {
            CHESTS.take(raid.roster.size).forEachIndexed { i, it -> if (placed[it.tile] == null) place(ToaIds.loc(44786), it.tile, it.rotation); if (raid.roster[i] == raid.purpleWinner) place(ToaIds.loc(44790), it.tile, it.rotation) }
            val id = ToaNpcs.TOA_OSMUMTEN_VAULT_VIS_2.localId
            if (osmumten == null && id != null) osmumten = Npc(id, ToaMap.instance(raid.map, OSMUMTEN), raid.world)
                .also { raid.world.spawn(it); it.respawns = false; it.walkRadius = 0 }
        }
    }

    /**
     * N606 (13-11): a demi-boss's corpse. cache2686 has an option-less npc per corpse whose stand is the one-tick dead pose of the boss
     * rig - 11722 toa_kephri_boss_dead (9583), 11733 toa_zebak_dead (9636), 11734 toa_zebak_tail_dead (9637) - placed where the boss
     * died once its death sequence has ended (local ids: ToaCorpseNpcTool). ONZEKER: how long OSRS keeps it is unpublished -> until the
     * raid closes. [at] is an instance tile.
     */
    fun corpse(osrs: Int, at: Tile, facing: gg.rsmod.game.model.Direction) {
        val id = ToaIds.npc(osrs) ?: return
        val npc = Npc(id, at, raid.world)
        npc.setSpawnFacing(facing)
        if (!raid.world.spawn(npc)) return
        npc.respawns = false; npc.walkRadius = 0
        corpses += npc
    }

    private enum class Sarcophagus { CLOSED, OPENING, READY }
    private var sarcophagus = Sarcophagus.CLOSED
    private var closed = false

    /**
     * RAID-REWARDS-OPTIES 05/12, Wiki Sarcophagus (Osmumten): the purple one (44826) has Open for the player who rolled the unique, the opened one
     * (44934) Search. Order, delays, sounds and the turning loot (44935): OpenRune ToaRewardEncounter.revealSarcophagus. Same escrow as the
     * chest, so nothing can be claimed twice.
     */
    fun openSarcophagus(player: Player, obj: GameObject): Boolean {
        if (!raid.progress.finished || !raid.contains(player)) return false
        if (ToaMap.source(raid.map, obj.tile) != SARCOPHAGUS || player.uid != raid.purpleWinner) return false
        when (sarcophagus) {
            Sarcophagus.CLOSED -> reveal(player)
            Sarcophagus.OPENING -> Unit
            Sarcophagus.READY -> showOrEmpty(player)
        }
        return true
    }

    private fun reveal(player: Player) {
        val unique = ToaRewards.open(player, raid)?.let(::unique)
        val name = player.username
        sarcophagus = Sarcophagus.OPENING
        player.faceTile(ToaMap.instance(raid.map, Tile(3680, 5141)))
        player.animate(832) // seq.human_pickuptable
        place(ToaIds.loc(44934), SARCOPHAGUS, 2)
        sound(5934, 20); sound(5939, 37); sound(5930, 132) // toa_loot_chest_open_01, _slide_04, _turn_02
        raid.world.queue {
            wait(1)
            if (closed) return@queue
            animate(44934, SARCOPHAGUS, 9505) // toa_osmumten_chest_reveal
            wait(7)
            if (closed) return@queue
            animate(44934, SARCOPHAGUS, 9506) // toa_osmumten_chest_open
            sound(5942, 0) // toa_loot_orb_03
            place(ToaIds.loc(44935), LOOT, 2)
            wait(7)
            if (closed) return@queue
            unique?.let { item ->
                val itemName = raid.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item.id).name
                raid.players().forEach { it.message("<col=ef1020>$name</col> found something special: <col=ef1020>$itemName</col>") }
            }
            sound(5925, 0) // toa_loot_inv_01
            animate(44935, LOOT, unique?.let { DISPLAY[osrsUnique(it)] } ?: 9508)
            sarcophagus = Sarcophagus.READY
        }
    }

    private fun sound(osrs: Int, delay: Int) {
        val id = ToaIds.synth(osrs) ?: return
        val front = ToaMap.instance(raid.map, SARCOPHAGUS_FRONT)
        raid.players().filter { it.tile.isWithinRadius(front, 7) }.forEach { it.playSound(id, delay = delay) }
    }

    private fun animate(loc: Int, source: Tile, seq: Int) {
        val id = ToaIds.loc(loc) ?: return
        val anim = ToaIds.seq(seq) ?: return
        val obj = DynamicObject(id, 10, 2, ToaMap.instance(raid.map, source))
        raid.players().forEach { it.write(LocAnimMessage(obj, anim)) }
    }

    private fun osrsUnique(item: ToaRewardItem): Int? =
        ToaLoot.Unique.values().firstOrNull { ToaLootItems.local(it.osrsItem) == item.id }?.osrsItem

    private fun unique(reward: ToaPersonalReward): ToaRewardItem? = reward.items.firstOrNull { osrsUnique(it) != null }

    /** OpenRune ToaRewardScript.openChest: an emptied chest only says so. */
    private fun showOrEmpty(player: Player): Boolean {
        val reward = ToaRewards.open(player, raid) ?: return false
        if (reward.unclaimed) ToaUi.showRewards(player) else player.message("The chest is empty.")
        return reward.unclaimed
    }

    fun openChest(player: Player, obj: GameObject): Boolean {
        if (!raid.progress.finished || !raid.contains(player)) return false
        val index = raid.roster.indexOf(player.uid)
        val chest = CHESTS.getOrNull(index) ?: return false
        if (ToaMap.source(raid.map, obj.tile) != chest.tile) return false
        // Wiki Chest (Tombs of Amascut): the chest of the player with the unique is emptied; everything of theirs is in the sarcophagus.
        if (player.uid == raid.purpleWinner) { player.message("The chest is empty."); return true }
        val full = showOrEmpty(player)
        place(ToaIds.loc(if (full) 44787 else 44790), chest.tile, chest.rotation)
        return true
    }

    fun close() {
        closed = true
        spirit?.let { raid.world.remove(it) }; spirit = null
        osmumten?.let { raid.world.remove(it) }; osmumten = null
        wardensOsmumten?.let { raid.world.remove(it) }; wardensOsmumten = null
        pathOsmumten.values.forEach { raid.world.remove(it) }; pathOsmumten.clear()
        corpses.forEach { if (it.isSpawned()) raid.world.remove(it) }; corpses.clear()
        placed.clear() // The allocator releases all owned scenery/collision with this instance.
    }

    companion object {
        private data class Door(val path: ToaPath, val sourceId: Int, val tile: Tile, val rotation: Int)
        private data class Chest(val tile: Tile, val rotation: Int)
        // 40-loc-placements.tsv, nexus; 50-loc-defs selected/unselected/closed IDs are consecutive triples.
        private val DOORS = listOf(Door(ToaPath.SCABARAS, 46155, Tile(3559, 5155), 0),
            Door(ToaPath.APMEKEN, 46158, Tile(3562, 5146), 1), Door(ToaPath.CRONDIS, 46161, Tile(3541, 5155), 3),
            Door(ToaPath.HET, 46164, Tile(3539, 5146), 3))
        private val WARDENS_DOOR = Tile(3548, 5134)
        private val SARCOPHAGUS = Tile(3679, 5140)
        private val SARCOPHAGUS_FRONT = Tile(3680, 5142)
        private val LOOT = Tile(3679, 5141)
        /** OpenRune ToaVaultDisplayTable: unique -> the fx_cycle_* sequence that shows it above the sarcophagus. */
        private val DISPLAY = mapOf<Int?, Int>(25975 to 9508, 27226 to 9509, 27229 to 9510, 27232 to 9511, 26219 to 9512, 25985 to 9513, 27277 to 9514)
        /** cache2686 14672 placements (tile, shape, rotation) of the vault sarcophagus / barrier / tile glow, with normal + rare variant. */
        private val VAULT: List<Triple<Int, Int, List<Triple<Tile, Int, Int>>>> = listOf(
            Triple(44825, 44826, listOf(Triple(Tile(3679, 5140), 10, 2))),
            Triple(44938, 44939, listOf(
                Triple(Tile(3678, 5140), 0, 2), Triple(Tile(3678, 5141), 0, 2), Triple(Tile(3679, 5140), 0, 3), Triple(Tile(3679, 5141), 0, 1),
                Triple(Tile(3680, 5140), 0, 3), Triple(Tile(3680, 5141), 0, 1), Triple(Tile(3681, 5140), 0, 3), Triple(Tile(3681, 5141), 0, 1),
                Triple(Tile(3682, 5140), 0, 0), Triple(Tile(3682, 5141), 0, 0))),
            Triple(44996, 44997, (3679..3681).flatMap { x -> (5140..5141).map { z -> Triple(Tile(x, z), 22, 3) } }),
        )
        // Helpful_Spirit and Deposit_pot wiki map pins (source snapshots under N462-notities/toa/sources/wiki).
        // Wiki {{Map|3547,5157|r=2}} is an area, not the tile: 3547,5157 holds the solid 'Pots' 45278 (opcode 27) and every tile next
        // to it is pots/brazier/blocked decor, so the spirit was unreachable ('I can't reach that!', testclient round 11). 3546,5156 is
        // the walkable tile inside r=2 that the Nexus floor reaches (from 3546,5155).
        private val SPIRIT = Tile(3546, 5156)
        private val DEPOSIT_POT = Tile(3546, 5154)
        // ONZEKER T30: adjacent to sarcophagus46220 at3679,5140 from placements; exact NPC spawn needs OSRS capture.
        private val OSMUMTEN = Tile(3681, 5143)
        private val WARDENS_OSMUMTEN = Tile(3808, 5173, 1)
        // ONZEKER T26: the boss-room Osmumten is a server spawn (not in the map); tile = inside each arena, near the boss's crystal
        // landing (ToaRaid.ARENA_ENTRY). Zebak: on the east platform, the dry side of his pool (ToaZebakReachTests x3926+).
        // TOA-1911 (eigenaar 19-11 'Osmumten spawnt na Kephri op de verkeerde tegel, moet richting het oosten'): Kaoz Entry guide
        // 1071-1073 s (compass: screen-up = east) shows him at the EAST wall, ~2 south of Kephri's centre 3551,5409 -> 3558,5407.
        val BOSS_OSMUMTEN = mapOf(ToaPath.HET to Tile(3687, 5407, 1), ToaPath.APMEKEN to Tile(3802, 5408),
            ToaPath.SCABARAS to Tile(3558, 5407), ToaPath.CRONDIS to Tile(3930, 5408))
        // loc.sym toa_vault_chest_loc0..7 and 40-loc-placements, each mapped to the corresponding roster slot.
        private val CHESTS = listOf(Chest(Tile(3686, 5145), 1), Chest(Tile(3673, 5145), 3),
            Chest(Tile(3686, 5142), 1), Chest(Tile(3673, 5142), 3), Chest(Tile(3686, 5148), 1),
            Chest(Tile(3673, 5148), 3), Chest(Tile(3686, 5139), 1), Chest(Tile(3673, 5139), 3))
    }
}
