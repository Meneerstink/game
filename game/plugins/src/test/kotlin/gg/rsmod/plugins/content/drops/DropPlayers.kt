package gg.rsmod.plugins.content.drops

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import io.mockk.every
import io.mockk.mockk

/** What every kill asks of the player besides his table: the monster's name (champion's scrolls; none here) and the gloves he wears (herb gloves; none). */
internal fun Player.asDropPlayer(): Player = also { player ->
    val definitions = mockk<gg.rsmod.game.fs.DefinitionSet>()
    every { definitions.getNullable(NpcDef::class.java, any()) } returns null
    val world = mockk<gg.rsmod.game.model.World>()
    every { world.definitions } returns definitions
    every { player.world } returns world
    val equipment = runCatching { player.equipment }.getOrNull() ?: mockk<gg.rsmod.game.model.container.ItemContainer>().also { every { player.equipment } returns it }
    every { equipment[EquipmentType.GLOVES.id] } returns null as Item?
}
