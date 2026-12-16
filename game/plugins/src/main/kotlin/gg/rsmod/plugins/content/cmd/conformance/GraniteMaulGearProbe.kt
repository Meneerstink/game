package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.GraniteMaul
import java.io.File

internal class GraniteMaulGearProbe(private val run: Conformance.Run) {
    private val source = "https://oldschool.runescape.wiki/w/Granite_maul"

    suspend fun QueueTask.probe(arena: Tile) {
        sample(arena, Items.GRANITE_MAUL, smashes = 1, remainingEnergy = 40, cooldown = null)
        if (!Conformance.stopRequested) {
            sample(arena, Items.GRANITE_MAUL_ORNATE_HANDLE, smashes = 2, remainingEnergy = 0, cooldown = 4)
        }
    }

    private suspend fun QueueTask.sample(tile: Tile, weapon: Int, smashes: Int, remainingEnergy: Int, cooldown: Int?) {
        val label = "quick-smash $weapon"
        val start = run.world.currentCycle
        val attacker = run.bot(tile, "QSA")
        val target = run.npc(1, tile.transform(1, 0), "QST").apply {
            attr[Sweeps.SWEEP_DUMMY_ATTR] = true
            lock = LockState.FULL
            setCurrentLifepoints(1_000_000)
        }
        val trace = File(run.dir, "quick-smash-$weapon.tsv")
        val expectedAccuracy: Double
        val expectedMaxHit: Double
        try {
            attacker.equipment[EquipmentType.WEAPON.id] = Item(weapon)
            check(GearTrace.start(attacker, target, emptySet(), trace).startsWith("Gear trace active:"))
            wait(2)
            AttackTab.setEnergy(attacker, 100)
            if (cooldown == null) attacker.timers.remove(ATTACK_DELAY) else attacker.timers[ATTACK_DELAY] = cooldown
            expectedAccuracy = MeleeCombatFormula.getAccuracy(attacker, target)
            expectedMaxHit = MeleeCombatFormula.getMaxHit(attacker, target)
            val fired = if (smashes == 1) {
                attacker.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 1)
                GraniteMaul.onCombatCycle(attacker, target)
            } else {
                GraniteMaul.smash(attacker, target, doubled = true)
            }
            run.expectTrue(label, "Quick Smash fired", fired, "weapon=$weapon")
            run.check(label, "energy remaining", AttackTab.getEnergy(attacker), source to remainingEnergy)
            val after = if (attacker.timers.has(ATTACK_DELAY)) attacker.timers[ATTACK_DELAY] else null
            run.expectTrue(label, "attack cooldown retained", after == cooldown, "before=$cooldown after=$after")
            wait(3)
        } finally {
            GearTrace.stop(attacker)
            run.retire(attacker)
            run.remove(target)
        }

        val rows = trace.readLines().drop(1).map { MeleeSpecialGearProbe.Row(it.split('\t', limit = 7)) }
        val attack = rows.singleOrNull { it.event == "ATTACK_PROCESS" && it.value("special") == "quick-smash" }
        val actionRows = rows.filter { attack != null && it.action == attack.action }
        val rolls = actionRows.filter { it.event == "ACCURACY_ROLL" }
        val queued = actionRows.filter { it.event == "HIT_QUEUED" }
        val impacts = actionRows.filter { it.event == "IMPACT" }
        run.expectTrue(label, "actual unboosted rolls", rolls.size == smashes && rolls.all {
            it.validRoll() && it.value("accuracy").toDoubleOrNull() == expectedAccuracy &&
                it.value("maxHit").toDoubleOrNull() == expectedMaxHit
        }, rolls.joinToString { it.detail })
        run.check(label, "queued as instant hits", queued.map { it.value("delay") }, source to List(smashes) { "0" })
        run.expectTrue(label, "all impacts share the first hit cycle", attack != null && impacts.size == smashes &&
            impacts.map { it.tick }.distinct().singleOrNull()?.let { it - attack.tick in 0..1 } == true,
            "attack=${attack?.tick} impacts=${impacts.map { it.tick }}")
        for ((event, id) in listOf("ANIMATION_QUEUED" to GraniteMaul.ANIMATION,
            "SYNTH_SOUND_PACKET" to Sfx.QUICKSMASH)) {
            run.check(label, event, actionRows.count { it.event == event && it.value("id") == id.toString() },
                "78legacy Quick Smash" to smashes)
        }
        // The update block deduplicates identical spot animations queued in the same tick.
        run.check(label, "GFX_QUEUED", actionRows.count {
            it.event == "GFX_QUEUED" && it.value("id") == GraniteMaul.GRAPHIC.toString()
        }, "78legacy UpdateBlockBuffer.putGraphic" to 1)
        run.window(label, start)
    }
}
