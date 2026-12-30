package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId

/** DMM corrupted weapons are unrelated to native corrupt Ancient Warriors gear (N457). */
object CorruptedWeapons {
    const val SCYTHE_CAPACITY = 20_000
    const val SCYTHE_ATTACK_SOURCE = 8056 // RuneLite gameval SCYTHE_OF_VITUR_ATTACK; cache2686.

    /** Presentation only: retain the wielded item's real bonuses, charges and special formula. */
    fun presentationBase(id: Int): Int = when {
        ItemId.VOIDWAKER.matches(id) -> Items.VOIDWAKER
        ItemId.CLAWS.matches(id) -> Items.DRAGON_CLAWS
        ItemId.GODSWORD.matches(id) -> Items.ARMADYL_GODSWORD
        ItemId.TWISTED_BOW.matches(id) -> Items.TWISTED_BOW
        ItemId.DARK_BOW.matches(id) -> Items.DARK_BOW
        ItemId.VOLATILE.matches(id) -> Items.VOLATILE_NIGHTMARE_STAFF
        else -> DeadmanCosmetics.base(id) ?: id
    }

    fun attackAnimation(id: Int, style: Int): Int? = when {
        isScythe(id) -> Dmm2Ids.seq(SCYTHE_ATTACK_SOURCE)
        // Wiki rev15262511: Slash Sword (Chop/Slash/Lunge/Block). Same classic style set as Voidwaker.
        ItemId.KHOPESH.matches(id) -> if (style == 2) gg.rsmod.plugins.content.items.osrs.OsrsSeq.HUMAN_SWORD_STAB
            else gg.rsmod.plugins.content.items.osrs.OsrsSeq.HUMAN_SWORD_SLASH
        else -> null
    }

