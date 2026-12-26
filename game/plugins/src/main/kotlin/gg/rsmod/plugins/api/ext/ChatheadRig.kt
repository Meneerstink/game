package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.tools.importer.ModelArchive
import gg.rsmod.game.tools.importer.ModernModelDecoder
import gg.rsmod.plugins.api.cfg.FacialExpression
import java.util.concurrent.ConcurrentHashMap

/**
 * Which head rig an npc's chathead models are built for, read from the models themselves.
 *
 * Native revision-667 heads are skinned for the HD head rig (base 2165, vertex labels 65 and up); OSRS-imported heads keep
 * the classic rig (base 82, labels 0-50). A head is classic when none of its vertex labels lies above [CLASSIC_MAX_LABEL]
 * (label 255 is the "no group" marker on both). A head whose models cannot be read is treated as HD, the native default.
 * See [FacialExpression] for the measurements.
 */
object ChatheadRig {
    private const val CLASSIC_MAX_LABEL = 50
    private const val NO_GROUP = 255

    private val classic = ConcurrentHashMap<Int, Boolean>()

    fun isClassic(
        world: World,
        npcId: Int,
    ): Boolean =
        classic.getOrPut(npcId) {
            val heads = world.definitions.getNullable(NpcDef::class.java, npcId)?.chatheadModels ?: return@getOrPut false
            val labels =
                heads.flatMap { model ->
                    // CHATHEAD-KLEIN-OSRS-NPC 27-11: model ids from 65536 up live in archive 37 (ModelArchive). Reading archive 7 only
                    // found nothing for them, so every OSRS-imported head with a new model id (Le-sabre 71079, Hatius 71070/71071)
                    // fell back to the HD poses, which never scale an OSRS head up - a tiny head in the dialogue.
                    val bytes = runCatching { ModelArchive.read(world.filestore, model) }.getOrNull() ?: return@flatMap emptyList()
                    runCatching { ModernModelDecoder.decode(bytes, flattenTextures = true).vertexLabel?.toList() }.getOrNull() ?: emptyList()
                }.filter { it != NO_GROUP }
            labels.isNotEmpty() && labels.all { it <= CLASSIC_MAX_LABEL }
        }
}

/**
 * N257 (owner 2026-10-24: the Loyalty store pets' chat heads were "te klein" and their animations "kloppen niet"): the 667 pets
 * (kittens, puppies, baby dragons, the baby monkey ...) have creature heads, neither the human HD head nor the OSRS one. The human
 * poses deformed them and without a pose they stay tiny. The cache's own creature chathead sequence - enum 1276 / 1275's default,
 * the Follower Details route of every familiar (SummoningChatheadAnimations) - frames and animates every one of them (checked in
 * the client for the 25 species, screens\N257\anim). Sad poses take the sad one.
 */
object CreatureChathead {
    const val TALK = 8373
    const val SAD_TALK = 8374

    private val SAD =
        setOf(
            FacialExpression.SAD, FacialExpression.SAD_2, FacialExpression.DISTRESSED, FacialExpression.NEARLY_CRYING, FacialExpression.TEARY,
            FacialExpression.UPSET, FacialExpression.CRYING, FacialExpression.WAILING, FacialExpression.AFRAID, FacialExpression.SCARED,
            FacialExpression.REALLY_SAD, FacialExpression.DEPRESSED, FacialExpression.WORRIED, FacialExpression.CHILD_SAD,
        )

    /** A 667 pet follower ([gg.rsmod.plugins.content.skills.summoning.Pets] classic table). */
    fun isCreaturePet(npcId: Int): Boolean =
        gg.rsmod.plugins.content.skills.summoning.Pets.variantOfNpc(npcId)?.classic == true &&
            // BARROWS-PETS-2512: the brothers' heads are their own helmets, made for the human poses.
            gg.rsmod.plugins.content.skills.summoning.BarrowsPets.Brother.of(npcId) == null

    fun animation(expression: FacialExpression): Int = if (expression in SAD) SAD_TALK else TALK
}

