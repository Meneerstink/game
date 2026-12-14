package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.action.EquipAction
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.game.model.timer.SPECIAL_ATTACK_TIMER
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.Burns
import gg.rsmod.plugins.content.items.osrs.MoonSets
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

internal class EclipseGearProbe(private val run: Conformance.Run) {
    private val source = "OSRS Wiki Eclipse atlatl, snapshot 2026-12-12: https://oldschool.runescape.wiki/w/Eclipse_atlatl"
    private val burnSource = "OSRS Wiki Eclipse Moon armour, snapshot 2026-12-12: https://oldschool.runescape.wiki/w/Eclipse_Moon_armour"
    private val setIds = listOf(Items.ECLIPSE_MOON_HELM, Items.ECLIPSE_MOON_CHESTPLATE, Items.ECLIPSE_MOON_TASSETS)
    private lateinit var archer: Client
    private lateinit var dummy: Npc

    suspend fun QueueTask.probe(arena: Tile, negativeFixture: Boolean) {
        archer = run.bot(arena, "EGA")
        dummy = run.npc(1, arena.transform(1, 0), "EGD")
        dummy.attr[Sweeps.SWEEP_DUMMY_ATTR] = true
        dummy.lock = LockState.FULL
        archer.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        dummy.setCurrentLifepoints(1_000_000)
        wait(2)
        val setup = "eclipse setup"
        for (id in setIds + listOf(Items.ATLATL_DART, Items.ECLIPSE_ATLATL)) {
            archer.inventory[0] = Item(id, if (id == Items.ATLATL_DART) 1_000 else 1)
            val option = if (id in setIds) "Wear" else "Wield"
            val queued = queueEquip(0, option)
            wait(2)
            val slot = archer.world.definitions.get(ItemDef::class.java, id).equipSlot
            run.expectTrue(setup, "inventory route equips $id", queued && archer.equipment[slot]?.id == id,
                "queued=$queued slot=$slot actual=${archer.equipment[slot]?.id}", "local loaded item $id")
        }
        run.expectTrue(setup, "full set worn", MoonSets.eclipseBurnActive(archer), "gear=${archer.equipment[3]?.id}", source)
        if (!MoonSets.eclipseBurnActive(archer)) return
        val controlled = "eclipse controlled rolls"
        run.check(controlled, "hit below threshold procs", MoonSets.rollEclipseBurn(archer, true) { 0.199 }, burnSource to true)
        run.check(controlled, "exact threshold excluded", MoonSets.rollEclipseBurn(archer, true) { 0.2 }, burnSource to false)
        run.check(controlled, "miss skips proc roll", MoonSets.rollEclipseBurn(archer, false) { error("rolled on miss") }, burnSource to false)
        if (negativeFixture) {
            run.check(controlled, "deliberately wrong fixture", MoonSets.rollEclipseBurn(archer, true) { 0.199 }, burnSource to false)
        }

        val full = sample("eclipse full set", "eclipse-full.tsv", 96)
        val hits = full.count { it.kind == "ACCURACY_ROLL" && "landed=true" in it.detail }
        val rolls = full.count { it.kind == "ECLIPSE_PROC_ROLL" }
        val applied = full.count { it.kind == "BURN_APPLIED" }
        run.check("eclipse full set", "every successful accuracy roll attempts the proc", rolls, burnSource to hits)
        if (hits < 64) run.notTested("eclipse full set", "20% live proc rate", "only $hits eligible hits from 96 attempts")
        else {
            val expected = hits * .2
            val tolerance = 4 * sqrt(hits * .2 * .8)
            val triggers = full.count { it.kind == "ECLIPSE_PROC_ROLL" && it.detail.substringAfter("roll=").toDouble() < .2 }
            run.expectTrue("eclipse full set", "20% live proc rate", abs(triggers - expected) <= tolerance,
                "$triggers/$hits, applied=$applied", "$burnSource (four standard deviations)")
        }
        checkBurnTimeline(full)

        val helm = EquipmentType.HEAD.id
        val helmId = archer.equipment[helm]?.id
        val removed = EquipAction.unequip(archer, helm)
        run.expectTrue("eclipse partial set", "helm removed", archer.equipment[helm] == null, removed.name)
        run.check("eclipse partial set", "skips proc even on low roll",
            MoonSets.rollEclipseBurn(archer, true) { error("rolled without full set") }, burnSource to false)
        val partial = sample("eclipse partial set", "eclipse-partial.tsv", 36)
        run.expectTrue("eclipse partial set", "eligible accuracy results observed",
            partial.any { it.kind == "ACCURACY_ROLL" && "landed=true" in it.detail }, "accuracy=${partial.count { it.kind == "ACCURACY_ROLL" }}")
        run.check("eclipse partial set", "no new burn roll or stack",
            partial.count { it.kind in setOf("ECLIPSE_PROC_ROLL", "BURN_APPLIED") }, burnSource to 0)

        val inventorySlot = archer.inventory.rawItems.indexOfFirst { it != null && it.id == helmId }
        val queued = queueEquip(inventorySlot, "Wear")
        wait(2)
        run.expectTrue("eclipse special", "helm equipped again", queued && archer.equipment[helm]?.id == helmId,
            "inventorySlot=$inventorySlot queued=$queued helm=${archer.equipment[helm]?.id}")
        val special = traced("eclipse-special.tsv") {
            repeat(40) {
                if (Burns.totalDamage(dummy) == 0) shot()
            }
            val remaining = Burns.totalDamage(dummy)
            run.expectTrue("eclipse special", "target has a natural burn before the special", remaining > 0, "remaining=$remaining", source)
            if (remaining > 0) {
                val ammo = archer.equipment[EquipmentType.AMMO.id]?.amount
                AttackTab.setEnergy(archer, 100)
                archer.timers[SPECIAL_ATTACK_TIMER] = 100
                AttackTab.clickSpecialBar(archer)
                shot(special = true)
                run.check("eclipse special", "50 special energy spent", AttackTab.getEnergy(archer), source to 50)
                run.check("eclipse special", "no dart consumed", archer.equipment[EquipmentType.AMMO.id]?.amount, source to ammo)
                run.check("eclipse special", "remaining burn removed", Burns.totalDamage(dummy), source to 0)
                wait(12)
            }
        }
        val specialId = special.singleOrNull { it.kind == "ATTACK_PROCESS" && "kind=special" in it.detail }?.id
        val specialEvents = special.filter { specialId != null && it.id == specialId }
        val consumed = specialEvents.singleOrNull { it.kind == "BURN_CONSUMED" }
        val hit = specialEvents.singleOrNull { it.kind == "HIT_RESOLVE" }
        run.expectTrue("eclipse special", "consumption, magic accuracy and impact share the special ID",
            consumed != null && specialEvents.any { it.kind == "ACCURACY_ROLL" && "style=magic" in it.detail } &&
                hit != null && specialEvents.any { it.kind == "IMPACT" },
            "id=$specialId events=${specialEvents.map { it.kind }}", source)
        run.notTested("eclipse special", "real client visuals and sound", "eclipse-special.tsv lists server events")
    }

