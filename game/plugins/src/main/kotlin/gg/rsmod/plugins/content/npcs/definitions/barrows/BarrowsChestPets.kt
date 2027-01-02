package gg.rsmod.plugins.content.npcs.definitions.barrows

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows.Brother
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets
import gg.rsmod.plugins.content.skills.summoning.Pets

/**
 * The battle pets of the Barrows brothers from the chest (owner 2027-01-02): 1 in 2,000 with six brothers beaten, 1 in 1,500 with Akrisae as
 * well, nothing with fewer; one of a brother beaten in this run, never one already won. A won pet is his for good and fights without 78
 * Legendary; the other brothers' pets still need it. The numbers are his own, so no drop rate boost on top.
 */
object BarrowsChestPets {
    const val ONE_IN_WITH_SIX = 2_000
    const val ONE_IN_WITH_ALL = 1_500

    /** Base pet items won from the chest, comma separated. */
    private val WON = AttributeKey<String>(persistenceKey = "barrows_chest_pets_won")

    /** The pet of each brother that has one; read from the pet table every time, so never before that is loaded. */
    val PETS: Map<Brother, Pets.Variant>
        get() = Brother.values().mapNotNull { b -> BarrowsPets.Brother.values().firstOrNull { it.name == b.name }?.variant?.let { b to it } }.toMap()

    fun oneIn(beaten: Int): Int? =
        when {
            beaten >= Brother.values().size -> ONE_IN_WITH_ALL
            beaten == Brother.SIX.size -> ONE_IN_WITH_SIX
            else -> null
        }

    private fun wonItems(player: Player): Set<Int> = player.attr[WON].orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()

    /** Whether [pet] (its table name) was won from the chest: his for good, whatever tier he has. */
    fun won(
        player: Player,
        pet: String,
    ): Boolean = player.attr[WON] != null && Pets.baseItem(pet) in wonItems(player)

    /** One of the pets of the brothers in [beaten] he has not won yet; those he has in no way at all go first. */
    fun candidates(
        player: Player,
        beaten: List<Brother>,
    ): List<Pets.Variant> {
        val open = beaten.mapNotNull { PETS[it] }.filter { !won(player, it.pet) }
        return open.filter { !Pets.owns(player, it.pet) }.ifEmpty { open }
    }

    /** The chest's pet roll, once per chest. */
    fun roll(player: Player) {
        val beaten = Brother.values().filter { Barrows.isKilled(player, it) }
        val oneIn = oneIn(beaten.size) ?: return
        if (player.world.random(oneIn - 1) != 0) return
        give(player, candidates(player, beaten).randomOrNull() ?: return)
    }

    fun give(
        player: Player,
        pet: Pets.Variant,
    ) {
        val had = Pets.owns(player, pet.pet)
        player.attr[WON] = (wonItems(player) + (Pets.baseItem(pet.pet) ?: pet.item)).sorted().joinToString(",")
        if (!had) {
            Pets.award(player, pet.pet, pet.item, source = "barrows")
        } else {
            runCatching { CollectionLog.record(player, "barrows", listOf(pet.item to 1)) }
            player.playSound(Pets.GETTING_PET_SOUND)
            val line = Pets.broadcast(gg.rsmod.util.Misc.formatForDisplay(player.username), pet.name)
            player.world.players.forEach { it.message(line) }
        }
        player.message("${pet.name} is yours for good now, with or without 78 Legendary.")
    }
}
