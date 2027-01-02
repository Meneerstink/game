package gg.rsmod.plugins.content.skills.prayer.ectofuntus

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.skills.prayer.burying.BoneData

/**
 * The Ectofuntus (SPELER-20270102-2/-3/-4, owner 2027-01-02 "ja bouw de ectofunghus"). Donor: Void (rev 634) BoneGrinder.kt, Ectofuntus.kt and
 * Ectopool.kt with its animations, sounds, tiles and lines; tokens: 2009scape GhostDiscipleDialogue + OSRS Wiki "Transcript:Ghost disciple".
 * OSRS Wiki Ectofuntus: four times the experience of burying, 5 ecto-tokens per worship, and "Once 1000 tokens have been earned but not
 * claimed, further attempts to worship will produce the message 'There isn't room to put any more in.'" (Void: 53 worships).
 */
object Ectofuntus {
    const val EXPERIENCE_FACTOR = 4
    const val TOKENS_PER_UNIT = 5
    const val MAX_TOKENS = 1_000

    const val ANIM_WIND = 1648
    const val ANIM_FILL = 1649
    const val ANIM_EMPTY = 1650
    const val ANIM_WORSHIP = 1651
    const val ANIM_FILL_BUCKET = 4471

    /** Void ectofuntus.sounds.toml: 2671 with the worship. */
    const val SOUND_WORSHIP = 2671

    val POOLS = listOf(Objs.POOL_OF_SLIME, Objs.POOL_OF_SLIME_17117, Objs.POOL_OF_SLIME_17118, Objs.POOL_OF_SLIME_17119)

    /** Where the player stands for each part of the machine, and the part itself. */
    val HOPPER_TILE = Tile(3660, 3524, 1)
    val GRINDER_TILE = Tile(3659, 3524, 1)
    val BIN_TILE = Tile(3658, 3524, 1)
    val HOPPER = Tile(3660, 3525, 1)
    val GRINDER = Tile(3659, 3525, 1)
    val BIN = Tile(3658, 3525, 1)

    /** Bone to its own bonemeal (Void bones.tables.toml + items.toml). A bone that is not here has no bonemeal in the 667 cache. */
    val BONEMEAL: Map<Int, Int> =
        mapOf(
            Items.BONES to 4255,
            Items.BONES_2530 to 4255,
            Items.BONES_14693 to 4255,
            Items.BAT_BONES to 4256,
            Items.BIG_BONES to 4257,
            Items.BURNT_BONES to 4258,
            Items.BURNT_JOGRE_BONES to 4259,
            Items.BABYDRAGON_BONES to 4260,
            Items.DRAGON_BONES to 4261,
            Items.WOLF_BONES to 4262,
            Items.MONKEY_BONES to 4263,
            Items.MONKEY_BONES_3180 to 4264,
            Items.MONKEY_BONES_3181 to 4265,
            Items.MONKEY_BONES_3182 to 4266,
            Items.MONKEY_BONES_3183 to 4267,
            Items.MONKEY_BONES_3185 to 4268,
            Items.MONKEY_BONES_3186 to 4269,
            Items.BONES_3187 to 4270,
            Items.JOGRE_BONES to 4271,
            Items.ZOGRE_BONES to 4852,
            Items.FAYRG_BONES to 4853,
            Items.RAURG_BONES to 4854,
            Items.OURG_BONES to 4855,
            Items.OURG_BONES_14793 to 4855,
            Items.SHAIKAHAN_BONES to 5615,
            Items.DAGANNOTH_BONES to 6728,
            Items.WYVERN_BONES to 6810,
            Items.FROST_DRAGON_BONES to 18834,
        )

    /** Bonemeal to the experience of burying its bones. */
    val EXPERIENCE: Map<Int, Double> = BONEMEAL.entries.associate { (bone, meal) -> meal to BoneData.boneDefinitions.getValue(bone).experience }

    enum class Stage { EMPTY, HOPPER, BIN }

    private val UNITS = AttributeKey<Int>(persistenceKey = "ectofuntus_units")
    private val LOADED = AttributeKey<Int>(persistenceKey = "ectofuntus_grinder_bone")
    private val STAGE = AttributeKey<Int>(persistenceKey = "ectofuntus_grinder_stage")
    private val AUTOMATIC = AttributeKey<Boolean>(persistenceKey = "ectofuntus_grinder_automatic")

    fun units(player: Player): Int = player.attr[UNITS] ?: 0

    fun tokens(player: Player): Int = units(player) * TOKENS_PER_UNIT

    fun stage(player: Player): Stage = Stage.values().getOrElse(player.attr[STAGE] ?: 0) { Stage.EMPTY }

    fun loaded(player: Player): Int? = player.attr[LOADED]

    fun automatic(player: Player): Boolean = player.attr[AUTOMATIC] == true

    fun setAutomatic(
        player: Player,
        on: Boolean,
    ) {
        player.attr[AUTOMATIC] = on
    }

