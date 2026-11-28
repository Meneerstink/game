package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.content.mechanics.clan.ClanWarArena
import gg.rsmod.plugins.content.mechanics.clan.ClanWarsMatch

/**
 * LANCERING soort 11 (MEERSPELER, 28-11, CLANWARS-KILLS): `cwprobe <teamtestbotA> <teamtestbotB>` - a started Clan War with A in
 * team 1 and B in team 2 (the match is built directly: the clan/challenge screens are not what is tested), then B dies:
 * (1) knock-out, B killed by A in the arena -> 1 kill for team 1, B off his team, the war ends; (2) first to 25 kills -> 1 kill,
 * B off his team, the war goes on; (3) B dies OUTSIDE the arena -> no kill, B stays in his team. In (1) and (2) B carries a whip:
 * the war is a safe death, so B must still have it after the respawn. '[cwprobe] OK|FOUT'. Test server + team bots only.
 */
gg.rsmod.game.CommandServerCommands.handlers["cwprobe"] = { w, a ->
    val pa = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    val pb = w.getPlayerForName(a.getOrNull(1) ?: "") as? Client
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "cwprobe: test server only"
    } else if (pa == null || pb == null || listOf(pa, pb).any { !it.username.lowercase().startsWith("teamtestbot") }) {
        "usage: cwprobe <teamtestbotA> <teamtestbotB> (both online)"
    } else if (ClanWarsMatch.active != null) {
        "cwprobe: a clan war is already running"
    } else {
        val whip = 4151
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[cwprobe] $s" }
        data class Case(val name: String, val victory: Int, val inArena: Boolean, val expKills: Int, val expBInTeam: Boolean, val expActive: Boolean)
        val cases =
            listOf(
                Case("knock-out, B killed in the arena", -1, true, 1, false, false),
                Case("first to 25, B killed in the arena", 25, true, 1, false, true),
                Case("first to 25, B dies outside the arena", 25, false, 0, true, true),
            )
        w.queue {
            var bad = 0
            for (c in cases) {
                ClanWarsMatch.active = null
                for (p in listOf(pa, pb)) {
                    p.inventory.removeAll(); p.equipment.removeAll()
                    p.timers.remove(gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER)
                    p.setCurrentLifepoints(p.getMaximumLifepoints())
                }
                val m = ClanWarsMatch("cwprobe-a", "cwprobe-b", ClanWarArena.CLASSIC_AREA)
                m.victoryType = c.victory
                m.started = true
                m.firstPlayers.add(pa)
                m.secondPlayers.add(pb)
                pa.moveTo(m.arena.firstSpawn())
                pb.moveTo(if (c.inArena) m.arena.firstSpawn().transform(1, 0, 0) else Tile(3222, 3218, 0))
                if (c.inArena) pb.inventory.add(Item(whip, 1))
                ClanWarsMatch.active = m
                repeat(4) { wait(1) }
                pb.setCurrentLifepoints(10)
                pb.hit(50, source = pa)
                repeat(16) { wait(1) }
                val kills = m.firstKills
                val bInTeam = m.teamOf(pb) == 2
                val active = ClanWarsMatch.active === m
                val whipKept = !c.inArena || pb.inventory.getItemCount(whip) == 1
                val ok = kills == c.expKills && bInTeam == c.expBInTeam && active == c.expActive && whipKept && !pb.isDead()
                if (!ok) bad++
                log("${if (ok) "OK" else "FOUT"} | ${c.name} | kills=$kills (verwacht ${c.expKills}) B-in-team=$bInTeam (${c.expBInTeam}) war-actief=$active (${c.expActive}) whip-bewaard=$whipKept | B op ${pb.tile.x},${pb.tile.z}")
            }
            ClanWarsMatch.active = null
            for (p in listOf(pa, pb)) { p.inventory.removeAll(); p.setCurrentLifepoints(p.getMaximumLifepoints()) }
            log("EINDE ${cases.size} gevallen, $bad fout")
        }
        "cwprobe: ${cases.size} cases started for ${pa.username} + ${pb.username} (log '[cwprobe]')"
    }
}
