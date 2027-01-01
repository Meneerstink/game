package gg.rsmod.plugins.content.npcs

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import gg.rsmod.plugins.api.cfg.FacialExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileReader

/** Guard over the whole generated transcript-dialogue table (every npc row, every node). */
class TranscriptDialogueTests {
    private val file = listOf(File(TranscriptDialogue.PATH), File("../../data/cfg/npcs/transcript-dialogue.json"), File("../data/cfg/npcs/transcript-dialogue.json"))
        .first { it.exists() }

    private val root: JsonObject = FileReader(file).use { JsonParser().parse(it).asJsonObject }

    @Test
    fun `the table covers the talkable npcs and every row names its wiki source`() {
        assertTrue("only ${root.size()} rows", root.size() > 1000)
        root.entrySet().forEach { (id, row) ->
            assertTrue("$id has no source", row.asJsonObject["src"].asString.contains("wiki"))
        }
    }

    @Test
    fun `the census npcs that answered with one greeting now hold their wiki conversation`() {
        // VOID-KNIGHT-PRAAT-1812 deel 3 (tools/npc-dialogue fetch_missing.py + merge_missing.py): H.A.M. guards, Kelvin (Fight Arena),
        // Finlay + Cadmus, the chompy ogres, the Wall guard and the camp dwellers.
        val ids = listOf(260, 1710, 1711, 1712, 1814, 1815, 1816, 1817, 1818, 2063, 2064, 2065, 4900, 4901, 13696)
        ids.forEach { id ->
            val row = root["$id"]?.asJsonObject
            assertTrue("$id has no conversation", row != null && row["nodes"].asJsonArray.size() > 0)
        }
        val ham = root["1711"].asJsonObject["nodes"].toString()
        assertTrue("H.A.M. Guard keeps its options", ham.contains("What are all you people doing here?"))
    }

    @Test
    fun `the beacon keepers talk`() {
        // SPELER-20261228-20 (owner: "waldo geen gepraat npc"): Waldo, Brother Fintan and Stubthumb stand in the world; what they say about the beacons is
        // left out, as All Fired Up is not here.
        for (id in listOf(8048, 8049, 8069, 8052, 8053, 8071, 8054, 8055, 8056, 8072)) {
            val nodes = root["$id"]!!.asJsonObject["nodes"].toString()
            assertTrue("$id", nodes.contains("How's it going?") && !nodes.contains("five logs"))
        }
    }

    @Test
    fun `no conversation is only the numbers of its variants`() {
        // NPC-PRATEN-FOUT-8 (25-12): 86 npcs (Canifis, Jatizso, Mos Le'Harmless, the goblin temple) answered "Dialogue 1", "Dialogue 2" ...
        val number = Regex("(Dialogue|Conversation) \\d+")
        val broken = root.entrySet().filter { (_, row) ->
            row.asJsonObject["nodes"].asJsonArray.any { n -> n.asJsonObject["x"]?.asString?.let { number.matches(it) } == true }
        }
        assertTrue("only numbers: ${broken.map { it.key }}", broken.isEmpty())
        val boris = root["6026"].asJsonObject["nodes"].asJsonArray.single().asJsonObject
        assertTrue("ten lines, one at random", boris["t"].asString == "rnd" && boris["o"].asJsonArray.size() == 10)
    }

    @Test
    fun `every node is well formed, every expression exists and every exchange takes something`() {
        val problems = ArrayList<String>()
        val expressions = FacialExpression.values().map { it.name }.toSet()
        fun walk(id: String, nodes: JsonArray) {
            nodes.forEach { el ->
                val n = el.asJsonObject
                when (n["t"].asString) {
                    "npc", "player", "other" -> {
                        if (n["x"].asString.isBlank()) problems += "$id empty line"
                        if (n["e"].asString !in expressions) problems += "$id bad expression ${n["e"]}"
                    }
                    "msg" -> if (n["x"].asString.isBlank()) problems += "$id empty message"
                    "opt" -> {
                        val o = n.getAsJsonArray("o")
                        if (o.size() !in 1..5) problems += "$id ${o.size()} options"
                        o.forEach { c -> if (c.asJsonArray[0].asString.isBlank()) problems += "$id blank option"; walk(id, c.asJsonArray[1].asJsonArray) }
                    }
                    "rnd" -> n.getAsJsonArray("o").forEach { walk(id, it.asJsonArray) }
                    "cond" -> n.getAsJsonArray("b").forEach { walk(id, it.asJsonArray[2].asJsonArray) }
                    "trade" -> if (n.getAsJsonArray("rm").size() == 0) problems += "$id free hand-out"
                    "open", "go" -> Unit
                    else -> problems += "$id unknown node ${n["t"]}"
                }
            }
        }
        root.entrySet().forEach { (id, row) -> walk(id, row.asJsonObject.getAsJsonArray("nodes")) }
        assertTrue(problems.take(20).joinToString("\n"), problems.isEmpty())
    }

