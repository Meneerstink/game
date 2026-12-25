package gg.rsmod.plugins.content.items.armor

import gg.rsmod.game.Server
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.plugin.KotlinPlugin
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.combat.isAttacking
import gg.rsmod.plugins.content.combat.isBeingAttacked

/**
 * RCV-011 Q-019 root cause: combat degradation was three copies of the same timer (Barrows, PvP armour, chaotics),
 * each with its own loop and id handling, and every family nobody had copied it for (the Nex sets) never degraded.
 * This is the one table-driven model for every combat-degrading worn item, the same shape as Void's `Degradation`
 * (`charges` + `degrade` per item, depleted per combat tick) and Novite's `ChargesManager.process` (every tick).
 *
 * A row ticks once per game cycle while the wearer is attacking or being attacked. Remaining charges live in
 * [ItemAttribute.CHARGES] on the item (absent = the row's full [DegradeRow.charges]); at 0 the item becomes
 * [DegradeRow.next] (fresh charges) or turns to dust ([DegradeRow.DESTROY]).
 *
 * Values per family (sources and conflicts):
 * - Barrows/Akrisae: pristine → 100 on the first combat tick, then 22,500 ticks per stage to 0 (Void rows + 2011 wiki
 *   15 hours). SOURCE_CONFLICT: Novite uses 1,000 ticks per stage; Void only charges the 100 stage.
 * - Vesta/Statius/Zuriel/Morrigan: NO LONGER DEGRADE (owner 2026-10-11, OSRS Deadman Mode:
 *   "released with their degradation mechanic removed") - see [DeadmanGear].
 * - Chaotics: 30,000 combat ticks then broken (Void).
 * - Torva: NO LONGER DEGRADES (owner 2026-10-11, OSRS Torva). Pernix/Virtus/Zaryte bow: pristine → used (id + 2) on the first combat tick (Novite
 *   `getDegradeItemWhenCombating`, Void), used → broken (id + 1) after 60,000 combat ticks (Void; the broken ids exist in
 *   the 667 cache). Novite never breaks the used item; Void's virtus_robe_legs_used points at the robe top's broken id
 *   (data slip) — the cache legs id is used. Message "Your <item> degraded." (Novite).
 * - Crystal bow/shield: not in the table. SOURCE_BLOCKED: Void's chain has charges only on the full stage, Novite none.
 */
data class DegradeRow(
    val id: Int,
    val next: Int,
    val charges: Int,
    /** Message on the transition, given the degrading item's cache name; null for none. */
    val message: (String) -> String?,
) {
    companion object {
        const val DESTROY = -1
    }
}

/** What one combat tick does to an item: count down, or replace/destroy it with an optional message. */
data class DegradeStep(
    val charges: Int?,
    val replaceWith: Int?,
    val destroy: Boolean,
    val message: String?,
)

object DegradeTable {
    const val NEX_USED_CHARGES = 60_000

    val rows: List<DegradeRow> =
        buildList {
            // Barrows, Moon armour and the Amulet of the damned degrade by OSRS points instead (CombatPoints).
            // Owner 2026-10-11 (OSRS Deadman Mode, DeadmanGear): Vesta's / Statius's / Zuriel's / Morrigan's
            // never degrade, and neither does Torva. N457: corrupt gear has been removed completely.
            ChaoticWeapon.values().forEach { weapon ->
                add(DegradeRow(weapon.chargedId, weapon.brokenId, ChaoticWeaponCharges.MAX_CHARGES) { name -> "<col=ff0000>Your $name has degraded and broken." })
            }
            NexArmour.values().filter { it !in NexArmour.TORVA }.forEach { armour ->
                add(DegradeRow(armour.pristineId, armour.usedId, 1) { name -> "Your $name degraded." })
                add(DegradeRow(armour.usedId, armour.brokenId, NEX_USED_CHARGES) { name -> "Your $name degraded." })
            }
            // Fist of Guthix robes, coifs and shields: five stages in six hours of combat.
            addAll(gg.rsmod.plugins.content.activity.fist_of_guthix.FogRewards.DEGRADE_ROWS)
        }

    private val byId: Map<Int, DegradeRow> = rows.associateBy { it.id }

    fun rowFor(itemId: Int): DegradeRow? = byId[itemId]

    /** One combat tick for [itemId] carrying [charges] (null = never ticked); null when the item does not degrade. */
    fun step(
        itemId: Int,
        charges: Int?,
        name: String,
    ): DegradeStep? {
        val row = byId[itemId] ?: return null
        val remaining = (charges ?: row.charges) - 1
        if (remaining > 0) return DegradeStep(remaining, null, false, null)
        val destroy = row.next == DegradeRow.DESTROY
        return DegradeStep(null, if (destroy) null else row.next, destroy, row.message(name))
    }
}

