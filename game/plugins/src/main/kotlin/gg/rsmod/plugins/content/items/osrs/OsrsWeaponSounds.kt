package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx

/**
 * Melee swing sounds of the imported OSRS weapons that have neither sound frames in their attack sequence nor an
 * `attack_audio` of their own (owner 2026-09-25: "some osrs ported weapons have no sound").
 *
 * OSRS sends a weapon's swing sound from the server per attack type. Source: the xrsps OSRS server weapon table
 * (`server/gamemodes/vanilla/data/weapons.ts`: `getDefaultHitSounds` per combat category, per-weapon `hitSounds`, and
 * `getHitSound`'s fallback order when a category has no sound for the attack type). The weapon's category is its OSRS Wiki
 * combat category. Every id is below the ~3800 point where the OSRS and 667 sound tables diverge, and each carries the same
 * Jagex name in this cache's `Sfx` table (hacksword_*, baxe_*, stabsword_*, staff_*, warhammer_crush).
 */
object OsrsWeaponSounds {
    class Category(
        val stab: Int? = null,
        val slash: Int? = null,
        val crush: Int? = null,
    ) {
        /** xrsps `getHitSound` fallback order. */
        fun of(style: StyleType): Int? =
            when (style) {
                StyleType.STAB -> stab ?: slash ?: crush
                StyleType.CRUSH -> crush ?: slash ?: stab
                else -> slash ?: stab ?: crush
            }
    }

    val SWORD = Category(stab = Sfx.HACKSWORD_STAB, slash = Sfx.HACKSWORD_SLASH, crush = Sfx.HACKSWORD_CRUSH)
    val AXE = Category(slash = Sfx.BAXE_SLASH, crush = Sfx.BAXE_CRUSH)
    val PICKAXE = Category(stab = Sfx.HACKSWORD_STAB, crush = Sfx.HACKSWORD_CRUSH)
    val SPEAR = Category(stab = Sfx.STABSWORD_STAB, slash = Sfx.STABSWORD_SLASH, crush = Sfx.STABSWORD_CRUSH)

    /**
     * HERC-SPEER-GELUID (18-12): OSRS packet captures (donor scimgg src/audio/coreAudioRules.ts:509-541,
     * ZAMORAKIAN_SPEAR_STYLE_SOUNDS for 11824 and the 22978 entry): the Zamorakian spear swings staff_stab 2562 / 2556 / newstaff 2555,
     * the Dragon hunter lance staff_stab 2562 / scythe_slash 2524 / newstaff 2555. Plain spears are not in any capture and keep the
     * xrsps stabsword set above.
     */
    val ZAMORAKIAN_SPEAR = Category(stab = Sfx.STAFF_STAB, slash = Sfx.STAFF_CRUSH, crush = Sfx.NEWSTAFF)
    val LANCE = Category(stab = Sfx.STAFF_STAB, slash = Sfx.SCYTHE_SLASH, crush = Sfx.NEWSTAFF)
    val STAFF = Category(stab = Sfx.STAFF_STAB, crush = Sfx.STAFF_CRUSH)
    val BLUNT = Category(crush = Sfx.WARHAMMER_CRUSH)
    val CLAW = Category(stab = Sfx.HACKSWORD_STAB, slash = Sfx.HACKSWORD_SLASH)

    /** OSRS Wiki "Spiked" category (maces): the Jagex mace_stab 2509 / mace_crush 2508 of the same name in this cache. */
    val SPIKED = Category(stab = Sfx.MACE_STAB, crush = Sfx.MACE_CRUSH)

    /**
     * N631 18-11 (Claude testclient: 'silent swing' weapon=24649 after the Partisan weapon type 28): OSRS has the Keris's own swing
     * sounds - RuneLite gameval SoundEffectID KERIS_CRUSH 2505 / KERIS_SLASH 2506 / KERIS_STAB 2507, same ids and names in this cache.
     */
    val KERIS = Category(stab = Sfx.KERIS_STAB, slash = Sfx.KERIS_SLASH, crush = Sfx.KERIS_CRUSH)

