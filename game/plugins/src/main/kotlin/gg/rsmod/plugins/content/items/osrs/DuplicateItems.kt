package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item

/**
 * SPELER-20261219-7 (owner ::bug 19-12 'wij hebben saradomin bracers en saradomin vambraces zijn er meer van zulke dubbele
 * onderdelen', 20-12 'geldt niet alleen voor saradomin'): the clue roster import (tx-20261117-162527) imported 63 OSRS items that
 * this 667 cache already has - the same item under its 667 name ('Saradomin bracers' = 667 'Saradomin vambraces', OSRS 10384 =
 * 667 10384) or under another 667 id (Ancient platebody, (h) platebodies, dragon masks, canes). The game now knows one item: the
 * 667 one, which the shops, the Grand Exchange and the drops already use. Clue rewards resolve to it ([gg.rsmod.plugins.content.
 * scrolls.ClueItems]) and a copy a player already holds becomes the 667 item at login ([migrate]); noted copies become the 667
 * note. Not duplicates and kept: the OSRS javelins (ballista ammo), ornament/colour variants and different items with the same
 * name (Zombie head, Overload (+), scroll boxes). List: work\dubbel-paren-2012.tsv (OSRS_IMPORT_MASTER + cache names).
 */
object DuplicateItems {
    /** OSRS import copy (and its note) -> the 667 item (and its note). */
    val TO_667: Map<Int, Int> = mapOf(
        23520 to 13355, 23521 to 13356, // Left eye patch -> 667 Left eyepatch
        25027 to 7370, 25028 to 7371, // Green d'hide body (g) -> 667 Dragonhide body (g)
        25029 to 7372, 25030 to 7373, // Green d'hide body (t) -> 667 Dragonhide body (t)
        25031 to 7374, 25032 to 7375, // Blue d'hide body (g) -> 667 Dragonhide body (g)
        25033 to 7376, 25034 to 7377, // Blue d'hide body (t) -> 667 Dragonhide body (t)
        25035 to 7378, 25036 to 7379, // Green d'hide chaps (g) -> 667 Dragonhide chaps (g)
        25037 to 7380, 25038 to 7381, // Green d'hide chaps (t) -> 667 Dragonhide chaps (t)
        25039 to 7382, 25040 to 7383, // Blue d'hide chaps (g) -> 667 Dragonhide chaps (g)
        25041 to 7384, 25042 to 7385, // Blue d'hide chaps (t) -> 667 Dragonhide chaps (t)
        25043 to 7390, 25044 to 7391, // Blue wizard robe (g) -> 667 Wizard robe (g)
        25045 to 7392, 25046 to 7393, // Blue wizard robe (t) -> 667 Wizard robe (t)
        25047 to 7394, 25048 to 7395, // Blue wizard hat (g) -> 667 Wizard hat (g)
        25049 to 7396, 25050 to 7397, // Blue wizard hat (t) -> 667 Wizard hat (t)
        25051 to 10316, 25052 to 10317, // Bob's red shirt -> 667 Bob shirt
        25053 to 10318, 25054 to 10319, // Bob's blue shirt -> 667 Bob shirt
        25055 to 10320, 25056 to 10321, // Bob's green shirt -> 667 Bob shirt
        25057 to 10322, 25058 to 10323, // Bob's black shirt -> 667 Bob shirt
        25059 to 10324, 25060 to 10325, // Bob's purple shirt -> 667 Bob shirt
        25061 to 10368, 25062 to 10369, // Zamorak bracers -> 667 Zamorak vambraces
        25063 to 10370, 25064 to 10371, // Zamorak d'hide body -> 667 Zamorak body
        25065 to 10376, 25066 to 10377, // Guthix bracers -> 667 Guthix vambraces
        25067 to 10378, 25068 to 10379, // Guthix d'hide body -> 667 Guthix body
        25069 to 10384, 25070 to 10385, // Saradomin bracers -> 667 Saradomin vambraces
        25071 to 10386, 25072 to 10387, // Saradomin d'hide body -> 667 Saradomin body
        25076 to 19382, 25077 to 19383, // Ancient robe top -> 667 Ancient robe top
        25126 to 19380, 25127 to 19381, // Armadyl robe top -> 667 Armadyl robe top
        25128 to 19384, 25129 to 19385, // Bandos robe top -> 667 Bandos robe top
        25202 to 13113, 25203 to 13114, // Cat mask -> 667 Cat mask
        25204 to 19296, 25205 to 19297, // Bronze dragon mask -> 667 Bronze dragon mask
        25206 to 19299, 25207 to 19300, // Iron dragon mask -> 667 Iron dragon mask
        25208 to 19302, 25209 to 19303, // Steel dragon mask -> 667 Steel dragon mask
        25210 to 19305, 25211 to 19306, // Mithril dragon mask -> 667 Mithril dragon mask
        25212 to 13095, 25213 to 13096, // Black cane -> 667 Black cane
        25214 to 13097, 25215 to 13098, // Adamant cane -> 667 Adamant cane
        25216 to 13099, 25217 to 13100, // Rune cane -> 667 Rune cane
        25218 to 13109, 25219 to 13110, // Penguin mask -> 667 Penguin mask
        25220 to 13101, 25221 to 13102, // Top hat -> 667 Top hat
        25234 to 19398, 25235 to 19399, // Ancient platebody -> 667 Ancient platebody
        25236 to 19413, 25237 to 19414, // Armadyl platebody -> 667 Armadyl platebody
        25238 to 19428, 25239 to 19429, // Bandos platebody -> 667 Bandos platebody
        25254 to 13103, 25255 to 13104, // Pith helmet -> 667 Pith helmet
        25256 to 19281, 25257 to 19282, // Green dragon mask -> 667 Green dragon mask
        25258 to 19284, 25259 to 19285, // Blue dragon mask -> 667 Blue dragon mask
        25260 to 19287, 25261 to 19288, // Red dragon mask -> 667 Red dragon mask
        25262 to 19290, 25263 to 19291, // Black dragon mask -> 667 Black dragon mask
        25355 to 19278, 25356 to 19279, // Black unicorn mask -> 667 Black unicorn mask
        25357 to 19275, 25358 to 19276, // White unicorn mask -> 667 White unicorn mask
        25396 to 19179, 25397 to 19180, // Rune platebody (h1) -> 667 Rune platebody (h1)
        25398 to 19200, 25399 to 19201, // Rune platebody (h2) -> 667 Rune platebody (h2)
        25400 to 19221, 25401 to 19222, // Rune platebody (h3) -> 667 Rune platebody (h3)
        25402 to 19242, 25403 to 19243, // Rune platebody (h4) -> 667 Rune platebody (h4)
        25404 to 19263, 25405 to 19264, // Rune platebody (h5) -> 667 Rune platebody (h5)
        25418 to 19167, 25419 to 19168, // Black platebody (h1) -> 667 Black platebody (h1)
        25420 to 19188, 25421 to 19189, // Black platebody (h2) -> 667 Black platebody (h2)
        25422 to 19209, 25423 to 19210, // Black platebody (h3) -> 667 Black platebody (h3)
        25424 to 19230, 25425 to 19231, // Black platebody (h4) -> 667 Black platebody (h4)
        25426 to 19251, 25427 to 19252, // Black platebody (h5) -> 667 Black platebody (h5)
        25432 to 19173, 25433 to 19174, // Adamant platebody (h1) -> 667 Adamant platebody (h1)
        25434 to 19194, 25435 to 19195, // Adamant platebody (h2) -> 667 Adamant platebody (h2)
        25436 to 19215, 25437 to 19216, // Adamant platebody (h3) -> 667 Adamant platebody (h3)
        25438 to 19236, 25439 to 19237, // Adamant platebody (h4) -> 667 Adamant platebody (h4)
        25440 to 19257, 25441 to 19258, // Adamant platebody (h5) -> 667 Adamant platebody (h5)
        25442 to 13115, 25443 to 13116, // Wolf mask -> 667 Wolf mask
        // UITERLIJK-667 (owner 28-12-2026): the rest of the pairs that really are one item; the 667 ones got the OSRS prayer bonus (items.yml).
        25240 to 19443, 25241 to 19444, // Ancient bracers -> 667 Ancient vambraces
        25242 to 19445, 25243 to 19446, // Ancient d'hide body -> 667 Ancient body
        25244 to 19451, 25245 to 19452, // Bandos bracers -> 667 Bandos vambraces
        25246 to 19453, 25247 to 19454, // Bandos d'hide body -> 667 Bandos body
        25248 to 19459, 25249 to 19460, // Armadyl bracers -> 667 Armadyl vambraces
        25250 to 19461, 25251 to 19462, // Armadyl d'hide body -> 667 Armadyl body
        23424 to 19320, 23425 to 19321, // 3rd Age druidic robe bottoms -> 667 Third-age druidic robe
        23689 to 19480, // Lumberyard teleport (a stackable scroll without a note) -> 667 Lumber yard teleport
    )

    fun canonical(id: Int): Int = TO_667[id] ?: id

    /** Replaces every copy in [player]'s containers in place (same slot, amount and attributes); returns how many stacks changed. */
    fun migrate(player: Player): Int = player.containers.values.sumOf { migrate(it) }

    fun migrate(container: ItemContainer): Int {
        var changed = 0
        for (slot in 0 until container.capacity) {
            val item = container[slot] ?: continue
            val target = TO_667[item.id] ?: continue
            container[slot] = Item(target, item.amount).copyAttr(item)
            changed++
        }
        return changed
    }
}