/** Nex armour: pristine, used (pristine + 2) and broken (pristine + 3) ids from the 667 cache. */
enum class NexArmour(
    val pristineId: Int,
    val usedId: Int,
    val brokenId: Int,
) {
    TORVA_FULL_HELM(Items.TORVA_FULL_HELM, Items.TORVA_FULL_HELM_20137, Items.TORVA_FULL_HELM_BROKEN),
    TORVA_PLATEBODY(Items.TORVA_PLATEBODY, Items.TORVA_PLATEBODY_20141, Items.TORVA_PLATEBODY_BROKEN),
    TORVA_PLATELEGS(Items.TORVA_PLATELEGS, Items.TORVA_PLATELEGS_20145, Items.TORVA_PLATELEGS_BROKEN),
    PERNIX_COWL(Items.PERNIX_COWL, Items.PERNIX_COWL_20149, Items.PERNIX_COWL_BROKEN),
    PERNIX_BODY(Items.PERNIX_BODY, Items.PERNIX_BODY_20153, Items.PERNIX_BODY_BROKEN),
    PERNIX_CHAPS(Items.PERNIX_CHAPS, Items.PERNIX_CHAPS_20157, Items.PERNIX_CHAPS_BROKEN),
    VIRTUS_MASK(Items.VIRTUS_MASK, Items.VIRTUS_MASK_20161, Items.VIRTUS_MASK_BROKEN),
    VIRTUS_ROBE_TOP(Items.VIRTUS_ROBE_TOP, Items.VIRTUS_ROBE_TOP_20165, Items.VIRTUS_ROBE_TOP_BROKEN),
    VIRTUS_ROBE_LEGS(Items.VIRTUS_ROBE_LEGS, Items.VIRTUS_ROBE_LEGS_20169, Items.VIRTUS_ROBE_LEGS_BROKEN),
    ZARYTE_BOW(Items.ZARYTE_BOW, Items.ZARYTE_BOW_20173, Items.ZARYTE_BOW_BROKEN),
    ;

    companion object {
        /** OSRS Torva never degrades (owner 2026-10-11); the Zaryte bow keeps degrading (2011). */
        val TORVA: Set<NexArmour> = setOf(TORVA_FULL_HELM, TORVA_PLATEBODY, TORVA_PLATELEGS)
    }
}

/** Moon armour: new, degraded and broken ids (OSRS-IMPORT moons). */
enum class MoonArmour(
    val newId: Int,
    val degradedId: Int,
    val brokenId: Int,
) {
    ECLIPSE_MOON_HELM(Items.ECLIPSE_MOON_HELM, Items.ECLIPSE_MOON_HELM_DEGRADED, Items.ECLIPSE_MOON_HELM_BROKEN),
    ECLIPSE_MOON_CHESTPLATE(Items.ECLIPSE_MOON_CHESTPLATE, Items.ECLIPSE_MOON_CHESTPLATE_DEGRADED, Items.ECLIPSE_MOON_CHESTPLATE_BROKEN),
    ECLIPSE_MOON_TASSETS(Items.ECLIPSE_MOON_TASSETS, Items.ECLIPSE_MOON_TASSETS_DEGRADED, Items.ECLIPSE_MOON_TASSETS_BROKEN),
    BLUE_MOON_HELM(Items.BLUE_MOON_HELM, Items.BLUE_MOON_HELM_DEGRADED, Items.BLUE_MOON_HELM_BROKEN),
    BLUE_MOON_CHESTPLATE(Items.BLUE_MOON_CHESTPLATE, Items.BLUE_MOON_CHESTPLATE_DEGRADED, Items.BLUE_MOON_CHESTPLATE_BROKEN),
    BLUE_MOON_TASSETS(Items.BLUE_MOON_TASSETS, Items.BLUE_MOON_TASSETS_DEGRADED, Items.BLUE_MOON_TASSETS_BROKEN),
    BLOOD_MOON_HELM(Items.BLOOD_MOON_HELM, Items.BLOOD_MOON_HELM_DEGRADED, Items.BLOOD_MOON_HELM_BROKEN),
    BLOOD_MOON_CHESTPLATE(Items.BLOOD_MOON_CHESTPLATE, Items.BLOOD_MOON_CHESTPLATE_DEGRADED, Items.BLOOD_MOON_CHESTPLATE_BROKEN),
    BLOOD_MOON_TASSETS(Items.BLOOD_MOON_TASSETS, Items.BLOOD_MOON_TASSETS_DEGRADED, Items.BLOOD_MOON_TASSETS_BROKEN),
}

