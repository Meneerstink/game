package gg.rsmod.plugins.content.magic

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.plugin.KotlinPlugin
import gg.rsmod.game.plugin.Plugin
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.Combat
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap

/**
 * @author Tom <rspsmods@gmail.com>
 */
object MagicSpells {
    const val INF_RUNES_VARBIT = 4145

    private val STAFF_ITEMS =
        arrayOf(
            Items.IBANS_STAFF,
            Items.SLAYERS_STAFF,
            Items.SLAYERS_STAFF_E,
            Items.SARADOMIN_STAFF,
            Items.GUTHIX_STAFF,
            Items.ZAMORAK_STAFF,
        )

    private val metadata = Int2ObjectOpenHashMap<SpellMetadata>()

    /** PROJECT48 ONTGR: spell unique id -> the quest that unlocks it (OSRS Wiki). 53 = Iban Blast (Underground Pass). */
    val QUEST_SPELLS: Map<Int, String> = mapOf(53 to "Underground Pass")

    fun getMetadata(spellId: Int): SpellMetadata? = metadata[spellId]

    fun getCombatSpells(): Map<Int, SpellMetadata> =
        metadata.filter { it.value.spellType == SpellType.COMBAT_SPELL_TYPE }

    private fun usingStaff(
        p: Player,
        rune: Int,
    ): Boolean {
        // A charged Tome of Fire / Water is an infinite source of its rune while worn (Tomes).
        if (gg.rsmod.plugins.content.items.osrs.Tomes.suppliesRune(p, rune)) return true
        if (gg.rsmod.plugins.content.items.osrs.TwinflameStaff.suppliesRune(p, rune)) return true
        val weapon: Item = p.equipment[3] ?: return false
        val staff: MagicStaves = MagicStaves.values().firstOrNull { rune == it.runeId } ?: return false
        staff.staves.forEach {
            if (weapon.id == it) {
                return true
            }
        }
        return false
    }

    /** Rune ids that [p]'s equipped staff or tome supplies without limit. */
    fun suppliesRune(
        p: Player,
        rune: Int,
    ): Boolean = usingStaff(p, rune)

    /** The runes [items] cost [p] through the shared [RunePayment] (inventory + carried rune pouch), `null` when unaffordable. */
    fun runePlan(
        p: Player,
        items: List<Item>,
    ): Map<Int, Int>? {
        val required = items.filter { it.id in RunePouch.RUNES }.groupBy { it.id }.mapValues { (_, stacks) -> stacks.sumOf { it.amount } }
        // Fist of Guthix: only the elemental and catalytic runes of the match can be carried in there; each stands for any rune of its kind.
        if (gg.rsmod.plugins.content.activity.fist_of_guthix.FistOfGuthix.isPlaying(p)) {
            return gg.rsmod.plugins.content.activity.fist_of_guthix.FistOfGuthix.runeCost(
                required, free = { rune -> usingStaff(p, rune) },
                elemental = p.inventory.getItemCount(gg.rsmod.plugins.content.activity.fist_of_guthix.FistOfGuthix.ELEMENTAL_RUNE), catalytic = p.inventory.getItemCount(gg.rsmod.plugins.content.activity.fist_of_guthix.FistOfGuthix.CATALYTIC_RUNE),
            )
        }
        return RunePayment.plan(
            required,
            available = { rune -> p.inventory.getItemCount(rune) + RunePouch.carried(p, rune) + gg.rsmod.plugins.content.items.osrs.BryophytasStaff.available(p, rune) },
            free = { rune -> usingStaff(p, rune) },
        )
    }

