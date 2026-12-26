package gg.rsmod.plugins.content.mechanics.identitykit

import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.SkinColours
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player

/**
 * INTRO-NIEUW/19 (Character Creator v3.1, GOEDGEKEURDE-ONTWERPEN blok CHARACTER-CREATOR-V31 (E)/(J), Void-634 patroon
 * modal/CharacterCreation.kt): in de creator mag een speler ALLES passen (78 Member-huid, Legendary Look); pas bij Play! beslist de
 * server wat hij houdt. Een niet-member houdt alleen gratis dingen: een gepaste member-huid valt terug op huid 0 (Skin 1), een gepaste
 * Legendary Look op zijn gewone kits. 78 Legendary Member = ook alle 78 Member-kleuren (eigenaar 11-12, punt 29).
 * Prijzen/kopen = eigenaar (blok (H)); hier alleen de vlaggen (persistent, standaard uit).
 */
object CharacterCreatorRules {
    /** 78 Member (store zet hem later aan; staff-commando voor tests) */
    val MEMBER78 = AttributeKey<Boolean>(persistenceKey = "member78")

    /** 78 Legendary Member without an end date (staff); the paid months are Membership.LEGENDARY_UNTIL */
    val LEGENDARY78 = AttributeKey<Boolean>(persistenceKey = "legendary78")

    /** vrijgespeelde huidkleuren: bit (index - 22) voor de 6 'Unlock in game'-kleuren (index 22-27); hoe vrijspelen = later (eigenaar) */
    val UNLOCKED_SKINS = AttributeKey<Int>(persistenceKey = "unlocked_skins")

    /**
     * true vanaf de eerste login van een NIEUW account tot de speler op Play! klikt; zolang true opent de creator bij elke login
     * opnieuw (en wacht Death's Delegate). Bestaande spelers hebben hem niet en krijgen de creator dus nooit vanzelf.
     */
    val CREATOR_PENDING = AttributeKey<Boolean>(persistenceKey = "creator_pending")

    const val FREE_FALLBACK_SKIN = 0
    // INTRO-NIEUW/31: Appearance.colors index 0 is NOT a colour - on the wire it is the low byte of the obj-customisation mask
    // (cache wearpos: 13 shown slots 0-11 + 14), so the colours are 1-5 (hair, top, legs, feet, skin; makeover mage: skin = 5).
    // A non-zero colors[0] crashed every client that saw the player (ObjTypeCustomisation NPE).
    const val HAIR_COLOUR = 1
    const val TOP_COLOUR = 2
    const val LEGS_COLOUR = 3
    const val FEET_COLOUR = 4
    const val SKIN_COLOUR = 5

    fun unlockedSet(mask: Int): Set<Int> =
        SkinColours.indicesOf(SkinColours.Tier.UNLOCK).filterIndexed { bit, _ -> (mask ushr bit) and 1 == 1 }.toSet()

    data class Rights(val member: Boolean, val legendary: Boolean, val unlockedMask: Int) {
        val memberColours get() = member || legendary
    }

    fun rights(player: Player): Rights =
        Rights(
            member = player.attr[MEMBER78] == true,
            legendary = gg.rsmod.plugins.content.mechanics.membership.Membership.legendary(player),
            unlockedMask = player.attr[UNLOCKED_SKINS] ?: 0,
        )

    /**
     * Wat de creator laat zien. [plainLooks] = de gewone kits (kapsel, top, broek, ...) die blijven bestaan terwijl een
     * Legendary Look gepast wordt; [legendaryLook] = index in LegendaryLooks.LOOKS of -1.
     */
    data class Choice(
        val female: Boolean,
        val plainLooks: IntArray,
        val colours: IntArray,
        val legendaryLook: Int = -1,
    )

    data class Result(val looks: IntArray, val colours: IntArray, val keptSkin: Boolean, val keptLook: Boolean)

    fun skinAllowed(
        index: Int,
        rights: Rights,
    ): Boolean = SkinColours.allowed(index, rights.memberColours, rights.legendary, unlockedSet(rights.unlockedMask))

    /** What Randomise picks from: only skins he may keep, so the look he sees is the look he gets. */
    fun randomSkins(
        free: List<Int>,
        rights: Rights,
    ): List<Int> = (free + SkinColours.indicesOf(SkinColours.Tier.MEMBER) + SkinColours.indicesOf(SkinColours.Tier.UNLOCK)).filter { skinAllowed(it, rights) }

    fun randomLooks(rights: Rights): List<Int> = LegendaryLooks.LOOKS.indices.filter { lookAllowed(it, rights) }

    /** The yellow button: only a new player enters the game with it, everybody else saves a look (owner 2026-12-26). */
    fun playText(firstLogin: Boolean): String = if (firstLogin) "Enter 78 Deadman" else "Save"

    /** 'Deadman Unlocks' counter, from the real unlocks: '2/6'. */
    fun unlockProgress(rights: Rights): String =
        SkinColours.indicesOf(SkinColours.Tier.UNLOCK).let { all -> "${all.count { skinAllowed(it, rights) }}/${all.size}" }

    fun lookAllowed(
        look: Int,
        rights: Rights,
    ): Boolean = look in LegendaryLooks.LOOKS.indices && !LegendaryLooks.LOOKS[look].candidate && rights.legendary

    /**
     * INTRO-NIEUW/36 (11-12, keuze agent - eigenaar nakijken): why a tried-on look is not kept, in the words the creator shows.
     * A candidate look (Void/Gilded: in the window, not chosen by the owner yet) is 'coming soon' - also for a Legendary
     * player, who was told 'is for 78 Legendary Members' while he is one. Null = the look is his.
     */
    fun lookBlockReason(
        look: Int,
        rights: Rights,
    ): String? =
        when {
            lookAllowed(look, rights) -> null
            look in LegendaryLooks.LOOKS.indices && LegendaryLooks.LOOKS[look].candidate -> "coming soon"
            else -> "for 78 Legendary Members"
        }

    /** Play!: het uiterlijk dat de speler echt houdt. Nooit een kandidaat-kleur/-look, nooit een index buiten de tabel. */
    /**
     * [fallbackSkin] (INTRO-NIEUW/45, T4 11-12): the free skin he plays with when the tried skin is not his - the creator passes
     * his last clicked free skin, else (opened later) his own skin, else Skin 1 of the design; never a skin he may not keep.
     */
    fun finalize(
        choice: Choice,
        rights: Rights,
        fallbackSkin: Int = FREE_FALLBACK_SKIN,
    ): Result {
        val colours = choice.colours.copyOf()
        if (colours.isNotEmpty()) colours[0] = 0
        val skin = colours.getOrElse(SKIN_COLOUR) { FREE_FALLBACK_SKIN }
        val keptSkin = skinAllowed(skin, rights)
        val fallback = if (skinAllowed(fallbackSkin, rights)) fallbackSkin else FREE_FALLBACK_SKIN
        if (!keptSkin && colours.size > SKIN_COLOUR) colours[SKIN_COLOUR] = fallback
        val wantsLook = choice.legendaryLook >= 0
        val keptLook = wantsLook && lookAllowed(choice.legendaryLook, rights)
        val looks = if (keptLook) LegendaryLooks.looksFor(choice.legendaryLook, choice.female) else choice.plainLooks.copyOf()
        return Result(looks, colours, keptSkin, !wantsLook || keptLook)
    }
}
