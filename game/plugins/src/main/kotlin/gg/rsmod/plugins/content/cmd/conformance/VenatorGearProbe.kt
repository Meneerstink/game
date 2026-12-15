package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.VenatorBow
import java.io.File

internal class VenatorGearProbe(private val run: Conformance.Run) {
    private val source = "OSRS Venator bow, 2026-12-15: https://oldschool.runescape.wiki/w/Venator_bow"
    private val weapon = EquipmentType.WEAPON.id
    private val ammo = EquipmentType.AMMO.id

    suspend fun QueueTask.probe(arena: Tile) {
        sample(arena, "charged-multi", charges = 3, bounces = 2)
        sample(arena, "last-charge-switch", charges = 1, bounces = 2, switchBow = true)
        sample(arena, "uncharged-multi", charges = 0, bounces = 0)
        sample(arena, "out-of-radius", charges = 3, bounces = 0, distance = 3)
        sample(Tile(3226, 3230), "charged-single", charges = 3, bounces = 0, multi = false)
        run.notTested("venator 23020 (OSRS 27613)", "noted variant equipment refusal", "noted item; no wearable shot setup")
        run.notTested("venator 23018/23019", "client frame, models and audible sound",
            "headless trace; client evidence is separate")
    }

    private suspend fun QueueTask.sample(
        tile: Tile,
        route: String,
        charges: Int,
        bounces: Int,
        distance: Int = 1,
        multi: Boolean = true,
        switchBow: Boolean = false,
    ) {
        if (Conformance.stopRequested) return
        val primaryTile = tile.transform(5, 0)
        val secondaryTile = primaryTile.transform(0, distance)
        check(listOf(tile, primaryTile, secondaryTile).all { it.isMulti(run.world) == multi }) {
            "Wrong combat zone for $route at $tile"
        }
        val item = if (charges == 0) "23019 (OSRS 27612)" else "23018 (OSRS 27610)"
        val entry = "venator $item $route"
        val started = run.world.currentCycle
        val archer = run.bot(tile, "VNA")
        val primary = dummy(primaryTile, "VNP")
        val secondary = dummy(secondaryTile, "VNS")
        val expectedTargets = if (bounces == 2) listOf(primary, secondary, primary) else listOf(primary)
        val targets = expectedTargets.map { "npc:${it.id}#${it.index}" }
        archer.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        archer.equipment[weapon] = VenatorBow.withEssence(Item(Items.VENATOR_BOW_UNCHARGED), charges)
        archer.equipment[ammo] = Item(Items.DRAGON_ARROW, 10)
        val file = File(run.dir, "venator-$route.tsv")
        check(GearTrace.start(archer, primary, emptySet(), file).startsWith("Gear trace active:"))
        var saved: String
        try {
            wait(2)
            val first = run.recording.events.size
            archer.attack(primary)
            for (tick in 1..6) {
                wait(1)
                if (run.recording.events.asSequence().drop(first).any { it.kind == "proj" && it.who == "VNA" }) break
            }
            archer.resetInteractions()
            Combat.reset(archer)

            val remaining = (charges - 1).coerceAtLeast(0)
            val worn = archer.equipment[weapon]
            run.check(entry, "arrow stack after one shot", archer.equipment[ammo]?.amount, source to 9)
            run.check(entry, "essence after one shot", worn?.let(VenatorBow::essence), source to remaining)
            run.check(entry, "worn variant after one shot", worn?.id,
                source to if (remaining > 0) Items.VENATOR_BOW else Items.VENATOR_BOW_UNCHARGED)

            if (switchBow) {
                val action = GearTrace.equip(archer, Items.MAGIC_SHORTBOW, "fixture-switch")
                archer.equipment[weapon] = Item(Items.MAGIC_SHORTBOW)
                GearTrace.equipResult(archer, action, "worn=${Items.MAGIC_SHORTBOW}")
            }
            wait(8)
        } finally {
            saved = GearTrace.stop(archer)
            run.retire(archer)
            run.remove(primary)
            run.remove(secondary)
        }
        run.expectTrue(entry, "trace saved", saved.startsWith("Gear trace saved:"), saved)
        val rows = file.readLines().drop(1).map { Row(it.split('\t', limit = 7)) }
        val attack = rows.singleOrNull { it.event == "ATTACK_PROCESS" }
        val impacts = rows.filter { it.event == "IMPACT" }
        val rolls = rows.filter { it.event == "ACCURACY_ROLL" || it.event == "VENATOR_BOUNCE_ROLL" }
        val launches = rows.filter { it.event == "PROJECTILE_QUEUED" }
        run.check(entry, "projectiles", launches.map(Row::target), source to targets)
        run.check(entry, "separate accuracy rolls", rolls.map(Row::target), source to targets)
        run.check(entry, "impact order", impacts.map(Row::actor), source to targets)
        run.expectTrue(entry, "launch, roll and impact share one action",
            attack != null && attack.action != "-" && (launches + rolls + impacts).all { it.action == attack.action },
            "attack=${attack?.action}, events=${(launches + rolls + impacts).map(Row::action)}")

        if (bounces > 0) {
            val primaryMax = rolls.firstOrNull()?.maxHit()
            val limit = primaryMax?.let { kotlin.math.floor(it * 2 / 3) }
            val bounceLimits = rolls.filter { it.event == "VENATOR_BOUNCE_ROLL" }.map(Row::maxHit)
            run.expectTrue(entry, "ricochet maximum is two-thirds rounded down",
                limit != null && bounceLimits == List(bounces) { limit }, "primary=$primaryMax bounces=$bounceLimits", source)
        }
        if (switchBow) {
            val equip = rows.singleOrNull { it.event == "EQUIP_RESULT" }
            val bounceImpacts = impacts.drop(1)
            run.expectTrue(entry, "delayed ricochets retain the shot after weapon switch",
                attack != null && equip != null && equip.action != attack.action && bounceImpacts.size == bounces &&
                    bounceImpacts.all { it.tick > equip.tick && it.action == attack.action },
                "switch=${equip?.tick} impacts=${bounceImpacts.map(Row::tick)}")
        }
        run.window(entry, started)
    }

    private fun dummy(tile: Tile, label: String): Npc = run.npc(1, tile, label).apply {
        attr[Sweeps.SWEEP_DUMMY_ATTR] = true
        lock = LockState.FULL
        setCurrentLifepoints(1_000_000)
    }

    private class Row(private val fields: List<String>) {
        val tick get() = fields[0].toInt()
        val action get() = fields[2]
        val event get() = fields[3]
        val actor get() = fields[4]
        val target get() = fields[5]

        fun maxHit(): Double? = fields[6].substringAfter("maxHit=", "").substringBefore(' ').toDoubleOrNull()
    }
}