    /** Category fallback for silent sequences, matching each underlying weapon; never substitute its stats. */
    fun swingSound(id: Int, style: gg.rsmod.game.model.combat.StyleType): Int? {
        val sounds = gg.rsmod.plugins.content.items.osrs.OsrsWeaponSounds
        return when {
            // Existing OSRS Scythe category cues; List of sound IDs rev in phase5-sources/sound-list.json.
            // Vitur-specific server audio is not encoded in seq8056; the category fallback is an explicit source-policy choice.
            isScythe(id) -> when (style) {
                gg.rsmod.game.model.combat.StyleType.STAB -> gg.rsmod.plugins.api.cfg.Sfx.SCYTHE_STAB
                gg.rsmod.game.model.combat.StyleType.CRUSH -> gg.rsmod.plugins.api.cfg.Sfx.SCYTHE_DOUBLE
                else -> gg.rsmod.plugins.api.cfg.Sfx.SCYTHE_SLASH
            }
            ItemId.VOIDWAKER.matches(id) || ItemId.KHOPESH.matches(id) -> sounds.SWORD.of(style)
            // Claude 17-11: Volatile uses its base staff's own cue (test client: base 23084 = 2555, STAFF.of gave 2556).
            ItemId.SHADOW.matches(id) || ItemId.SHADOW_EMPTY.matches(id) -> sounds.STAFF.of(style)
            else -> sounds.melee(presentationBase(id), style)
        }
    }
    /** Source cache2686 param14; dark bow=7 (param13 range6), resolving the contradictory wiki infobox. */
    fun attackSpeed(id: Int?): Int? = when {
        ItemId.VOIDWAKER.matches(id) || ItemId.CLAWS.matches(id) || ItemId.KHOPESH.matches(id) -> 4
        ItemId.GODSWORD.matches(id) || ItemId.TWISTED_BOW.matches(id) -> 6
        isScythe(id) || ItemId.SHADOW.matches(id) || ItemId.VOLATILE.matches(id) -> 5
        ItemId.DARK_BOW.matches(id) -> 7
        else -> null
    }
    fun specialBase(id: Int): Int = when {
        ItemId.VOIDWAKER.matches(id) -> Items.VOIDWAKER
        ItemId.CLAWS.matches(id) -> Items.DRAGON_CLAWS
        ItemId.GODSWORD.matches(id) -> Items.ARMADYL_GODSWORD
        ItemId.DARK_BOW.matches(id) -> Items.DARK_BOW
        ItemId.VOLATILE.matches(id) -> Items.VOLATILE_NIGHTMARE_STAFF
        else -> DeadmanCosmetics.base(id) ?: id
    }
    fun bowBase(id: Int?): Int? = when {
        ItemId.TWISTED_BOW.matches(id) -> Items.TWISTED_BOW
        ItemId.DARK_BOW.matches(id) -> Items.DARK_BOW
        else -> DeadmanCosmetics.base(id)
    }
    /**
     * Charged scythe -> its uncharged item: the DMM corrupted scythe and the OSRS Scythe of Vitur family (OSRS-ONTBREKEND-2012/01,
     * [gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons]: plain, holy, sanguine). Same OSRS rules for all: 3 hits on a large
     * target / the arc, 1 charge per hit swing, 300 blood runes per 100 charges, max 20,000.
     */
    val SCYTHE_PAIRS: Map<Int, Int> get() {
        val charged = ItemId.SCYTHE.local
        val empty = ItemId.SCYTHE_EMPTY.local
        val known = scythePairs
        // Follows Dmm2Ids: a first call before (or with other) installed ids must not freeze the corrupted scythe out of the map.
        if (known != null && known.first == charged && known.second == empty) return known.third
        val map = LinkedHashMap(gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.SCYTHE_UNCHARGED_FOR)
        if (charged != null && empty != null) map[charged] = empty
        scythePairs = Triple(charged, empty, map)
        return map
    }
    @Volatile private var scythePairs: Triple<Int?, Int?, Map<Int, Int>>? = null
    fun isChargedScythe(id: Int?): Boolean = id != null && id in SCYTHE_PAIRS.keys
    fun isUnchargedScythe(id: Int?): Boolean = id != null && id in SCYTHE_PAIRS.values
    /** The uncharged item of a charged scythe (null for anything else). */
    fun scytheEmptyOf(id: Int): Int? = SCYTHE_PAIRS[id]
    /** The charged item of a (charged or uncharged) scythe. */
    fun scytheChargedOf(id: Int): Int? = if (id in SCYTHE_PAIRS.keys) id else SCYTHE_PAIRS.entries.firstOrNull { it.value == id }?.key
    fun isScythe(id: Int?): Boolean = isChargedScythe(id) || isUnchargedScythe(id)
    /** Charged scythe hits a large target up to three times, each independent accuracy, max/2 rounded down at each step. */
    fun scytheMaxHits(max: Int, targetSize: Int): List<Int> = (0 until targetSize.coerceIn(1, 3)).map { max.coerceAtLeast(0) shr it }
    /** Wiki Scythe of Vitur rev15398553: three adjacent squares in the direction of the primary target. */
    fun scytheArc(origin: gg.rsmod.game.model.Tile, facing: gg.rsmod.game.model.Tile): List<gg.rsmod.game.model.Tile> {
        if (origin.height != facing.height) return emptyList()
        val dx = (facing.x - origin.x).coerceIn(-1, 1)
        val dz = (facing.z - origin.z).coerceIn(-1, 1)
        if (dx == 0 && dz == 0) return emptyList()
        return (-1..1).flatMap { x -> (-1..1).map { z -> x to z } }
            .filter { (x, z) -> x * dx + z * dz > 0 && kotlin.math.abs(x * dz - z * dx) <= 1 }
            .map { (x, z) -> origin.transform(x, z) }
    }

