package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.ext.getBonus
import gg.rsmod.plugins.api.ext.hasWeaponType

/**
 * OSRS Wiki "Ranged" and "Ammunition": a monster has three ranged defence bonuses and the weapon decides which one counts - thrown weapons
 * and the blowpipe are light, bows are standard, crossbows, ballistae, chinchompas and cannonballs are heavy; a salamander rolls against the
 * average of the three (weirdgloop/osrs-dps-calc PlayerVsNPCCalc: trunc((light + standard + heavy) / 3)). Players have only one.
 *
 * [BonusSlot.DEFENCE_RANGED] holds the standard bonus. [TYPES] (name|standard|light|heavy, wiki DPS calculator cdn/json/monsters.json,
 * 31-12-2026) lists the monsters whose three bonuses differ; a row counts only while the npc really has that standard bonus, so a monster
 * with its own numbers here (667 revenants, tormented demons) keeps one bonus for all three.
 */
object RangedDefenceTypes {
    enum class Type { LIGHT, STANDARD, HEAVY, MIXED }

    /** Name + standard bonus -> light to heavy. */
    private val BY_NAME: Map<Pair<String, Int>, Pair<Int, Int>> by lazy {
        TYPES.trimIndent().lines().associate { line ->
            val (name, standard, light, heavy) = line.split('|')
            (name to standard.toInt()) to (light.toInt() to heavy.toInt())
        }
    }

    fun typeOf(attacker: Pawn): Type =
        when {
            attacker !is Player -> Type.STANDARD
            attacker.hasWeaponType(WeaponType.CROSSBOW, WeaponType.CHINCHOMPA) -> Type.HEAVY
            attacker.hasWeaponType(WeaponType.THROWN, WeaponType.THROWN_EXTRA) -> Type.LIGHT
            attacker.hasWeaponType(WeaponType.SALAMANDER) -> Type.MIXED
            else -> Type.STANDARD
        }

    fun bonus(
        target: Npc,
        type: Type,
    ): Int = bonus(target.def.name, target.getBonus(BonusSlot.DEFENCE_RANGED), type)

    fun bonus(
        name: String,
        standard: Int,
        type: Type,
    ): Int {
        if (type == Type.STANDARD) return standard
        val (light, heavy) = BY_NAME[name.trim().lowercase() to standard] ?: return standard
        return when (type) {
            Type.LIGHT -> light
            Type.HEAVY -> heavy
            else -> (light + standard + heavy) / 3
        }
    }

    private const val TYPES = """
        aberrant spectre|-15|15|15
        abhorrent spectre|-30|30|30
        abyssal guardian|70|0|0
        abyssal leech|10|0|0
        abyssal portal|140|140|110
        abyssal walker|75|0|0
        adamant dragon|95|95|65
        agrith-na-na|100|100|60
        albatross|25|20|10
        ancient custodian|5|-10|60
        ancient wyvern|120|120|90
        archive guardian|115|50|50
        archive guardian|120|55|50
        armoured kraken|125|175|125
        assassin|20|60|30
        aviansie|0|-20|0
        ba-ba|200|200|120
        baby black dragon|30|30|5
        baby blue dragon|30|30|5
        baby red dragon|30|30|10
        balance elemental|0|5|-40
        basilisk knight|20|20|-15
        black dragon|50|50|10
        bloody jack|33|21|40
        blue dragon|50|50|10
        boatswain bill teak|33|21|40
        bork|50|80|5
        bronze dragon|90|90|10
        brutal black dragon|50|50|10
        brutal blue dragon|50|50|10
        brutal green dragon|50|50|10
        brutal red dragon|50|50|10
        bull shark|20|100|40
        butterfly ray|50|50|20
        captain jack|33|21|40
        captain ruban acer|33|21|40
        chaos fanatic|50|80|80
        chasm crawler|20|40|40
        chuck up|120|200|200
        commander zilyana|100|100|75
        corporeal beast|230|230|100
        corpse|80|-20|80
        demonic brutus|418|460|110
        deviant spectre|85|85|20
        dolphin|15|15|0
        drake|100|100|0
        dreadnoth the jellied|80|100|80
        drink troll queen|50|100|100
        eagle ray|50|50|20
        elder custodian stalker|5|30|-10
        elite black knight|135|140|60
        elite dark mage|0|5|10
        elite dark ranger|5|10|15
        elite dark warrior|30|40|15
        experiment no.2|25|55|55
        ezekiel|370|445|320
        ferocious barbarian spirit|30|72|72
        flambeed|30|50|50
        frigatebird|30|30|10
        frost dragon|50|70|30
        gargoyle|20|20|-20
        giant lobster|50|70|70
        giant rock crab|250|250|80
        giant scarab|103|149|149
        glod|80|100|100
        great white shark|20|100|40
        green dragon|50|50|10
        guardian drake|150|150|0
        hammerhead shark|20|100|40
        iron dragon|90|90|10
        jelly|18|-45|-50
        juvenile custodian stalker|5|-10|30
        kalphite guardian|30|50|50
        kalphite soldier|30|50|50
        king black dragon|70|70|40
        lava dragon|70|70|20
        lizardman|0|-10|0
        lizardman brute|0|-10|0
        lizardman shaman|0|-10|0
        long-tailed wyvern|120|120|70
        lucius|80|80|60
        mad angel|155|175|135
        mad angel|185|205|165
        maggot king|158|232|43
        manta ray|50|50|20
        mature custodian stalker|5|-10|30
        mercenary axeman|70|90|30
        mercenary mage|10|5|15
        metzli, teokan of ranul|20|20|10
        mister u.|33|21|40
        mithril dragon|90|90|20
        moia|120|60|140
        mountain troll|40|200|200
        mutated tortoise|60|60|0
        mute jack|33|21|40
        narwhal|65|65|40
        nex|190|190|150
        oaky doak|33|21|40
        obelisk|20|60|60
        ocellus|110|100|80
        ocellus|135|50|50
        old jack|33|21|40
        orca|60|150|40
        osprey|30|30|10
        pygmy kraken|75|120|60
        red dragon|50|50|10
        revenant cyclops|135|135|95
        revenant dark beast|158|158|118
        revenant dragon|197|197|157
        revenant hellhound|140|110|140
        revenant hobgoblin|50|50|20
        revenant knight|190|190|150
        revenant ork|148|148|118
        rock|200|200|180
        rock lobster|150|150|90
        rune dragon|95|95|50
        shadow wyrm|0|20|20
        skeletal mystic|115|115|75
        spawn of sarachnis|150|150|20
        spined kraken|75|120|60
        spitting wyvern|70|120|120
        steel dragon|90|90|10
        stingray|50|50|20
        strange creature|5|-10|30
        suqah|30|50|50
        taloned wyvern|70|120|120
        tern|30|30|10
        the leviathan|50|50|25
        the smorks|150|80|80
        thrower troll|120|200|200
        tiger shark|20|100|40
        tormented demon|150|140|90
        troll general|120|200|200
        undead binder|90|30|20
        vampyre kraken|75|120|60
        vasa nistirio|40|40|30
        veiled kraken|325|325|0
        vespula|60|20|60
        void augmenter|50|0|50
        warped terrorbird|62|20|62
        warped tortoise|60|60|20
        waterfiend|100|100|20
        white knight|74|74|54
        white knight|85|85|65
        wyrm|20|20|10
        xarth|230|125|155
        yama|220|333|333
        yama|297|449|449
        """
}
