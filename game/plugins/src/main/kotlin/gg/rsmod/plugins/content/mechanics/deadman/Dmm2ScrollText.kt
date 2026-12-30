package gg.rsmod.plugins.content.mechanics.deadman

/**
 * Claude 18-11 (testclient: reading the Armageddon teleport scroll asked 'Yes./No.' and said nothing; weapon scrolls were consumed on Read):
 * the Nigel reward items' dialogue, verbatim from the OSRS Wiki transcripts (Transcript:Armageddon_teleport_scroll,
 * Transcript:Annihilation_teleport_scroll, Transcript:Armageddon_weapon_scroll, Transcript:Annihilation_weapon_scroll, Transcript:Nigel
 * 'Using Armageddon cape fabric on Nigel' / 'Using Annihilation weapon scroll on Nigel'). Wiki {{mes|colour=green}} = CSS green.
 */
object Dmm2ScrollText {
    private const val RED = "<col=6f0000>"
    private const val GREEN = "<col=007f00>"

    class Teleport(val ask: String, val option: String, val learned: String, val unlocked: String, val already: String)

    /** Read on a teleport scroll: confirm, consume, learn. */
    fun teleport(reward: NigelRewardStore.Reward): Teleport? = when (reward) {
        NigelRewardStore.Reward.ARMAGEDDON_TELEPORT -> Teleport(
            "This scroll will unlock a new Home Teleport animation from Deadman: Armageddon. Would you like to read the scroll?",
            "Unlock the Deadman: Armageddon home teleport.",
            "You feel empowered by the scroll and learn the ${RED}Deadman: Armageddon Home Teleport</col>. This can be toggled by " +
                "right-clicking on the Home Teleport in your spellbook.",
            "${GREEN}You've unlocked the Deadman: Armageddon Home Teleport! This can be toggled by right-clicking on the Home Teleport in " +
                "your Spellbook.</col>",
            "This scroll contains an incantation which unlocks the ${RED}Deadman: Armageddon home teleport</col> animation. However you " +
                "have already unlocked this animation.",
        )
        NigelRewardStore.Reward.ANNIHILATION_TELEPORT -> Teleport(
            "This scroll will unlock a new Home Teleport animation from Deadman: Annihilation. Would you like to read the scroll?",
            "Unlock the Deadman: Annihilation home teleport.",
            "You feel empowered by the scroll and learn the ${RED}Deadman: Annihilation Home Teleport</col>. This can be toggled by " +
                "right-clicking on the Home Teleport in your spellbook.",
            "${GREEN}You've unlocked the Deadman: Annihilation Home Teleport! This can be toggled by right-clicking on the Home Teleport in " +
                "your Spellbook.</col>",
            // SPELER-20261225-5: the wiki has no Annihilation line for a second read; the same line as the Armageddon scroll, else Read did nothing.
            "This scroll contains an incantation which unlocks the ${RED}Deadman: Annihilation home teleport</col> animation. However you " +
                "have already unlocked this animation.",
        )
        else -> null
    }

    /** Read on a weapon scroll only explains it; the scroll is used on Nigel. */
    fun weaponRead(reward: NigelRewardStore.Reward): String? = when (reward) {
        NigelRewardStore.Reward.ARMAGEDDON_WEAPONS ->
            "You can use this on Nigel in Lumbridge to unlock the Deadman: Armageddon ornament theme for your weapons."
        NigelRewardStore.Reward.ANNIHILATION_WEAPONS ->
            "You can use this on Nigel in Lumbridge to unlock the Deadman: Annihilation ornament theme for your weapons and armour."
        else -> null
    }

    /** A weapon scroll used straight on a weapon: it is Nigel who applies it. */
    const val ROUTE = "Take the scroll to Nigel in Lumbridge, then use this item on him to give it the new look."

    fun wrongWeapon(names: List<String>): String = "This scroll has no look for that. Nigel can use it for: ${names.joinToString(", ")}."

    /**
     * Use on Nigel: the option under 'This will consume the scroll.'. Fabric + Annihilation scroll are transcribed; the Armageddon weapon
     * scroll follows the same transcribed pattern ('Unlock Deadman: <theme> weapon ornaments.'). Teleport scrolls are read, not used on Nigel.
     */
    fun nigelOption(reward: NigelRewardStore.Reward): String? = when (reward) {
        NigelRewardStore.Reward.CAPE_FABRIC -> "Unlock Deadman: Armageddon cape ornaments."
        NigelRewardStore.Reward.ANNIHILATION_WEAPONS -> "Unlock Deadman: Annihilation weapon ornaments."
        NigelRewardStore.Reward.ARMAGEDDON_WEAPONS -> "Unlock Deadman: Armageddon weapon ornaments."
        else -> null
    }

    /** Nigel's answer after the unlock; none transcribed for the Armageddon weapon scroll, so none is invented. */
    fun nigelReply(reward: NigelRewardStore.Reward): String? = when (reward) {
        NigelRewardStore.Reward.CAPE_FABRIC -> "Bring me an imbued Zamorak, Guthix or Saradomin Cape and I'll give it a trim."
        NigelRewardStore.Reward.ANNIHILATION_WEAPONS ->
            "Bring me a Toxic Staff of the Dead, Bow of Faerdhinen (c) or Crystal armour and I'll give it a trim."
        else -> null
    }

    private fun theme(reward: NigelRewardStore.Reward): String? = when (reward) {
        NigelRewardStore.Reward.CAPE_FABRIC -> "${RED}Deadman: Armageddon cape ornaments</col>"
        NigelRewardStore.Reward.ARMAGEDDON_WEAPONS -> "${RED}Deadman: Armageddon weapon ornaments</col>"
        NigelRewardStore.Reward.ANNIHILATION_WEAPONS -> "${RED}Deadman: Annihilation weapon ornaments</col>"
        else -> null
    }

    /**
     * SPELER-20261225-8 (owner 'permanent'): a second scroll said nothing, so he bought a second fabric. In the wording of the transcribed
     * 'However you have already unlocked this animation.'; the scroll is kept (Nigel buys it back for the full price).
     */
    fun nigelAlready(reward: NigelRewardStore.Reward): String? =
        theme(reward)?.let { "This unlocks the $it. However you have already unlocked this theme permanently, for every item you bring to Nigel." }

    /** Nigel is shown an item whose theme is still locked (no OSRS line known: game message, not a line put in his mouth). */
    fun locked(reward: NigelRewardStore.Reward): String? {
        val scroll = when (reward) {
            NigelRewardStore.Reward.CAPE_FABRIC -> "Armageddon cape fabric"
            NigelRewardStore.Reward.ARMAGEDDON_WEAPONS -> "Armageddon weapon scroll"
            NigelRewardStore.Reward.ANNIHILATION_WEAPONS -> "Annihilation weapon scroll"
            else -> return null
        }
        return "You need to give Nigel an $scroll before he can add this trim."
    }

    /** Transcript:Nigel 'Using Imbued godcapes / weapons on Nigel after having unlocked ...': an item box with the item he was given. */
    fun trimmed(name: String, removed: Boolean): String =
        if (removed) "Nigel removes the trim from your $name." else "Nigel adds a trim to your $name."

    /** Wiki Imbued ancient cape (Deadman): 'it cannot be made by using an imbued ancient cape on Nigel'. */
    const val ANCIENT_ROUTE = "Nigel cannot theme this cape. Use Ancient fabric on a Deadman imbued god cape to make the Deadman ancient cape."
}