    private fun queueEquip(slot: Int, option: String): Boolean =
        Bots.itemOption(archer, slot, option) || Bots.itemOption(archer, slot, "Equip") || Bots.itemOption(archer, slot, "Wear")

    private fun checkBurnTimeline(events: List<Event>) {
        val byAction = events.groupBy(Event::id)
        val applies = events.filter { it.kind == "BURN_APPLIED" }
        val firstComplete = applies.firstOrNull { applied ->
            byAction[applied.id].orEmpty().count { it.kind == "BURN_IMPACT_SHARE" } == 10
        }
        if (firstComplete == null) {
            run.notTested("eclipse full set", "burn share interval and lifetime", "no complete single attack's burn was captured")
            return
        }
        val ticks = byAction[firstComplete.id].orEmpty().filter { it.kind == "BURN_IMPACT_SHARE" }.map(Event::tick)
        run.check("eclipse full set", "one burn pays 10 shares", ticks.size, burnSource to 10)
        run.check("eclipse full set", "burn pay-outs four game ticks apart", ticks.zipWithNext { a, b -> b - a }.distinct(), burnSource to listOf(4))
        run.expectTrue("eclipse full set", "burn keeps the original launch ID", byAction[firstComplete.id].orEmpty().any { it.kind == "PROJECTILE_QUEUED" },
            "action=${firstComplete.id} applied=${firstComplete.tick} ticks=$ticks")
    }

    private suspend fun QueueTask.sample(entry: String, report: String, count: Int): List<Event> {
        val from = run.world.currentCycle
        val events = traced(report) {
            repeat(count) { if (!Conformance.stopRequested) shot() }
            wait(42)
        }
        run.window(entry, from)
        run.check(entry, "one processed shot per attempt", events.count { it.kind == "ACCURACY_ROLL" }, "isolated attack input" to count)
        return events
    }

    private suspend fun QueueTask.traced(fileName: String, body: suspend QueueTask.() -> Unit): List<Event> {
        val file = File(run.dir, fileName)
        check(GearTrace.start(archer, dummy, setOf(Items.ECLIPSE_ATLATL), file).startsWith("Gear trace active:"))
        try { body() } finally { GearTrace.stop(archer) }
        val lines = file.readLines()
        check(lines.lastOrNull()?.split('\t')?.getOrNull(3) == "END") { "Incomplete trace $fileName" }
        return lines.drop(1).map { line ->
            val fields = line.split('\t', limit = 7)
            Event(fields[0].toInt(), fields[2], fields[3], fields[6])
        }
    }

    private suspend fun QueueTask.shot(special: Boolean = false) {
        val from = run.world.currentCycle
        val start = run.recording.events.size
        dummy.setCurrentLifepoints(1_000_000)
        archer.timers.remove(ATTACK_DELAY)
        archer.attack(dummy)
        for (tick in 1..6) {
            wait(1)
            val sawLaunch = run.recording.events.asSequence().drop(start).any {
                it.cycle >= from && if (special) it.who == "EGA" && it.kind == "out" && it.text.startsWith("anim ") &&
                    !it.text.startsWith("anim id=-1 ") else it.kind == "proj" && "to=EGD " in it.text
            }
            if (sawLaunch) break
        }
        archer.resetInteractions()
        Combat.reset(archer)
        wait(3)
    }

    private data class Event(val tick: Int, val id: String, val kind: String, val detail: String)
}