/**
 * QUESTS-VOLLEDIG/42 (hoofdchat 20: Dad's head in the dialogue was a small grey block): the troll heads (Dad, Cliff, Aga,
 * Burntmeat, My Arm, Arrg, the Trollheim trolls; models 62654/62655 and 64484-64493, vertex labels up to 103) are skinned for
 * their own head rig, base 266. Neither the classic nor the HD human pose moves them. The cache has the troll poses 12936-12977
 * (all on base 266); Darkan-727 HeadE names them T_CALM_TALK 12936 ... T_SURPRISED 12977 and its Troll Stronghold uses them.
 */
object TrollChathead {
    const val CALM_TALK = 12936
    const val ANGRY = 12940
    const val VERY_SAD = 12944
    const val SAD = 12948
    const val HAPPY_TALK = 12952
    const val CONFUSED = 12957
    const val LAUGH = 12964
    const val SCARED = 12968
    const val ANGRY_NO = 12973
    const val SURPRISED = 12977

    private val HEADS = setOf(62654, 62655) + (64484..64493)

    private val troll = java.util.concurrent.ConcurrentHashMap<Int, Boolean>()

    fun isTroll(
        world: World,
        npcId: Int,
    ): Boolean =
        troll.getOrPut(npcId) {
            world.definitions.getNullable(NpcDef::class.java, npcId)?.chatheadModels?.any { it in HEADS } == true
        }

    fun animation(expression: FacialExpression): Int =
        when (expression) {
            FacialExpression.ANGRY, FacialExpression.ANGRY_2, FacialExpression.FURIOUS, FacialExpression.MAD, FacialExpression.GRUMPY,
            FacialExpression.ANNOYED, FacialExpression.MEAN_FACE, FacialExpression.MEAN_HEAD_BANG, FacialExpression.EVIL,
            -> ANGRY
            FacialExpression.DISAGREE -> ANGRY_NO
            FacialExpression.SAD, FacialExpression.SAD_2, FacialExpression.DISTRESSED, FacialExpression.UPSET, FacialExpression.WORRIED -> SAD
            FacialExpression.REALLY_SAD, FacialExpression.DEPRESSED, FacialExpression.CRYING, FacialExpression.WAILING,
            FacialExpression.NEARLY_CRYING, FacialExpression.TEARY,
            -> VERY_SAD
            FacialExpression.HAPPY, FacialExpression.HAPPY_TALKING, FacialExpression.CHEERFUL, FacialExpression.DRUNK_HAPPY_TIRED -> HAPPY_TALK
            FacialExpression.CONFUSED, FacialExpression.UNCERTAIN, FacialExpression.THINK, FacialExpression.SUSPICIOUS,
            FacialExpression.CONFLICTED, FacialExpression.WHAT_THE_CRAP,
            -> CONFUSED
            FacialExpression.LAUGH, FacialExpression.LAUGHING, FacialExpression.HYSTERICS, FacialExpression.GOOFY -> LAUGH
            FacialExpression.SCARED, FacialExpression.AFRAID -> SCARED
            FacialExpression.SHOCK, FacialExpression.DISBELIEF -> SURPRISED
            FacialExpression.NONE -> -1
            else -> CALM_TALK
        }
}

/** The pose [expression] plays on [npcId]'s own head rig. */
fun FacialExpression.chatheadAnimation(
    world: World,
    npcId: Int,
): Int {
    // BARROWS-HOOFD-2612: every Lil' brother has his own poses on the 667 head rig.
    gg.rsmod.plugins.content.skills.summoning.BarrowsPets.Brother.of(npcId)?.let {
        return gg.rsmod.plugins.content.skills.summoning.BarrowsPetFaces.animation(it, this)
    }
    return when {
        CreatureChathead.isCreaturePet(npcId) -> CreatureChathead.animation(this)
        TrollChathead.isTroll(world, npcId) -> TrollChathead.animation(this)
        // K02: an OSRS pet plays its own OSRS chathead sequence or stays still - the human poses only for PetChatheads.HUMAN_POSE.
        gg.rsmod.plugins.content.skills.summoning.PetChatheads.animation(npcId) != null -> gg.rsmod.plugins.content.skills.summoning.PetChatheads.animation(npcId)!!
        ChatheadRig.isClassic(world, npcId) -> classic
        else -> hd
    }
}
