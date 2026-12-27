package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.getLastHitBy
import gg.rsmod.util.Misc
import java.lang.ref.WeakReference

/**
 * PETS-9-2712 (owner 2026-12-27: "volledige chatmeldingen in de chatbox van je eigen character en chatbox van de enemy die missen wij", the
 * six Barrows pets too): what a fight with a pet says in the chatbox. The owner always reads it, the enemy when he is a player. Sent only when
 * it really happened - frozen, lowered, healed - and never for an ordinary hit. The texts are his approved list
 * (team\dossiers\PETS-9-2712\CHATMELDINGEN.txt).
 */
object PetMessages {
    /**
     * PETFIJN-2712 (owner 2026-12-27: "tekstmeldingen van de combat pets in speciale kleur"): what your own pet does is purple, what somebody
     * else's pet does to you is red.
     */
    const val OURS = "<col=7f007f>"
    const val THEIRS = "<col=ef1020>"

    /** [text] in [colour] to its end: a name with a colour of its own (the combat dummies) would end it early. */
    fun coloured(
        colour: String,
        text: String,
    ): String = colour + text.replace("</col>", "</col>$colour")

    /**
     * `{pet}` the pet, `{e}` the enemy, `{b}` the owner, `{n}` the real number (points drained, hitpoints healed); [theirs] is null when only
     * the owner has something to read.
     */
    class Line(
        val ours: String,
        val theirs: String?,
    )

    val FIGHTS = Line("Your {pet} attacks {e}!", "{b}'s {pet} attacks you!")
    val FREEZES = Line("Your {pet} freezes {e}!", "{b}'s {pet} has frozen you!")
    const val DEFEATED = "You have defeated {b}'s {pet}!"
    const val RECOVERED = "Your {pet} has recovered and is ready to fight again."

