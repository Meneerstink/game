package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*

/**
 * The achievement gallery's cape hanger (31-12; OSRS Wiki "Cape hanger", donor TSPS-241 CapeHanger.Construction.js): use a cape on it, with its
 * hood when it has one, and it hangs there. Admire, Take, and the cape's own power (Teleport, Search, Commune, Spellbook, Perks) as if worn.
 * An untrimmed skillcape shows trimmed once its owner has two 99s. Locs: OsrsLocImportTool batch "poh-mounted-capes", in that order from [FIRST].
 *
 * Capes OSRS has no mounted form of (Summoning, Dungeoneering, the kiln cape ...) can't hang there.
 */
object PohCapeHanger {
    const val HANGER = 71380
    const val HANGER_KEY = "GAL_CAPE_HANGER"
    const val FIRST = 74316
    private const val PICK_UP = 832 // human_pickuptable
    private const val ADMIRE = 645 // human_pray (the donor's castlewars_pray_start is not in this cache)

    /** What hangs on loc [loc]; [trimmed] = the loc of the same cape with a trim. */
    class Mounted(val loc: Int, val cape: Int, val hood: Int?, val trimmed: Int? = null)

    val MOUNTED: List<Mounted> by lazy {
        var next = FIRST
        val list = ArrayList<Mounted>()
        listOf(
            Items.INFERNAL_CAPE to null, Items.FIRE_CAPE to null, Items.MAX_CAPE_20767 to Items.MAX_HOOD_20768, Items.FIRE_MAX_CAPE to Items.FIRE_MAX_HOOD,
            Items.INFERNAL_MAX_CAPE to Items.INFERNAL_MAX_HOOD, Items.IMBUED_SARADOMIN_MAX_CAPE to Items.IMBUED_SARADOMIN_MAX_HOOD,
            Items.IMBUED_ZAMORAK_MAX_CAPE to Items.IMBUED_ZAMORAK_MAX_HOOD, Items.IMBUED_GUTHIX_MAX_CAPE to Items.IMBUED_GUTHIX_MAX_HOOD,
            Items.ACCUMULATOR_MAX_CAPE to Items.ACCUMULATOR_MAX_HOOD, Items.ASSEMBLER_MAX_CAPE to Items.ASSEMBLER_MAX_HOOD,
            Items.MASORI_ASSEMBLER_MAX_CAPE to Items.MASORI_ASSEMBLER_MAX_HOOD, Items.DIZANAS_MAX_CAPE to Items.DIZANAS_MAX_HOOD,
        ).forEach { (cape, hood) -> list += Mounted(next++, cape, hood) }
        list += Mounted(next++, Items.QUEST_POINT_CAPE, Items.QUEST_POINT_HOOD)
        next++ // the quest cape's trimmed loc: this revision has one quest cape
        // cape, cape (t), hood are three ids in a row in both games.
        listOf(
            Items.AGILITY_CAPE, Items.ATTACK_CAPE, Items.CONSTRUCT_CAPE, Items.COOKING_CAPE, Items.CRAFTING_CAPE, Items.DEFENCE_CAPE, Items.FARMING_CAPE,
            Items.FIREMAKING_CAPE, Items.FISHING_CAPE, Items.FLETCHING_CAPE, Items.HERBLORE_CAPE, Items.CONSTITUTION_CAPE, Items.HUNTER_CAPE, Items.MAGIC_CAPE,
            Items.MINING_CAPE, Items.PRAYER_CAPE, Items.RANGING_CAPE, Items.RUNECRAFT_CAPE, Items.SLAYER_CAPE, Items.SMITHING_CAPE, Items.STRENGTH_CAPE,
            Items.THIEVING_CAPE, Items.WOODCUTTING_CAPE,
        ).forEach { cape ->
            list += Mounted(next, cape, cape + 2, trimmed = next + 1)
            list += Mounted(next + 1, cape + 1, cape + 2)
            next += 2
        }
        list
    }

    /** The cape that hangs in the owner's gallery. */
    private val CAPE = AttributeKey<Int>(persistenceKey = "poh_hanger_cape")

    private val locs: Set<Int> by lazy { MOUNTED.mapTo(HashSet()) { it.loc } }

    fun handles(loc: Int): Boolean = loc in locs

    fun hanging(player: Player): Int? = player.attr[CAPE]?.takeIf { it > 0 }

    private fun shown(
        player: Player,
        mounted: Mounted,
    ): Int = mounted.trimmed?.takeIf { (0 until Skills.DUNGEONEERING + 1).count { player.skills.getMaxLevel(it) >= 99 } > 1 } ?: mounted.loc

