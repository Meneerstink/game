package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.sendRunEnergy
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.diaries.Diaries.Tier
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * DIARIES-OSRS D6: what the reward items do (OSRS Wiki item pages, 27-11).
 *  - Kandarin headgear 1-4: "Acts as a light source when worn or held in the inventory"; worn: double logs from regular trees (no
 *    extra xp). Headgear 3: one teleport to Sherlock per day, headgear 4: unlimited (options "Teleport", worn "Teleport").
 *  - Western banner 3: one teleport to the Piscatoris Fishing Colony per day, banner 4: unlimited. Banner 1/2 have the option too, but
 *    (wiki) "the ability to teleport using the banner is not available until the completion of the hard or elite" diary.
 *  - Wilderness sword 3/4 teleports are DmmItems.wildernessSwordTeleport (already there).
 * Days are UTC days (OSRS resets at 00:00 UTC).
 */
object DiaryItems {
    /** The ghostspeak amulet and the enchanted one of Ghosts Ahoy. */
    val AMULETS = setOf(gg.rsmod.plugins.api.cfg.Items.GHOSTSPEAK_AMULET, gg.rsmod.plugins.api.cfg.Items.GHOSTSPEAK_AMULET_4250)

    /**
     * OSRS Wiki "Morytania legs 2/3/4": "When worn: Acts as a ghostspeak amulet". Every ghost that needs the amulet asks this.
     */
    fun ghostspeak(player: Player): Boolean {
        val amulet = player.equipment[gg.rsmod.plugins.api.EquipmentType.AMULET.id]?.id
        if (amulet != null && amulet in AMULETS) return true
        val legs = player.equipment[gg.rsmod.plugins.api.EquipmentType.LEGS.id]?.id ?: return false
        return DiaryRewards.items(player.world, Diary.MORYTANIA).drop(1).contains(legs)
    }

    /**
     * OSRS Wiki "Morytania Diary" rewards: 2.5 / 5 / 7.5 / 10% more Slayer experience in the Slayer Tower while on a Slayer task
     * (easy / medium / hard / elite claimed). The task check is the caller's (only task kills give Slayer xp here).
     */
    fun slayerTowerFactor(player: Player): Double {
        if (!DiaryTasks.SLAYER_TOWER.has(player.tile)) return 1.0
        return 1.0 + 0.025 * Diaries.claimed(player, Diary.MORYTANIA).coerceIn(0, 4)
    }

    /** OSRS Wiki "Morytania legs 4": "Completely blocks the attack that Ghasts use to turn food into Rotten food" (worn). */
    fun blocksGhastRot(player: Player): Boolean {
        val legs = player.equipment[gg.rsmod.plugins.api.EquipmentType.LEGS.id]?.id ?: return false
        return DiaryRewards.items(player.world, Diary.MORYTANIA).lastOrNull() == legs
    }

    val SHERLOCK = Tile(2733, 3415, 0)
    val PISCATORIS = Tile(2337, 3690, 0)
    private val KANDARIN_DAY = AttributeKey<Int>(persistenceKey = "diary_kandarin_tele_day")
    private val WESTERN_DAY = AttributeKey<Int>(persistenceKey = "diary_western_tele_day")

    fun utcDay(): Int = gg.rsmod.plugins.api.TestClock.utcEpochDay().toInt()

    fun tierOf(player: Player, diary: Diary, item: Int): Int = DiaryRewards.items(player.world, diary).indexOf(item) + 1

    fun headgearWorn(player: Player): Boolean = DiaryRewards.items(player.world, Diary.KANDARIN).any { it >= 0 && player.equipment.contains(it) }

    fun headgearCarried(player: Player): Boolean =
        DiaryRewards.items(player.world, Diary.KANDARIN).any { it >= 0 && (player.equipment.contains(it) || player.inventory.contains(it)) }

    fun headgearTeleport(player: Player, item: Int) {
        val tier = tierOf(player, Diary.KANDARIN, item)
        if (tier < 3) {
            player.message("Your headgear needs to be upgraded before it can teleport you.")
            return
        }
        daily(player, tier == 3, KANDARIN_DAY, "headgear") { player.teleport(SHERLOCK, TeleportType.JEWELRY) }
    }

