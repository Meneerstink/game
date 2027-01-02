package gg.rsmod.plugins.content.magic

import gg.rsmod.game.model.Graphic
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Sfx

/**
 * @author Tom <rspsmods@gmail.com>
 */

enum class TeleportType(
    val teleportDelay: Int,
    val animation: Int,
    val endAnimation: Int? = null,
    val graphic: Graphic? = null,
    val endGraphic: Graphic? = null,
    val wildLvlRestriction: Int = 20,
) {
    MODERN(
        teleportDelay = 5,
        animation = Anims.MODERN_TELEPORT_START,
        graphic = Graphic(Gfx.MODERN_TELEPORT_START, 0),
        endAnimation = Anims.MODERN_TELEPORT_END,
        endGraphic = Graphic(Gfx.MODERN_TELEPORT_END, 0),
    ),
    /**
     * Owner 2026-10-09: the quest's own trip to the next step right after a quest foe falls - the way home from a boss, out of
     * deep Wilderness too (Temple at Senntisten's ice demon at Ghorrock, level 45). The modern teleport's look; Tele Block, the
     * Deadman countdown and activity locks still apply (canTeleport).
     */
    QUEST_RETURN(
        teleportDelay = 5,
        animation = Anims.MODERN_TELEPORT_START,
        graphic = Graphic(Gfx.MODERN_TELEPORT_START, 0),
        endAnimation = Anims.MODERN_TELEPORT_END,
        endGraphic = Graphic(Gfx.MODERN_TELEPORT_END, 0),
        wildLvlRestriction = Int.MAX_VALUE,
    ),
    TAB(
        teleportDelay = 4,
        animation = Anims.TAB_TELEPORT_START,
        graphic = Graphic(Gfx.GFX_1680, 0),
        endAnimation = Anims.TAB_TELEPORT_END),
    LUNAR(
        teleportDelay = 8,
        animation = Anims.LUNAR_TELEPORT,
        graphic = Graphic(Gfx.GFX_531, 0)),
    ANCIENT(
        teleportDelay = 8,
        animation = Anims.ANCIENT_TELEPORT,
        graphic = (Graphic(Gfx.GFX_1681, 0))),
    LYRE(
        teleportDelay = 11,
        animation = Anims.LYRE_TELEPORT,
        graphic = Graphic(Gfx.GFX_1682, 0)),
    SKULL_SCEPTRE(
        teleportDelay = 6,
        animation = Anims.SKULL_SCEPTRE_TELEPORT,
        graphic = Graphic(Gfx.GFX_1683, 0)),
    /** Grand seed pod squash sequence: 4544/767, four cycles, then 4546/769. */
    GRAND_SEED_POD(
        teleportDelay = 4,
        animation = Anims.HUMANOID_4544,
        graphic = Graphic(Gfx.GFX_767, 0),
        endAnimation = Anims.HUMANOID_4546,
        endGraphic = Graphic(Gfx.GFX_769, 0),
        wildLvlRestriction = 30),
    /** Grand seed pod "Launch": the pod is launched and Captain Lamdoo's glider picks the player up (2009scape GrandSeedPodHandler: 4547, 768, 7 ticks). */
    GRAND_SEED_POD_LAUNCH(
        teleportDelay = 7,
        animation = 4547,
        graphic = Graphic(Gfx.GFX_768, 0),
        wildLvlRestriction = 30),
    WILDERNESS_OBELISK(
        teleportDelay = 5,
        animation = Anims.WILDERNESS_OBELISK_TELEPORT,
        graphic = Graphic(Gfx.OBELISK_TELEPORT, 0),
        wildLvlRestriction = Int.MAX_VALUE),
    /** Wilderness levers may leave deep Wilderness, but Tele Block and Deadman timing still apply. */
    LEVER(
        teleportDelay = 0,
        animation = Anims.RESET,
        wildLvlRestriction = Int.MAX_VALUE),
    JEWELRY(
        teleportDelay = 5,
        animation = Anims.JEWELLERY_TELEPORT,
        graphic = Graphic(Gfx.GFX_1684, 0),
        wildLvlRestriction = 30),
    /**
     * Skillcape / max cape / Construction cape teleports: the jewellery visuals, but OSRS Wiki "Wilderness" lists no cape among the
     * teleports that work up to level 30 (only glory, combat bracelet, skills necklace, ring of wealth/slayer/life, seed pods,
     * Pharaoh's sceptre, escape crystal) - so level 20 (C11 27-11; was [JEWELRY] = 30).
     */
    SKILLCAPE(
        teleportDelay = 5,
        animation = Anims.JEWELLERY_TELEPORT,
        graphic = Graphic(Gfx.GFX_1684, 0),
        wildLvlRestriction = 20),
    /** RS Wiki Ferocious ring: unlike glory jewellery, usable only through level 20 Wilderness. */
    FEROCIOUS_RING(
        teleportDelay = 5,
        animation = Anims.JEWELLERY_TELEPORT,
        graphic = Graphic(Gfx.GFX_1684, 0),
        wildLvlRestriction = 20),
    SPIRIT_TREE(
        teleportDelay = 6,
        animation = Anims.SPIRIT_TREE_TELEPORT_START,
        graphic = Graphic(Gfx.GFX_129, 0),
        endAnimation = Anims.SPIRIT_TREE_TELEPORT_END,
        endGraphic = Graphic(Gfx.GFX_1229, 0),
    ),
    DRAKAN_MEDALLION(
        teleportDelay = 6,
        animation = Anims.MODERN_TELEPORT_START,
        graphic = Graphic(Gfx.EMOTE_TRICK, 0),
        endAnimation = Anims.MODERN_TELEPORT_END,
        endGraphic = Graphic(Gfx.EMOTE_TRICK, 0),
    ),
    ECTOFUNTUS_GREEN(
        teleportDelay = 6,
        animation = Anims.MODERN_TELEPORT_START,
        graphic = Graphic(Gfx.ECTOFUNTUS_TELEPORT_START, 0),
        endAnimation = Anims.MODERN_TELEPORT_END,
        endGraphic = Graphic(Gfx.ECTOFUNTUS_TELEPORT_END, 0),
    ),
    ECTOPHIAL(
        teleportDelay = 6,
        animation = Anims.ECTOPHIAL_TELEPORT,
        graphic = Graphic(Gfx.ECTOPHIAL_POUR, 0)),
    JUJU_SPIRIT(
        teleportDelay = 4,
        animation = Anims.JUJU_SPIRIT_TELEPORT),
    CABBAGE(
        teleportDelay = 8,
        animation = Anims.CABBAGE_TELEPORT_START,
        graphic = Graphic(Gfx.CABBAGE_TELEPORT_START, 0),
        endAnimation = Anims.CABBAGE_TELEPORT_END,
        endGraphic = Graphic(Gfx.CABBAGE_TELEPORT_END, 0),
    ),
    BROOMSTICK(
        teleportDelay = 4,
        animation = Anims.BROOMSTICK_TELEPORT_START,
        graphic = Graphic(Gfx.BROOMSTICK_TELEPORT, 0),
        endAnimation = Anims.BROOMSTICK_TELEPORT_END),
    BONESACK(
        teleportDelay = 6,
        animation = Anims.BONESACK_TELEPORT_START,
        graphic = Graphic(Gfx.BONESACK_TELEPORT_START, 0),
        endAnimation = Anims.BONESACK_TELEPORT_END,
        endGraphic = Graphic(Gfx.BONESACK_TELEPORT_END, 0),
    ),
    FARM_PATCH(
        teleportDelay = 5,
        animation = Anims.FARM_PATCH_TELEPORT_START,
        graphic = Graphic(Gfx.FARM_PATCH_TELEPORT_START, 0),
        endAnimation = Anims.FARM_PATCH_TELEPORT_END,
        endGraphic = Graphic(Gfx.FARM_PATCH_TELEPORT_END, 0),
    ),
    MONASTERY(
        teleportDelay = 8,
        animation = Anims.MONASTERY_TELEPORT_START,
        graphic = Graphic(Gfx.MONASTERY_TELEPORT_START, 0),
        endAnimation = Anims.MONASTERY_TELEPORT_END,
        endGraphic = Graphic(Gfx.MONASTERY_TELEPORT_END, 0),
    ),
    // DGN (owner 2026-10-11): the Dungeoneering gatestone and Ring of kinship teleports are gone with the skill.
    SCROLL(
        teleportDelay = 4,
        animation = Anims.SCROLL_TELEPORT,
        graphic = Graphic(Gfx.SCROLL_TELEPORT, 0)),
    OBELISK(
        teleportDelay = 6,
        animation = Anims.MODERN_TELEPORT_START,
        graphic = Graphic(Gfx.OBELISK_TELEPORT, 0),
        endAnimation = Anims.MODERN_TELEPORT_END,
        wildLvlRestriction = Int.MAX_VALUE),
    FAIRY(
        teleportDelay = 6,
        animation = Anims.FAIRY_TELEPORT_START,
        graphic = Graphic(Gfx.FAIRY_RING_TELEPORT, 0),
        endAnimation = Anims.FAIRY_TELEPORT_END),

    /**
     * Trinket of fairies (OSRS Wiki, Deadman): the same fairy ring / spirit tree travel, but "The trinket cannot be used beyond level
     * 30 Wilderness" - the only difference from [FAIRY] / [SPIRIT_TREE].
     */
    TRINKET_FAIRY(
        teleportDelay = 6,
        animation = Anims.FAIRY_TELEPORT_START,
        graphic = Graphic(Gfx.FAIRY_RING_TELEPORT, 0),
        endAnimation = Anims.FAIRY_TELEPORT_END,
        wildLvlRestriction = 30),
    TRINKET_SPIRIT_TREE(
        teleportDelay = 6,
        animation = Anims.SPIRIT_TREE_TELEPORT_START,
        graphic = Graphic(Gfx.GFX_129, 0),
        endAnimation = Anims.SPIRIT_TREE_TELEPORT_END,
        endGraphic = Graphic(Gfx.GFX_1229, 0),
        wildLvlRestriction = 30),

    ;

    /**
     * Sound when the teleport starts and when the player lands (2026-09-22: every non-spell teleport - jewellery,
     * obelisks, ectophial, fairy rings, scrolls - was silent because the shared [teleport] played none). Values are the
     * Void donor's same-era `teleport.sounds.toml`: teleport / teleport_jewellery / teleport_ectophial /
     * teleport_skull_sceptre / teleport_wilderness / teleport_modern = 200, their teleport_land_* = 201,
     * teleport_tablet = 965, teleport_fairy = 1098. Ancient and lunar are silent here: those are spells, with their spell's own cast
     * sound. Spirit trees, the juju spiritbag and the broomstick are heard through their animation (frame sounds in the 667 cache).
     *
     * SPELER-20270102-50 (owner: "rev cave teleport geen geluid hebben meerdere teleports hier last van"): the scrolls, skillcapes,
     * the quest trips and every other item teleport had neither; they now make the two sounds of every teleport, TELEPORT_ALL and
     * TELEPORT_REVERSE.
     */
    val startSound: Int?
        get() =
            when (this) {
                in SOUNDED -> Sfx.TELEPORT_ALL
                TAB -> Sfx.POH_TABLET_BREAK_TELEPORT
                FAIRY, TRINKET_FAIRY -> Sfx.FT_FAIRY_TELEPORT
                else -> null
            }

    val landSound: Int?
        get() =
            when (this) {
                in SOUNDED -> Sfx.TELEPORT_REVERSE
                else -> null
            }

    companion object {
        /** Every type whose animation is silent and that is no spell. */
        val SOUNDED: Set<TeleportType> by lazy {
            setOf(
                MODERN, QUEST_RETURN, JEWELRY, SKILLCAPE, FEROCIOUS_RING, ECTOPHIAL, ECTOFUNTUS_GREEN, SKULL_SCEPTRE, WILDERNESS_OBELISK, OBELISK,
                SCROLL, LYRE, GRAND_SEED_POD, GRAND_SEED_POD_LAUNCH, DRAKAN_MEDALLION, CABBAGE, BONESACK, FARM_PATCH, MONASTERY,
            )
        }
    }
}
