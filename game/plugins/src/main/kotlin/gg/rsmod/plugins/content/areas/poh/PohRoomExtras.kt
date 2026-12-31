package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*

/**
 * CONSTRUCTION-3112 ('construction volledig afmaken'): the pieces that only answered with a line - chapel lights and instruments, the
 * study's crystal balls and charts, the bedroom's mirrors and wardrobes. After the donor TSPS-241 `Altars` / `Study` / `Bedroom` /
 * `Decorations.Construction.js` (rsprox captures and the OSRS Wiki); every sequence by its own name in the cache.
 */
object PohRoomExtras {
    /** Unlit -> lit chapel lights: wooden and steel torches, steel and gold candlesticks. */
    val LIGHTS: Map<Int, Int> = mapOf(13200 to 13201, 13202 to 13203, 13204 to 13205, 13206 to 13207)
    private const val LIGHT_TORCH = 3687

    /** A lit light or burner -> the piece it was built as. */
    val LIT_PIECES: Map<Int, Int> = LIGHTS.entries.associate { it.value to it.key } + mapOf(13209 to 13208, 13211 to 13210, 13213 to 13212)

    private class Instrument(val anim: Int, val locAnim: Int, val sound: Int, val jingle: Int = -1)

    private val INSTRUMENTS =
        mapOf(
            13214 to Instrument(3674, 3576, 2225),
            13215 to Instrument(3674, 3577, 932),
            13216 to Instrument(3675, -1, -1, 72),
        )

    private const val STUDY_CHART = 3653
    private const val USE_CRYSTAL_BALL = 3651
    private const val PREEN = 3670
    private val CHARTS = setOf(13662, 13663, 13664)
    private val WARDROBES = (13155..13161).toSet()
    private const val PLAIN_STAND = 13162
    private val MIRRORS = (13162..13168).toSet()

    fun handles(id: Int): Boolean = id in LIGHTS || id in INSTRUMENTS || id in CHARTS || id in WARDROBES || id in MIRRORS

    fun handle(
        player: Player,
        obj: GameObject,
        option: String,
    ): Boolean {
        val id = obj.id
        when {
            option == "light" && id in LIGHTS -> light(player, obj)
            option == "play" && id in INSTRUMENTS -> play(player, obj)
            option == "study" && id in CHARTS -> player.animate(STUDY_CHART)
            option == "change-clothes" && id in WARDROBES -> changeClothes(player)
            option == "preen" && id in MIRRORS -> player.queue { preen(this, id) }
            else -> return false
        }
        return true
    }

    /** OSRS Wiki: the chapel's torches and candlesticks need only a tinderbox and stay lit. */
    private fun light(
        player: Player,
        obj: GameObject,
    ) {
        if (!player.inventory.contains(Items.TINDERBOX_590)) {
            player.message("You need a tinderbox to light the torch.")
            return
        }
        player.animate(LIGHT_TORCH)
        player.playSound(Sfx.FIRE_LIT)
        player.world.spawn(DynamicObject(LIGHTS.getValue(obj.id), obj.type, obj.rot, obj.tile))
        player.message("You light the torch.")
    }

    private fun play(
        player: Player,
        obj: GameObject,
    ) {
        val instrument = INSTRUMENTS.getValue(obj.id)
        player.animate(instrument.anim)
        if (instrument.locAnim >= 0) player.write(LocAnimMessage(obj, instrument.locAnim))
        if (instrument.sound >= 0) player.playSound(instrument.sound)
        if (instrument.jingle >= 0) player.playJingle(instrument.jingle)
    }

    // ---- crystal ball, elemental sphere, crystal of power ----

    /** Ball -> the highest kind of staff it changes. */
    val BALLS: Map<Int, Int> = mapOf(13659 to 1, 13660 to 2, 13661 to 3)

    private class Staffs(val tier: Int, val runes: Int, val ids: List<Int>)