    fun bannerTeleport(player: Player, item: Int) {
        val tier = tierOf(player, Diary.WESTERN, item)
        if (tier < 3) {
            player.message("Your banner needs to be upgraded before it can teleport you.")
            return
        }
        daily(player, tier == 3, WESTERN_DAY, "banner") { player.teleport(PISCATORIS, TeleportType.JEWELRY) }
    }

    private fun daily(player: Player, limited: Boolean, key: AttributeKey<Int>, what: String, go: () -> Unit) {
        player.canTeleport(TeleportType.JEWELRY) {
            if (limited) {
                val today = utcDay()
                if (player.attr[key] == today) {
                    player.message("You have already used your $what's teleport today. It recharges at midnight.")
                    return@canTeleport
                }
                player.attr[key] = today
            }
            go()
        }
    }

    /** DIARIES-OSRS 68 / 82: the taskmasters' switch back to bones that are not noted (Lesser Fanatic, Thorodin). */
    val UNNOTED_DRAGON_BONES = AttributeKey<Boolean>(persistenceKey = "diary_unnoted_dragon_bones")
    val UNNOTED_DAGANNOTH_BONES = AttributeKey<Boolean>(persistenceKey = "diary_unnoted_dagannoth_bones")

    /** Wilderness hard: "Wine of Zamorak taken from the Chaos Temple (church) ... will now be noted" - the
     * one in level 38 Wilderness, not the temple of Asgarnia (that stood here until 31-12). The Deep Wilderness Dungeon has no wine room on our map. */
    val WINE_SPAWN = gg.rsmod.plugins.content.areas.asgarnia.ZamorakWine.WILDERNESS

    fun notedWine(player: Player, item: Int, tile: Tile): Boolean =
        item == gg.rsmod.plugins.api.cfg.Items.WINE_OF_ZAMORAK && tile == WINE_SPAWN && Diaries.hasClaimed(player, Diary.WILDERNESS, Tier.HARD)

    /** Wilderness elite (Wiki "Raw dark crab": 16% -> 34% at 99 Fishing): "With diary bonus, you roll 13-55 / 255. If that fails, you still do the standard roll". */
    fun darkCrabBonus(player: Player): Boolean = Diaries.hasClaimed(player, Diary.WILDERNESS, Tier.ELITE)

    /** Wilderness hard: the Lesser Fanatic buys ecumenical keys. */
    const val ECUMENICAL_KEY_PRICE = 61_500

