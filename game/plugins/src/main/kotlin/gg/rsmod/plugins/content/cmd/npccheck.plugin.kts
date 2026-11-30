package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.CommandServerCommands
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.combat.NpcLeash
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.combat.canEngageCombat
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.strategy.MeleeCombatStrategy

/*
 * LESSEN-HULPMIDDELEN (3) NPC-CHECK (eigenaar 30-11 'ja'; les PC-MONSTERS-STAAN-STIL: 'npc doet niets met doel X' = eerst ALLE vroege
 * returns van de gevechtslus tegen de echte afstand leggen). `npccheck <speler> <npc-index|npc-id> [r=20]`: per gate van
 * combat.plugin.kts cycle() en npc_aggro refusal() of hij doorlaat (ok) of tegenhoudt (NEE), met de getallen erbij:
 *   lock (lock.canAttack), engage (Combat.canEngage: dood/onzichtbaar/niet gespawnd/> 15 tegels), plugins (world.plugins.canAttack),
 *   leash (NpcLeash.mayPursue vanaf de spawn met de echte aanvalsafstand), reach (NpcAttacks.hasValidAttack voor data-npc's, anders
 *   Combat.inMeleeReach / afstand <= range), plus afstand (max |dx|,|dz|, zuidwest-hoek tot zuidwest-hoek), grootte, doel en aggro-straal.
 * Bij een npc-id kiest hij de dichtstbijzijnde levende npc met dat id binnen r. Testserver en live (alleen lezen, verandert niets).
 */
CommandServerCommands.handlers["npccheck"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val key = a.getOrNull(1)?.removePrefix("#")?.toIntOrNull()
    val r = a.getOrNull(2)?.toIntOrNull() ?: 20
    if (p == null || key == null) {
        "usage: npccheck <name> <npc-index|npc-id> [radius]"
    } else {
        var byIndex: Npc? = null
        val sameId = ArrayList<Npc>()
        w.npcs.forEach { n ->
            if (n.index == key) byIndex = n
            if (n.id == key && !n.isDead() && n.tile.height == p.tile.height && n.tile.isWithinRadius(p.tile, r)) sameId += n
        }
        fun cheb(n: Npc) = maxOf(Math.abs(n.tile.x - p.tile.x), Math.abs(n.tile.z - p.tile.z))
        // An id match near the player wins over an index match (ids and indexes overlap in small numbers).
        val npc: Npc? = sameId.minByOrNull { cheb(it) } ?: byIndex
        if (npc == null) {
            "npccheck: no npc index/id $key (id within $r of ${p.username})"
        } else {
            fun ok(b: Boolean) = if (b) "ok" else "NEE"
            val strategy = CombatConfigs.getCombatStrategy(npc)
            val dataRange = NpcAttacks.attackRange(npc)
            val range = dataRange ?: strategy.getAttackRange(npc)
            val lockOk = npc.lock.canAttack()
            val engage = Combat.canEngage(npc, p)
            val engage2 = npc.canEngageCombat(p)
            val plugins = w.plugins.canAttack(npc, p)
            val leash = NpcLeash.mayPursue(npc, p, range)
            val reach =
                when {
                    dataRange != null -> NpcAttacks.hasValidAttack(npc, p)
                    strategy == MeleeCombatStrategy -> Combat.inMeleeReach(npc, p, range)
                    else -> cheb(npc) <= range
                }
            val explain = if (dataRange != null) " (" + runCatching { NpcAttacks.explainReach(npc, p) }.getOrDefault("?").take(160) + ")" else ""
            val sp = npc.spawnTile
            val spawnDist = maxOf(Math.abs(p.tile.x - sp.x), Math.abs(p.tile.z - sp.z))
            val first =
                when {
                    !lockOk -> "lock"
                    !engage || !engage2 -> "engage"
                    !plugins -> "plugins"
                    !leash -> "leash"
                    !reach -> "reach (loopt nog)"
                    else -> "geen - slaat"
                }
            val t = npc.getCombatTarget()
            "npccheck ${npc.id}#${npc.index} '${npc.name}'@${npc.tile.x},${npc.tile.z},${npc.tile.height} size=${npc.getSize()} -> ${p.username}@${p.tile.x},${p.tile.z}" +
                " dist=${cheb(npc)} | lock=${ok(lockOk)}(${npc.lock}) engage=${ok(engage && engage2)}(max ${Player.NORMAL_VIEW_DISTANCE}) plugins=${ok(plugins)}" +
                " leash=${ok(leash)}(spawn ${sp.x},${sp.z} speler ${spawnDist} van spawn, walkRadius=${npc.walkRadius}, aggroRadius=${npc.combatDef.aggressiveRadius})" +
                " reach=${ok(reach)}(${strategy.javaClass.simpleName} range=$range${if (dataRange != null) " data" else ""})$explain" +
                " | doel=${when (t) { null -> "-"; is Player -> t.username; is Npc -> "${t.id}#${t.index}"; else -> "?" }} | EERSTE STOP: $first"
        }
    }
}