    /** K02 2026-10-29: Lil' Sot said Lil' Zik's lines, the Penance pet showed another npc's head, Greatish guardian had dead options. */
    @Test
    fun `every pet form talks with its own head and every option of a pet leads somewhere`() {
        val pets = listOf(File("../../data/cfg/pets/pets.tsv"), File("../data/cfg/pets/pets.tsv"), File("data/cfg/pets/pets.tsv")).first { it.exists() }
        val forms = pets.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.associate { it[3] to it[1] }
        val problems = ArrayList<String>()
        fun walk(form: String, nodes: JsonArray) {
            nodes.forEach { el ->
                val n = el.asJsonObject
                when (n["t"].asString) {
                    "other" -> if (n["s"].asString !in PET_SIDE_SPEAKERS) problems += "$form speaks as another npc: ${n["s"].asString}"
                    "go" -> if (n["to"].asString == "above") problems += "$form has an unresolved 'same as above'"
                    "opt" -> n.getAsJsonArray("o").forEach { c ->
                        val body = c.asJsonArray[1].asJsonArray
                        if (body.size() == 0) problems += "$form option '${c.asJsonArray[0].asString}' does nothing"
                        walk(form, body)
                    }
                    "rnd" -> n.getAsJsonArray("o").forEach { walk(form, it.asJsonArray) }
                    "cond" -> n.getAsJsonArray("b").forEach { walk(form, it.asJsonArray[2].asJsonArray) }
                }
            }
        }
        forms.forEach { (npc, form) ->
            val row = root[npc]?.asJsonObject
            if (row == null) problems += "$form ($npc) has no conversation" else walk(form, row.getAsJsonArray("nodes"))
        }
        assertTrue(problems.take(30).joinToString("\n"), problems.isEmpty())
    }

    private companion object {
        /** Real second speakers on the OSRS Wiki pet pages: Ikkle Hydra's four heads, Scurry's rats, the voice in Butch's talk. */
        val PET_SIDE_SPEAKERS = setOf("Right-most head", "Left-most head", "2nd head from the left", "Central head", "Chewy", "Nibbles", "Mysterious Voice")
    }

    @Test
    fun `the open spots of a transcript are filled in for the player who talks`() {
        // SPELER-20261227-1 (owner 27-12): Wisp said "You can trust me, [player name]."
        fun him(text: String) = TranscriptWords.fill(text, "Anudd", female = false)
        fun her(text: String) = TranscriptWords.fill(text, "Anudd", female = true)
        assertEquals("You can trust me, Anudd.", him("You can trust me, [player name]."))
        assertEquals("Good day to you, sir.", him("Good day to you, [sir/madam]."))
        assertEquals("Good day to you, madam.", her("Good day to you, [sir/madam]."))
        assertEquals("Keep yer voice down lad", him("Keep yer voice down [lass/lad]"))
        assertEquals("little city woman?", her("little city [man/woman/person]?"))
        assertEquals("She says she's looking for her quest!", her("[He/She] says [he's/she's] looking for [his/her] quest!"))
        assertEquals("You want help, JalYt-Ket-Anudd?", him("You want help, [Title]-[Caste]-Player?"))
        assertEquals("you're in sector one,", him("you're in sector [one/two/three/four/five/six],"))
        assertEquals("Are you not JalYt-Ket?", him("Are you not [Title]-[Caste]?"))
        assertEquals("a real menu line stays", "[Previous options]", him("[Previous options]"))
    }

    @Test
    fun `no conversation still names a player or a form of address between brackets`() {
        val left = ArrayList<String>()
        val address = Regex("(?i)\\[[^\\]]*(player name|fremennik name|sir|madam|lad|lass|lady|woman|girl|sister|she|her)\\b[^\\]]*]")
        fun walk(id: String, el: com.google.gson.JsonElement) {
            when {
                el.isJsonArray -> el.asJsonArray.forEach { walk(id, it) }
                el.isJsonObject -> el.asJsonObject.entrySet().forEach { walk(id, it.value) }
                el.isJsonPrimitive && el.asJsonPrimitive.isString ->
                    listOf(true, false).map { TranscriptWords.fill(el.asString, "Anudd", it) }.filter { address.containsMatchIn(it) }.forEach { left += "$id $it" }
            }
        }
        root.entrySet().forEach { (id, row) -> walk(id, row.asJsonObject["nodes"]) }
        assertTrue(left.distinct().take(20).joinToString("\n"), left.all { "Fight Pits champion" in it })
    }

    @Test
    fun `no npc reads the notes of the wiki editors aloud`() {
        // NPC-REGIETEKST-0101: Dr Harlow said "(If the player has a beer in backpack:)", Beefy Bill offered "{{tact|opens=Beefy Bill's Supplies}}" and
        // the shopkeepers "[Leave]"; what belonged under such a line was lost. 148 npcs had one.
        val note = Regex("(?i)\\{\\{|}}|^\\((if|before|after|dialogue|conversation|end of|same as|with|without|only|otherwise|continues)\\b|^\\(.*\\b(opens?|dialogues?:?)\\.?\\)$|^\\[leave]$|task system")
        val left = ArrayList<String>()
        fun walk(id: String, nodes: JsonArray) {
            nodes.forEach { el ->
                val n = el.asJsonObject
                n["x"]?.asString?.let { if (n["t"].asString != "open" && note.containsMatchIn(it)) left += "$id $it" }
                n["b"]?.asJsonArray?.forEach { walk(id, it.asJsonArray[2].asJsonArray) }
                n["o"]?.asJsonArray?.forEach { c ->
                    if (n["t"].asString == "opt") {
                        if (note.containsMatchIn(c.asJsonArray[0].asString)) left += "$id option ${c.asJsonArray[0].asString}"
                        walk(id, c.asJsonArray[1].asJsonArray)
                    } else {
                        walk(id, c.asJsonArray)
                    }
                }
            }
        }
        root.entrySet().forEach { (id, row) -> walk(id, row.asJsonObject["nodes"].asJsonArray) }
        assertTrue("${left.size}: " + left.take(25).joinToString("\n"), left.isEmpty())
        val harlow = root["756"].asJsonObject["nodes"].toString()
        assertTrue("Dr Harlow takes the beer", harlow.contains("lacks_item:1917") && harlow.contains("has_item:1917") && harlow.contains("Cheersh, matey."))
        assertTrue("Beefy Bill opens his shop", root["246"].asJsonObject["nodes"].toString().contains("\"t\":\"open\""))
    }
}
