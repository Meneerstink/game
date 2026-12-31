package gg.rsmod.plugins.content.objs.looks

// GEMAAKT door work/snel-3112/R2/maak.py (SNELPLAN blok R2, 31-12): niet met de hand bijwerken zonder de bron erbij.
/**
 * Look, search, read and inspect options of scenery that had no answer at all. Every line is the game text of its source (named above the
 * entry): an OSRS quest transcript or wiki page, or a donor server. A line starts with its kind: `m:` chat message, `b:` message box,
 * `p:` said by the player in a dialogue, `o:` overhead text.
 */
object LookTexts {
    class Entry(val option: String, val ids: IntArray, val lines: List<String>, val oneOf: Boolean = false)

    val texts: List<Entry> =
        listOf(
            // OSRS Wiki, Fairy workbench
            Entry("search", intArrayOf(16212, 16213, 16214, 16215), listOf("m:You don't find anything useful, just some glass from a broken vial.")),
            // OSRS Wiki, Transcript:A rock (Searching the rock)
            Entry("search", intArrayOf(4883), listOf("b:The rock appears to move slightly as you touch it... It's a trap! You don't see any way to disarm it: maybe you can find a way to cross over it...")),
            // RS Wiki, Transcript:Banana Tree
            Entry("search", intArrayOf(21550), listOf("m:There are no bananas left on the tree.")),
            // OSRS Wiki, Transcript:Between a Rock... (Searching the mine carts)
            Entry("search", intArrayOf(4974, 6045, 17966, 17967, 17968, 17969, 18119), listOf("m:You search the cart but find nothing.")),
            // OSRS Wiki, Transcript:Zogre Flesh Eaters (Search the stand again)
            Entry("search", intArrayOf(6897), listOf("b:You search the plinth...", "m:You find nothing in particular.")),
            // OSRS Wiki, Transcript:Zogre Flesh Eaters (Search Broken Lecturn)
            Entry("search", intArrayOf(6846), listOf("m:You search the broken down lectern.")),
            // OSRS Wiki, Transcript:Zogre Flesh Eaters (Search Ogre Coffin)
            Entry("search", intArrayOf(6843, 6844, 6845), listOf("b:You search the coffin and find a small geometrically shaped hole in the side. It looks as if this hole was made with a considerable amount of force, maybe the thing which made the hole is still inside?")),
            // OSRS Wiki, Transcript:Legends' Quest (Searching the marked wall)
            Entry("search", intArrayOf(2927), listOf("m:You search the wall.", "b:You find five slightly round depressions and some strange markings. There is a lot of dirt and mould growing over the markings, but you clear it out. It looks like some kind of message - would you like to try and read it?")),
            // OSRS Wiki, Transcript:Legends' Quest (Searching the winch)
            Entry("search", intArrayOf(2934), listOf("m:You see nothing special about this...", "m:Perhaps with a rope, it might be a bit more functional.")),
            // OSRS Wiki, Transcript:Shilo Village (Search Loose rocks)
            Entry("search", intArrayOf(2222), listOf("m:You notice nothing significant about this.")),
            // OSRS Wiki, Transcript:Demon Slayer (Searching the drain outside the quest)
            Entry("search", intArrayOf(17423, 17424, 31759), listOf("m:Nothing interesting seems to have been dropped down here today.")),
            // OSRS Wiki, Transcript:Waterfall Quest (Searching Glarial's Tomb)
            Entry("search", intArrayOf(33066), listOf("m:You search the tomb but find nothing.")),
            // OSRS Wiki, Transcript:Witch's House (Attempting to search the music stand)
            Entry("search", intArrayOf(24728, 24883), listOf("m:You can't see anything of interest on the stand.")),
            // OSRS Wiki, Transcript:Darkness of Hallowvale (Searching the broken rune case again)
            Entry("search", intArrayOf(18052), listOf("m:You search the rune case, but it appears to be empty.")),
            // OSRS Wiki, Transcript:Darkness of Hallowvale (Inspecting the vampyre statue)
            Entry("search", intArrayOf(18045, 18046, 18127), listOf("b:The statue seems to depict some sort of female vampyre. Her hands are lifted up in the air as if they're holding something invisible. Closer inspection shows that the hands are smoother than other parts of the statue.")),
            // OSRS Wiki, Transcript:Recipe for Disaster/Freeing Sir Amik Varze (Searching the vanilla plant)
            Entry("search", intArrayOf(12239), listOf("m:You search through the leaves of the vanilla plant.")),
            // OSRS Wiki, Transcript:Mourning's End Part II (Searching the slaves and some of the slaves)
            Entry("search", intArrayOf(9766, 9767), listOf("b:The man died with nothing.")),
            // OSRS Wiki, Transcript:Mourning's End Part II (Searching the slaves and some of the slaves)
            Entry("search", intArrayOf(46491), listOf("b:The man died with nothing.")),
            // OSRS Wiki, Transcript:Mourning's End Part II (Searching the crystal)
            Entry("search", intArrayOf(9750, 9751), listOf("b:There are many blackened crystal shards here. They are firmly attached. You'll need something suitable to chip one off.")),
            // OSRS Wiki, Transcript:Heroes' Quest (Investigating the rockslide on White Wolf Mountain)
            Entry("search", intArrayOf(56885, 56886), listOf("m:These rocks contain nothing interesting. They are just in the way.")),
            // OSRS Wiki, Transcript:Fishing Contest (Searching the wall pipe)
            Entry("search", intArrayOf(41), listOf("p:Ewww - it's a smelly sewage pipe.")),
            // OSRS Wiki, Spice stall
            Entry("search", intArrayOf(20348), listOf("m:Nothing interesting happens.")),
            // donor 2009scape VarrockInteractionListener.kt
            Entry("search", intArrayOf(23055), listOf("b:You search the cart but are surprised to find very little there. It's a little odd for a travelling trader not to have anything to trade.")),
            // donor 2009scape TouristTrapPlugin.java
            Entry("search", intArrayOf(2673, 2674), listOf("b:You see what looks like a mining compound. There seems to be people mining rocks. They look as if they're chained to the rocks and they're being watched over by the guards. It's not a very happy place.")),
            // donor 2009scape TouristTrapPlugin.java
            Entry("search", intArrayOf(2685, 2686), listOf("b:It looks as if this is where very difficult prisoners are sent as a punishment.")),
            // donor 2009scape TouristTrapPlugin.java
            Entry("search", intArrayOf(2687, 2688), listOf("b:These wrought iron gates look like they're designed to keep people out. It looks like you'll need a key to get past these.")),
            // OSRS Wiki, Transcript:Shilo Village (Look-at Ancient gallows)
            Entry("look-at", intArrayOf(2224), listOf("b:You take a look at the gallows. It's pretty eerie looking.")),
            // OSRS Wiki, Transcript:Darkness of Hallowvale (Looking at the fireplace across from the portrait)
            Entry("look-at", intArrayOf(18039), listOf("b:This fireplace looks pretty old. It certainly hasn't been dusted recently. You see a loose tile and some scratch marks where a sharp instrument has been used.")),
            // OSRS Wiki, Transcript:Darkness of Hallowvale (Inspecting the portrait)
            Entry("look-at", intArrayOf(18042, 18043, 18044, 18126), listOf("b:This painting is a little odd. It seems to depict the statue of a female vampyre holding a key.")),
            // donor Void NatureSpirit.kt
            Entry("look-at", intArrayOf(3517), listOf("m:It looks like a tree on a large rock with roots trailing down to the ground.")),
            // OSRS Wiki, Transcript:The Eyes of Glouphrie (Inspecting the machine panel)
            Entry("look-at", intArrayOf(17272), listOf("b:The panel shows a diagram of boxes stacked on top of each other. The stacks are split into seven columns, with each column being taller than the previous. Each column is also a different colour.", "b:From left to right, the colours are: red, orange, yellow, green, blue, indigo and violet.")),
            // OSRS Wiki, Transcript:Shilo Village (Look-at Mound of earth)
            Entry("look-at", intArrayOf(2217), listOf("b:It looks as if something is buried here.")),
            // OSRS Wiki, Transcript:Shilo Village (Look-at Smashed table)
            Entry("look-at", intArrayOf(2226), listOf("b:This table might be useful with some adjustment.")),
            // OSRS Wiki, Transcript:Shilo Village (Look-at Strange looking stone)
            Entry("look-at", intArrayOf(2221), listOf("b:This stone seems to have strange markings on it.")),
            // OSRS Wiki, Transcript:Shilo Village (Inspect Tomb dolmen)
            Entry("look-at", intArrayOf(2258), listOf("b:The dolmen is intricately decorated with the symbol of two crossed palm trees. It might be the family crest?")),
            // OSRS Wiki, Transcript:Shilo Village (Look-at Waterfall rocks)
            Entry("look-at", intArrayOf(2225), listOf("b:There is a huge cascading waterfall in front of you, the roar of the water is quite loud.")),
            // OSRS Wiki, Transcript:Legends' Quest (Looking at the carved rocks)
            Entry("look", intArrayOf(2928), listOf("b:It's meant to look like a stalagmite, but there's something unnatural about it. Looking carefully, you notice a strange carving on the rocky surface.")),
            // OSRS Wiki, Transcript:Legends' Quest (Looking at a Totem pole)
            Entry("look", intArrayOf(2144, 2936, 2937), listOf("b:This totem pole looks corrupted. You don't like to look at it for too long.")),
            // OSRS Wiki, Transcript:Legends' Quest (Looking at the water pool)
            Entry("look", intArrayOf(2942), listOf("b:A pretty babbling spring. The water bubbles with a strange effervescence.")),
            // OSRS Wiki, Tall Reeds
            Entry("look", intArrayOf(2944), listOf("m:These look like interesting plants, right next to the waters edge. They make the pool look really picturesque.")),
            // OSRS Wiki, Gnome landing light
            Entry("look", intArrayOf(5815, 5816, 5817, 5818, 5819, 5820, 5821, 5822, 5823), listOf("m:You fear the Gnome's wrath if you touch these!")),
            // OSRS Wiki, Transcript:One Small Favour (Looking at the Sculpture)
            Entry("look", intArrayOf(5808), listOf("m:It looks like a very well carved statue of a young girl.", "m:The expression is incredibly life-like.")),
            // OSRS Wiki, Transcript:The Tourist Trap (Looking at the footprints)
            Entry("look at", intArrayOf(18877, 18878, 18879, 18880, 18881, 18882, 18884, 18885, 18886, 18898, 18899, 18900), listOf("b:This looks like some disturbed sand. Footsteps seem to be heading off towards the South.")),
            // OSRS Wiki, Transcript:The Tourist Trap (Look at mine cart)
            Entry("look at", intArrayOf(2684), listOf("b:This cart is being unloaded into this section of the mine. Before being sent back to another section for another load.")),
            // donor 2009scape TouristTrapPlugin.java
            Entry("look at", intArrayOf(18888), listOf("b:This looks like a winch, it probably brings rocks up from underground.")),
            // OSRS Wiki, Transcript:The Tourist Trap (Look at winch bucket)
            Entry("look at", intArrayOf(18951), listOf("b:This looks like a lift of some sort. You see barrels of rocks being placed on the lift and they're hauled up to the surface.")),
            // OSRS Wiki, Transcript:The Tourist Trap (Look at wooden cart)
            Entry("look at", intArrayOf(2682, 18958, 18959), listOf("b:A sturdy looking cart for carrying barrels of rocks out of the mining camp.")),
            // donor 2009scape TouristTrapPlugin.java
            Entry("look in", intArrayOf(2681), listOf("b:This looks like an empty mining barrel. Slaves use this to load up the rocks and stones that they're mining.")),
            // donor 2009scape TouristTrapPlugin.java
            Entry("look-in", intArrayOf(2680), listOf("m:You search the full barrel... It's full of rocks.")),
            // OSRS Wiki, Transcript:A Soul's Bane (Look-inside dark holes)
            Entry("look-inside", intArrayOf(13891, 13892, 13893, 13894, 13895, 13896), listOf("o:Hello?", "o:What's going on?", "o:What on Gielinor?", "o:Ahhhh"), true),
            // OSRS Wiki, Transcript:Defender of Varrock (Looking over the balcony after finishing the cutscene)
            Entry("look-over", intArrayOf(39192, 39194, 39195, 39196), listOf("b:There doesn't seem to be a lot going on down there.")),
            // OSRS Wiki, Transcript:Observatory Quest (Inspecting the goblin stove)
            Entry("inspect", intArrayOf(25440, 25441, 25442), listOf("b:Just a plain stove. Nothing here.")),
            // OSRS Wiki, Transcript:Rum Deal (Inspecting trashed patches)
            Entry("inspect", intArrayOf(10103), listOf("m:The soil here is too poor to farm on.")),
            // OSRS Wiki, Transcript:Machinery (Investigating the machine)
            Entry("inspect", intArrayOf(72899, 72900, 72904), listOf("b:The machine seems to have a depression and various mechanisms. It looks dormant.")),
            // OSRS Wiki, Transcript:Eagles' Peak (When inspecting the opening)
            Entry("inspect", intArrayOf(11385), listOf("m:You peer down the tunnel for signs of the mysterious creature.", "p:Er...")),
            // OSRS Wiki, Transcript:Eagles' Peak (Inspecting an incorrect rock)
            Entry("inspect", intArrayOf(19969, 19970, 19971, 38885, 38902, 38903, 38904, 38905), listOf("m:Closer inspection reveals the rocks to be hard, grey and generally just rock-like.")),
            // OSRS Wiki, Transcript:Eagles' Peak (Inspecting the stone pedestal again)
            Entry("inspect", intArrayOf(19974), listOf("b:There is a clear patch in the layer of dust covering the top of the pedestal. It looks like something lay here recently, but you can't find any further clues as to where it may have gone.")),
            // OSRS Wiki, Broken machinery
            Entry("investigate", intArrayOf(71822), listOf("p:This machine doesn't look like it's in working order... I wonder if there's a fixed one, anywhere.")),
            // OSRS Wiki, Transcript:Heroes' Quest (Investigating the rockslide on White Wolf Mountain)
            Entry("investigate", intArrayOf(2634), listOf("m:These rocks contain nothing interesting. They are just in the way.")),
            // OSRS Wiki, Transcript:Shilo Village (Investigate Well stacked rocks)
            Entry("investigate", intArrayOf(2234), listOf("b:These rocks look like they have been stacked uniformly.")),
            // OSRS Wiki, Transcript:Mountain Daughter (Listening to the outer shining pools)
            Entry("listen-to", intArrayOf(5897), listOf("m:You think you can hear soft singing!", "m:The sound seems to be coming from the center of the pool.")),
            // OSRS Wiki, Transcript:Telescope (Observing heavenly bodies)
            Entry("observe", intArrayOf(7092), listOf("p:It's overcast. I can't see anything", "p:Hmm... are the stars really small, or are they just a long way off?", "p:One of those stars... has little stars moving around it... interesting...", "p:Oh no! A giant space-spider is eating the moon!", "p:Oh, it was just a spider crawling across the lens!", "p:My goodness... it's full of stars!"), true),
            // donor 2009scape ObservatoryQuestListeners.kt
            Entry("view", intArrayOf(25438, 25439), listOf("m:The telescope is broken.")),
            // donor 2009scape ObservatoryQuestListeners.kt
            Entry("view", intArrayOf(25401), listOf("o:Oooooh, bizarre!")),
            // OSRS Wiki, Transcript:Information (Checking the information board)
            Entry("check", intArrayOf(69144), listOf("b:There are no gang meetings listed at the moment.")),
            // donor Void CombatScroll.kt
            Entry("read", intArrayOf(24192), listOf("b:A Beginner's Guide to Killing Things, by Ali Morrisane. Step 1: Choose your target. Step 2: Hit it. Step 3: Go to Step 2.")),
            // donor 2009scape ObservatoryQuestListeners.kt
            Entry("read", intArrayOf(2211), listOf("b:Here lies Scorpius: Only those who have seen beyond the stars may seek his counsel.")),
            // donor 2009scape VarrockInteractionListener.kt
            Entry("read", intArrayOf(23636), listOf("p:Hmm. The Varrock Census - year 160. That means it's nine years out of date.")),
            // donor 2009scape VarrockInteractionListener.kt
            Entry("read", intArrayOf(37209), listOf("p:Hmm. The Varrock Census - year 160. That means it's nine years out of date.")),
            // OSRS Wiki, Transcript:Creature of Fenkenstrain (Reading the signpost)
            Entry("read", intArrayOf(5164), listOf("b:The signpost has a note pinned onto it. The note says: '---- Braindead Butler Wanted ---- Gravedigging skills essential - Hunchback advantageous. See Dr Fenkenstrain at the castle NE of Canifis'")),
            // RS Wiki, Transcript:Legends' Quest (Look)
            Entry("look-at", intArrayOf(2906), listOf("b:A crudely constructed makeshift table made from various pieces of wood. You see a piece of screwed up paper on the table top.")),
            // RS Wiki, Transcript:Legends' Quest (Looking at the desk)
            Entry("look", intArrayOf(2910), listOf("m:It's a very old rickety desk made of bamboo.")),
            // RS Wiki, Transcript:Legends' Quest (Looking at the north-eastern bookcase)
            Entry("look", intArrayOf(2911), listOf("b:This bamboo book shelf doesn't house many books, it doesn't look as if the Shaman has much opportunity to read at the moment in any case.")),
            // RS Wiki, Transcript:Legends' Quest (Looking at the jagged wall)
            Entry("look", intArrayOf(9292, 34917), listOf("b:It looks like this room was once sealed, but the top wall fell down. If you're feeling particularly agile, you could try jumping over it.")),
            // RS Wiki, Transcript:Legends' Quest (Look, the crate in the recess)
            Entry("look", intArrayOf(2905), listOf("b:It looks like a rickety old crate, perhaps placed in this recess to hide it from prying eyes.")),
            // RS Wiki, Transcript:While Guthix Sleeps (Looking at the waste-paper basket)
            Entry("look-at", intArrayOf(40944), listOf("m:It looks like it's just full of rubbish. You check through anyway, but only see paperwork regarding tedious, everyday details.")),
            // RS Wiki, Transcript:Eagles' Peak (Inspect campfire)
            Entry("inspect", intArrayOf(19785, 19884, 43373), listOf("m:A few logs are still burning so it can't have been unattended long.")),
            // RS Wiki, Transcript:Eagles' Peak (Inspect camping equipment)
            Entry("inspect", intArrayOf(19788, 19888), listOf("m:Some of the equipment seems to have been trampled into the ground.")),
            // RS Wiki, Transcript:Legacy of Seergaze (Looking at instruction)
            Entry("look-at", intArrayOf(7128, 30531), listOf("m:It looks like some hastily-written ideas about how to construct something called the 'Ivandis Flail'.")),
            // RS Wiki, Transcript:The Eyes of Glouphrie (Inspecting the singing bowl)
            Entry("inspect", intArrayOf(17239), listOf("b:This is a beautiful and elegant looking crystal bowl. It is clearly of elvish origin, and reminds you of a large crystal drinking glass.", "b:Every now and then you're sure you can hear the bowl resonate with sounds echoing around the cave, giving off a keening noise that makes you think for a moment that it's calling home.")),
            // RS Wiki, Transcript:Meeting History (Inspecting the pear tree)
            Entry("inspect", intArrayOf(38158), listOf("b:The pear tree is alive and well.")),
            // RS Wiki, Transcript:Meeting History (Inspecting the dead pear tree)
            Entry("inspect", intArrayOf(38152, 38154, 38156, 38160, 38162), listOf("b:The pear tree is dead. It doesn't like the patch or its location.")),
            // RS Wiki, Transcript:Garden of Tranquillity (Inspecting a statue plinth)
            Entry("inspect", intArrayOf(9246, 9248, 9252, 9253), listOf("p:This plinth looks like it's the property of Varrock palace. Maybe I should go and speak to Queen Ellamaria about it.")),
            // RS Wiki, Transcript:Garden of Tranquillity (Inspecting a patch or a plantpot)
            Entry("inspect", intArrayOf(9197, 9198, 9203, 9204), listOf("p:This patch looks like it's the property of Varrock palace. Maybe I should go and speak to Queen Ellamaria about it.")),
            // RS Wiki, Transcript:As a First Resort (Checking a fire pit)
            Entry("check", intArrayOf(29152, 29155, 29176, 29177, 29178, 29179, 29180), listOf("m:There is nothing but ashes and char in this fire pit.")),
            // RS Wiki, Transcript:One Small Favour (Investigating the weathervane)
            Entry("look", intArrayOf(5809, 5811), listOf("m:It looks pretty broken!")),
            // RS Wiki, Transcript:Meeting History (Reading the grave)
            Entry("read", intArrayOf(38047), listOf("b:The inscription reads:", "b:Our beloved Snowy. Died age 10. A truly kind-hearted dog, so gentle and fun.")),
            // RS Wiki, Transcript:Blood Runs Deep (Listening to Silas)
            Entry("listen", intArrayOf(47251), listOf("b:Silas doesn't react as you approach, instead concentrating on his journal and muttering the words as he writes them.")),
            // OSRS Wiki, Transcript:Shilo Village (Inspect Tomb dolmen)
            Entry("inspect", intArrayOf(2235), listOf("b:The dolmen is intricately decorated with the symbol of two crossed palm trees. It might be the family crest?")),
            // donor LostCity quest_zombiequeen.rs2
            Entry("look-at", intArrayOf(2216), listOf("b:You see a broken cart has been placed here. You suspect it's intended to keep people out.")),
            // donor LostCity quest_legends.rs2
            Entry("search", intArrayOf(2965), listOf("m:These rocks look somehow manufactured.")),
            // donor LostCity quest_legends.rs2
            Entry("search", intArrayOf(2969), listOf("b:You see a heart-shaped depression in the wall. A message reads... All ye who stand 'ere the dragons teeth, Place your full true heart within, and proceed...")),
            // donor LostCity quest_itwatchtower.rs2
            Entry("search", intArrayOf(2835, 2836, 2837), listOf("m:You search the rock.", "m:There's nothing here.")),
            // donor LostCity quest_itwatchtower.rs2
            Entry("search", intArrayOf(2798, 2799, 2800, 2801, 2802, 2803, 17989, 18121, 31018, 31019, 31020, 31021, 31022, 31023, 31024, 31025, 53515), listOf("p:I am not sure why I am searching this bush.")),
            // donor LostCity area_digsite.rs2
            Entry("search", intArrayOf(651), listOf("m:You search the skeleton...", "m:You find nothing of interest.")),
            // donor LostCity quest_legends.rs2
            Entry("search", intArrayOf(2929, 19996), listOf("b:It looks as if some poor unfortunate soul died here.")),
            // donor LostCity quest_mortton.rs2
            Entry("search", intArrayOf(4066, 6849), listOf("b:You inspect the signpost more closely. You see nothing wrong with it initially, but after some time you notice teeth marks in the wood.. it looks like several people have tried eating the post.")),
            // donor LostCity quest_zombiequeen.rs2
            Entry("search", intArrayOf(2243), listOf("b:You can see a small recepticle, not unlike the one on the opposite side of the door!")),
            // donor LostCity quest_desertrescue.rs2
            Entry("watch", intArrayOf(2675, 2676), listOf("b:You watch the doors for some time. You notice that only slaves seem to go down there. You might be able to sneak down if you pass as a slave.")),
            // donor LostCity quest_blackknight.rs2
            Entry("listen-at", intArrayOf(2342), listOf("m:I can't hear much right now.")),
            // donor LostCity quest_ball.rs2
            Entry("check", intArrayOf(2864), listOf("m:There is nothing in the fountain.")),
            // donor LostCity quest_ball.rs2
            Entry("look-under", intArrayOf(2867), listOf("m:You don't find anything interesting.")),
            // donor LostCity quest_legends.rs2
            Entry("look", intArrayOf(2966), listOf("b:This is an ancient looking furnace, it is partially molten and buried by years of rock debris. Inside the furnace there is a compartment with strangely shaped sections.")),
            // donor LostCity shilo_sandpit.rs2
            Entry("look", intArrayOf(2978), listOf("m:This looks like a medium pile of sand.")),
            // donor LostCity routequest_myreque.rs2
            Entry("look", intArrayOf(5050), listOf("b:It looks like an ordinary stalagmite, however, beyond it you can see that there is a small cave entrance.")),
            // donor LostCity boardgames.rs2
            Entry("read", intArrayOf(4642, 11755, 11756, 18969, 52603, 52689, 52739, 52911), listOf("b:Board Games News: The empty rooms will be used for future expansion. If the games rooms prove to be popular then these rooms will be opened up for other board games such as Slime Wars and Chess.")),
            // donor LostCity railings.rs2
            Entry("inspect", intArrayOf(15, 16, 17, 18, 19, 20, 15590, 15591, 15592, 15593, 15594, 15595, 15601), listOf("m:Nothing interesting happens.")),
            // donor LostCity quest_totem.rs2
            Entry("investigate", intArrayOf(2707), listOf("b:There is a label on this crate. It says; To Lord Handelmort, Handelmort Mansion, Ardougne.")),
            // donor LostCity quest_totem.rs2
            Entry("investigate", intArrayOf(2708), listOf("b:There is a label on this crate. It says;", "b:Senior Patents Clerk, Chamber of Invention, The Wizards' Tower, Misthalin. The crate is securely fastened shut and ready for delivery.")),
            // donor LostCity quest_upass.rs2
            Entry("read", intArrayOf(3295), listOf("m:The writing seems to have been scratched", "m:into the rock with bare hands, it reads...", "b:All those who thirst for knowledge, Bow down to the lord. All you that crave eternal life, Come and meet your god. For no man nor beast can cast a spell against the wake of eternal hell.")),
            // donor LostCity quest_upass.rs2
            Entry("read", intArrayOf(3296), listOf("m:The writing seems to have been scratched", "m:into the rock with bare hands, it reads...", "b:Most men do live in fear of death that it might steal their soul. Some work and pray, to shield their life from the ravages of the cold. But only those who embrace the end can truly make their life extend.", "b:And when all hope begins to fade look above and use nature as your aid.")),
            // donor LostCity quest_upass.rs2
            Entry("read", intArrayOf(3297), listOf("m:The writing seems to have been scratched", "m:into the rock with bare hands, it reads...", "b:And now our God has given us one who is from our own. A saviour who once sat upon his father's glorious throne. It is in your name that we will lead the attack, Iban, Son of Zamorak!")),
            // donor LostCity quest_upass.rs2
            Entry("read", intArrayOf(3298), listOf("m:The writing seems to have been scratched", "m:into the rock with bare hands, it reads...", "b:Here lies the sacred well, entrance to Iban's hell. He blesses all his disciples keen. 'We bathe in pure evil' they yell. The force of darkness is strong, the wait for morning forever long.", "b:If a light should break the night the dark will rise to win the fight.")),
            // donor LostCity quest_upass.rs2
            Entry("read", intArrayOf(3299), listOf("m:The writing seems to have been scratched", "m:into the rock with bare hands, it reads...", "b:Leave this battered corpse be, for now he lives as spirit alone. Turn and leave, run and flee before the Soulless writhe and moan. It is the soil that shall rise to turn away the mites and flies.", "b:Only as flesh becomes ash, and wood becomes dust, will Iban's corpse embrace nature's eternal lust.")),
        )

