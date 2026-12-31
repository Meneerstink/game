package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Player
import java.io.File

/**
 * PET-SPEC-ICOON (owner 2026-12-31: "voor elke battlepet de icoon verlicht hebben en in de tooltip zijn daadwerkelijke special", "akkoord" on
 * screens/PET-SPEC-ICOON): what the special move button of the Summoning tab says about each battle pet - the name, what it does with the real
 * figures of [BarrowsPets], and his scroll (clientscript 9833, PetSpecialTooltipTool; the scrolls themselves: PetSpecialScrollTool).
 * The box holds two lines of title and three of description.
 */
object PetSpecialTooltip {
    data class Text(val move: String, val description: String) {
        /** As a familiar's "Steel of Legends (12 Special Move points)". */
        val title: String get() = "$move (ready every $MINUTES minutes)"
    }

    /** The client variable with the scroll in the picture; 0 = the follower is no battle pet. */
    const val ITEM_VARC = 1650

    private const val PATH = "./data/cfg/pets/pet_special_scroll_ids.tsv"
    private const val MINUTES = BarrowsPets.SPECIAL_CYCLES / 100
    private val RUN = BarrowsPets.SPECIAL_RUN_ENERGY.toInt()

    val ALL: Map<FightingPet, Text> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Text("Strength Curse", "Ahrim's next attack will drain ${BarrowsPets.SPECIAL_DRAIN} of the enemy's Strength levels"),
            BarrowsPets.Brother.DHAROK to Text("All His Rage", "Dharok's next attack will hit harder the more hurt he is, up to ${BarrowsPets.RAGE_EXTRA} extra damage"),
            BarrowsPets.Brother.GUTHAN to Text("Infestation", "Guthan's next attack will heal him for ${BarrowsPets.GUTHAN_HEAL} hitpoints"),
            BarrowsPets.Brother.KARIL to Text("Tainted Bolt", "Karil's next bolt will drain ${BarrowsPets.SPECIAL_DRAIN} of the enemy's Ranged levels"),
            BarrowsPets.Brother.TORAG to Text("Hammer Blow", "Torag's next attack will drain ${BarrowsPets.SPECIAL_DRAIN} Defence levels, and $RUN% run energy from players"),
            BarrowsPets.Brother.VERAC to Text("Prayer Smash", "Verac's next attack will always hit, straight through prayers"),
            UniquePet.LIL_CHICKEN to Text("Egg Storm", "Lil' Chicken's next attack will throw three eggs at once"),
            UniquePet.CRAZY_GNOME to Text("Huge Godsword", "The gnome's next attack will be one big swing with 2 extra max hit"),
            UniquePet.DURIAL321 to Text("Energy Drain", "Durial321's next attack will whip $RUN% run energy out of a player"),
            UniquePet.LIL_DICK to Text("Big Boo", "His next attack will scare ${BarrowsPets.BOO_ENERGY}% special attack energy out of a player"),
            UniquePet.SMALL_MARK to Text("Blood Barrage", "Mark's next spell will heal him for ${BarrowsPets.BLOOD_HEAL} and hit a group in multi"),
            UniquePet.I_DSCIM_YOU to Text("Sever", "His next attack will cut off a player's protection prayers"),
            UniquePet.COW1337 to Text("Mad Cow", "The cow's next attack will have 1 extra max hit, or ${BarrowsPets.MAD_EXTRA} below half hitpoints"),
            UniquePet.ENRAGED_PERDU to Text("Berserk", "Perdu's next attack will hit harder the more hurt he is, up to ${BarrowsPets.RAGE_EXTRA} extra damage"),
            UniquePet.BATTLEMAGE_SARA to Text("Saradomin Strike", "The battlemage's next spell will drain ${BarrowsPets.PRAYER_DRAIN} of the enemy's Prayer points"),
            UniquePet.BATTLEMAGE_ZAMMY to Text("Flames of Zamorak", "The battlemage's next spell will drain ${BarrowsPets.GOD_DRAIN} of the enemy's Magic levels"),
            UniquePet.BATTLEMAGE_GUTHIX to Text("Claws of Guthix", "The battlemage's next spell will drain ${BarrowsPets.GOD_DRAIN} of the enemy's Defence levels"),
            UniquePet.STRANGER to Text("Double Stab", "Backstabber's next attack will stab twice, the second at half strength"),
            UniquePet.HOPELESS_CREATURE to Text("Crushed Hope", "His next attack will drain ${BarrowsPets.DESPAIR_DRAIN} level of Attack, Strength and Defence"),
            UniquePet.FEAR_REAPER to Text("Jump Scare", "The reaper will jump in the enemy's face with 1 extra max hit"),
            UniquePet.SPOOKY_QUEEN to Text("Raise the Dead", "The witch will raise three skeletons that attack for 1 damage each"),
            UniquePet.GHOST_QUEEN to Text("Fade Away", "The queen will fade away, and nothing can hurt her for 1.8 seconds"),
            UniquePet.AMLODD to Text("Snipe", "Amlodd's next arrow will never miss"),
            UniquePet.CADARN to Text("Double Shot", "Cadarn's next attack will fire two arrows, the second hits 1"),
            UniquePet.CRWYS to Text("Rapid Fire", "Crwys' next attack will fire three arrows, the last two hit 1"),
            UniquePet.IORWERTH to Text("Blood Arrow", "Iorwerth's next arrow will be one hard shot with 1 extra max hit"),
            UniquePet.MEILYR to Text("First Aid", "Meilyr will heal himself for ${BarrowsPets.AID_HEAL} hitpoints"),
            UniquePet.TRAHAEARN to Text("Crystal Skin", "Trahaearn will take half damage for the next 5 seconds"),
            UniquePet.ANNIHILATION to Text("Dark Bow", "His next attack will fire two dragon arrows, the second hits 1"),
            UniquePet.MORRIGAN to Text("Aimed Shot", "Loose Cannon's next attack will be one hard shot with 1 extra max hit"),
            UniquePet.ZURIEL to Text("Miasmic Barrage", "Slow Death's next spell will hit a group in multi and slow them for 3 seconds"),
            UniquePet.DEADMAN to Text("Voidwaker", "His next attack will be lightning that never misses, with 1 extra max hit"),
            UniquePet.COLD_BLOODED to Text("Skeleton Army", "He will raise three skeletons that attack for 1 damage each"),
            UniquePet.HOLY_SMOKE to Text("Holy Lightning", "The next attack will be holy lightning with 1 extra max hit"),
            UniquePet.JACK to Text("Reap", "Jack's next swing will hit everything around him in multi"),
            UniquePet.SCRAP to Text("Good Boy", "Scrap's next attack will be three bites"),
            UniquePet.SUSHI_CHEF to Text("All You Can Eat", "The chef's next attack will serve two hits, the second is a small one"),
            UniquePet.KNOCKOUT_BOB to Text("Fart Cloud", "Bob's next attack will poison the enemy, starting at ${BarrowsPets.POISON_DAMAGE} damage"),
            UniquePet.HOLY_PECKER to Text("Healing Blade", "His next attack will heal him for ${BarrowsPets.PECKER_HEAL} hitpoints"),
            UniquePet.HOT_WING to Text("Ice Cleave", "His next attack will freeze the enemy for 2 seconds"),
            UniquePet.TWEET to Text("Claws of Guthix", "Tweet's next attack will drain ${BarrowsPets.GOD_DRAIN} of the enemy's Defence levels"),
            UniquePet.SLIPPERY_STEVE to Text("Banana Split", "Steve's next attack will hit twice with his banana"),
            UniquePet.NANA to Text("Face Full of Pan", "Nana's next attack will be one hard swing with 1 extra max hit"),
            UniquePet.BANK_ROBBER to Text("Double Withdrawal", "The robber's next attack will hit twice with his maul"),
            UniquePet.YOURE_FIRED to Text("Fire Surge", "His next spell will be one big ball of fire with 1 extra max hit"),
            UniquePet.BROKE_BILLY to Text("Tears", "Billy will cry first, then hit hard with 2 extra max hit"),
            UniquePet.HEADLESS_BILLY to Text("Tears", "Billy will cry first, then hit hard with 2 extra max hit"),
            UniquePet.DEATH to Text("Her Skeletons", "Death will send three skeletons that attack for 1 damage each"),
        )

    private val scrolls: Map<String, Int> by lazy { File(PATH).let { if (it.exists()) parse(it.readLines()) else emptyMap() } }

    /** The scroll item of every pet, by the name of its constant. */
    fun parse(lines: List<String>): Map<String, Int> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.associate { line -> line.split('\t').let { it[0] to it[1].trim().toInt() } }

    fun key(pet: FightingPet): String = (pet as Enum<*>).name

    /** 0 without a scroll: the icon then stays dark, as it was. */
    fun scroll(pet: FightingPet): Int = scrolls[key(pet)] ?: 0

    /** The battle pet [player] has out, with its special; null without one. */
    fun of(player: Player): Pair<FightingPet, Text>? = Pets.current(player)?.let { FightingPet.of(it.id) }?.let { pet -> ALL[pet]?.let { pet to it } }
}
