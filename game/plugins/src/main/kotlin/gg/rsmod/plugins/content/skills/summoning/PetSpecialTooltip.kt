package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items

/**
 * PET-SPEC-ICOON (owner 2026-12-31: "voor elke battlepet de icoon verlicht hebben en in de tooltip zijn daadwerkelijke special"): what the
 * special move button of the Summoning tab says about each battle pet - the name, what it does with the real figures of [BarrowsPets], and
 * the item in its picture (clientscript 9833, PetSpecialTooltipTool).
 */
object PetSpecialTooltip {
    data class Text(val move: String, val description: String, val item: Int)

    /** The client variable with the item in the picture; 0 = the follower is no battle pet. */
    const val ITEM_VARC = 1650

    private val RUN = BarrowsPets.SPECIAL_RUN_ENERGY.toInt()

    val ALL: Map<FightingPet, Text> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Text("Strength Curse", "Drains the enemy's Strength by ${BarrowsPets.SPECIAL_DRAIN}.", Items.AHRIMS_STAFF),
            BarrowsPets.Brother.DHAROK to Text("All His Rage", "The more hurt he is, the harder he hits. Max hit up to +${BarrowsPets.RAGE_EXTRA}.", Items.DHAROKS_GREATAXE),
            BarrowsPets.Brother.GUTHAN to Text("Infestation", "Heals himself for ${BarrowsPets.GUTHAN_HEAL}.", Items.GUTHANS_WARSPEAR),
            BarrowsPets.Brother.KARIL to Text("Tainted Bolt", "Drains the enemy's Ranged by ${BarrowsPets.SPECIAL_DRAIN}.", Items.KARILS_CROSSBOW),
            BarrowsPets.Brother.TORAG to Text("Hammer Blow", "Drains the enemy's Defence by ${BarrowsPets.SPECIAL_DRAIN}, and $RUN% run energy from players.", Items.TORAGS_HAMMERS),
            BarrowsPets.Brother.VERAC to Text("Prayer Smash", "Always hits, straight through prayers.", Items.VERACS_FLAIL),
            UniquePet.LIL_CHICKEN to Text("Egg Storm", "Throws three eggs at once.", Items.EGG),
            UniquePet.CRAZY_GNOME to Text("Huge Godsword", "One big swing. Max hit +2.", Items.ARMADYL_GODSWORD),
            UniquePet.DURIAL321 to Text("Energy Drain", "Whips $RUN% run energy out of a player.", Items.ABYSSAL_WHIP),
            UniquePet.LIL_DICK to Text("Big Boo", "Scares ${BarrowsPets.BOO_ENERGY}% special attack energy out of a player.", Items.SKULL),
            UniquePet.SMALL_MARK to Text("Blood Barrage", "Hits a group in multi and heals himself for ${BarrowsPets.BLOOD_HEAL}.", Items.BLOOD_RUNE),
            UniquePet.I_DSCIM_YOU to Text("Sever", "Cuts off a player's protection prayers.", Items.DRAGON_SCIMITAR),
            UniquePet.COW1337 to Text("Mad Cow", "Max hit +1, or +${BarrowsPets.MAD_EXTRA} below half his hitpoints.", Items.COWHIDE),
            UniquePet.ENRAGED_PERDU to Text("Berserk", "The more hurt he is, the harder he hits. Max hit up to +${BarrowsPets.RAGE_EXTRA}.", Items.BERSERKER_RING),
            UniquePet.BATTLEMAGE_SARA to Text("Saradomin Strike", "Takes ${BarrowsPets.PRAYER_DRAIN} Prayer points from the enemy.", Items.SARADOMIN_STAFF),
            UniquePet.BATTLEMAGE_ZAMMY to Text("Flames of Zamorak", "Drains the enemy's Magic by ${BarrowsPets.GOD_DRAIN}.", Items.ZAMORAK_STAFF),
            UniquePet.BATTLEMAGE_GUTHIX to Text("Claws of Guthix", "Drains the enemy's Defence by ${BarrowsPets.GOD_DRAIN}.", Items.GUTHIX_STAFF),
            UniquePet.STRANGER to Text("Double Stab", "Stabs twice, the second at half strength.", Items.DRAGON_DAGGER),
            UniquePet.HOPELESS_CREATURE to Text("Crushed Hope", "Drains the enemy's Attack, Strength and Defence by ${BarrowsPets.DESPAIR_DRAIN}.", Items.SOUL_RUNE),
            UniquePet.FEAR_REAPER to Text("Jump Scare", "Jumps in the enemy's face. Max hit +1.", Items.SCYTHE),
            UniquePet.SPOOKY_QUEEN to Text("Raise the Dead", "Three skeletons attack for 1 damage each.", Items.BIG_BONES),
            UniquePet.GHOST_QUEEN to Text("Fade Away", "Nothing can hurt her for 1.8 seconds.", Items.GHOSTSPEAK_AMULET),
            UniquePet.AMLODD to Text("Snipe", "One arrow that never misses.", Items.MAGIC_LONGBOW),
            UniquePet.CADARN to Text("Double Shot", "Fires two arrows. The second hits 1.", Items.MAGIC_SHORTBOW),
            UniquePet.CRWYS to Text("Rapid Fire", "Fires three arrows. The last two hit 1.", Items.RUNE_ARROW),
            UniquePet.IORWERTH to Text("Blood Arrow", "One hard shot. Max hit +1.", Items.DRAGON_ARROW),
            UniquePet.MEILYR to Text("First Aid", "Heals himself for ${BarrowsPets.AID_HEAL}.", Items.BANDAGES),
            UniquePet.TRAHAEARN to Text("Crystal Skin", "Takes half damage for 5 seconds.", Items.NEW_CRYSTAL_SHIELD),
            UniquePet.ANNIHILATION to Text("Dark Bow", "Fires two dragon arrows. The second hits 1.", Items.DARK_BOW),
            UniquePet.MORRIGAN to Text("Aimed Shot", "One hard shot. Max hit +1.", Items.HAND_CANNON),
            UniquePet.ZURIEL to Text("Miasmic Barrage", "Hits a group in multi and slows them for 3 seconds.", Items.ZURIELS_STAFF),
            UniquePet.DEADMAN to Text("Voidwaker", "Lightning that never misses. Max hit +1.", Items.VOIDWAKER),
            UniquePet.COLD_BLOODED to Text("Skeleton Army", "Three skeletons attack for 1 damage each.", Items.SKULL_SCEPTRE),
            UniquePet.HOLY_SMOKE to Text("Holy Lightning", "Strikes with holy lightning. Max hit +1.", Items.SARADOMIN_SWORD),
            UniquePet.JACK to Text("Reap", "Hits everything around him in multi.", 26042),
            UniquePet.SCRAP to Text("Good Boy", "Bites three times.", Items.WOLF_BONES),
            UniquePet.SUSHI_CHEF to Text("All You Can Eat", "Serves two hits. The second is a small one.", Items.SHARK),
            UniquePet.KNOCKOUT_BOB to Text("Fart Cloud", "Poisons the enemy, starting at ${BarrowsPets.POISON_DAMAGE}.", Items.CABBAGE),
            UniquePet.HOLY_PECKER to Text("Healing Blade", "Heals himself for ${BarrowsPets.PECKER_HEAL}.", Items.SARADOMIN_GODSWORD),
            UniquePet.HOT_WING to Text("Ice Cleave", "Freezes the enemy for 2 seconds.", Items.ZAMORAK_GODSWORD),
            UniquePet.TWEET to Text("Claws of Guthix", "Drains the enemy's Defence by ${BarrowsPets.GOD_DRAIN}.", Items.DRAGON_CLAWS),
            UniquePet.SLIPPERY_STEVE to Text("Banana Split", "Hits twice with his banana.", Items.BANANA),
            UniquePet.NANA to Text("Face Full of Pan", "One hard swing. Max hit +1.", Items.FRYING_PAN),
            UniquePet.BANK_ROBBER to Text("Double Withdrawal", "Hits twice with his maul.", Items.GRANITE_MAUL),
            UniquePet.YOURE_FIRED to Text("Fire Surge", "One big ball of fire. Max hit +1.", Items.FIRE_RUNE),
            UniquePet.BROKE_BILLY to Text("Tears", "Cries first, then hits hard. Max hit +2.", Items.ONION),
            UniquePet.HEADLESS_BILLY to Text("Tears", "Cries first, then hits hard. Max hit +2.", Items.ONION),
            UniquePet.DEATH to Text("Her Skeletons", "Three skeletons attack for 1 damage each.", Items.GRIM_REAPER_HOOD),
        )

    /** The special of the battle pet [player] has out; null without one. */
    fun of(player: Player): Text? = Pets.current(player)?.let { FightingPet.of(it.id) }?.let { ALL[it] }
}
