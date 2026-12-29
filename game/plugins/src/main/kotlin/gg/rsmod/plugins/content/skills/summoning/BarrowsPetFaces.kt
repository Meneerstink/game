package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.CreatureChathead
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets.Brother

/**
 * BARROWS-HOOFD-2612 (owner 2026-12-26: "de barrows pet dialoge animation kunnen beter ook het model in de summoning tab", and of the
 * 667 and the OSRS heads: "laten we 667 doen"): how the heads of the six Lil' brothers talk, in the chat and in Follower Details.
 *
 * Their heads are native 667 helmets on the HD head rig (base 2165, labels 65-199), so only the 97xx/98xx poses move them; Follower
 * Details sent 591 of the OSRS rig, which moved nothing. In the chat nearly every line had the one plain pose 9808. Now every
 * brother has his own way of talking ([calm]) and his own angry, sad, laughing ... pose.
 *
 * The poses are the 667 cache's own; what they show is named by Darkan `HeadE`, Novite `ChatAnimation` and Dusk-667 `Expression`.
 * Measured on Dharok's helmet (fam-2612/praat_meet.py): none of them stretches a helmet. Verac's face does not show, Guthan's and
 * Torag's only their eyes: they get poses that move the whole head.
 */
object BarrowsPetFaces {
    private class Faces(
        val calm: Int,
        val angry: Int,
        val sad: Int,
        val laugh: Int,
        val worried: Int,
        val confused: Int = 9811,
        val think: Int = 9830,
        val happy: Int = 9847,
        /** The evil laugh. */
        val evil: Int = 9842,
    ) {
        val all get() = listOf(calm, angry, sad, laugh, worried, confused, think, happy, evil).distinct()
    }

    private val CREATURE =
        Faces(
            calm = CreatureChathead.TALK, angry = CreatureChathead.TALK, sad = CreatureChathead.SAD_TALK, laugh = CreatureChathead.TALK, worried = CreatureChathead.SAD_TALK,
            confused = CreatureChathead.SAD_TALK, think = CreatureChathead.TALK, happy = CreatureChathead.TALK, evil = CreatureChathead.TALK,
        )

    /** Null for a pet with an OSRS head (Durial321, Small Mark, Enraged Perdu): it plays the classic pose of every expression. */
    private fun faces(brother: FightingPet): Faces? =
        when (brother) {
            // The eldest, full of himself: rolls his eyes, chuckles, never shouts.
            Brother.AHRIM -> Faces(calm = 9832, angry = 9785, sad = 9761, laugh = 9840, worried = 9836)
            // Short, fierce bursts; furious and roaring with laughter.
            Brother.DHAROK -> Faces(calm = 9788, angry = 9792, sad = 9760, laugh = 9841, worried = 9773)
            // Sways slowly from side to side, as if he is chewing.
            Brother.GUTHAN -> Faces(calm = 9844, angry = 9785, sad = 9757, laugh = 9840, worried = 9827)
            // The sniper: his eyes dart from left to right, his head hardly moves.
            Brother.KARIL -> Faces(calm = 9838, angry = 9781, sad = 9764, laugh = 9840, worried = 9775)
            // The friendly one: nods and beams at his hammers.
            Brother.TORAG -> Faces(calm = 9847, angry = 9789, sad = 9757, laugh = 9840, worried = 9827, happy = 9850)
            // The preacher.
            Brother.VERAC -> Faces(calm = 9850, angry = 9789, sad = 9757, laugh = 9841, worried = 9827)
            // PETS-9-2712: the unique pets with a 667 head, or a head cut from their own body on the 667 rig (DonatorPetTool).
            UniquePet.LIL_CHICKEN, UniquePet.CRAZY_GNOME, UniquePet.I_DSCIM_YOU -> Faces(calm = 9788, angry = 9792, sad = 9760, laugh = 9841, worried = 9773)
            UniquePet.LIL_DICK, UniquePet.COW1337 -> Faces(calm = 9844, angry = 9785, sad = 9757, laugh = 9840, worried = 9827)
            UniquePet.BATTLEMAGE_SARA -> Faces(calm = 9832, angry = 9789, sad = 9761, laugh = 9840, worried = 9836)
            UniquePet.BATTLEMAGE_ZAMMY -> Faces(calm = 9850, angry = 9785, sad = 9760, laugh = 9841, worried = 9827)
            UniquePet.BATTLEMAGE_GUTHIX -> Faces(calm = 9844, angry = 9789, sad = 9757, laugh = 9840, worried = 9836)
            UniquePet.STRANGER -> Faces(calm = 9838, angry = 9781, sad = 9764, laugh = 9840, worried = 9775)
            // QUEENS-2712: heads cut from their own bodies. The creature hardly moves, the reaper never keeps still.
            UniquePet.HOPELESS_CREATURE -> Faces(calm = 9838, angry = 9781, sad = 9761, laugh = 9842, worried = 9775)
            UniquePet.FEAR_REAPER -> Faces(calm = 9788, angry = 9792, sad = 9760, laugh = 9841, worried = 9773)
            UniquePet.SPOOKY_QUEEN -> Faces(calm = 9832, angry = 9785, sad = 9761, laugh = 9840, worried = 9836)
            UniquePet.GHOST_QUEEN -> Faces(calm = 9844, angry = 9789, sad = 9757, laugh = 9840, worried = 9827)
            // GEARPETS-2712: whole faces of the character customizer. Amlodd, Iorwerth and Meilyr have an OSRS head.
            UniquePet.CADARN -> Faces(calm = 9788, angry = 9792, sad = 9760, laugh = 9841, worried = 9773)
            UniquePet.CRWYS -> Faces(calm = 9847, angry = 9789, sad = 9757, laugh = 9840, worried = 9827, happy = 9850)
            UniquePet.TRAHAEARN -> Faces(calm = 9850, angry = 9785, sad = 9761, laugh = 9841, worried = 9836)
            UniquePet.MORRIGAN -> Faces(calm = 9844, angry = 9792, sad = 9757, laugh = 9841, worried = 9827)
            UniquePet.ZURIEL -> Faces(calm = 9832, angry = 9785, sad = 9761, laugh = 9840, worried = 9836)
            // UITERLIJK-667: the 667 slayer helmet.
            UniquePet.ANNIHILATION -> Faces(calm = 9788, angry = 9792, sad = 9760, laugh = 9841, worried = 9773)
            UniquePet.DEADMAN -> Faces(calm = 9838, angry = 9781, sad = 9764, laugh = 9840, worried = 9775)
            // PKERPETS-2812: heads cut from their own bodies (the hood, the pumpkin); Holy Smoke has the Ankou's OSRS head.
            UniquePet.COLD_BLOODED -> Faces(calm = 9838, angry = 9781, sad = 9764, laugh = 9840, worried = 9775)
            UniquePet.JACK -> Faces(calm = 9788, angry = 9792, sad = 9760, laugh = 9841, worried = 9773)
            // GEKKEPETS-2912: whole 667 faces; Headless Billy talks with the head he holds, back on a neck for the chat.
            UniquePet.SLIPPERY_STEVE -> Faces(calm = 9847, angry = 9785, sad = 9760, laugh = 9841, worried = 9773, happy = 9850)
            UniquePet.NANA -> Faces(calm = 9844, angry = 9789, sad = 9757, laugh = 9840, worried = 9836)
            UniquePet.BANK_ROBBER -> Faces(calm = 9838, angry = 9781, sad = 9764, laugh = 9842, worried = 9775)
            UniquePet.BROKE_BILLY -> Faces(calm = 9764, angry = 9785, sad = 9761, laugh = 9840, worried = 9827)
            UniquePet.HEADLESS_BILLY -> Faces(calm = 9832, angry = 9792, sad = 9757, laugh = 9841, worried = 9836)
            UniquePet.DEATH -> Faces(calm = 9838, angry = 9781, sad = 9764, laugh = 9842, worried = 9838, confused = 9838)
            // PETHD-2912 (owner 2026-12-29: "scrap ... sum tab animatie en chatdialoge animatie veel te klein", "geldt ook voor de combat pets birds"): the
            // 667 pets' own creature heads. The human poses shrink such a head to a third; the cache's creature pose is the one all other 667 pets have.
            UniquePet.SCRAP, UniquePet.HOLY_PECKER, UniquePet.HOT_WING, UniquePet.TWEET -> CREATURE
            else -> null
        }