    /** Sells up to [amount] keys; the number sold (0 without room for the coins). */
    fun sellEcumenicalKeys(player: Player, amount: Int): Int {
        val key = gg.rsmod.plugins.api.cfg.Items.ECUMENICAL_KEY
        val sold = minOf(amount, player.inventory.getItemCount(key))
        if (sold <= 0 || !Diaries.hasClaimed(player, Diary.WILDERNESS, Tier.HARD)) return 0
        val coins = gg.rsmod.plugins.api.cfg.Items.COINS_995
        if (player.inventory.getItemCount(coins).toLong() + sold * ECUMENICAL_KEY_PRICE > Int.MAX_VALUE) return 0
        val removed = player.inventory.remove(key, sold).completed
        player.inventory.add(coins, removed * ECUMENICAL_KEY_PRICE)
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "diary-ecumenical ${player.username} sold=$removed" }
        return removed
    }

    /** Wilderness elite: dragon bones of a kill in the Wilderness drop noted. */
    fun wildyDragonBones(player: Player, tile: Tile, items: List<gg.rsmod.game.model.item.Item>): List<gg.rsmod.game.model.item.Item> {
        if (items.none { it.id == gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES }) return items
        if (!Diaries.hasClaimed(player, Diary.WILDERNESS, Tier.ELITE) || player.attr[UNNOTED_DRAGON_BONES] == true) return items
        if (tile.getWildernessLevel() <= 0) return items
        return items.map { if (it.id == gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES) gg.rsmod.game.model.item.Item(gg.rsmod.plugins.api.cfg.Items.DRAGON_BONES_NOTED, it.amount) else it }
    }

    /**
     * Noted drops from diary rewards (OSRS Wiki rewards sections):
     *  - Karamja elite: "Red dragonhide from red dragons in the Brimhaven Dungeon is now noted"; "Bars from metal dragons in the
     *    Brimhaven Dungeon are now noted".
     *  - Fremennik hard: "Adamantite bars from aviansie killed in the God Wars Dungeon are now noted".
     *  - Fremennik elite: "Dagannoth bones from the Dagannoth Kings are now noted".
     *  - Falador hard: Giant Mole skins and claws noted.
     * NOT built: the OSRS switch to turn the bars noting off (Pirate Jackie dialogue option).
     */
    fun notedDiaryDrops(player: Player, npcId: Int, tile: Tile, items: List<gg.rsmod.game.model.item.Item>): List<gg.rsmod.game.model.item.Item> {
        val world = player.world
        val name = world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npcId)?.name?.lowercase() ?: return items
        val note: (Int) -> Boolean = when {
            DiaryTasks.BRIM_DUNGEON.has(tile) && name.endsWith("dragon") && Diaries.hasClaimed(player, Diary.KARAMJA, Tier.ELITE) -> { id ->
                (id == gg.rsmod.plugins.api.cfg.Items.RED_DRAGONHIDE && name == "red dragon") ||
                    world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, id).name.endsWith(" bar")
            }
            npcId in intArrayOf(gg.rsmod.plugins.api.cfg.Npcs.DAGANNOTH_SUPREME, gg.rsmod.plugins.api.cfg.Npcs.DAGANNOTH_PRIME, gg.rsmod.plugins.api.cfg.Npcs.DAGANNOTH_REX) &&
                Diaries.hasClaimed(player, Diary.FREMENNIK, Tier.ELITE) && player.attr[UNNOTED_DAGANNOTH_BONES] != true -> { id -> id == gg.rsmod.plugins.api.cfg.Items.DAGANNOTH_BONES }
            // Falador hard: "The Giant Mole's mole skin and claw drops will be noted".
            npcId == gg.rsmod.plugins.api.cfg.Npcs.GIANT_MOLE && Diaries.hasClaimed(player, Diary.FALADOR, Tier.HARD) -> { id ->
                id == gg.rsmod.plugins.api.cfg.Items.MOLE_SKIN || id == gg.rsmod.plugins.api.cfg.Items.MOLE_CLAW
            }
            name == "aviansie" && DiaryTasks.GWD.has(tile) && Diaries.hasClaimed(player, Diary.FREMENNIK, Tier.HARD) -> { id ->
                world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, id).name.equals("adamantite bar", ignoreCase = true)
            }
            else -> return items
        }
        return items.map { if (!it.getDef(world.definitions).noted && note(it.id)) it.toNoted(world.definitions) else it }
    }

    /** Falador medium (OSRS Wiki "Falador Diary"): "10% more experience from the Falador farming patch" (the farm south of Falador). */
    fun faladorFarmFactor(player: Player, patch: gg.rsmod.plugins.content.skills.farming.data.Patch): Double =
        if (patch.name.startsWith("Falador") && patch != gg.rsmod.plugins.content.skills.farming.data.Patch.FaladorTree &&
            Diaries.hasClaimed(player, Diary.FALADOR, Tier.MEDIUM)
        ) 1.1 else 1.0

    /** Kandarin hard: Camelot Teleport lands at Seers' Village bank when the player chose that at the Wedge. */
    val CAMELOT_SEERS = AttributeKey<Boolean>(persistenceKey = "diary_camelot_seers")

    fun camelotToSeers(player: Player): Boolean =
        player.attr[CAMELOT_SEERS] == true && Diaries.hasClaimed(player, Diary.KANDARIN, Tier.HARD)

    /**
     * Ardougne (OSRS Wiki "Ardougne Diary" rewards): "10% increased chance of successfully pickpocketing within Ardougne" (medium) and
     * "anywhere around Gielinor" (hard).
     */
    fun ardougnePickpocketFactor(player: Player): Double = when {
        Diaries.hasClaimed(player, Diary.ARDOUGNE, Tier.HARD) -> 1.1
        Diaries.hasClaimed(player, Diary.ARDOUGNE, Tier.MEDIUM) && DiaryTasks.NEAR_ARDOUGNE.has(player.tile) -> 1.1
        else -> 1.0
    }

    /** Ardougne cloak 2 / 3: three / five teleports a day to the Ardougne farm; cloak 4 unlimited (OSRS Wiki). Day = 00:00 UTC. */
    val FARM_TELE_DAY = AttributeKey<Int>(persistenceKey = "diary_ard_farm_day")
    val FARM_TELE_USED = AttributeKey<Int>(persistenceKey = "diary_ard_farm_used")

    fun farmTeleLimit(cloak: Int): Int = when (cloak) {
        gg.rsmod.plugins.api.cfg.Items.ARDOUGNE_CLOAK_2 -> 3
        gg.rsmod.plugins.api.cfg.Items.ARDOUGNE_CLOAK_3 -> 5
        else -> Int.MAX_VALUE
    }

    private fun today() = gg.rsmod.plugins.api.TestClock.utcEpochDay().toInt()

    fun farmTelesUsed(player: Player): Int = if (player.attr[FARM_TELE_DAY] == today()) player.attr[FARM_TELE_USED] ?: 0 else 0

    /** True (and counted) when [cloak] still has a farm teleport left today; the counter is shared by every cloak, like OSRS. */
    fun useFarmTele(player: Player, cloak: Int): Boolean {
        val used = farmTelesUsed(player)
        if (used >= farmTeleLimit(cloak)) return false
        player.attr[FARM_TELE_DAY] = today()
        player.attr[FARM_TELE_USED] = used + 1
        return true
    }

    /** Fremennik sea boots (OSRS Wiki): Rellekka marketplace teleports, 1 / 3 / 5 a day (boots 1-3), boots 4 unlimited. */
    val SEA_BOOTS_DAY = AttributeKey<Int>(persistenceKey = "diary_seaboots_day")
    val SEA_BOOTS_USED = AttributeKey<Int>(persistenceKey = "diary_seaboots_used")
    val RELLEKKA_MARKET = Tile(2642, 3678, 0)

    fun seaBootsTeleport(player: Player, boots: Int) {
        val uses = when (boots) {
            gg.rsmod.plugins.api.cfg.Items.FREMENNIK_SEA_BOOTS_1 -> 1
            gg.rsmod.plugins.api.cfg.Items.FREMENNIK_SEA_BOOTS_2 -> 3
            gg.rsmod.plugins.api.cfg.Items.FREMENNIK_SEA_BOOTS_3 -> 5
            else -> Int.MAX_VALUE
        }
        player.canTeleport(TeleportType.JEWELRY) {
            val used = if (player.attr[SEA_BOOTS_DAY] == today()) player.attr[SEA_BOOTS_USED] ?: 0 else 0
            if (used >= uses) {
                player.message("You have used all of your boots' teleports for today.")
                return@canTeleport
            }
            player.attr[SEA_BOOTS_DAY] = today()
            player.attr[SEA_BOOTS_USED] = used + 1
            player.teleport(RELLEKKA_MARKET, TeleportType.JEWELRY)
        }
    }

    /**
     * Morytania legs (OSRS Wiki "Morytania legs 1-4"): teleports to the slime pit beneath the Ectofuntus 2 / 5 / 5 a day (legs 1-3),
     * unlimited with legs 4; legs 3 and 4 also teleport to Burgh de Rott without limit.
     */
    val MORY_LEGS_DAY = AttributeKey<Int>(persistenceKey = "diary_morylegs_day")
    val MORY_LEGS_USED = AttributeKey<Int>(persistenceKey = "diary_morylegs_used")
    val SLIME_PIT = Tile(3683, 9888, 0)
    val BURGH_DE_ROTT = Tile(3482, 3231, 0)

    fun moryLegsSlime(player: Player, tier: Int) =
        counted(player, if (tier >= 4) Int.MAX_VALUE else intArrayOf(2, 5, 5)[tier - 1], MORY_LEGS_DAY, MORY_LEGS_USED, "legs") { player.teleport(SLIME_PIT, TeleportType.JEWELRY) }

    fun moryLegsBurgh(player: Player, tier: Int) {
        if (tier < 3) {
            player.message("Your legs need to be upgraded before they can take you to Burgh de Rott.")
            return
        }
        player.canTeleport(TeleportType.JEWELRY) { player.teleport(BURGH_DE_ROTT, TeleportType.JEWELRY) }
    }

    /** Desert amulet (OSRS Wiki "Desert amulet 1-4"): no teleport on amulet 1, Nardah once a day (2-3), unlimited Nardah + Kalphite Cave (4). */
    val DESERT_AMULET_DAY = AttributeKey<Int>(persistenceKey = "diary_desertamulet_day")
    val DESERT_AMULET_USED = AttributeKey<Int>(persistenceKey = "diary_desertamulet_used")
    val NARDAH = Tile(3426, 2911, 0)
    val KALPHITE_CAVE = Tile(3322, 3122, 0)

    fun desertAmuletNardah(player: Player, tier: Int) {
        if (tier < 2) {
            player.message("Your amulet needs to be upgraded before it can teleport you.")
            return
        }
        counted(player, if (tier >= 4) Int.MAX_VALUE else 1, DESERT_AMULET_DAY, DESERT_AMULET_USED, "amulet") { player.teleport(NARDAH, TeleportType.JEWELRY) }
    }

    fun desertAmuletKalphite(player: Player, tier: Int) {
        if (tier < 4) {
            player.message("Your amulet needs to be upgraded before it can take you to the Kalphite Cave.")
            return
        }
        player.canTeleport(TeleportType.JEWELRY) { player.teleport(KALPHITE_CAVE, TeleportType.JEWELRY) }
    }

    private fun counted(player: Player, uses: Int, dayKey: AttributeKey<Int>, usedKey: AttributeKey<Int>, what: String, go: () -> Unit) {
        player.canTeleport(TeleportType.JEWELRY) {
            val used = if (player.attr[dayKey] == today()) player.attr[usedKey] ?: 0 else 0
            if (used >= uses) {
                player.message("You have used all of your $what' teleports for today.".replace("amulet'", "amulet's"))
                return@canTeleport
            }
            player.attr[dayKey] = today()
            player.attr[usedKey] = used + 1
            go()
        }
    }

    /** Explorer's ring (OSRS Wiki): run energy 50% 2x / 3x / 4x a day (ring 1-3), ring 4 full energy 3x a day. Shared day counter. */
    val EXPLORER_RUN_DAY = AttributeKey<Int>(persistenceKey = "diary_explorer_run_day")
    val EXPLORER_RUN_USED = AttributeKey<Int>(persistenceKey = "diary_explorer_run_used")
    private val EXPLORER_RINGS = intArrayOf(gg.rsmod.plugins.api.cfg.Items.EXPLORERS_RING_1, gg.rsmod.plugins.api.cfg.Items.EXPLORERS_RING_2,
        gg.rsmod.plugins.api.cfg.Items.EXPLORERS_RING_3, gg.rsmod.plugins.api.cfg.Items.EXPLORERS_RING_4)

    fun explorerTier(ring: Int): Int = EXPLORER_RINGS.indexOf(ring) + 1

    /**
     * OSRS Wiki "Explorer's ring 2/3/4": "Cast Low Level Alchemy (Magic 21) [ring 4: or High Level Alchemy (Magic 55)] without using
     * any runes 30 times per day (however, does not grant any Magic XP for casting)"; "Casting alchemy spells while holding an
     * Explorer's ring now consumes runes first, instead of ring charges." So: only used when the runes are missing (alchemy plugin).
     */
    val EXPLORER_ALCH_DAY = AttributeKey<Int>(persistenceKey = "diary_explorer_alch_day")
    val EXPLORER_ALCH_USED = AttributeKey<Int>(persistenceKey = "diary_explorer_alch_used")
    const val EXPLORER_ALCH_PER_DAY = 30

    fun heldExplorerTier(player: Player): Int =
        EXPLORER_RINGS.filter { player.equipment.contains(it) || player.inventory.contains(it) }.maxOfOrNull { explorerTier(it) } ?: 0

    fun explorerAlchLeft(player: Player): Int =
        EXPLORER_ALCH_PER_DAY - (if (player.attr[EXPLORER_ALCH_DAY] == today()) player.attr[EXPLORER_ALCH_USED] ?: 0 else 0)

    /** True when the held ring may pay this cast (every ring low, tier 4 high, charges left; OSRS Wiki "Explorer's ring 1"). Does not use a charge. */
    fun explorerAlchCovers(player: Player, high: Boolean): Boolean {
        val tier = heldExplorerTier(player)
        return (if (high) tier >= 4 else tier >= 1) && explorerAlchLeft(player) > 0
    }

    fun useExplorerAlch(player: Player) {
        val used = EXPLORER_ALCH_PER_DAY - explorerAlchLeft(player)
        player.attr[EXPLORER_ALCH_DAY] = today()
        player.attr[EXPLORER_ALCH_USED] = used + 1
    }

    /** Explorer's ring 4 (RuneScape Wiki 28-02-2012): "27 charges of Superheat per day"; like the alchemy casts, only used when the runes are missing. */
    val EXPLORER_HEAT_DAY = AttributeKey<Int>(persistenceKey = "diary_explorer_heat_day")
    val EXPLORER_HEAT_USED = AttributeKey<Int>(persistenceKey = "diary_explorer_heat_used")
    const val EXPLORER_HEAT_PER_DAY = 27

    fun explorerHeatLeft(player: Player): Int =
        EXPLORER_HEAT_PER_DAY - (if (player.attr[EXPLORER_HEAT_DAY] == today()) player.attr[EXPLORER_HEAT_USED] ?: 0 else 0)

    fun explorerHeatCovers(player: Player): Boolean = heldExplorerTier(player) >= 4 && explorerHeatLeft(player) > 0

    fun useExplorerHeat(player: Player) {
        val used = EXPLORER_HEAT_PER_DAY - explorerHeatLeft(player)
        player.attr[EXPLORER_HEAT_DAY] = today()
        player.attr[EXPLORER_HEAT_USED] = used + 1
    }

    fun explorerRunUses(ring: Int): Int = when (explorerTier(ring)) { 1 -> 2; 2 -> 3; 3 -> 4; else -> 3 }

    fun explorerRunRestore(player: Player, ring: Int): String {
        val used = if (player.attr[EXPLORER_RUN_DAY] == today()) player.attr[EXPLORER_RUN_USED] ?: 0 else 0
        if (used >= explorerRunUses(ring)) return "You have used all of your ring's run energy restores for today."
        if (player.runEnergy >= 100.0) return "You already have full run energy."
        val add = if (explorerTier(ring) == 4) 100.0 else 50.0
        player.runEnergy = minOf(100.0, player.runEnergy + add)
        player.sendRunEnergy(player.runEnergy.toInt())
        player.attr[EXPLORER_RUN_DAY] = today()
        player.attr[EXPLORER_RUN_USED] = used + 1
        return "You feel refreshed and renewed."
    }

    /** Explorer's ring 2: three cabbage-patch teleports a day (South Falador farm); ring 3 and 4 unlimited (OSRS Wiki). */
    val EXPLORER_TELE_DAY = AttributeKey<Int>(persistenceKey = "diary_explorer_tele_day")
    val EXPLORER_TELE_USED = AttributeKey<Int>(persistenceKey = "diary_explorer_tele_used")
    val CABBAGE_PATCH = Tile(3053, 3284, 0)

    fun cabbageTeleport(player: Player, ring: Int) {
        if (explorerTier(ring) < 2) { player.message("Your ring needs to be upgraded to teleport you to the cabbage patch."); return }
        player.canTeleport(TeleportType.JEWELRY) {
            if (!useCabbageTele(player, ring)) player.message("You have used all of your cabbage-patch teleports for today.")
            else player.teleport(CABBAGE_PATCH, TeleportType.JEWELRY)
        }
    }

    private fun useCabbageTele(player: Player, ring: Int): Boolean {
        if (explorerTier(ring) >= 3) return true
        val used = if (player.attr[EXPLORER_TELE_DAY] == today()) player.attr[EXPLORER_TELE_USED] ?: 0 else 0
        if (used >= 3) return false
        player.attr[EXPLORER_TELE_DAY] = today()
        player.attr[EXPLORER_TELE_USED] = used + 1
        return true
    }

    /** Lumbridge & Draynor elite: "Ability to use fairy rings without the need of a Dramen or Lunar staff" (claimed elite). */
    fun fairyRingsWithoutStaff(player: Player): Boolean = Diaries.hasClaimed(player, Diary.LUMBRIDGE, Tier.ELITE)

    /**
     * Falador shield prayer restore (OSRS Wiki "Falador shield"): shield 1 = 25%, 2 = 50%, 3 = 100% once a day, 4 = 100% twice a day.
     * The day counter is shared by every shield (00:00 UTC). Returns the message for the player.
     */
    val FALADOR_PRAYER_DAY = AttributeKey<Int>(persistenceKey = "diary_fally_pray_day")
    val FALADOR_PRAYER_USED = AttributeKey<Int>(persistenceKey = "diary_fally_pray_used")

    fun faladorShieldPercent(shield: Int): Int = when (shield) {
        gg.rsmod.plugins.api.cfg.Items.FALADOR_SHIELD_1 -> 25
        gg.rsmod.plugins.api.cfg.Items.FALADOR_SHIELD_2 -> 50
        else -> 100
    }

    fun faladorShieldUses(shield: Int): Int = if (shield == gg.rsmod.plugins.api.cfg.Items.FALADOR_SHIELD_4) 2 else 1

    fun faladorPrayerUsed(player: Player): Int = if (player.attr[FALADOR_PRAYER_DAY] == today()) player.attr[FALADOR_PRAYER_USED] ?: 0 else 0

    fun faladorPrayerRestore(player: Player, shield: Int): String {
        val skills = player.skills
        val max = skills.getMaxLevel(gg.rsmod.plugins.api.Skills.PRAYER)
        val cur = player.getCurrentPrayerPoints()
        val used = faladorPrayerUsed(player)
        if (used >= faladorShieldUses(shield)) return "You have already used your shield's prayer restore today."
        if (cur >= max) return "You already have full prayer points."
        val add = maxOf(1, max * faladorShieldPercent(shield) / 100)
        player.setCurrentPrayerPoints(minOf(max, cur + add))
        player.attr[FALADOR_PRAYER_DAY] = today()
        player.attr[FALADOR_PRAYER_USED] = used + 1
        return "You feel a surge of energy as your prayer points are restored."
    }

    /** Ardougne cloak 4, Summoning-restore (Darkan AchievementSetRewards): all Summoning points back, once a day. */
    val ARDOUGNE_SUMMONING_DAY = AttributeKey<Int>(persistenceKey = "diary_ardy_summoning_day")

    fun ardougneSummoningRestore(player: Player): String {
        if (player.attr[ARDOUGNE_SUMMONING_DAY] == today()) return "You've already restored your summoning points today."
        val summoning = gg.rsmod.plugins.api.Skills.SUMMONING
        if (player.skills.getCurrentLevel(summoning) >= player.skills.getMaxLevel(summoning)) return "You already have full summoning points."
        player.skills.setCurrentLevel(summoning, player.skills.getMaxLevel(summoning))
        player.attr[ARDOUGNE_SUMMONING_DAY] = today()
        player.graphic(7)
        return "You restore your summoning points."
    }

    /** Ardougne medium / hard / elite: Wizard Cromperty gives 100 / 150 / 250 noted pure essence once a day (OSRS Wiki). */
    val CROMPERTY_DAY = AttributeKey<Int>(persistenceKey = "diary_cromperty_day")

    fun crompertyEssence(player: Player): Int = when (Diaries.claimed(player, Diary.ARDOUGNE)) {
        2 -> 100
        3 -> 150
        4 -> 250
        else -> 0
    }

    fun crompertyClaimedToday(player: Player) = player.attr[CROMPERTY_DAY] == today()

    fun markCrompertyToday(player: Player) { player.attr[CROMPERTY_DAY] = today() }

    /** Ardougne hard: "Watchtower Teleport can now be used to teleport to Yanille instead" (chosen at Two-pints). */
    val WATCHTOWER_YANILLE = AttributeKey<Boolean>(persistenceKey = "diary_watchtower_yanille")

    fun watchtowerToYanille(player: Player): Boolean =
        player.attr[WATCHTOWER_YANILLE] == true && Diaries.hasClaimed(player, Diary.ARDOUGNE, Tier.HARD)

    /** Varrock medium: Varrock Teleport lands at the Grand Exchange when the player chose that at Toby. */
    val VARROCK_GE = AttributeKey<Boolean>(persistenceKey = "diary_varrock_ge")

    fun varrockToGe(player: Player): Boolean =
        player.attr[VARROCK_GE] == true && Diaries.hasClaimed(player, Diary.VARROCK, Tier.MEDIUM)

    /** Kandarin medium: "10% increased experience from cutting maple trees in Seers' Village". */
    fun mapleXpBonus(player: Player): Double =
        if (Diaries.hasClaimed(player, Diary.KANDARIN, Tier.MEDIUM) && DiaryTasks.SEERS.has(player.tile)) 1.1 else 1.0
}