    fun firstBone(player: Player): Int? = player.inventory.rawItems.firstOrNull { it != null && it.id in BONEMEAL }?.id

    // ---- the fountain

    /** One worship; true when it was done. */
    fun worship(player: Player): Boolean {
        if (tokens(player) >= MAX_TOKENS) {
            player.message("There isn't room to put any more in.")
            return false
        }
        val meal = player.inventory.rawItems.firstOrNull { it != null && it.id in EXPERIENCE }?.id
        val slime = player.inventory.contains(Items.BUCKET_OF_SLIME)
        if (meal == null || !slime) {
            player.message(
                when {
                    meal == null && !slime -> "You don't have any ectoplasm or crushed bones to put into the Ectofuntus."
                    meal == null -> "You need a pot of crushed bones to put into the Ectofuntus."
                    else -> "You need ectoplasm to put into the Ectofuntus."
                },
            )
            return false
        }
        if (!swap(player, Items.BUCKET_OF_SLIME, Items.BUCKET) || !swap(player, meal, Items.EMPTY_POT)) return false
        player.animate(ANIM_WORSHIP)
        player.playSound(SOUND_WORSHIP)
        player.attr[UNITS] = units(player) + 1
        player.addXp(Skills.PRAYER, EXPERIENCE.getValue(meal) * EXPERIENCE_FACTOR)
        player.message("You put some ectoplasm and bonemeal into the Ectofuntus, and worship it.")
        return true
    }

    /** Hands over the earned tokens; the number given, 0 = nothing earned, null = no room. */
    fun claimTokens(player: Player): Int? {
        val amount = tokens(player)
        if (amount == 0) return 0
        if (!player.inventory.add(Items.ECTOTOKEN, amount, assureFullInsertion = true).hasSucceeded()) return null
        player.attr.remove(UNITS)
        return amount
    }

    // ---- the slime

    fun fillBucket(player: Player): Boolean {
        if (!swap(player, Items.BUCKET, Items.BUCKET_OF_SLIME)) return false
        player.animate(ANIM_FILL_BUCKET)
        player.playSound(Sfx.FILL_ECTOPLASM)
        return true
    }

    // ---- the bone grinder, one part at a time

    fun fill(
        player: Player,
        bone: Int?,
    ): Boolean {
        if (stage(player) != Stage.EMPTY) {
            player.message(if (stage(player) == Stage.HOPPER) "You already have some bones in the hopper." else "You already have some bonemeal that needs to be collected.")
            return false
        }
        if (bone == null) {
            player.message("You have no bones to grind.")
            return false
        }
        if (!player.inventory.remove(bone).hasSucceeded()) return false
        player.animate(ANIM_FILL)
        player.playSound(Sfx.FILL_GRINDER)
        player.attr[LOADED] = bone
        player.attr[STAGE] = Stage.HOPPER.ordinal
        player.message("You fill the hopper with bones.")
        return true
    }

    fun wind(player: Player): Boolean {
        when (stage(player)) {
            Stage.EMPTY -> player.message("You have no bones loaded to grind.")
            Stage.BIN -> player.message("You already have some bonemeal that needs to be collected.")
            Stage.HOPPER -> {
                player.animate(ANIM_WIND)
                player.playSound(Sfx.GRINDER_GRINDING)
                player.attr[STAGE] = Stage.BIN.ordinal
                player.message("You wind the grinder handle.")
                player.message("Some crushed bones pour into the bin.")
                return true
            }
        }
        return false
    }

    fun empty(player: Player): Boolean {
        val meal = loaded(player)?.let { BONEMEAL[it] }
        if (stage(player) != Stage.BIN || meal == null) {
            player.message("You have no bonemeal to collect.")
            return false
        }
        if (!swap(player, Items.EMPTY_POT, meal)) {
            player.message("You don't have any pots to take the bonemeal with.")
            return false
        }
        player.animate(ANIM_EMPTY)
        player.playSound(Sfx.GRINDER_EMPTY)
        player.attr.remove(LOADED)
        player.attr.remove(STAGE)
        player.message("You empty the bin into the pot.")
        return true
    }

    fun status(player: Player) {
        val content =
            when (stage(player)) {
                Stage.HOPPER -> "There are bones in the hopper."
                Stage.BIN -> "There is bonemeal waiting in the bin."
                Stage.EMPTY -> "The grinder is empty."
            }
        player.message("$content The grinder is set to ${if (automatic(player)) "automatic" else "manual"}.")
    }

    /** One [from] becomes one [to] in the same slot. */
    fun swap(
        player: Player,
        from: Int,
        to: Int,
    ): Boolean {
        val slot = player.inventory.rawItems.indexOfFirst { it?.id == from }
        if (slot < 0 || !player.inventory.remove(from, beginSlot = slot).hasSucceeded()) return false
        player.inventory.add(to, beginSlot = slot)
        return true
    }
}