    /** Nothing to find: noun to object ids ("You search the <noun> but find nothing.", donor 2009scape SearchOptionPlugin). */
    val nothing: List<Pair<String, IntArray>> =
        listOf(
            "holey wall" to intArrayOf(31331, 31332),
            "adventuring equipment" to intArrayOf(47984),
            "boat" to intArrayOf(12944, 17953, 17954),
            "broken roof" to intArrayOf(12751, 12782, 12783),
            "bucket" to intArrayOf(9568),
            "bunkbed" to intArrayOf(52693, 52694),
            "bush" to intArrayOf(19427, 19428, 19429, 56735),
            "cabinet" to intArrayOf(30838, 46549),
            "centre piece" to intArrayOf(6606),
            "coffin" to intArrayOf(61092),
            "cooking pot" to intArrayOf(3662),
            "counter" to intArrayOf(10812, 41355),
            "damaged wall" to intArrayOf(12752, 12760, 12787),
            "dead body" to intArrayOf(28586),
            "dead tree" to intArrayOf(20749, 20751),
            "death clock" to intArrayOf(27896, 31818),
            "disturbed sand" to intArrayOf(19430),
            "door" to intArrayOf(7127, 30522),
            "door" to intArrayOf(30523),
            "door lock" to intArrayOf(40263, 40265, 40267),
            "elf messenger" to intArrayOf(46492),
            "elven lamp" to intArrayOf(14633),
            "fire remains" to intArrayOf(5252, 15206, 15207, 15208, 15209, 15210),
            "fishing rods" to intArrayOf(30563),
            "foliage" to intArrayOf(37404, 37405, 37438, 37440, 37446, 37447),
            "footlocker" to intArrayOf(31747),
            "guard" to intArrayOf(9763, 9764, 9765),
            "hammocks" to intArrayOf(52661),
            "hidden compartment" to intArrayOf(14702, 14716, 14717, 14731),
            "jars" to intArrayOf(52659),
            "junk" to intArrayOf(53633, 53634, 53635, 53636, 53637, 53638, 53639),
            "body" to intArrayOf(20288),
            "keyhole" to intArrayOf(12765),
            "landscape" to intArrayOf(6276),
            "larder" to intArrayOf(52816),
            "lectern" to intArrayOf(30567),
            "log" to intArrayOf(53595),
            "machinery" to intArrayOf(18593, 18594),
            "mast" to intArrayOf(5274),
            "mud mound" to intArrayOf(64371),
            "odd markings" to intArrayOf(20272, 31351, 43031, 43032, 43033),
            "palm tree" to intArrayOf(2237),
            "pedestal" to intArrayOf(44237, 44240),
            "pillar of light" to intArrayOf(9898, 9899, 9900, 9901, 9902, 9903, 9904, 9905, 9906, 9907, 9908, 9909, 9910, 9911, 9912, 9913, 9914, 9915, 9916, 9917, 9918, 9919, 9920, 9921, 9922, 9923, 9924, 9925, 9926, 9927, 9928, 9929, 9930, 9931, 9932, 9933, 9934, 9935, 9936, 9937, 9939, 9941, 9942, 9943, 9944, 9945, 9946, 9947, 9948, 9949, 9950, 9951, 9952, 9953, 9954, 9955, 9956, 9957, 9958, 9959, 9960, 9961, 9962, 9963, 9964, 9965, 9966, 9967, 9968, 9969, 9970, 9971, 9972, 9973),
            "plant" to intArrayOf(53516),
            "plaque" to intArrayOf(12750),
            "pots" to intArrayOf(18065),
            "rack" to intArrayOf(3821),
            "rocks" to intArrayOf(47713),
            "rubble pile" to intArrayOf(12749),
            "rubble" to intArrayOf(6650, 6654, 6655, 31546, 33049, 37743, 37744),
            "ruined boat" to intArrayOf(43371),
            "sarcophagus" to intArrayOf(6512, 6513, 6514, 6515, 6516, 6517, 6630, 61189),
            "sealed door" to intArrayOf(28376),
            "shrub" to intArrayOf(53593),
            "skeleton" to intArrayOf(6893, 64131),
            "snow drift" to intArrayOf(19435),
            "spiral staircase" to intArrayOf(40932),
            "statue" to intArrayOf(26073),
            "stones" to intArrayOf(53517),
            "strange stones" to intArrayOf(2464, 30529),
            "succulent" to intArrayOf(53594),
            "tapestry" to intArrayOf(44214),
            "tomb" to intArrayOf(12802, 31323, 31324, 31325, 31326, 31327),
            "tool rack" to intArrayOf(5063, 30515, 30516),
            "tools" to intArrayOf(52775),
            "tools" to intArrayOf(52771, 52772, 52773, 52774),
            "towels" to intArrayOf(31819),
            "trough" to intArrayOf(30521),
            "wall storage" to intArrayOf(30535, 30536, 30622),
            "workbench" to intArrayOf(53658, 53659, 53660, 53661),
        )

