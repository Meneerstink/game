package gg.rsmod.plugins.content.inter.friends

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.social.FriendsChatRank
import gg.rsmod.game.model.social.FriendsChatSettings
import gg.rsmod.plugins.api.ChatMessageType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.setVarbit

/**
 * LootShare and CoinShare of the 2011 friends chat ("clan chat" in the 667 client), as the 667 Void donor builds them
 * (content/social/clan/LootShare.kt, content/entity/death/NPCDeath.kt shareLoot/shareCoin, clan.varbits.toml):
 *
 * - The Friends Chat tab LootShare button toggles it after 2 minutes (varbit 4072 "loading", 4071 "active"; RuneScape Wiki "LootShare":
 *   "LootShare requires 2 minutes to activate"). The channel owner's LootShare rank decides who may (1108; -1 = No-one).
 * - A drop from an npc killed in a multi-combat area by a player whose LootShare is active is shared among the channel members within
 *   16 tiles with LootShare active: each tradeable item goes to one of them, chosen at random weighted by LootShare points (a
 *   member's points grow by the value of every item somebody else receives - "bad luck mitigation" - and shrink by what they receive).
 *   Untradeable items stay with the killer. With CoinShare on, an item worth over 100,000 coins is split as coins instead.
 * - CoinShare (1108 component 33, the owner's setting, varbit 4466) reaches the members 30 seconds later (varbit 4465).
 */
object LootShare {
    const val ACTIVE_VARBIT = 4071
    const val LOADING_VARBIT = 4072
    const val COIN_SHARE_VARBIT = 4465
    const val COIN_SHARE_SETTING_VARBIT = 4466

    const val TOGGLE_TICKS = 200 // 2 minutes
    const val COIN_SHARE_TICKS = 50 // 30 seconds
    const val RANGE = 16
    const val COIN_SHARE_MINIMUM = 100_000

    val POINTS = AttributeKey<Int>("loot_share_potential")
    private val pendingToggle = AttributeKey<Any>("loot_share_pending_toggle")

    private fun Player.notice(text: String) = message(text, ChatMessageType.FRIENDS_CHAT_NOTIFICATION)

    /** When [POINTS] last decayed (epoch ms, persisted). */
    val POINTS_DECAYED_AT = AttributeKey<Long>("loot_share_potential_decayed")

    /** RuneScape Wiki "LootShare" (Mod Emilee, 5 Nov 2009): "LootShare points ... are automatically reduced by 10% per day". */
    const val DAILY_DECAY = 0.9
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Applies the whole days of decay since the last one (login and before every share); the part-day carries over. */
    fun decayPoints(
        player: Player,
        now: Long = System.currentTimeMillis(),
    ) {
        val last = player.attr[POINTS_DECAYED_AT]
        if (last == null) {
            player.attr[POINTS_DECAYED_AT] = now
            return
        }
        val days = ((now - last) / DAY_MS).toInt()
        if (days <= 0) return
        val points = player.attr[POINTS] ?: 0
        if (points != 0) player.attr[POINTS] = (points * Math.pow(DAILY_DECAY, days.toDouble())).toInt()
        player.attr[POINTS_DECAYED_AT] = last + days * DAY_MS
    }

    private val RANK_NAMES = mapOf(0 to "friend", 1 to "recruit", 2 to "corporal", 3 to "sergeant", 4 to "lieutenant", 5 to "captain", 6 to "general", 7 to "owner")

    fun isActive(player: Player): Boolean = player.getVarbit(ACTIVE_VARBIT) == 1

    /** Leaving the channel (or logging in fresh) switches LootShare and CoinShare off (Novite 667 FriendChatsManager.disableLootShare). */
    fun disable(player: Player, quiet: Boolean = false) {
        val wasOn = isActive(player) || player.getVarbit(LOADING_VARBIT) == 1
        player.attr.remove(pendingToggle)
        player.setVarbit(LOADING_VARBIT, 0)
        player.setVarbit(ACTIVE_VARBIT, 0)
        player.setVarbit(COIN_SHARE_VARBIT, 0)
        if (wasOn && !quiet && player.isOnline) player.notice("LootShare is no longer active.")
        FriendsChatTab.show(player)
    }

