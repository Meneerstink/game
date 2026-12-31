package gg.rsmod.game.model.entity

import com.google.common.base.MoreObjects
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import java.util.*

/**
 * An item that is spawned on the ground.
 *
 * @param ownerUID
 * If null, the item will be visible and can be interacted with by any player
 * in the world. Otherwise, it will only be visible to the player who's [Player.uid]
 * matches [ownerUID].
 *
 * @author Tom <rspsmods@gmail.com>
 */
class GroundItem private constructor(
    val item: Int,
    var amount: Int,
    internal var ownerUID: PlayerUID?,
    internal val fromPhotoActor: Boolean,
) : Entity() {
    constructor(item: Int, amount: Int, tile: Tile, owner: Player? = null) :
        this(item, amount, owner?.uid, owner?.attr?.get(PHOTO_ACTOR_ATTR) == true) {
        this.tile = tile
    }

    // Audit X-06: keep charges/stored contents - a dropped or death-looted item must not come back "fresh".
    constructor(item: Item, tile: Tile, owner: Player? = null) : this(item.id, item.amount, tile, owner) {
        attr.putAll(item.attr)
    }

    var currentCycle = 0

    /** CoinShare payouts stay separate so stack-size limits cannot truncate a payout. */
    var mergeStacks = true

    /**
     * Who the item was dropped for (the dropper, or the player a kill's loot belongs to). Unlike [ownerUID] it stays after
     * the item turns public, so the Ground Items overlay can still tell "your drop" (RuneLite's ownership filter).
     */
    internal val droppedFor: PlayerUID? = ownerUID

    internal var respawnCycles = -1

    /**
     * N503 (owner 2026-11-01 D5/D7/D8): this item's own timing, in cycles since it appeared. Null = the world's
     * gItemPublicDelay / gItemDespawnDelay (every ordinary drop keeps 1 + 1 minute); PvP death loot sets its own
     * (1 minute for the killer, then 4 minutes in the Wilderness or 60 outside it).
     */
    var publicCycles: Int? = null

    /** N503: when this item despawns, counted from its appearance like [currentCycle]; null = the world's despawn delay. */
    var despawnCycles: Int? = null

    /** This one stays with its owner until it disappears, although the item is tradeable (food and potions dropped in the Wilderness). */
    var staysPrivate = false

    fun publicAt(world: World): Int = publicCycles ?: world.gameContext.gItemPublicDelay

    fun despawnAt(world: World): Int = despawnCycles ?: world.gameContext.gItemDespawnDelay

    /** N503: two stacks only merge on the ground when they would also disappear at the same moment. */
    fun sameTiming(other: GroundItem): Boolean =
        publicCycles == other.publicCycles && despawnCycles == other.despawnCycles && staysPrivate == other.staysPrivate

    internal val attr = EnumMap<ItemAttribute, Int>(ItemAttribute::class.java)

    override val entityType: EntityType = EntityType.GROUND_ITEM

    fun isOwnedBy(p: Player): Boolean = ownerUID != null && p.uid.value == ownerUID!!.value

    fun isPublic(): Boolean = ownerUID == null

    fun canBeViewedBy(p: Player): Boolean = isPublic() || isOwnedBy(p)

    fun removeOwner() {
        ownerUID = null
    }

    fun copyAttr(attributes: Map<ItemAttribute, Int>): GroundItem {
        attr.putAll(attributes)
        return this
    }

    /** Snapshot for pickup routes, including telegrab; clue step/charges must survive the ground. */
    fun asItem(amount: Int = this.amount): Item = Item(item, amount).also { it.attr.putAll(attr) }

    fun isSpawned(world: World): Boolean = world.isSpawned(this)

    override fun toString(): String =
        MoreObjects
            .toStringHelper(
                this,
            ).add("item", item)
            .add("amount", amount)
            .add("tile", tile.toString())
            .add("owner", ownerUID)
            .toString()

    companion object {
        /**
         * The default amount of cycles for this ground item to respawn if flagged
         * to do so.
         */
        const val DEFAULT_RESPAWN_CYCLES = 50

        /**
         * The default amount of cycles for this item to be publicly visible.
         */
        const val DEFAULT_PUBLIC_SPAWN_CYCLES = 100

        /**
         * The default amount of cycles for this item to despawn from the world.
         */
        const val DEFAULT_DESPAWN_CYCLES = 200

        /**
         * PROJECT48 G14 (OSRS Wiki, sigils: "Tradeable: No", traded only via the Grand Exchange): items that never turn public
         * on the floor although the server marks them tradeable for the GE. Set by the sigil plugin; null = none.
         */
        @Volatile
        @JvmStatic
        var neverPublic: ((Int) -> Boolean)? = null
    }
}
