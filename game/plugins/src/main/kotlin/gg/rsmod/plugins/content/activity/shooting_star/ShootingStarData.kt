package gg.rsmod.plugins.content.activity.shooting_star

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.cfg.Objs

/**
 * Real-world 2011-era tile locations for the Shooting Star event, sourced from Void's
 * `content/activity/shooting_star/StarLocationData.kt`. These are plain overworld tile
 * coordinates (not cache-specific ids), so they carry over unchanged between donor caches.
 */
enum class StarLocation(val description: String, val tile: Tile) {
    AL_KHARID_BANK("the north west edge of the Al Kharid Bank.", Tile(3276, 3174, 0)),
    AL_KHARID_MINE("the north of the scorpion mine.", Tile(3299, 3308, 0)),
    MAGE_TRAINING_ARENA("the south of the entrance to the Mage Training Arena.", Tile(3348, 3284, 0)),
    CRAFTING_GUILD("the Crafting Guild by the gold rocks.", Tile(2940, 3281, 0)),
    RIMMINGTON_MINING_SITE("the centre of the big mine north of Rimmington.", Tile(2974, 3240, 0)),
    FALADOR_WEST_MINE("the mine east of the dark wizard tower.", Tile(2927, 3336, 0)),
    SOUTHERN_CRANDOR_MINE("the beach beneath the south-western mining area on Crandor.", Tile(2823, 3237, 0)),
    KELDAGRIM_ENTRANCE("the mine located south of cave entrance to Keldagrim.", Tile(2726, 3678, 0)),
    JATIZO_MINE("the right of the mine's entrance on north-west Jatizso.", Tile(2391, 3813, 0)),
    LUNAR_ISLE_MINE("the ladder to the Rune essence mines on Lunar Isle.", Tile(2146, 3942, 0)),
    MISCELLANIA_MINE_SITE("south of coal mine on Miscellania.", Tile(2531, 3887, 0)),
    CENTRAL_FREMENNIK_MINING("the central Fremennik Isles mining site.", Tile(2375, 3833, 0)),
    RELLEKKA_MINING_SITE("the mining site in the fenced off area inside the town of Rellekka.", Tile(2676, 3698, 0)),
    ARDOUGNE_MINING_SITE("the iron rocks north of the monastery, south of East Ardougne.", Tile(2701, 3333, 0)),
    COAL_TRUCK_MINING("the middle of the coal rocks that supply the Coal trucks.", Tile(2586, 3477, 0)),
    FIGHT_ARENA_MINING("the mining spot north-east of Yanille, south-west of Port Khazard.", Tile(2634, 3133, 0)),
}

/**
 * The 9 crashed-star tier objects, confirmed present and sequential in this project's own
 * generated `Objs.kt` (native to this 667 cache, not guessed).
 */
val ShootingStarTierObjects =
    listOf(
        Objs.CRASHED_STAR,
        Objs.CRASHED_STAR_38661,
        Objs.CRASHED_STAR_38662,
        Objs.CRASHED_STAR_38663,
        Objs.CRASHED_STAR_38664,
        Objs.CRASHED_STAR_38665,
        Objs.CRASHED_STAR_38666,
        Objs.CRASHED_STAR_38667,
        Objs.CRASHED_STAR_38668,
    )

val ShootingStarEventTimer = TimerKey(persistenceKey = "shooting_star_event", tickOffline = false)
val ShootingStarSpriteDespawnTimer = TimerKey(persistenceKey = "shooting_star_sprite_despawn", tickOffline = false)
val ShootingStarBonusOreTimer = TimerKey(persistenceKey = "shooting_star_bonus_ore", tickOffline = true, resetOnDeath = false)

/**
 * World-shared state for the single currently-active crashed star (Void's design only ever
 * runs one star event at a time; mirrored here). Not persisted across server restarts, matching
 * Void's own in-memory-only handling.
 */
object ShootingStarState {
    var tile: Tile? = null
    var tierIndex: Int = -1
    var obj: GameObject? = null
    var spriteRef: Npc? = null

    var collected: Int = 0

    /** Whether somebody has touched this star yet: the first one gets the experience for finding it. */
    var discovered: Boolean = false

    val layer: StarLayer?
        get() = StarLayer.values().getOrNull(tierIndex)

    val active: Boolean
        get() = tile != null

    fun reset() {
        tile = null
        tierIndex = -1
        obj = null
        collected = 0
        discovered = false
    }

    fun percentageRemaining(): String {
        val total = layer?.stardust ?: return "0"
        val remaining = (total - collected).coerceAtLeast(0)
        return String.format(java.util.Locale.US, "%.0f", kotlin.math.ceil(remaining * 100.0 / total))
    }
}

/**
 * Void's real stardust-exchange reward formula (`ShootingStar.calculateRewards`), sourced
 * verbatim - ratios are per 200 stardust, scaled linearly to however much the player is
 * carrying.
 */
object ShootingStarRewards {
    fun calculate(stardust: Int): Map<Int, Int> {
        val coinsPerStardust = 50002.0 / 200
        val astralRunesPerStardust = 52.0 / 200
        val cosmicRunesPerStardust = 152.0 / 200
        val goldOresPerStardust = 20.0 / 200

        return linkedMapOf(
            gg.rsmod.plugins.api.cfg.Items.COINS to (coinsPerStardust * stardust).toInt(),
            gg.rsmod.plugins.api.cfg.Items.ASTRAL_RUNE to Math.round(astralRunesPerStardust * stardust).toInt(),
            gg.rsmod.plugins.api.cfg.Items.COSMIC_RUNE to Math.round(cosmicRunesPerStardust * stardust).toInt(),
            gg.rsmod.plugins.api.cfg.Items.GOLD_ORE_NOTED to Math.round(goldOresPerStardust * stardust).toInt(),
        )
    }
}

/**
 * The layers of a star, biggest first, in the order of [ShootingStarTierObjects]: the Mining level is ten times the size, and every layer
 * holds its own stardust and pays its own experience (2009scape ShootingStarType; the same layers as Void's shooting_star.objs.toml).
 */
enum class StarLayer(val size: Int, val stardust: Int, val experience: Double) {
    SIZE_9(9, 15, 210.0),
    SIZE_8(8, 25, 145.0),
    SIZE_7(7, 40, 114.0),
    SIZE_6(6, 80, 71.0),
    SIZE_5(5, 175, 47.0),
    SIZE_4(4, 250, 32.0),
    SIZE_3(3, 439, 29.0),
    SIZE_2(2, 700, 25.0),
    SIZE_1(1, 1200, 14.0),
    ;

    val miningLevel: Int get() = size * 10
}