    // 27-12 (server logs: 'silent swing' of the Soulreaper axe and more): OSRS packet captures, donor scimgg src/audio/coreAudioRules.ts:509-590.
    val SOULREAPER = Category(slash = Sfx.DHAROK_AXE_SLASH, crush = Sfx.DHAROK_AXE_CRUSH)
    val BLUDGEON = Category(crush = Sfx.BONE_CLUB)

    /** The Noxious halberd's captured pair; the donor uses it for every halberd. */
    val HALBERD = Category(stab = Sfx.STAFF_STAB, slash = Sfx.SCYTHE_SLASH)
    val STAB_SWORD = Category(stab = Sfx.STABSWORD_STAB, slash = Sfx.STABSWORD_SLASH)
    val TWO_HANDED = Category(stab = Sfx.TWOHAND_STAB, slash = Sfx.TWOHAND_SLASH, crush = Sfx.TWOHAND_CRUSH)

    /** The Ivandis flail lashes like a whip (28-12: its own swing 9097 has no sound of its own). */
    val FLAIL = Category(stab = Sfx.WHIP, slash = Sfx.WHIP, crush = Sfx.WHIP)
    val SCYTHE = Category(stab = Sfx.SCYTHE_STAB, slash = Sfx.SCYTHE_SLASH, crush = Sfx.SCYTHE_DOUBLE)

    /**
     * The last resort for a melee swing whose sequence, item and [melee] entry are all silent (server logs of December: Dragon mace, Dragon
     * halberd, hatchets, Barrelchest anchor, Ancient mace): the sound of its weapon class.
     */
    fun ofClass(
        weaponType: Int,
        style: StyleType,
    ): Int? =
        when (WeaponType.values().find { it.id == weaponType }) {
            WeaponType.STAFF, WeaponType.SCEPTRE, WeaponType.BLADED_STAFF -> STAFF
            WeaponType.AXE -> AXE
            WeaponType.PICKAXE -> PICKAXE
            WeaponType.DAGGER -> STAB_SWORD
            WeaponType.LONG_SWORD -> SWORD
            WeaponType.TWO_HANDED -> TWO_HANDED
            WeaponType.MACE -> SPIKED
            WeaponType.CLAWS -> CLAW
            WeaponType.HAMMER, WeaponType.HAMMER_EXTRA -> BLUNT
            WeaponType.SPEAR -> SPEAR
            WeaponType.HALBERD -> HALBERD
            WeaponType.SCYTHE -> SCYTHE
            WeaponType.FLAIL -> FLAIL
            else -> null
        }?.of(style)

    /** Keris partisan + 4 ornaments: local ids come from the ToA id table at runtime (OsrsWeaponLooks.kerisIds). */
    private val kerisPartisans: Set<Int> by lazy { OsrsWeaponLooks.kerisIds().toSet() }

    private val byWeapon = mutableMapOf<Int, Category>()

    private fun register(
        category: Category,
        vararg items: Int,
    ) = items.forEach { byWeapon[it] = category }

