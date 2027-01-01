package gg.rsmod.game.sync.segment

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.sync.SynchronizationSegment
import gg.rsmod.game.sync.block.GraphicBlock
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.net.packet.DataType
import gg.rsmod.net.packet.GamePacketBuilder
import gg.rsmod.util.Misc
import kotlin.math.max

/**
 * @author Tom <rspsmods@gmail.com>
 */
class PlayerUpdateBlockSegment(
    val other: Player,
    private val newPlayer: Boolean,
    /** The player this update is written for (the CLANMATE block is relative to them). */
    private val observer: Player? = null,
) : SynchronizationSegment {
    private val clanmate: Boolean by lazy { observer != null && observer !== other && other.world.socialHooks.isClanmate?.invoke(observer, other) == true }

    override fun encode(buf: GamePacketBuilder) {
        var mask = other.blockBuffer.blockValue()
        val blocks = other.world.playerUpdateBlocks
        var forceFacePawn = false
        var forceFaceTile = false

        var forceFace: Tile? = null
        if (newPlayer) {
            mask = mask or blocks.updateBlocks[UpdateBlockType.APPEARANCE]!!.bit

            when {
                other.blockBuffer.faceDegrees != 0 -> {
                    mask = mask or blocks.updateBlocks[UpdateBlockType.FACE_TILE]!!.bit
                    forceFaceTile = true
                }
                other.blockBuffer.facePawnIndex != -1 -> {
                    mask = mask or blocks.updateBlocks[UpdateBlockType.FACE_PAWN]!!.bit
                    forceFacePawn = true
                }
                else -> {
                    mask = mask or blocks.updateBlocks[UpdateBlockType.FACE_TILE]!!.bit
                    forceFace = other.tile.step(other.lastFacingDirection)
                }
            }
        }

        // A player coming into view carries the observer's clanmate flag (only when set: the client's default is false).
        val forceClanmate = newPlayer && clanmate
        if (forceClanmate) mask = mask or blocks.updateBlocks[UpdateBlockType.CLANMATE]!!.bit

        if (mask >= 0x100) {
            mask = mask or blocks.updateBlockExcessMask
        }
        if (mask >= 0x10000) {
            mask = mask or 0x800
        }

        buf.put(DataType.BYTE, mask and 0xFF)

        if (mask >= 0x100) {
            buf.put(DataType.BYTE, mask shr 8)
        }
        if (mask >= 0x10000) {
            buf.put(DataType.BYTE, mask shr 16)
        }

        blocks.updateBlockOrder.forEach { blockType ->
            val force =
                when (blockType) {
                    UpdateBlockType.FACE_TILE -> forceFaceTile || forceFace != null
                    UpdateBlockType.FACE_PAWN -> forceFacePawn
                    UpdateBlockType.APPEARANCE -> newPlayer
                    UpdateBlockType.CLANMATE -> forceClanmate
                    else -> false
                }
            if (other.hasBlock(blockType) || force) {
                write(buf, blockType, forceFace)
            }
        }
    }

    private fun write(
        buf: GamePacketBuilder,
        blockType: UpdateBlockType,
        forceFace: Tile?,
    ) {
        val blocks = other.world.playerUpdateBlocks
        val renderAnim = other.appearance.renderAnim
        when (blockType) {
            UpdateBlockType.CLANMATE -> {
                val structure = blocks.updateBlocks[blockType]!!.values
                buf.put(structure[0].type, structure[0].order, structure[0].transformation, if (clanmate) 1 else 0)
            }

            UpdateBlockType.FORCE_CHAT -> {
                // NOTE(Tom): do not need the structure since this value is always
                // written as a string.
                buf.putString(other.blockBuffer.forceChat)
            }

            UpdateBlockType.MOVEMENT -> {
                val structure = blocks.updateBlocks[blockType]!!.values
                buf.put(
                    structure[0].type,
                    structure[0].order,
                    structure[0].transformation,
                    if (other.blockBuffer.teleport) {
                        127
                    } else if (other.steps?.runDirection != null) {
                        2
                    } else {
                        1
                    },
                )
            }

            UpdateBlockType.MOVEMENT_TYPE -> {
                val structure = blocks.updateBlocks[blockType]!!.values
                buf.put(
                    structure[0].type,
                    structure[0].order,
                    structure[0].transformation,
                    if (other.blockBuffer.teleport) {
                        127
                    } else if (other.steps?.runDirection !=
                        null
                    ) {
                        2
                    } else {
                        1
                    },
                )
            }

            UpdateBlockType.FACE_TILE -> {
                val structure = blocks.updateBlocks[blockType]!!.values
                if (forceFace != null) {
                    val srcX = other.tile.x
                    val srcZ = other.tile.z
                    val dstX = forceFace.x
                    val dstZ = forceFace.z

                    var degreesX = (srcX - dstX).toDouble()
                    var degreesZ = (srcZ - dstZ).toDouble()
                    buf.put(
                        structure[0].type,
                        structure[0].order,
                        structure[0].transformation,
                        (Math.atan2(degreesX, degreesZ) * 2607.5945876176133).toInt() and 0x3fff,
                    )
                } else {
                    buf.put(
                        structure[0].type,
                        structure[0].order,
                        structure[0].transformation,
                        other.blockBuffer.faceDegrees,
                    )
                }
            }

            UpdateBlockType.APPEARANCE -> {
                val appBuf = GamePacketBuilder()
                // INTRO-NIEUW/18: a look being tried on in the Character Creator goes to this player's own client only, drawn
                // bare (no equipment) like the creator doll; everybody else gets the real, saved appearance.
                val preview = if (observer === other) other.creatorPreview else null
                val app = preview ?: other.appearance

                val settings = 0
                appBuf.put(DataType.BYTE, settings or app.gender.id) // flag
                appBuf.put(DataType.BYTE, 0) // title
                // Deadman head icon: low nibble = skull icon id (-1 = none), bits 4-6 = loot key count (0-5),
                // bit 7 = really skulled (yellow-eyed variant: skull ids 24-28 = tier id + 16, owner 2026-09-26);
                // decoded by the 2011scape client's PlayerEntity appearance reader.
                val pkIcon =
                    if (other.skullIcon < 0) {
                        -1
                    } else {
                        (other.skullIcon and 0xF) or (other.lootKeyIcons.coerceIn(0, 5) shl 4) or (if (other.skullIcon and 0x10 != 0) 0x80 else 0)
                    }
                appBuf.put(DataType.BYTE, pkIcon)
                appBuf.put(DataType.BYTE, other.prayerIcon)
                appBuf.put(DataType.BYTE, if (other.invisible) 1 else 0) // hidden

                val transmog = preview == null && other.getTransmogId() >= 0
                val equipment = other.equipment

                fun eq(slot: Int) = if (preview != null) null else equipment[slot]

                if (!transmog) {
                    // displays weapon, amulet, cape, and head item
                    for (i in 0 until 4) {
                        val item = eq(i)
                        if (item != null) {
                            val shown = Player.appearanceItemOverride?.invoke(other, i, item.id) ?: item.id
                            val def = other.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, shown) ?: item.getDef(other.world.definitions)
                            appBuf.put(DataType.SHORT, 0x8000 + def.appearanceId)
                        } else {
                            appBuf.put(DataType.BYTE, 0)
                        }
                    }

                    // chest
                    var item = eq(4)
                    if (item != null) {
                        appBuf.put(DataType.SHORT, 0x8000 + item.getDef(other.world.definitions).appearanceId)
                    } else {
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[2])
                    }

                    // shield
                    item = eq(5)
                    if (item != null) {
                        appBuf.put(DataType.SHORT, 0x8000 + item.getDef(other.world.definitions).appearanceId)
                    } else {
                        appBuf.put(DataType.BYTE, 0)
                    }

                    // arms
                    item = eq(4)
                    if (item != null && item.getDef(other.world.definitions).removeArms) {
                        appBuf.put(DataType.BYTE, 0)
                    } else {
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[3])
                    }

                    // legs
                    item = eq(7)
                    if (item != null) {
                        appBuf.put(DataType.SHORT, 0x8000 + item.getDef(other.world.definitions).appearanceId)
                    } else {
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[5])
                    }

                    // hair
                    item = eq(0)
                    if (item != null && item.getDef(other.world.definitions).removeHead) {
                        appBuf.put(DataType.BYTE, 0)
                    } else if (item != null && gg.rsmod.game.model.LegendaryLooks.isLegendaryKit(app.looks[0])) {
                        // INTRO-NIEUW/28: Legendary Look (Ankou-kop) onder een open helm/hoed: de eigen kop-kit blijft (geen
                        // kapsel-variant in de hair-enums voor kits >= 652); alleen een helm die de kop weghaalt bedekt hem.
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[0])
                    } else if (item != null) {
                        appBuf.put(
                            DataType.SHORT,
                            0x100 +
                                app.lookupHairStyle(
                                    other.world,
                                    app.looks[0],
                                    item.getDef(other.world.definitions).params[625] == 1,
                                ),
                        )
                    } else {
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[0])
                    }

                    // wrists
                    item = eq(9)
                    if (item != null) {
                        appBuf.put(DataType.SHORT, 0x8000 + item.getDef(other.world.definitions).appearanceId)
                    } else if (eq(3)?.getDef(other.world.definitions)?.removeHands == true) {
                        appBuf.put(DataType.BYTE, 0)
                    } else {
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[4])
                    }

                    // feet
                    item = eq(10)
                    if (item != null) {
                        appBuf.put(DataType.SHORT, 0x8000 + item.getDef(other.world.definitions).appearanceId)
                    } else {
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[6])
                    }

                    // beard
                    item = eq(0)
                    if (item != null && item.getDef(other.world.definitions).removeBeard) {
                        appBuf.put(DataType.BYTE, 0)
                    } else {
                        appBuf.put(DataType.SHORT, 0x100 + app.looks[1])
                    }

                    // INTRO-NIEUW/31: cache wearpos shows 13 slots (0-11 and 14 = aura; 12/13 hidden). Slot 14 (empty) and
                    // then the obj-customisation mask (auras, skillcape colours; 0 = none) are written apart, so that
                    // colors[0] can never become mask bits (that crashed every client seeing the player: ObjTypeCustomisation
                    // NPE on a slot without an obj). Same bytes as before whenever colors[0] == 0.
                    appBuf.put(DataType.BYTE, 0) // slot 14 (aura)
                    appBuf.put(DataType.SHORT, 0) // customisation mask
                } else {
                    appBuf.put(DataType.SHORT, -1)
                    appBuf.put(DataType.SHORT, other.getTransmogId())
                }

                if (transmog) {
                    // npc look: after 0xFFFF + npc id the client reads a team byte (no mask); was colors[0], now always 0
                    appBuf.put(DataType.BYTE, 0)
                }
                // the client reads 10 colours = colors[1..10] (hair, top, legs, feet, skin, ...); colors[0] is not a colour
                // INTRO-NIEUW/28: met een Legendary Look krijgt de huid de kleur van de look, zodat het eigen gezicht van een coif/kap
                // (die de kop vervangt) geen mensenhuid onder de Ankou toont. Alleen wat verstuurd wordt; de save houdt de eigen huid.
                val legendarySkin = gg.rsmod.game.model.LegendaryLooks.lookOfKit(app.looks.getOrElse(2) { -1 })?.skin?.takeIf { it >= 0 }
                for (i in 1..10) {
                    val color = if (i == SKIN_COLOUR_SLOT && legendarySkin != null) legendarySkin else max(0, app.colors.getOrElse(i) { 0 })
                    appBuf.put(DataType.BYTE, color)
                }

                if (!transmog) {
                    val weapon = eq(3) // Assume slot 3 is the weapon.
                    if (renderAnim == -1) {
                        if (weapon != null) {
                            val def: Any =
                                gg.rsmod.game.model.RenderAnimations.forWeapon(weapon.id, !app.gender.isMale())
                                    ?: weapon.getDef(other.world.definitions).params.get(644)
                                    ?: 1426
                            appBuf.put(DataType.SHORT, def as Int)
                        } else {
                            appBuf.put(DataType.SHORT, 1426)
                        }
                    } else {
                        appBuf.put(DataType.SHORT, renderAnim)
                    }
                } else {
                    val def = other.world.definitions.get(NpcDef::class.java, other.getTransmogId())
                    appBuf.put(DataType.SHORT, def.basId)
                }
                appBuf.putString(Misc.formatForDisplay(other.username))
                appBuf.put(DataType.BYTE, other.photoCombatLevel ?: other.combatLevel)
                appBuf.put(DataType.BYTE, other.photoCombatLevel ?: other.combatLevel)
                appBuf.put(DataType.BYTE, -1)
                appBuf.put(DataType.BYTE, if (transmog) 1 else 0)

                if (transmog) {
                    for (i in 0..3) {
                        appBuf.put(DataType.SHORT, 0)
                    }
                    appBuf.put(DataType.BYTE, 0) // sound
                }

                val structure = blocks.updateBlocks[blockType]!!.values
                buf.put(
                    structure[0].type,
                    structure[0].order,
                    structure[0].transformation,
                    appBuf.byteBuf.readableBytes(),
                )
                buf.putBytes(structure[1].transformation, appBuf.byteBuf)
            }

            UpdateBlockType.HITMARK -> {
                val structure = blocks.updateBlocks[blockType]!!.values

                val hitmarkCountStructure = structure[0]
                val hitbarPercentageStructure = structure[1]

                val entries = HitmarkEntries.of(other.blockBuffer.hits, other, observer)

                buf.put(
                    hitmarkCountStructure.type,
                    hitmarkCountStructure.order,
                    hitmarkCountStructure.transformation,
                    entries.size,
                )
                val max: Int = other.getMaximumLifepoints()
                var percentage = 0
                if (max > 0) {
                    percentage =
                        if (max < other.getCurrentLifepoints()) {
                            255
                        } else {
                            other.getCurrentLifepoints() * 255 / max
                        }
                }
                entries.forEach { entry ->
                    buf.putSmart(entry.type)
                    if (entry.type != HitmarkEntries.NO_HITMARK) buf.putSmart(entry.damage)
                    buf.putSmart(entry.delay)
                    buf.put(
                        hitbarPercentageStructure.type,
                        hitbarPercentageStructure.order,
                        hitbarPercentageStructure.transformation,
                        percentage,
                    )
                }
            }

            UpdateBlockType.FACE_PAWN -> {
                val structure = blocks.updateBlocks[blockType]!!.values
                buf.put(
                    structure[0].type,
                    structure[0].order,
                    structure[0].transformation,
                    other.blockBuffer.facePawnIndex,
                )
            }

            UpdateBlockType.ANIMATION -> {
                val structure = blocks.updateBlocks[blockType]!!.values
                val idleOnly = other.blockBuffer.idleOnly

                for (i in 0..3) {
                    val value = if (idleOnly && i > 0) -1 else other.blockBuffer.animation
                    buf.put(structure[i].type, structure[i].order, structure[i].transformation, value)
                }

                buf.put(
                    structure[4].type,
                    structure[4].order,
                    structure[4].transformation,
                    other.blockBuffer.animationDelay,
                )
            }

            UpdateBlockType.GFX, UpdateBlockType.GFX_2, UpdateBlockType.GFX_3, UpdateBlockType.GFX_4 -> {
                GraphicBlock.write(buf, blocks.updateBlocks[blockType]!!, other.blockBuffer.graphics[GraphicBlock.slotOf(blockType)])
            }

            UpdateBlockType.RECOL -> {
                gg.rsmod.game.sync.block.RecolourBlock.write(buf, blocks.updateBlocks[blockType]!!, other.blockBuffer.recolour)
            }

            UpdateBlockType.FORCE_MOVEMENT -> {
                val structure = blocks.updateBlocks[blockType]!!.values
                buf.put(
                    structure[0].type,
                    structure[0].order,
                    structure[0].transformation,
                    other.blockBuffer.forceMovement.diffX1,
                )
                buf.put(
                    structure[1].type,
                    structure[1].order,
                    structure[1].transformation,
                    other.blockBuffer.forceMovement.diffZ1,
                )
                buf.put(
                    structure[2].type,
                    structure[2].order,
                    structure[2].transformation,
                    other.blockBuffer.forceMovement.diffX2,
                )
                buf.put(
                    structure[3].type,
                    structure[3].order,
                    structure[3].transformation,
                    other.blockBuffer.forceMovement.diffZ2,
                )
                buf.put(
                    structure[4].type,
                    structure[4].order,
                    structure[4].transformation,
                    other.blockBuffer.forceMovement.clientDuration1,
                )
                buf.put(
                    structure[5].type,
                    structure[5].order,
                    structure[5].transformation,
                    other.blockBuffer.forceMovement.clientDuration2,
                )
                buf.put(
                    structure[6].type,
                    structure[6].order,
                    structure[6].transformation,
                    other.blockBuffer.forceMovement.directionAngle / 2,
                )
            }

            else -> throw RuntimeException("Unhandled update block type: $blockType")
        }
    }

    private companion object {
        /** colors[5] = huid (CharacterCreatorRules.SKIN_COLOUR) */
        const val SKIN_COLOUR_SLOT = 5
    }
}
