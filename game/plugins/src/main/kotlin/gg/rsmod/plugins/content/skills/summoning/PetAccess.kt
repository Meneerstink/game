package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.content.mechanics.membership.Membership
import java.io.File

/**
 * PETS-9-2712 (owner 2026-12-27: "we beslissen later welke pets wij in welke tier plaatsen welke hoeveel kost en welke gratis worden"): who may
 * have which fighting pet, one row per pet in `data/cfg/pets/pet_access.tsv`. Change the word there and restart; no code.
 */
enum class PetAccess {
    /** With 78 Legendary: free from Perdu, and outside only for as long as he is Legendary. */
    LEGENDARY,

    /** With 78 Member (Legendary holds everything of a Member): free from Perdu. */
    MEMBER,

    /** Sold on its own: for good, whatever tier he has. */
    LOS,

    /** Free from Perdu for everybody. */
    GRATIS,

    /** One of the three a new player chooses from (DeathsDelegate): his for good, but not free from Perdu. */
    STARTER,

    /** Not chosen yet: an admin alone gets it, and an admin alone brings it out. */
    DICHT,
    ;

    /** Whether this pet may be outside with [player]. */
    fun mayBringOut(player: Player): Boolean =
        when (this) {
            LEGENDARY -> Membership.legendary(player)
            MEMBER -> Membership.member(player)
            LOS, GRATIS, STARTER -> true
            DICHT -> player.world.privileges.isEligible(player.privilege, Privilege.ADMIN_POWER)
        }

    /** Whether Perdu gives it to [player] for nothing. */
    fun fromPerdu(player: Player): Boolean =
        when (this) {
            LEGENDARY, MEMBER -> mayBringOut(player)
            GRATIS -> true
            LOS, STARTER, DICHT -> false
        }

    companion object {
        const val PATH = "./data/cfg/pets/pet_access.tsv"

        @Volatile
        private var table: Map<String, PetAccess> = emptyMap()

        /** `name<TAB>access` rows. */
        fun parse(lines: List<String>): Map<String, PetAccess> =
            lines.filter { it.isNotBlank() && !it.startsWith("#") }.associate { line ->
                val c = line.split('\t')
                require(c.size >= 2) { "bad pet access line '$line'" }
                val name = c[0].trim()
                name to requireNotNull(values().firstOrNull { it.name == c[1].trim().uppercase() }) { "pet '$name' has unknown access '${c[1]}'" }
            }

        fun install(rows: Map<String, PetAccess>) {
            table = rows
        }

        fun load(file: File = File(PATH)) = install(if (file.exists()) parse(file.readLines()) else emptyMap())

        /** A pet without a row is closed, never free. */
        fun of(pet: FightingPet): PetAccess = table[pet.petName] ?: DICHT
    }
}