class EquipmentDegradation(
    r: PluginRepository,
    world: World,
    server: Server,
) : KotlinPlugin(r, world, server) {
    private val degradeCheck = TimerKey()

    init {
        on_login {
            player.timers[degradeCheck] = 1
        }

        on_timer(degradeCheck) {
            if (player.isAttacking() || player.isBeingAttacked()) {
                tick(player)
                pointsTick(player)
                gg.rsmod.plugins.content.items.osrs.SerpentineHelm.combatTick(player)
            } else {
                gg.rsmod.plugins.content.items.osrs.SerpentineHelm.resetCombat(player)
                player.attr.remove(pointTicks)
            }
            player.timers[degradeCheck] = 1
        }
    }

    /** Combat ticks of the current combat session for [CombatPoints] (absent = out of combat). */
    private val pointTicks = gg.rsmod.game.model.attr.AttributeKey<Int>()

    /**
     * OSRS points ([CombatPoints]): one point off every worn Barrows / Moon / Amulet of the damned item on the first combat tick of
     * a combat session ("immediately degrade by 1 point when the player enters combat") and one more every 90 ticks of it.
     */
    private fun pointsTick(player: Player) {
        val ticks = player.attr[pointTicks]
        val spend = ticks == null || (ticks + 1) % CombatPoints.TICKS_PER_POINT == 0
        player.attr[pointTicks] = if (ticks == null) 0 else ticks + 1
        if (!spend) return
        for (slot in 0 until player.equipment.capacity) {
            val item = player.equipment[slot] ?: continue
            // PROJECT48 S20 Sigil of Barrows: Barrows armour does not degrade.
            if (BarrowsPiece.forId(item.id) != null && gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.effective(player, gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.BARROWS)) continue
            val spent = CombatPoints.spend(item) ?: continue
            val next = spent.item
            val def = player.world.definitions.get(ItemDef::class.java, item.id)
            when {
                next == null -> player.equipment[slot] = null
                next.id == item.id || player.world.definitions.get(ItemDef::class.java, next.id).equipSlot == def.equipSlot -> player.equipment[slot] = next
                else -> {
                    // A stage this cache cannot wear comes off into the inventory (or onto the floor) - never deleted.
                    player.equipment[slot] = null
                    if (!player.inventory.add(next, applyCreationRedirect = false).hasSucceeded()) {
                        player.world.spawn(gg.rsmod.game.model.entity.GroundItem(next, player.tile, player))
                    }
                }
            }
            spent.message?.let { player.message(it) }
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "degrade point ${player.username} ${item.id} -> ${next?.id ?: "dust"} points=${next?.attr?.get(gg.rsmod.game.model.item.ItemAttribute.DEGRADE_POINTS)}" }
        }
    }

    private fun tick(player: Player) {
        for (slot in 0 until player.equipment.capacity) {
            val item = player.equipment[slot] ?: continue
            if (DegradeTable.rowFor(item.id) == null) continue
            val def = player.world.definitions.get(ItemDef::class.java, item.id)
            val step = DegradeTable.step(item.id, item.attr[ItemAttribute.CHARGES], def.name) ?: continue
            if (step.charges != null) {
                item.attr[ItemAttribute.CHARGES] = step.charges
                continue
            }
            // Owner 2026-09-29 ("torva / eclipse / blue moon vanish from my body"): `remove` zeroes the removed Item's amount, so
            // the replacement used to be created with amount 0, refused by `add`, and the worn piece was deleted on the first
            // combat tick. The next stage now replaces the piece in its own slot with the amount read before anything changes.
            val amount = item.amount
            val next = step.replaceWith
            val nextWearable = next != null && player.world.definitions.get(ItemDef::class.java, next).equipSlot == def.equipSlot
            player.equipment[slot] = if (next != null && nextWearable) Item(next, amount) else null
            if (next != null && !nextWearable) {
                // A stage that cannot be worn (Barrows "0", the 667 broken pieces that need repairing) comes off: into the
                // inventory, or at the player's feet when it is full - never deleted.
                if (!player.inventory.add(Item(next, amount), applyCreationRedirect = false).hasSucceeded()) {
                    player.world.spawn(gg.rsmod.game.model.entity.GroundItem(next, amount, player.tile, player))
                }
            }
            step.message?.let { player.message(it) }
        }
    }
}