    init {
        // OSRS Wiki "Slash sword" category.
        register(SWORD, Items.ARCLIGHT, Items.ARCLIGHT_INACTIVE, Items.EMBERLIGHT)
        register(AXE, Items.THIRDAGE_AXE, Items.GILDED_AXE)
        register(PICKAXE, Items.THIRDAGE_PICKAXE, Items.GILDED_PICKAXE, Items.DRAGON_PICKAXE_OR, Items.DRAGON_PICKAXE_OR_UPGRADED)
        // 18-11 (server logs: 360x 'silent swing' weapon=15259 anim=395): OSRS Wiki Dragon pickaxe 'combatstyle = Pickaxe' - the whole
        // pickaxe family (the category sound only plays when the attack sequence itself is silent).
        register(
            PICKAXE, Items.BRONZE_PICKAXE, Items.IRON_PICKAXE, Items.STEEL_PICKAXE, Items.MITHRIL_PICKAXE, Items.ADAMANT_PICKAXE,
            Items.RUNE_PICKAXE, Items.DRAGON_PICKAXE, Items.GILDED_DRAGON_PICKAXE,
        )
        register(LANCE, Items.DRAGON_HUNTER_LANCE, OsrsMeleeWeapons.ZAMORAKIAN_HASTA, *OsrsMeleeWeapons.DRAGON_HASTAS) // the Zamorakian hasta's capture
        register(SOULREAPER, OsrsMeleeWeapons.SOULREAPER_AXE)
        register(BLUDGEON, OsrsMeleeWeapons.ABYSSAL_BLUDGEON)
        register(HALBERD, OsrsMeleeWeapons.CRYSTAL_HALBERD, OsrsMeleeWeapons.CRYSTAL_HALBERD_INACTIVE)
        register(BLUNT, Items.BARRELCHEST_ANCHOR)
        register(SPEAR, Items.GILDED_SPEAR, Items.GILDED_HASTA)
        register(
            SPEAR,
            Items.BRONZE_SPEAR, Items.IRON_SPEAR, Items.STEEL_SPEAR, Items.BLACK_SPEAR, Items.MITHRIL_SPEAR,
            Items.ADAMANT_SPEAR, Items.RUNE_SPEAR, Items.DRAGON_SPEAR,
            Items.GUTHANS_WARSPEAR, Items.GUTHANS_WARSPEAR_100, Items.GUTHANS_WARSPEAR_75,
            Items.GUTHANS_WARSPEAR_50, Items.GUTHANS_WARSPEAR_25,
        )
        register(ZAMORAKIAN_SPEAR, Items.ZAMORAKIAN_SPEAR)
        // SPELER-20261212-1 "vesta spear maakt geen geluid" (trace: silent swing weapon=13905 anim=440): its 667 spear sequences 428 / 429 /
        // 440 carry no frame sounds and it has no attack_audio, so it takes the same category sounds as the other spears.
        register(SPEAR, Items.VESTAS_SPEAR, Items.VESTAS_SPEAR_DEG)
        register(KERIS, Items.KERIS, Items.KERIS_P, Items.KERIS_P_10583, Items.KERIS_P_10584)
        // Bladed staves (xrsps: "Bladed staff" -> staff sounds), staves and wands (xrsps: Kodai / 3rd age wand -> staff sounds). The
        // powered staves only melee here because this server gives them staff styles; their bash uses the staff sounds (ADAPTED).
        register(
            STAFF,
            Items.STAFF_OF_THE_DEAD, Items.TOXIC_STAFF_UNCHARGED, Items.TOXIC_STAFF_OF_THE_DEAD, Items.STAFF_OF_BALANCE,
            Items.KODAI_WAND, Items.THIRDAGE_WAND, Items.DRAGON_HUNTER_WAND,
            Items.TRIDENT_OF_THE_SEAS, Items.TRIDENT_OF_THE_SEAS_FULL, Items.UNCHARGED_TRIDENT, Items.TRIDENT_OF_THE_SWAMP,
            Items.UNCHARGED_TOXIC_TRIDENT, Items.TRIDENT_OF_THE_SEAS_E, Items.UNCHARGED_TRIDENT_E, Items.TRIDENT_OF_THE_SWAMP_E,
            Items.UNCHARGED_TOXIC_TRIDENT_E, Items.SANGUINESTI_STAFF, Items.SANGUINESTI_STAFF_UNCHARGED,
            OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF, OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF_UNCHARGED,
            OsrsRaidUpgrades.EYE_OF_AYAK, OsrsRaidUpgrades.EYE_OF_AYAK_UNCHARGED,
            // Revenant sceptres (OSRS Wiki category "Powered Staff"): their staff bash like the tridents above.
            Items.THAMMARONS_SCEPTRE, Items.THAMMARONS_SCEPTRE_U, Items.THAMMARONS_SCEPTRE_A, Items.THAMMARONS_SCEPTRE_AU,
            Items.ACCURSED_SCEPTRE, Items.ACCURSED_SCEPTRE_U, Items.ACCURSED_SCEPTRE_A, Items.ACCURSED_SCEPTRE_AU,
            // 18-11 (MA2 naspel trace 'silent swing' weapon=8841 anim=419): OSRS Wiki Void knight mace 'combatstyle = Staff'.
            Items.VOID_KNIGHT_MACE,
        )
        // Revenant chainmaces (OSRS Wiki category "Spiked"): the crush sequence (OSRS 245) carries its own OSRS frame sounds, the
        // stab sequence (OSRS 246) none - the stab takes the category sound (only played for a silent sequence, MeleeCombatStrategy).
        register(SPIKED, Items.VIGGORAS_CHAINMACE, Items.VIGGORAS_CHAINMACE_U, Items.URSINE_CHAINMACE, Items.URSINE_CHAINMACE_U)
        // OSRS Wiki "Blunt" category (xrsps generated header "Blunt" -> warhammer_crush).
        register(BLUNT, Items.GILDED_SPADE, Items.DRAGON_CANE)
        register(CLAW, Items.BURNING_CLAWS)
        // NACHT-OSRS-WEAPON-SOUNDS (05-12): the clue-reward weapons that got their class look in WAPENS-ZONDER-STIJL (OsrsWeaponLooks)
        // play imported OSRS sequences without frame sounds in this cache - the category sound of the same OSRS Wiki class:
        // Pickaxe (Black pickaxe); Blunt (canes, Zombie head, Nunchaku, Crier bell, Ham joint, Soulflame horn, Heavy casket, Large spade,
        // Clueless scroll); Polestaff = staff sounds (house banners, Staff of Bob the Cat, Twinflame staff); Stab sword = stabsword_*
        // like the spears (Dual sai, Wilderness swords, Amy's saw).
        register(PICKAXE, 25150)
        register(BLUNT, 25212, 25214, 25216, 25280, 25284, 25340, 25414, 25493, 25299, 25300, 25344)
        register(STAFF, 25345, 25347, 25349, 25351, 25353, 25709, 25710, 25711, 25712, 25416, 25494)
        // CW-BANNER-KLASSE (08-12, keuze agent - no source names a 'Banner' category sound): the Castle Wars Saradomin / Zamorak
        // banner 25755 / 25756 swing the banner sequence like the banners above -> the same staff sounds.
        register(STAFF, 25755, 25756)
        register(SPEAR, 25394, 25480, 25481, 25482, 25483, 25702)
        // N21 (LC07 trace 10-15 "silent swing" weapon=14484 anim=393): the 667 claws play the claws sequence 393, which has no
        // frame sounds in this cache, and none of them has an attack_audio - every normal claw hit was silent. Same OSRS Wiki
        // "Claw" category as the Burning claws (xrsps claws -> hacksword stab/slash); Void/Novite/Darkan send no swing cue at all.
        register(
            CLAW,
            Items.BRONZE_CLAWS, Items.IRON_CLAWS, Items.STEEL_CLAWS, Items.BLACK_CLAWS, Items.MITHRIL_CLAWS, Items.ADAMANT_CLAWS,
            Items.RUNE_CLAWS, Items.WHITE_CLAWS, Items.DRAGON_CLAWS, 14486, // 14486 = Dragon claws (lent)
        )
    }

    /** Every weapon this table gives a swing sound (guard: `OsrsWeaponSoundsTests`). */
    val COVERED: Set<Int> get() = byWeapon.keys + kerisPartisans

    /** The swing sound of [weaponId] for an attack of [style], or null when the table does not cover the weapon. */
    fun melee(
        weaponId: Int,
        style: StyleType,
    ): Int? = (byWeapon[weaponId] ?: KERIS.takeIf { weaponId in kerisPartisans })?.of(style)
}