    val EFFECTS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("Your {pet} drains {e}'s Strength.", "{b}'s {pet} drains your Strength."),
            BarrowsPets.Brother.GUTHAN to Line("Your {pet} steals health from {e}.", "{b}'s {pet} steals your health."),
            BarrowsPets.Brother.KARIL to Line("Your {pet} drains {e}'s Ranged.", "{b}'s {pet} drains your Ranged."),
            BarrowsPets.Brother.TORAG to Line("Your {pet} drains {e}'s Defence.", "{b}'s {pet} drains your Defence."),
            BarrowsPets.Brother.VERAC to Line("Your {pet} ignores {e}'s defence.", "{b}'s {pet} ignores your defence."),
            UniquePet.LIL_DICK to Line("Your {pet} drains {n} prayer points from {e}.", "{b}'s {pet} drains {n} of your prayer points."),
            UniquePet.COW1337 to Line("Your {pet} slaughters the cow! Cows never learn.", null),
            UniquePet.SMALL_MARK to Line("Your {pet} drinks {e}'s blood and heals {n}.", "{b}'s {pet} drinks your blood and heals {n}."),
            UniquePet.STRANGER to Line("Your {pet} poisons {e}!", "{b}'s {pet} has poisoned you!"),
            UniquePet.HOPELESS_CREATURE to Line("Your {pet} feeds on {e}'s meal and heals {n}.", "{b}'s {pet} feeds on your meal and heals {n}."),
            UniquePet.FEAR_REAPER to Line("{e} trembles with fear and loses some Attack.", "{b}'s {pet} makes you tremble. Your Attack drops."),
            UniquePet.SPOOKY_QUEEN to Line("The hand of your {pet} pulls at {e} and drains some Defence.", "A cold hand grabs your ankle. Your Defence drops."),
            UniquePet.GHOST_QUEEN to Line("The pup of your {pet} brings you {n} hitpoints.", "The pup of {b}'s {pet} runs off with {n} hitpoints."),
            UniquePet.IORWERTH to Line("Your {pet} sips {e}'s blood and heals {n}.", "{b}'s {pet} sips your blood and heals {n}."),
            UniquePet.ZURIEL to Line("Your {pet} slows {e} down with his miasma.", "{b}'s {pet} slows you down with his miasma."),
            UniquePet.DEADMAN to Line("Your {pet} takes his cut of {e}'s blood and heals {n}.", "{b}'s {pet} takes his cut of your blood and heals {n}."),
        )

    val SPECIALS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("Your {pet} curses {e} and drains {n} Strength!", "{b}'s {pet} curses you! Your Strength drops by {n}."),
            BarrowsPets.Brother.DHAROK to Line("Your {pet} smashes {e} with all his rage!", "{b}'s {pet} smashes you with all his rage!"),
            BarrowsPets.Brother.GUTHAN to Line("Your {pet} heals himself and you!", "{b}'s {pet} heals himself and his master!"),
            BarrowsPets.Brother.KARIL to Line("Your {pet} taints {e} and drains {n} Ranged!", "{b}'s {pet} taints you! Your Ranged drops by {n}."),
            BarrowsPets.Brother.TORAG to
                Line("Your {pet} hammers {e} and drains Defence and run energy!", "{b}'s {pet} hammers you! You lose Defence and run energy."),
            BarrowsPets.Brother.VERAC to Line("Your {pet} strikes right through {e}'s prayers!", "{b}'s {pet} strikes right through your prayers!"),
            UniquePet.I_DSCIM_YOU to Line("Your {pet} disables {e}'s protection prayers!", "{b}'s {pet} disables your protection prayers!"),
            UniquePet.CRAZY_GNOME to Line("Your {pet} lands a massive godsword hit on {e}!", "{b}'s {pet} lands a massive godsword hit on you!"),
            UniquePet.ENRAGED_PERDU to Line("Your {pet} goes berserk on {e}!", "{b}'s {pet} goes berserk on you!"),
            UniquePet.BATTLEMAGE_SARA to Line("Your {pet} drains {e}'s Prayer!", "{b}'s {pet} drains your Prayer!"),
            UniquePet.BATTLEMAGE_ZAMMY to Line("Your {pet} drains {e}'s Magic!", "{b}'s {pet} drains your Magic!"),
            UniquePet.BATTLEMAGE_GUTHIX to Line("Your {pet} drains {e}'s Defence!", "{b}'s {pet} drains your Defence!"),
            UniquePet.STRANGER to Line("Your {pet} stabs {e} twice!", "{b}'s {pet} stabs you twice!"),
            UniquePet.HOPELESS_CREATURE to
                Line("Your {pet} takes all hope from {e}! Attack, Strength and Defence drop by {n}.", "{b}'s {pet} takes all your hope! Attack, Strength and Defence drop by {n}."),
            UniquePet.FEAR_REAPER to Line("Your {pet} scares {e} half to death!", "{b}'s {pet} jumps right in your face!"),
            UniquePet.SPOOKY_QUEEN to Line("Your {pet} raises the dead against {e}!", "{b}'s {pet} raises the dead against you!"),
            UniquePet.GHOST_QUEEN to Line("Your {pet} fades away. Nothing can hurt her now!", "{b}'s {pet} fades away. You can't hurt her now!"),
            UniquePet.MORRIGAN to Line("Your {pet} takes aim and blows {e} up!", "{b}'s {pet} takes aim and blows you up!"),
            UniquePet.DEADMAN to Line("Your {pet} strikes {e} with the lightning of the Voidwaker!", "{b}'s {pet} strikes you with the lightning of the Voidwaker!"),
        )

    /** Guthan when his master had nothing to heal, Torag against a monster (it has no run energy). */
    private val GUTHAN_ALONE = Line("Your {pet} heals himself!", "{b}'s {pet} heals himself!")
    private val TORAG_MONSTER = Line("Your {pet} hammers {e} and drains Defence!", null)

    fun name(pawn: Pawn): String =
        when (pawn) {
            is Player -> Misc.formatForDisplay(pawn.username)
            is Npc -> pawn.def.name.ifBlank { "your enemy" }
            else -> "your enemy"
        }

    fun fill(
        text: String,
        pet: FightingPet,
        enemy: String,
        owner: String,
        n: Int = 0,
    ): String {
        // One point is no "points".
        val one = if (n == 1) text.replace("{n} prayer points", "1 prayer point").replace("{n} hitpoints", "1 hitpoint") else text
        return one.replace("{pet}", pet.petName).replace("{e}", enemy).replace("{b}", owner).replace("{n}", n.toString())
    }

    private fun send(
        line: Line,
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        n: Int = 0,
    ) {
        owner.message(coloured(OURS, fill(line.ours, pet, name(target), name(owner), n)))
        if (target is Player && target !== owner && line.theirs != null) target.message(coloured(THEIRS, fill(line.theirs, pet, name(target), name(owner), n)))
    }

    fun effect(
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        n: Int = 0,
    ) = EFFECTS[pet]?.let { send(it, owner, pet, target, n) } ?: Unit

    fun special(
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        n: Int = 0,
    ) {
        val line =
            when {
                pet == BarrowsPets.Brother.GUTHAN && n == 0 -> GUTHAN_ALONE
                pet == BarrowsPets.Brother.TORAG && target !is Player -> TORAG_MONSTER
                else -> SPECIALS[pet] ?: return
            }
        send(line, owner, pet, target, n)
    }

    /** The Hopeless creature died once and gets up again. */
    val RISES = Line("Your {pet} dies... and crawls back up, smaller than before.", "{b}'s {pet} dies... and crawls back up.")

    fun rises(
        owner: Player,
        pet: FightingPet,
        enemy: Pawn?,
    ) = send(RISES, owner, pet, enemy ?: owner)

    fun freezes(
        owner: Player,
        pet: FightingPet,
        target: Pawn,
    ) = send(FREEZES, owner, pet, target)

    /** The player he fights and the cycle of his last attack on him: a new fight after this long without one. */
    const val FIGHT_MEMORY = 50
    private val FOE = AttributeKey<Pair<WeakReference<Pawn>, Int>>()

    /** His attack on [target]: said once per fight, against a player only. */
    fun fights(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ) {
        if (target !is Player) return
        val now = npc.world.currentCycle
        val last = npc.attr[FOE]
        npc.attr[FOE] = WeakReference<Pawn>(target) to now
        if (last != null && last.first.get() === target && now - last.second <= FIGHT_MEMORY) return
        send(FIGHTS, owner, pet, target)
    }

    /** Tells the player who defeated him - himself or with his own follower. */
    fun defeated(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
    ) {
        val killer = npc.getLastHitBy()
        val player = killer as? Player ?: (killer as? Npc)?.owner ?: return
        if (player !== owner) player.message(coloured(OURS, fill(DEFEATED, pet, "", name(owner))))
    }

    fun recovered(
        owner: Player,
        petName: String,
    ) = owner.message(coloured(OURS, RECOVERED.replace("{pet}", petName)))
}
