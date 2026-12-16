package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries.Diary

object DiaryDailyRewards {
    enum class Result { LOCKED, USED, NO_BONES, NO_SPACE, SUCCESS }

    private val arrowDay = AttributeKey<Int>(persistenceKey = "diary_rantz_arrow_day")
    private val boneUsage = AttributeKey<String>(persistenceKey = "diary_robin_bone_usage")
    private val arrowLimits = intArrayOf(0, 25, 50, 100, 150)
    private val boneLimits = intArrayOf(0, 0, 13, 26, 39)

    // RuneLite gameval POT_BONEMEAL entries cross-checked against the local 667 cache.
    private val meals = mapOf(
        Items.BONES to Items.BONEMEAL,
        Items.BAT_BONES to Items.BONEMEAL_4256,
        Items.BIG_BONES to Items.BONEMEAL_4257,
        Items.BURNT_BONES to Items.BONEMEAL_4258,
        Items.BURNT_JOGRE_BONES to Items.BONEMEAL_4259,
        Items.BABYDRAGON_BONES to Items.BONEMEAL_4260,
        Items.DRAGON_BONES to Items.BONEMEAL_4261,
        Items.WOLF_BONES to Items.BONEMEAL_4262,
        Items.MONKEY_BONES to Items.BONEMEAL_4263,
        Items.MONKEY_BONES_3180 to Items.BONEMEAL_4264,
        Items.MONKEY_BONES_3181 to Items.BONEMEAL_4265,
        Items.MONKEY_BONES_3182 to Items.BONEMEAL_4266,
        Items.MONKEY_BONES_3183 to Items.BONEMEAL_4267,
        Items.MONKEY_BONES_3185 to Items.BONEMEAL_4268,
        Items.MONKEY_BONES_3186 to Items.BONEMEAL_4269,
        Items.BONES_3187 to Items.BONEMEAL_4270,
        Items.JOGRE_BONES to Items.BONEMEAL_4271,
        Items.ZOGRE_BONES to Items.BONEMEAL_4852,
        Items.FAYRG_BONES to Items.BONEMEAL_4853,
        Items.RAURG_BONES to Items.BONEMEAL_4854,
        Items.OURG_BONES to Items.BONEMEAL_4855,
        Items.SHAIKAHAN_BONES to Items.BONEMEAL_5615,
        Items.DAGANNOTH_BONES to Items.BONEMEAL_6728,
        Items.WYVERN_BONES to Items.WYVERN_BONEMEAL,
        Items.FROST_DRAGON_BONES to Items.BONEMEAL_18834,
    )

    fun claimArrows(player: Player): Result {
        val count = arrowLimits.getOrElse(Diaries.claimed(player, Diary.WESTERN)) { 0 }
        if (count == 0) return Result.LOCKED
        val day = DiaryItems.utcDay()
        if (player.attr[arrowDay] == day) return Result.USED
        val inventory = player.inventory
        val staged = ItemContainer(inventory)
        if (!staged.add(Items.OGRE_ARROW, count).hasSucceeded()) return Result.NO_SPACE
        commit(inventory, staged)
        player.attr[arrowDay] = day
        return Result.SUCCESS
    }

    fun exchangeBones(player: Player): Result {
        val limit = boneLimits.getOrElse(Diaries.claimed(player, Diary.MORYTANIA)) { 0 }
        if (limit == 0) return Result.LOCKED
        val day = DiaryItems.utcDay()
        val usage = player.attr[boneUsage]
        val used = if (usage?.substringBefore(':') == day.toString()) {
            usage.substringAfter(':').toIntOrNull() ?: limit
        } else {
            0
        }
        if (used >= limit) return Result.USED

        val inventory = player.inventory
        val bones = inventory.sequence().map { it.id }.filter { it in meals }.take(limit - used).toList()
        if (bones.isEmpty()) return Result.NO_BONES

        // Stage every removal and both outputs before applying any change to the live inventory.
        val staged = ItemContainer(inventory)
        for (bone in bones) {
            if (!staged.remove(bone).hasSucceeded()) return Result.NO_BONES
        }
        for (bone in bones) {
            if (!staged.add(meals.getValue(bone)).hasSucceeded()) return Result.NO_SPACE
        }
        if (!staged.add(Items.BUCKET_OF_SLIME, bones.size).hasSucceeded()) return Result.NO_SPACE
        commit(inventory, staged)
        player.attr[boneUsage] = "$day:${used + bones.size}"
        return Result.SUCCESS
    }

    private fun commit(inventory: ItemContainer, staged: ItemContainer) {
        for (slot in 0 until inventory.capacity) {
            if (inventory[slot]?.id != staged[slot]?.id || inventory[slot]?.amount != staged[slot]?.amount) {
                inventory[slot] = staged[slot]
            }
        }
    }
}