    /** The LootShare button on the Friends Chat tab. */
    fun toggle(player: Player) {
        val chat = player.world.friendsChat
        val channel = chat.channelOf(player) ?: run {
            player.message("You need to be in a Friends Chat channel to activate LootShare.")
            return
        }
        val lootRank = chat.settingsOf(channel.owner)?.lootShareRank ?: FriendsChatRank.GUEST
        if (lootRank == FriendsChatRank.GUEST) {
            player.notice("LootShare is disabled by the clan owner.")
            return
        }
        if (channel.rankOf(player) < lootRank) {
            player.notice("Only ${RANK_NAMES[lootRank] ?: "owner"}s can share loot.")
            return
        }
        if (player.getVarbit(LOADING_VARBIT) == 1) return
        val request = Any()
        player.attr[pendingToggle] = request
        player.setVarbit(LOADING_VARBIT, 1)
        val active = isActive(player)
        player.notice("You will ${if (active) "stop sharing" else "be able to share"} loot in 2 minutes.")
        FriendsChatTab.show(player)
        player.world.queue {
            wait(TOGGLE_TICKS)
            if (!player.isOnline || player.attr[pendingToggle] !== request || chat.channelOf(player) !== channel) return@queue
            player.attr.remove(pendingToggle)
            player.setVarbit(LOADING_VARBIT, 0)
            val rank = chat.settingsOf(channel.owner)?.lootShareRank ?: FriendsChatRank.GUEST
            val now = !active && rank != FriendsChatRank.GUEST && channel.rankOf(player) >= rank
            player.setVarbit(ACTIVE_VARBIT, if (now) 1 else 0)
            val coinShare = chat.settingsOf(channel.owner)?.activeCoinShare == true
            player.setVarbit(COIN_SHARE_VARBIT, if (coinShare) 1 else 0)
            player.notice(if (now) "LootShare is now active. The CoinShare option is ${if (coinShare) "on" else "off"}." else "LootShare is no longer active.")
            FriendsChatTab.show(player)
        }
    }

    /** The CoinShare button of the owner's Friends Chat Setup: reaches every member of the live channel 30 seconds later. */
    fun toggleCoinShare(owner: Player) {
        val chat = owner.world.friendsChat
        val settings = chat.settingsOf(owner.username)
        val on = settings?.coinShare != true
        val request = FriendsChatSettings.PendingCoinShare(settings?.activeCoinShare == true)
        chat.setCoinShare(owner, on)
        val updated = chat.settingsOf(owner.username) ?: return
        updated.pendingCoinShare = request
        owner.setVarbit(COIN_SHARE_SETTING_VARBIT, if (on) 1 else 0)
        owner.world.queue {
            wait(COIN_SHARE_TICKS)
            if (updated.pendingCoinShare !== request) return@queue
            updated.pendingCoinShare = null
            if (request.wasActive == on) return@queue
            val channel = chat.channelOwnedBy(owner.username) ?: return@queue
            // N152: one member whose send throws no longer stops the members after him.
            chat.eachMember(channel.members(), "CoinShare toggle") { member ->
                member.setVarbit(COIN_SHARE_VARBIT, if (on) 1 else 0)
                member.notice("CoinShare has been switched ${if (on) "on" else "off"}.")
            }
        }
    }

