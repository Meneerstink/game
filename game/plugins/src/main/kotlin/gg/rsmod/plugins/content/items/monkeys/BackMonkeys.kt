package gg.rsmod.plugins.content.items.monkeys

import java.io.File

/**
 * AAPJES-2912 (owner 2026-12-29: "alle 6 de osrs aapjes ! zsm zo hoogst mogelijke kwaliteit"): the six monkeys of Monkey Madness II that ride on one's back, in the
 * order of their OSRS ids (24862-24867). Their local ids come from the import's own table, `data/cfg/monkeys.tsv` (item<TAB>name).
 */
object BackMonkeys {
    const val TABLE = "./data/cfg/monkeys.tsv"

    class Monkey(val item: Int, val name: String)

    fun parse(lines: List<String>): List<Monkey> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.map { Monkey(it[0].trim().toInt(), it[1].trim()) }

    val ALL: List<Monkey> by lazy { File(TABLE).takeIf { it.isFile }?.let { parse(it.readLines()) }.orEmpty() }

    fun of(item: Int): Monkey? = ALL.firstOrNull { it.item == item }

    /** What the monkey on [item] can turn into: the five others. */
    fun others(item: Int): List<Monkey> = ALL.filter { it.item != item }
}