    fun canCast(
        p: Player,
        lvl: Int,
        items: List<Item>,
        /** The spell's unique id; lets a Blighted sack replace the runes (`BlightedSacks`). -1 = no sack applies. */
        spellId: Int = -1,
    ): Boolean {
        val problem = castProblem(p, lvl, items, spellId)
        if (problem == null) {
            // FONTEIN-RUNES: no XP for a spell cast at the Fountain of Rune - marked here because alchemy/enchanting give their XP
            // before removeRunes runs.
            if (gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.inRange(p.tile)) gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.markCast(p)
            return true
        }
        // Debug toolkit: every refused cast with the spell and the reason.
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) { "cast refused ${p.username} spell=$spellId level=$lvl: $problem" }
        p.message(problem)
        return false
    }

    /** Why [p] cannot cast a spell right now (level, runes, staff items), or `null` when it can. Sends nothing. */
    fun castProblem(
        p: Player,
        lvl: Int,
        items: List<Item>,
        spellId: Int = -1,
    ): String? {
        // DUELARENA-CONTROLE/01 (Near-Reality MagicSpell.canUse): an activity without magic forbids every spell, not only the attack spells.
        gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refusal(p, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.SPELL)?.let { return it }
        gg.rsmod.plugins.content.activity.fist_of_guthix.FistOfGuthix.spellRefusal(p, getMetadata(spellId))?.let { return it }
        // Audit S-02: a spell of another spellbook (sent by a modified client through spell-on-player/npc/item) is refused.
        val book = getMetadata(spellId)?.let { spellbookOf(it.interfaceId) }
        if (book != null && !p.hasSpellbook(book)) {
            return WRONG_SPELLBOOK
        }
        // PROJECT48 ONTGR: a spell that OSRS unlocks with a quest (see PROJECT48-notities, ONTGR of the quest rows).
        QUEST_SPELLS[spellId]?.let { quest ->
            if (!gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(p, quest)) return "You need to complete $quest to cast this spell."
        }
        if (p.skills.getCurrentLevel(Skills.MAGIC) < lvl) {
            return "Your Magic level is not high enough for this spell."
        }
        // FONTEIN-RUNES: "unlimited runes when casting a spell within its line-of-sight" (OSRS Wiki 'Fountain of Rune').
        if (p.getVarbit(INF_RUNES_VARBIT) == 0 && !gg.rsmod.plugins.content.items.osrs.BlightedSacks.usable(p, spellId) &&
            !gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.inRange(p.tile)
        ) {
            if (runePlan(p, items) == null) {
                gg.rsmod.plugins.content.items.osrs.BlightedSacks.safeZoneRefusal(p, spellId)?.let { return it }
                val missing =
                    items.firstOrNull { item ->
                        item.id in RunePouch.RUNES && !usingStaff(p, item.id) &&
                            p.inventory.getItemCount(item.id) + RunePouch.carried(p, item.id) + gg.rsmod.plugins.content.items.osrs.BryophytasStaff.available(p, item.id) +
                            RunePayment.COMBINATIONS.filter { it.second == item.id || it.third == item.id }
                                .sumOf { p.inventory.getItemCount(it.first) + RunePouch.carried(p, it.first) } < item.amount
                    } ?: items.first { it.id in RunePouch.RUNES }
                return "You do not have enough ${missing.getDef(p.world.definitions).name.lowercase()}s to cast this spell."
            }
            for (item in items) {
                if (item.id in RunePouch.RUNES || usingStaff(p, item.id)) {
                    continue
                }
                // OSRS-ONTBREKEND-2012/11: Iban's staff (o) (demonic staff kit) counts as Iban's staff.
                if (item.id in STAFF_ITEMS && gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.ornamentsOf(item.id).any { p.equipment.contains(it) }) {
                    continue
                }
                if (p.inventory.getItemCount(item.id) < item.amount &&
                    p.equipment.getItemCount(item.id) < item.amount
                ) {
                    return "You do not have enough ${item.getDef(p.world.definitions).name.lowercase()}s to cast this spell."
                }
            }
        }
        return null
    }

    fun removeRunes(
        p: Player,
        items: List<Item>,
        spellId: Int,
    ) {
        if (p.getVarbit(INF_RUNES_VARBIT) == 0) {
            // FONTEIN-RUNES: at the Fountain of Rune the runes (and a Blighted sack) are not used; other items a spell takes still are.
            val fountain = gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.inRange(p.tile)
            if (fountain) gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.markCast(p)
            // Staff of the dead family: a combat spell uses no runes 1 time in 7 (StaffOfTheDead).
            // Kodai wand: 15 % for offensive spells (KodaiWand).
            val savedByStaff =
                !fountain && getMetadata(spellId)?.spellType == SpellType.COMBAT_SPELL_TYPE &&
                    (gg.rsmod.plugins.content.items.osrs.StaffOfTheDead.savesRunes(p) || gg.rsmod.plugins.content.items.osrs.KodaiWand.savesRunes(p))
            // Fist of Guthix battle and combat robes: now and then the robes supply the catalytic runes of a combat spell.
            val robes = if (fountain || getMetadata(spellId)?.spellType != SpellType.COMBAT_SPELL_TYPE) emptySet() else gg.rsmod.plugins.content.activity.fist_of_guthix.FogRobes.suppliedRunes(p)
            // PROJECT48 S15 Meticulous Mage: "a 50% chance of saving runes or staff charges when using Magic". Only the RUNES (and the
            // Blighted sack that stands in for them) are saved: the other things a spell uses up (an orb, bones, the item to enchant ...)
            // are still taken below, or the spell would make its product from nothing.
            val savedBySigil = !savedByStaff && gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.savesRunes(p)
            // A usable Blighted sack is used up instead of the runes ("It is consumed upon cast").
            if (!savedByStaff && (savedBySigil || fountain || !gg.rsmod.plugins.content.items.osrs.BlightedSacks.consume(p, spellId))) {
                // Runes: staves/tomes, then combination runes, then the rest, from the inventory and then the rune pouch (RunePayment).
                (if (savedBySigil || fountain) null else runePlan(p, items))?.forEach { (rune, cost) ->
                    if (rune in robes) return@forEach
                    val amount = cost - gg.rsmod.plugins.content.items.osrs.BryophytasStaff.take(p, rune, cost) // the runes inside a worn Bryophyta's staff first
                    val fromInventory = minOf(amount, p.inventory.getItemCount(rune))
                    if (fromInventory > 0) p.inventory.remove(rune, fromInventory)
                    if (amount > fromInventory) RunePouch.take(p, rune, amount - fromInventory)
                }
                for (item in items) {
                    /*
                     * Do not remove staff item requirements.
                     */
                    if (item.id in STAFF_ITEMS || item.id in RunePouch.RUNES) {
                        continue
                    }
                    if (usingStaff(p, item.id)) {
                        continue
                    }
                    p.inventory.remove(item)
                }
            }

            // Play the sound associated with the spell. Combat spells are voiced by MagicCombatStrategy (SpellSounds cast + impact);
            // playing the metadata sound here too doubled them (god spells: 1655 on cast and again on impact) and sent id -1.
            val spellMetadata = getMetadata(spellId)
            if (spellMetadata != null && spellMetadata.sound > 0 && spellMetadata.spellType != SpellType.COMBAT_SPELL_TYPE) {
                p.playSound(spellMetadata.sound)
            }
        }
        SpellbookSwap.onSpellCast(p, spellId)
    }

    fun isLoaded(): Boolean = metadata.isNotEmpty()

    const val WRONG_SPELLBOOK = "You can't cast that spell from your current spellbook."

    /** The spellbook whose interface is [interfaceId] (192 standard, 193 Ancient Magicks, 430 Lunar), or null for any other interface. */
    fun spellbookOf(interfaceId: Int): Spellbook? =
        when (interfaceId) {
            192 -> Spellbook.STANDARD
            193 -> Spellbook.ANCIENT
            430 -> Spellbook.LUNAR
            else -> null
        }

    fun loadSpellRequirements() {
        for (spell in SpellbookData.values()) {
            val spellMetadata =
                SpellMetadata(
                    interfaceId = spell.interfaceId,
                    component = spell.component,
                    sprite = spell.uniqueId,
                    spellType = spell.spellType,
                    name = spell.spellName,
                    lvl = spell.level,
                    runes = spell.runes,
                    sound = spell.sound, // Load the sound ID
                    hitSound = spell.hitSound, // load hitsound
                )
            metadata[spellMetadata.sprite] = spellMetadata
        }
    }

    /** The spell button [on_magic_spell_button] binds for [name]: the standard book first when a name exists in several books
     * (e.g. "Trollheim Teleport"). Conformance bots press exactly this button. */
    fun metadataByName(name: String): SpellMetadata? {
        if (!isLoaded()) loadSpellRequirements()
        return metadata.values.filter { it.name == name }.minByOrNull { it.interfaceId }
    }

    fun KotlinPlugin.on_magic_spell_button(
        name: String,
        plugin: Plugin.(SpellMetadata) -> Unit,
    ) {
        if (!isLoaded()) {
            loadSpellRequirements()
        }

        val spell = metadataByName(name) ?: error("No spell named '$name'")

        on_button(spell.interfaceId, spell.component) {
            plugin(this, spell)
        }
    }
}
