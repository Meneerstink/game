package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.diaries.Diaries

/**
 * AANVUL-GWD-NEX-MA-1512/10: the OSRS Ecumenical key (OSRS 11942 -> local 25848) and its shard (OSRS 26388 -> local 25849).
 *
 * Sources (overgenomen):
 * - Door: Zenyte GodwarsBossDoorObject.pay (near-reality-server-main core/.../godwars/objects/GodwarsBossDoorObject.java:157-178):
 *   the kill count is used first; only when the kills are short does the door take one key ("The door devours the ecumenical key.").
 *   Kronos GodwarsBossEntrance.java:13-40 is the same door with the key first; Zenyte's order (kills first, the key is kept
 *   for when the kills are short) is the one taken over.
 * - Holding limit: Zenyte EcumenicalKeyFloorItemPlugin.java:14-35 - 3 keys, 4 after the medium and 5 after the hard Wilderness
 *   Diary ("You can only own up to N ecumenical keys at any given time.").
 * - Shards: Zenyte EcunemincalKeyShardItemAction.kt (Combine: 50 shards -> 1 key) and NexDropTable.kt:142 (6..39 shards, common).
 * The Wilderness God Wars Dungeon (the key's other OSRS source, Zenyte EcumenicalKeyProcessor) does not exist on this map.
 */
object EcumenicalKey {
    const val KEY = Items.ECUMENICAL_KEY
    const val SHARD = Items.ECUMENICAL_KEY_SHARD
    const val SHARDS_PER_KEY = 50

    const val MSG_DEVOURS_KEY = "The door devours the ecumenical key."
    const val MSG_FREE_SLOT = "Please free up at least one inventory space to do this."

    fun msgTooMany(max: Int) = "You can only own up to $max ecumenical keys at any given time."
    fun msgTooFewShards() = "You need at least $SHARDS_PER_KEY Ecumenical key shards to create a key."

    /** Zenyte: 5 after the hard Wilderness Diary (WILDERNESS_SWORD3), 4 after the medium (WILDERNESS_SWORD2), otherwise 3. */
    fun maxHeld(wildernessTiersClaimed: Int): Int = when {
        wildernessTiersClaimed >= 3 -> 5
        wildernessTiersClaimed >= 2 -> 4
        else -> 3
    }

    fun maxHeld(player: Player): Int = maxHeld(Diaries.claimed(player, Diaries.Diary.WILDERNESS))

    /** Zenyte player.getAmountOf: what the player owns in the inventory and the bank. */
    fun held(player: Player): Int = player.inventory.getItemCount(KEY) + player.bank.getItemCount(KEY)

    fun mayTake(player: Player): Boolean {
        val max = maxHeld(player)
        if (held(player) >= max) {
            player.message(msgTooMany(max))
            return false
        }
        return true
    }

    /** Pure door rule: true = enough kill count (pay with kills), false = pay with the key, null = neither. */
    fun payWithKills(killCount: Int, hasKey: Boolean, required: Int): Boolean? = when {
        killCount >= required -> true
        hasKey -> false
        else -> null
    }

    fun canEnter(player: Player, god: GodWars.God, required: Int): Boolean =
        payWithKills(GodWars.getKillCount(player, god), player.inventory.contains(KEY), required) != null

    /** Takes the entry price: [required] kills, or else one key. False when the player can pay neither. */
    fun pay(player: Player, god: GodWars.God, required: Int): Boolean {
        val kills = GodWars.getKillCount(player, god)
        return when (payWithKills(kills, player.inventory.contains(KEY), required)) {
            true -> {
                GodWars.setKillCount(player, god, kills - required)
                true
            }
            false -> {
                if (!player.inventory.remove(KEY, 1).hasSucceeded()) return false
                player.message(MSG_DEVOURS_KEY)
                true
            }
            null -> false
        }
    }
}