    private val ELEMENTS = listOf("Air", "Water", "Earth", "Fire")
    private val ELEMENT_RUNES = listOf(Items.AIR_RUNE, Items.WATER_RUNE, Items.EARTH_RUNE, Items.FIRE_RUNE)
    private val STAFFS =
        listOf(
            Staffs(1, 0, listOf(Items.STAFF_OF_AIR, Items.STAFF_OF_WATER, Items.STAFF_OF_EARTH, Items.STAFF_OF_FIRE)),
            Staffs(2, 100, listOf(Items.AIR_BATTLESTAFF, Items.WATER_BATTLESTAFF, Items.EARTH_BATTLESTAFF, Items.FIRE_BATTLESTAFF)),
            Staffs(3, 1000, listOf(Items.MYSTIC_AIR_STAFF, Items.MYSTIC_WATER_STAFF, Items.MYSTIC_EARTH_STAFF, Items.MYSTIC_FIRE_STAFF)),
        )
    val STAFF_IDS: List<Int> = STAFFS.flatMap { it.ids }

    /** OSRS Wiki "Crystal ball": an elemental staff becomes another element's; battlestaffs take 100 of its runes, mystic staffs 1,000. */
    suspend fun changeStaff(
        task: QueueTask,
        ball: Int,
        item: Int,
    ) {
        val player = task.player
        val tier = BALLS[ball] ?: return
        val staff = STAFFS.firstOrNull { item in it.ids } ?: return
        if (staff.tier > tier) {
            task.messageBox(if (tier == 1) "That crystal ball can only change ordinary staffs." else "That sphere can only change ordinary staffs and battlestaffs.")
            return
        }
        val element = task.options(*ELEMENTS.toTypedArray(), title = "Select an element") - 1
        val into = staff.ids.getOrNull(element) ?: return
        if (into == item || !player.inventory.contains(item)) return
        if (staff.runes > 0) {
            if (player.inventory.getItemCount(ELEMENT_RUNES[element]) < staff.runes) {
                task.messageBox("You need ${"%,d".format(java.util.Locale.US, staff.runes)} ${ELEMENTS[element].lowercase()} runes to change that staff.")
                return
            }
            if (!player.inventory.remove(ELEMENT_RUNES[element], staff.runes).hasSucceeded()) return
        }
        if (!player.inventory.remove(item, 1).hasSucceeded()) return
        player.inventory.add(into, 1)
        player.animate(USE_CRYSTAL_BALL)
        player.message("The staff changes into the element of ${ELEMENTS[element].lowercase()}.")
    }

    // ---- bedroom ----

    private const val HAIR_SCREEN = 309
    private const val CLOTHES_SCREEN = 729

    /** Hats and weapons hide the character in the screens, as at the hairdresser and Thessalia. */
    private fun dressed(
        player: Player,
        vararg slots: EquipmentType,
    ): Boolean {
        if (slots.none { player.getEquipment(it) != null }) return false
        player.message("Take off what you are wearing there first.")
        return true
    }

    private fun changeClothes(player: Player) {
        if (dressed(player, EquipmentType.WEAPON, EquipmentType.SHIELD, EquipmentType.CHEST, EquipmentType.LEGS, EquipmentType.GLOVES, EquipmentType.CAPE)) return
        player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = CLOTHES_SCREEN)
    }

    private val LINES = listOf("Looking good!", "Do I look okay?", "How about this?", "Hmm, how do I look?", "Hmm...")

    private suspend fun preen(
        task: QueueTask,
        mirror: Int,
    ) {
        val player = task.player
        if (mirror == PLAIN_STAND) {
            task.chatPlayer(LINES[0])
            return
        }
        player.animate(PREEN)
        task.chatPlayer(LINES[player.world.random(LINES.size - 1)])
        // The hairdresser's screen has the hair and the facial hair on its own two tabs.
        if (task.options("Change my hair or facial hair.", "Finish.") != 1) return
        if (dressed(player, EquipmentType.WEAPON, EquipmentType.SHIELD, EquipmentType.HEAD)) return
        player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = HAIR_SCREEN)
    }
}
