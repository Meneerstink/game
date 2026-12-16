package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import java.io.File

internal class HeavyBallistaGearProbe(private val run: Conformance.Run) {
    private val source = "https://oldschool.runescape.wiki/w/Heavy_ballista"

    suspend fun QueueTask.probe(arena: Tile) {
        sample(arena, Items.HEAVY_BALLISTA, pvp = false)
        if (!Conformance.stopRequested) {
            sample(Tile(3096, 3530, 0), Items.HEAVY_BALLISTA_OR, pvp = true)
        }
    }

    private suspend fun QueueTask.sample(tile: Tile, weapon: Int, pvp: Boolean) {
        val label = "concentrated-shot $weapon"
        val start = run.world.currentCycle
        val attacker = run.bot(tile, "BSA")
        val targetTile = tile.transform(if (pvp) 5 else 3, 0)
        val target: Pawn = if (pvp) {
            run.bot(targetTile, "BST").apply { setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1) }
        } else {
            run.npc(1, targetTile, "BST").apply {
                attr[Sweeps.SWEEP_DUMMY_ATTR] = true
                lock = LockState.FULL
                setCurrentLifepoints(1_000_000)
            }
        }
        val ammo = Items.OSRS_DRAGON_JAVELIN
        val hitDelay = if (pvp) 3 else 2
        val trace = File(run.dir, "concentrated-shot-$weapon.tsv")
        val expectedAccuracy: Double
        val expectedMaxHit: Double
        try {
            attacker.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
            attacker.equipment[EquipmentType.WEAPON.id] = Item(weapon)
            attacker.equipment[EquipmentType.AMMO.id] = Item(ammo, 2)
            if (pvp) {
                attacker.inventory.add(Item(Items.COINS_995, 200_000))
                PvpSkull.applyTestSkull(attacker)
            }
            check(GearTrace.start(attacker, target, emptySet(), trace).startsWith("Gear trace active:"))
            wait(2)
            expectedAccuracy = RangedCombatFormula.getAccuracy(attacker, target, specialAttackMultiplier = 1.25)
            expectedMaxHit = RangedCombatFormula.getMaxHit(attacker, target, specialAttackMultiplier = 1.25)
            AttackTab.setEnergy(attacker, 100)
            attacker.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 1)
            attacker.attack(target)
            for (tick in 1..6) {
                wait(1)
                if (!AttackTab.isSpecialEnabled(attacker)) break
            }
            attacker.resetInteractions()
            Combat.reset(attacker)
            run.check(label, "energy remaining", AttackTab.getEnergy(attacker), source to 35)
            run.check(label, "one javelin spent", attacker.equipment[EquipmentType.AMMO.id]?.amount, "78legacy no recovery device" to 1)
            wait(4)
        } finally {
            GearTrace.stop(attacker)
            run.retire(attacker)
            when (target) {
                is Client -> run.retire(target)
                is Npc -> run.remove(target)
            }
        }

        val rows = trace.readLines().drop(1).map { MeleeSpecialGearProbe.Row(it.split('\t', limit = 7)) }
        val attack = rows.singleOrNull { it.event == "ATTACK_PROCESS" && it.value("kind") == "special" }
        val actionRows = rows.filter { attack != null && it.action == attack.action }
        val roll = actionRows.singleOrNull { it.event == "ACCURACY_ROLL" && it.value("special") == "concentrated-shot" }
        run.expectTrue(label, "actual boosted roll", roll != null && roll.validRoll() &&
            roll.value("ammo") == ammo.toString() && roll.value("accuracy").toDoubleOrNull() == expectedAccuracy &&
            roll.value("maxHit").toDoubleOrNull() == expectedMaxHit, roll?.detail ?: "missing roll")
        val delay = actionRows.singleOrNull { it.event == "HIT_QUEUED" }?.value("delay")?.toIntOrNull()
        val impact = actionRows.singleOrNull { it.event == "IMPACT" }
        run.check(label, "queue and impact timing", delay to impact?.let { it.tick - (attack?.tick ?: start) },
            "78legacy travel at ${if (pvp) 5 else 3} tiles" to (hitDelay to hitDelay))
        val animation = if (pvp) OsrsSeq.BALLISTA_SPECIAL_ATTACK else OsrsSeq.BALLISTA_SPECIAL_ATTACK_PVN
        for ((event, id) in listOf("ANIMATION_QUEUED" to animation, "GFX_QUEUED" to OsrsGfx.BALLISTA_SPECIAL,
            "PROJECTILE_QUEUED" to OsrsGfx.DRAGON_JAVELIN_TRAVEL, "SYNTH_SOUND_PACKET" to Sfx.POWERSHOT)) {
            run.check(label, event, actionRows.count { it.event == event && it.value("id") == id.toString() },
                "78legacy Concentrated Shot" to 1)
        }
        run.window(label, start)
    }
}
