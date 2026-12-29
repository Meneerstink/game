package gg.rsmod.game.sync.block

/**
 * @author Tom <rspsmods@gmail.com>
 */
enum class UpdateBlockType {
    APPEARANCE,

    ANIMATION,

    /** Spot-anim slot 0; [GFX_2]..[GFX_4] are slots 1..3 - see [GraphicBlock]. */
    GFX,

    GFX_2,

    GFX_3,

    GFX_4,

    FACE_TILE,

    FACE_PAWN,

    MOVEMENT_TYPE,

    MOVEMENT,

    CONTEXT_MENU,

    FORCE_MOVEMENT,

    HITMARK,

    FORCE_CHAT,

    /**
     * Player only. `PlayerExtendedInfoFlag.CLANMATE` (0x100000): whether this player is in the *observer's* clan - the client
     * draws a clanmate dot on the minimap (Minimap: mapdots[7]). The value differs per observer, so [PlayerUpdateBlockSegment]
     * computes it for the observer it writes for; raising the block on a player makes every observer re-read it.
     */
    CLANMATE,

    /**
     * NPC only. `NpcExtendedInfoFlag.COMBAT_LEVEL` (0x80000): overrides the combat level the
     * client would otherwise take from its own cached `NPCType`, for as long as that npc is
     * tracked. `NPCList` falls back to the cache value when 65535 is sent.
     */
    COMBAT_LEVEL,

    /**
     * NPC only. `NpcExtendedInfoFlag.NAME` (0x40000): the name the client shows for this npc instead of its cached
     * `NPCType` name; an empty string (or the cached name) puts the cached name back.
     */
    NAME,

    /**
     * Player 0x20000 / npc 0x200 (`PlayerExtendedInfoFlag.RECOL` / `NpcExtendedInfoFlag.RECOL`): a temporary colour tint over the
     * whole model - hue, saturation, lightness, amount (0-255) between two client-cycle offsets (20 ms each, 30 per game tick).
     * DONATOR-WAPENS-CHECK/13: the red Ancient-mark tint of Blood Sacrifice. See [UpdateBlockBuffer.recolour].
     */
    RECOL,

    /**
     * NPC only. `NpcExtendedInfoFlag.CUSTOMISE` (0x800): the colours the owner of a battle pet chose for its skin, hair and beard
     * ([UpdateBlockBuffer.npcColours]). Only written for a client that said it reads them (`Player.readsNpcColours`): the client has a
     * form of its own for this block (NPCList), an older one would lose its place in the packet.
     */
    CUSTOMISE,
}