    /** The cape takes the hanger's place after entering or rebuilding; without a hanger (its room was removed) it comes back to its owner. */
    fun refresh(player: Player) {
        val mounted = hanging(player)?.let { cape -> MOUNTED.firstOrNull { it.cape == cape } } ?: return
        val area = PlayerHouse.houseAreaOf(player) ?: return
        val room = PohRooms.rooms(player).firstOrNull { r -> PohRooms.furniture(player).any { (key, deco) -> deco == HANGER_KEY && key.startsWith("${r.x},${r.z},${r.plane}:") } }
        if (room == null) {
            player.attr[CAPE] = 0
            listOfNotNull(mounted.cape, mounted.hood).forEach { PohConstruct.giveBack(player, it, 1) }
            player.message("Your cape comes back from the cape hanger that was taken down.")
            return
        }
        val world = player.world
        val corner = PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, room.x, room.z, room.plane)
        PohRooms.spots(world, PlayerHouse.styleOf(player), room, corner)
            .filter { PohRooms.furniture(player)[it.key(room)] == HANGER_KEY }
            .flatMap { PohRooms.objectsAt(world, it.pieceTile(world, HANGER)) }
            .filter { it.id == HANGER }
            .forEach { swap(player, it, shown(player, mounted)) }
    }

    private fun swap(
        player: Player,
        obj: GameObject,
        loc: Int,
    ) {
        player.world.remove(obj)
        player.world.spawn(DynamicObject(loc, obj.type, obj.rot, obj.tile))
    }

    /** [item] used on the hanger, or on the cape that hangs there already. */
    fun mount(
        player: Player,
        obj: GameObject,
        item: Int,
    ) {
        if (PlayerHouse.houseArea(obj.tile) == null) return
        val named = MOUNTED.filter { it.cape == item || it.hood == item }
        val mounted = named.firstOrNull { player.inventory.contains(it.cape) } ?: named.firstOrNull()
        when {
            mounted == null -> player.message("You can't display that here.")
            hanging(player) != null || obj.id != HANGER -> player.message("There's something there already.")
            !PlayerHouse.ownsHouseAt(player) -> player.message("You can only do that in your own house.")
            !player.inventory.contains(mounted.cape) || (mounted.hood != null && !player.inventory.contains(mounted.hood)) ->
                player.message("You need both the cape and the hood for display.")
            else -> {
                if (!player.inventory.remove(mounted.cape, 1).hasSucceeded()) return
                if (mounted.hood != null) player.inventory.remove(mounted.hood, 1)
                player.attr[CAPE] = mounted.cape
                player.animate(PICK_UP)
                swap(player, obj, shown(player, mounted))
                player.message(if (mounted.hood != null) "You mount your cape and hood for display." else "You mount your cape for display.")
            }
        }
    }

    fun handle(
        player: Player,
        obj: GameObject,
        option: String,
    ): Boolean {
        val mounted = hanging(player)?.let { cape -> MOUNTED.firstOrNull { it.cape == cape } } ?: return false
        when {
            option == "admire" -> player.animate(ADMIRE)
            !PlayerHouse.ownsHouseAt(player) -> player.message("Only the owner of the house can use the cape's powers.")
            option == "take" -> {
                val back = listOfNotNull(mounted.cape, mounted.hood)
                if (player.inventory.freeSlotCount < back.size) {
                    player.message(if (back.size > 1) "You don't have space to take the cape and hood." else "You don't have space to take the cape.")
                    return true
                }
                player.attr[CAPE] = 0
                back.forEach { player.inventory.add(it, 1) }
                player.animate(PICK_UP)
                swap(player, obj, HANGER)
                player.message("You remove your cape from the hanger.")
            }
            else -> if (!power(player, mounted.cape, option)) player.message("Nothing interesting happens.")
        }
        return true
    }

    /** The cape's own menu option of the same use, as if it were carried. The fishing cape has two places instead of "Teleport". */
    private fun power(
        player: Player,
        cape: Int,
        option: String,
    ): Boolean {
        val def = player.world.definitions.get(ItemDef::class.java, cape)
        val places = def.inventoryMenu.withIndex().filter { it.value == "Fishing Guild" || it.value == "Otto's Grotto" }
        if (option == "teleport" && places.size == 2) {
            player.queue {
                places.getOrNull(options(*places.map { it.value!! }.toTypedArray()) - 1)?.let { player.world.plugins.executeItem(player, cape, it.index + 1) }
            }
            return true
        }
        val opt = optionOf(def, option) ?: return false
        return player.world.plugins.executeItem(player, cape, opt)
    }

    internal fun optionOf(
        def: ItemDef,
        option: String,
    ): Int? {
        val menu = def.inventoryMenu.map { it?.lowercase() }
        val wanted = if (option == "perks") "features" else option
        val i = menu.indexOf(wanted)
        return if (i >= 0) i + 1 else null
    }
}