    /** Haystacks give a needle now and then, or prick you (donor LostCity haybales.rs2). */
    val haystacks = intArrayOf(300)

    /** The trapped stairs of Tribal Totem: seen from 21 Thieving (donor LostCity quest_totem.rs2). */
    val trapStairs = intArrayOf(2711)

    /** The strange wall of Horror from the Deep: from behind there is nothing to see (donor LostCity quest_horror.rs2). */
    val strangeWalls = intArrayOf(4543, 4544)

    /** Tall mirrors: the player admires themselves (OSRS Wiki, Tall mirror). */
    val mirrors = intArrayOf(16708)

    /** The gravestones of Creature of Fenkenstrain: each grave names who lies there (donor Void, CreatureOfFenkenstrain.kt). */
    val gravestones = intArrayOf(5168, 5169)

    val graveNames: Map<Pair<Int, Int>, String> =
        mapOf(
            (3608 to 3491) to "Ed Lestwit",
            (3594 to 3491) to "Isla Skye",
            (3596 to 3479) to "Kandik Kludge",
            (3588 to 3472) to "Jayna Harrow",
            (3604 to 3466) to "Korvic Frey",
            (3608 to 3466) to "Marcus Harrow",
            (3619 to 3469) to "Anton Hayes",
            (3616 to 3478) to "Serra Alcanthric",
            (3631 to 3476) to "Petrik Corbo",
            (3639 to 3470) to "Jayna Corbo",
            (3629 to 3483) to "Eryn Treforest",
            (3634 to 3503) to "Domin O'Raleigh",
            (3626 to 3495) to "Callum Elding",
            (3593 to 3509) to "Elena Frey",
            (3585 to 3497) to "Marabella Kludge",
            (3502 to 3576) to "Rolomere, 14th Lord of the North Coast",
            (3504 to 3577) to "Rolovanne, 13th Lord of the North Coast",
            (3506 to 3576) to "Rologray, 12th Lord of the North Coast",
            (3542 to 3486) to "Unknown",
            (3541 to 3471) to "Unknown",
            (3572 to 3527) to "Unknown",
            (3576 to 3526) to "Unknown",
        )

    private val byClick: Map<Pair<Int, String>, Entry> by lazy {
        texts.flatMap { e -> e.ids.map { (it to e.option) to e } }.toMap()
    }

    private val nothingById: Map<Int, String> by lazy { nothing.flatMap { (noun, ids) -> ids.map { it to noun } }.toMap() }

    fun find(
        id: Int,
        option: String,
    ): Entry? = byClick[id to option]

    fun nothingNoun(id: Int): String? = nothingById[id]
}