    /** His plain talking pose: ordinary lines, and for nearly all of them the head in Follower Details ([panel]). */
    fun calm(brother: FightingPet): Int = faces(brother)?.calm ?: FacialExpression.NORMAL.classic

    /** His head in Follower Details: as he talks, but Small Mark laughs - the plain classic pose hardly opens the mouth (SPELER-20261227-11). */
    fun panel(brother: FightingPet): Int = if (brother == UniquePet.SMALL_MARK) FacialExpression.LAUGH.classic else calm(brother)

    /** Every pose he can play (their widest frame decides how large his head is drawn: pet_chathead_extents.tsv). */
    fun all(brother: FightingPet): List<Int> =
        faces(brother)?.all ?: BarrowsPetTalk.scriptOf(brother).let { s -> s.chats.flatten() + s.hurt + s.barrows + s.wearing + s.weapon + s.prop + s.stranger }
            .filter { it.pet }.map { it.face.classic }.plus(panel(brother)).distinct()

    fun animation(
        brother: FightingPet,
        expression: FacialExpression,
    ): Int {
        val faces = faces(brother) ?: return expression.classic
        return when (expression) {
            FacialExpression.NONE -> -1
            FacialExpression.ANGRY, FacialExpression.ANGRY_2, FacialExpression.FURIOUS, FacialExpression.MAD, FacialExpression.GRUMPY,
            FacialExpression.ANNOYED,
            -> faces.angry
            FacialExpression.SAD, FacialExpression.SAD_2, FacialExpression.REALLY_SAD, FacialExpression.DEPRESSED, FacialExpression.UPSET -> faces.sad
            FacialExpression.LAUGH, FacialExpression.LAUGHING, FacialExpression.HYSTERICS, FacialExpression.LAUGH_EXCITED -> faces.laugh
            FacialExpression.EVIL -> faces.evil
            FacialExpression.WORRIED, FacialExpression.SCARED, FacialExpression.AFRAID -> faces.worried
            FacialExpression.CONFUSED, FacialExpression.UNCERTAIN -> faces.confused
            FacialExpression.THINK, FacialExpression.THINKING, FacialExpression.SUSPICIOUS -> faces.think
            FacialExpression.HAPPY, FacialExpression.CHEERFUL -> faces.happy
            else -> faces.calm
        }
    }
}