    /** Primary first, up to three hit slots total; extras obey the same combat/multi/line-of-sight checks as the swing. */
    fun scytheTargets(player: Player, primary: gg.rsmod.game.model.entity.Pawn): List<gg.rsmod.game.model.entity.Pawn> {
        val out = MutableList(primary.getSize().coerceIn(1, 3)) { primary }
        if (out.size == 3) return out
        val facing = gg.rsmod.game.model.Tile(
            player.tile.x.coerceIn(primary.tile.x, primary.tile.x + primary.getSize() - 1),
            player.tile.z.coerceIn(primary.tile.z, primary.tile.z + primary.getSize() - 1), primary.tile.height)
        val arc = scytheArc(player.tile, facing)
        if (!player.tile.isMulti(player.world) || !primary.tile.isMulti(player.world)) return out
        val candidates: List<gg.rsmod.game.model.entity.Pawn> =
            if (primary is gg.rsmod.game.model.entity.Npc) player.world.npcs.entries.filterNotNull()
            else player.world.players.entries.filterNotNull().filter { it !== player }
        for (candidate in candidates) {
            if (candidate === primary || candidate.isDead() || candidate.tile.height != player.tile.height) continue
            if (candidate is gg.rsmod.game.model.entity.Npc && !candidate.isSpawned()) continue
            if (candidate is Player && !candidate.isOnline) continue
            if (!candidate.tile.isMulti(player.world)) continue
            val touched = arc.filter { it.x in candidate.tile.x until candidate.tile.x + candidate.getSize() &&
                it.z in candidate.tile.z until candidate.tile.z + candidate.getSize() }
            if (touched.isEmpty()) continue
            if (!gg.rsmod.plugins.content.combat.Combat.canEngageQuietly(player, candidate) ||
                touched.none { player.world.collision.raycast(player.tile, it, projectile = false) }) continue
            repeat(minOf(candidate.getSize(), 3 - out.size)) { out += candidate }
            if (out.size == 3) break
        }
        return out
    }
    fun scytheCharges(item: Item): Int = if (isChargedScythe(item.id)) (item.attr[ItemAttribute.CHARGES] ?: 0).coerceIn(0, SCYTHE_CAPACITY) else 0
    fun consumeScythe(item: Item): Item {
        val empty = scytheEmptyOf(item.id) ?: return Item(item)
        val left = (scytheCharges(item) - 1).coerceAtLeast(0)
        return Item(if (left == 0) empty else item.id).copyAttr(item).also {
            if (left == 0) it.attr.remove(ItemAttribute.CHARGES) else it.attr[ItemAttribute.CHARGES] = left
        }
    }
    enum class Result { OK, NOT_READY, ITEM_CHANGED, INVALID_AMOUNT, NO_RUNES, NO_SPACE }
    /** Whole 100-charge batches, 300 blood runes each; no vial cost. */
    fun chargeScythe(player: Player, slot: Int, expectedId: Int, batches: Int): Result {
        if (slot !in 0 until player.inventory.capacity) return Result.ITEM_CHANGED
        val held = player.inventory[slot] ?: return Result.ITEM_CHANGED
        val charged = scytheChargedOf(held.id) ?: return Result.ITEM_CHANGED
        if (held.id != expectedId || held.amount != 1 || held.getDef(player.world.definitions).noted) return Result.ITEM_CHANGED
        val current = scytheCharges(held)
        if (batches <= 0 || batches.toLong() * 100 + current > SCYTHE_CAPACITY) return Result.INVALID_AMOUNT
        val inventory = ItemContainer(player.inventory)
        if (!inventory.remove(Items.BLOOD_RUNE, batches * 300, assureFullRemoval = true).hasSucceeded()) return Result.NO_RUNES
        inventory[slot] = Item(charged).copyAttr(held).putAttr(ItemAttribute.CHARGES, current + batches * 100)
        DeadmanInventory.publish(inventory, player.inventory); player.persistNow()
        return Result.OK
    }
    fun unchargeScythe(player: Player, slot: Int, expectedId: Int, atWell: Boolean = false): Result {
        if (slot !in 0 until player.inventory.capacity) return Result.ITEM_CHANGED
        val held = player.inventory[slot] ?: return Result.ITEM_CHANGED
        val empty = scytheEmptyOf(held.id) ?: return Result.ITEM_CHANGED
        if (held.id != expectedId || held.amount != 1) return Result.ITEM_CHANGED
        val inventory = ItemContainer(player.inventory)
        inventory[slot] = Item(empty).copyAttr(held).also { it.attr.remove(ItemAttribute.CHARGES) }
        // Scythe wiki: outside a vyre well charges are destroyed; at a well only whole 100-charge batches return.
        val returned = scytheCharges(held) / 100 * 300
        if (atWell && returned > 0 && !DeadmanInventory.add(inventory, Item(Items.BLOOD_RUNE, returned))) return Result.NO_SPACE
        DeadmanInventory.publish(inventory, player.inventory); player.persistNow()
        return Result.OK
    }
}