    /** The members a drop at [tile] is shared among, or null when the kill is not shared. */
    fun sharers(killer: Player, tile: Tile): List<Player>? {
        if (!isActive(killer) || !tile.isMulti(killer.world)) return null
        val channel = killer.world.friendsChat.channelOf(killer) ?: return null
        // Owner 2026-09-30 (kill/damage-group ownership): only members who damaged the npc share its drop (Void NPCDeath.shareLoot:
        // `npc.damageDealers.keys ... within(tile, 16) && clan.members.contains(it) && loot_share`). The dying npc still holds its
        // damage map while the death hooks run (NpcDeathAction resets it after); without it nobody but the killer would qualify.
        val npc = killer.world.npcs.entries.asSequence().filterNotNull()
            .singleOrNull { it.isDead() && it.tile == tile && it.damageMap[killer] != null } ?: return null
        val rank = killer.world.friendsChat.settingsOf(channel.owner)?.lootShareRank ?: FriendsChatRank.GUEST
        if (rank == FriendsChatRank.GUEST) return null
        val members =
            channel.members().filter {
                it.isOnline && isActive(it) && it.tile.height == tile.height && it.tile.isWithinRadius(tile, RANGE) &&
                    channel.rankOf(it) >= rank && npc.damageMap[it] != null
            }
        return members.takeIf { killer in it && it.size > 1 }
    }

    /** Spawns one npc drop for [members]; returns false when the item is not shared (the caller drops it normally). */
    fun share(world: World, killer: Player, members: List<Player>, item: Item, tile: Tile, spawn: (Item, Player) -> Unit): Boolean {
        val def = world.definitions.get(ItemDef::class.java, item.id)
        val chat = world.friendsChat
        val coinShare = chat.channelOf(killer)?.let { chat.settingsOf(it.owner)?.activeCoinShare } == true
        val value = def.cost.toLong() * item.amount
        if (coinShare && def.tradeable && def.cost > COIN_SHARE_MINIMUM) {
            val splits = coinSplits(value, members.size)
            if (splits != null) {
                val payouts = members.zip(splits).toMap()
                payouts.forEach { (member, split) ->
                    world.spawn(GroundItem(Items.COINS_995, split, tile, member).apply { mergeStacks = false })
                }
                chat.eachMember(members, "CoinShare payout") { member ->
                    member.notice("You received ${payouts.getValue(member)} gold as your split of this drop: ${item.amount} x ${def.name}.")
                }
                return true
            }
        }
        if (!def.tradeable) {
            spawn(item, killer)
            chat.eachMember(listOf(killer), "LootShare personal drop") {
                it.notice("You received: ${item.amount} ${plural(def.name, item.amount)}.")
            }
            return true
        }
        members.forEach { decayPoints(it) }
        val awardee = weighted(world, members) ?: killer
        // RuneScape Wiki "LootShare": the others "have their LootShare Points increased, by an even share of the value of the item"
        // (each used to get the whole value).
        val others = members.filter { it !== awardee }
        val share = if (others.isEmpty()) 0L else value / others.size
        spawn(item, awardee)
        others.forEach { member ->
            member.attr[POINTS] = ((member.attr[POINTS] ?: 0).toLong() + share).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        awardee.attr[POINTS] = ((awardee.attr[POINTS] ?: 0).toLong() - value).coerceAtLeast(0).toInt()
        chat.eachMember(members, "LootShare payout") { member ->
            val recipient = if (member === awardee) "You" else awardee.username
            member.notice("$recipient received: ${item.amount} ${plural(def.name, item.amount)}.")
            if (member !== awardee) member.notice("Your chance of receiving loot has improved.")
        }
        return true
    }

    /** Keep the item if its coin value cannot be represented by one stack per member. */
    internal fun coinSplits(value: Long, members: Int): List<Int>? {
        if (members <= 0 || value < members || value > Int.MAX_VALUE.toLong() * members) return null
        val base = (value / members).toInt()
        val remainder = (value % members).toInt()
        return List(members) { if (it < remainder) base + 1 else base }
    }

    private fun weighted(world: World, members: List<Player>): Player? {
        val total = members.sumOf { (it.attr[POINTS] ?: 0).toLong() }
        if (total <= 0) return null
        var roll = (world.randomDouble() * total).toLong()
        for (member in members) {
            roll -= member.attr[POINTS] ?: 0
            if (roll < 0) return member
        }
        return members.last()
    }

    private fun plural(name: String, amount: Int): String = if (amount != 1 && !name.endsWith("s")) "${name}s" else name
}
