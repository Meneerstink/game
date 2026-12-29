package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.content.skills.summoning.BarrowsPetLines.Quarrel
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk.Moment

/**
 * PETS-9-2712 (owner 2026-12-27: funny, English, "nog grover" - the pk talk of the old days with some swearing, never about where somebody comes
 * from, what he believes, illness or who he loves): what the twelve unique pets shout above their heads, in the format of [BarrowsPetLines].
 * One habit each:
 *
 *  Lil' Chicken thinks he is the final boss, the Crazy Gnome bites everybody who calls him a child, Durial321 tells about 2006 and it was always a
 *  bug, Lil' Dick is touchy about his size, Small Mark is a bad magician who drinks blood like wine, I DSCIM YOU still talks like the first
 *  day of 2005, Cow1337 hates cows, Enraged Perdu has had enough of repairing your junk, the battle mages preach (Sara), plot (Zammy) and
 *  hug trees (Guthix), and the Stranger was never here.
 *
 * QUEENS-2712 (owner 2026-12-27: "pets zo eng mogelijk"): four who should give you the creeps first and make you laugh second. The Hopeless
 * creature has given up on everything but you, the Fear reaper lives for the moment you jump, the Witch measures everybody for a
 * coffin, Haunted Queen is lonely, bored and heavily armed.
 *
 * GEARPETS-2712 (owner 2026-12-27: "maak t echt hilarisch"): Amlodd is a general who never won a war, Cadarn kills whoever laughs at his pigtails,
 * Crwys is the hero of his own never-ending show, Iorwerth died years ago and is still fabulous, Meilyr can't stand a stain, Trahaearn has been
 * at the same party since the Second Age, Annihilation is the end of all things and knits for his cat, Morrigan went deaf from his cannon,
 * Zuriel is in no hurry, Deadman is only after what is in your bank.
 *
 * PKERPETS-2812 (owner 2026-12-28: "angstaanjagende combatpets echte pkers"): Cold Blooded is a hitman who never raises his voice, Holy Smoke has
 * been on fire for years and loves it, Jack the Rusher can't stand still for one second.
 */
object UniquePetLines {
    private const val CHICKEN = """
APPEARS | BAWK! Kneel, peasants! | The final boss has arrived. It's me. | Who touched my eggs?
PUT_AWAY | You can't bag a GOD! Bawk! | I'm not finished pecking!
FIGHTS | Prepare to be pecked to death! | Feel the wrath of my BEAK!
FIGHTS_PLAYER | Give us your loot or lose your kneecaps! BAWK! | You killed my cousins at level 3, you bastard!
PLAYER_ATTACKS | Master, peck him in the balls! | You're losing to a guy who farms feathers!
NPC_ATTACKS | It's touching you, master! Peck it! PECK IT! | I've laid eggs scarier than that thing.
BOSS | Pff. I was a boss before this idiot hatched.
OWNER_ZERO | Zero! My unborn children hit harder! | Another zero! Try using your beak! | You fight like you're made of nuggets.
OWNER_BIG_HIT | HOLY CLUCK! | That one ruffled his feathers!
OWNER_HURT | He's plucking you, master! | You're getting battered! Literally! | Next stop: deep fried!
OWNER_LOW | EAT! EAT! Anything but chicken! | Eat, you dumb cluck! | You're one hit from being a drumstick!
NO_FOOD | No food left?! DON'T you look at me like that!
BOTH_LOW | We're both cooked, master! COOKED! | Tell my eggs I love them!
OWNER_EATS | That had better be fish. | Chew! CHEW! Stop pecking at it!
ENEMY_EATS | He's eating! Is that CHICKEN?! MURDERER! | Choke on it, you greasy noob!
ENEMY_PRAYS | Pray to me, noob! I'm right here!
ENEMY_RUNS | Who's the chicken NOW?! BAWK BAWK BAWK!
PET_MISSES | The worm distracted me. | I was scratching. On purpose. | My wing slipped.
EFFECT | Pecked! | That'll leave a mark!
SPECIAL | BEHOLD! THE FOWL OF DEATH! | Bawk to the grave with you!
WEAK | I'm down to my last feather! | I can smell the breadcrumbs, master!
DEFEATED | Not... the... bucket... | I'll be bawk...
KILL_PLAYER | Plucked, you filthy noob! | Your loot belongs to the coop now!
WINS | Winner winner. DON'T finish that sentence. | Bow down, bitch! Bawk!
OWNER_DIES | You died? Great. Who scatters my corn now?
OWNER_DIES_PLAYER | He's all yours, noob! I never liked him!
OWNER_DIES_WEAK | Killed by THAT?! Even I'm less embarrassing!
TELEPORT | You absolute chicken! Wait. That came out wrong.
PRAYER_OUT | Out of prayer! You prayed to the wrong bird!
SKULL | A skull! Finally a hat that says 'chase me'!
RUN_OUT | Out of breath?! I have legs like twigs and I'm fine!
GOOD_DROP | SHINY! I'm sitting on it till it hatches! | We're rich! Buy a gold coop!
BAD_DROP | I've scratched better crap out of the dirt.
LEVEL | A level up! Do a little chicken dance! | You grew! You're still not a boss like me!
BANK | You have 4,000 feathers in there. Explain. NOW.
AFK | Hello? If he's dead, I'm sleeping on his face. | He's broody. Leave him.
SKILL | Watching you skill is slower than hatching. | Boring! Go kill something! Not a chicken!
CARRY | I am a GOD and you hang shopping bags on me.
RANDOM | Why did I cross the road? To kill a noob. | One day every noob in Lumbridge will pay. | I dropped feathers for years. FIVE at a time! | Don't call me 'lil'. I will end you.
"""

    private const val GNOME = """
APPEARS | WHO CALLED ME A CHILD?! | I'm 47 years old and I'm bloody FURIOUS!
PUT_AWAY | Not the bag! It's DARK in there! | I'll bite you for this! You sleep SOMETIME!
FIGHTS | KNEECAPS! I SEE KNEECAPS! | Bend over so I can hit your face!
FIGHTS_PLAYER | Hand over the loot or I chop you to MY size! | This sword is bigger than your future, noob!
PLAYER_ATTACKS | HE HIT YOU! I'M GOING FOR HIS ANKLES! | Pick on someone YOUR size! Then I'll bite you!
NPC_ATTACKS | IT'S BITING YOU! THAT'S MY THING! | Hold it still! I need a run-up!
BOSS | THE BIGGER THEY ARE, THE MORE ANKLE I GET!
OWNER_ZERO | ZERO?! GIVE ME THAT WEAPON! | ANOTHER ZERO! ARE YOU BLOODY BLIND? | I'VE SEEN TERRORBIRDS WITH BETTER AIM!
OWNER_BIG_HIT | YES! CHOP HIM LIKE FIREWOOD! | HAHAHA! DID YOU HEAR THAT CRUNCH?!
OWNER_HURT | THAT MADE ME ANGRY! ANGRIER! | HIT HIM BACK, YOU TALL PIECE OF SHIT! | I'M BITING SOMETHING! I DON'T CARE WHAT!
OWNER_LOW | EAT! EAT OR I BITE YOU MYSELF! | SHOVE A SHARK IN YOUR FACE! NOW! | DON'T YOU DARE DIE! I'M NOT WALKING HOME!
NO_FOOD | NO FOOD?! CHEW ON YOUR BLOODY BOOT!
BOTH_LOW | WE'RE BOTH DYING AND I'M STILL ANGRY! | IF I GO DOWN, HIS TOES COME WITH ME!
OWNER_EATS | FASTER! SWALLOW IT WHOLE! | GOOD! NOW CHEW LIKE YOU'RE FURIOUS!
ENEMY_EATS | I'LL KNOCK THAT FISH OUT OF HIS TEETH! | HE'S SNACKING! WHAT A LITTLE BITCH!
ENEMY_PRAYS | PRAY FOR LONGER LEGS, NOOB!
ENEMY_RUNS | COME BACK! MY LEGS ARE TINY! THAT'S CHEATING!
PET_MISSES | STUPID LONG SWORD! | STOP MOVING! STOP BEING TALL! | I HIT THE FLOOR! THE FLOOR DESERVED IT!
EFFECT | CHOP! | HOW'S THE VIEW DOWN HERE?!
SPECIAL | GODSWORD TO THE SHINS, BITCH! | TIMBERRR!
WEAK | I'M BLEEDING AND I LOVE IT! | Somebody hold my hat!
DEFEATED | I'll... bite... your... children... | Bury me... standing up...
KILL_PLAYER | WHO'S SHORT NOW?! LIE DOWN AND FIND OUT! | HAHA! I'M KEEPING HIS SHOES!
WINS | NEXT! TALLER! | CHOPPED! STACK HIM WITH THE REST!
OWNER_DIES | YOU HAD ONE JOB! STAY VERTICAL!
OWNER_DIES_PLAYER | YOU! KILLER! YOUR SHINS ARE NEXT!
OWNER_DIES_WEAK | I'VE BITTEN THINGS TOUGHER THAN THAT FOR FUN!
TELEPORT | COWARD! I STILL HAD A TOE IN MY MOUTH!
PRAYER_OUT | WHO NEEDS PRAYER?! USE YOUR TEETH!
SKULL | A SKULL! NOW THEY ALL COME TO US! COME ON THEN!
RUN_OUT | TIRED?! I TAKE NINE STEPS FOR EVERY ONE OF YOURS!
GOOD_DROP | MINE! I SAW IT FIRST! I'M CLOSER TO THE GROUND! | RICH! BUY ME A LADDER AND A LAWYER!
BAD_DROP | WHAT IS THIS GARBAGE?! KILL IT AGAIN!
LEVEL | YOU LEVELLED UP! STOP GROWING! | GOOD! USE IT TO HIT SOMEONE!
BANK | HURRY UP! I CAN'T EVEN SEE THE COUNTER!
AFK | HELLOOO?! I'M DRAWING ON HIS LEGS. | MOVE! I'M TURNING INTO A GARDEN ORNAMENT!
SKILL | THIS IS BORING! LET ME STAB THE BENCH! | DROP THAT AND START A FIGHT, YOU LAZY SHIT!
CARRY | THIS BACKPACK IS TALLER THAN I AM, YOU SADIST!
RANDOM | WHAT ARE YOU LOOKING AT?! | I bit a guard once. He tasted like taxes. | SOMEONE PATTED MY HEAD TODAY. HE HAS SEVEN FINGERS NOW. | They kicked me out of gnomeball. For murder.
"""

    private const val DURIAL = """
APPEARS | Did they fix it yet? | Miss me? Falador still does.
PUT_AWAY | Banned again? For WHAT? | I'll be back. I always find a glitch.
FIGHTS | Relax. You can't attack back. Oh wait. | This is safe. Trust me.
FIGHTS_PLAYER | Nice gear, noob. It's mine in ten seconds. | Don't worry, this isn't a pvp world. Haha.
PLAYER_ATTACKS | You picked the wrong noob to hit, dumbass. | Hold still, master. I know this trick.
NPC_ATTACKS | Monsters? I don't do monsters. No loot. | It hits back. That's new for me.
BOSS | Big guy. Does he drop a party hat?
OWNER_ZERO | Zero. Have you tried cheating? | Another zero. At least mine was a bug. | In 2006 they stood still for me. Just saying.
OWNER_BIG_HIT | Damn! Report that one, it can't be legit! | That's a proper massacre hit!
OWNER_HURT | So THIS is what the other side feels like. | He's hitting you. You can hit him. How unfair. | Ouch. Tell him you're lagging.
OWNER_LOW | Eat or I'm looting you first! | Eat, idiot! I've seen this end badly. For them. | Log out! LOG OUT! Oh right, combat.
NO_FOOD | No food. No bug to save you either. Shit.
BOTH_LOW | We're both screwed! Where's the glitch?! | Quick, build a house party! It worked last time!
OWNER_EATS | They never got time to eat back then. | Eat up. You're worth more alive. To me.
ENEMY_EATS | Eat all you like. It drops at my feet anyway. | Save me one of those, dead man.
ENEMY_PRAYS | Praying? They all did. Cute.
ENEMY_RUNS | Running? The whole of Falador tried that!
PET_MISSES | That was server lag. | They patched my accuracy. | I let him live. I'm nicer now.
EFFECT | Chill, noob. Ice cold. | Don't move. Oh, you can't!
SPECIAL | It's June 2006 again, bitches! | One whip. One world. One legend.
WEAK | They're... hitting me back? Is that allowed?! | Master, the mods are online. RUN.
DEFEATED | Permanently... banned... | They finally... fixed the bug...
KILL_PLAYER | Sit. Another one for the video. | Thanks for the bank, noob. No refunds.
WINS | Too easy. I didn't even need a glitch. | Next victim, please.
OWNER_DIES | Awkward. Can I have your stuff? Asking as a pro.
OWNER_DIES_PLAYER | Good kill. I'd have taken the hat too.
OWNER_DIES_WEAK | I killed half a city and my master dies to THAT.
TELEPORT | Smart. That's how I left Falador.
PRAYER_OUT | No prayer? Join the club, loser.
SKULL | A skull? I never even got one. Best bug ever.
RUN_OUT | Out of breath? I chased people all day!
GOOD_DROP | Now THAT is worth getting banned for! | Pick it up before a mod sees it!
BAD_DROP | I've looted better shit off a level 3.
LEVEL | Grats. I got banned at 99 something. | Level up! Tell everyone! I always did!
BANK | Show me the hats. I just want to look. Honest.
AFK | He's afk in public. Oh, you sweet innocent loot pile. | Hello? Fine. I'm checking his pockets.
SKILL | I skilled once. Then I found a shortcut. | Skilling? I got other people's stuff instead.
CARRY | A bag full of your stuff? Big mistake. Huge.
RANDOM | It wasn't hacking. It was... enthusiasm. | Everybody remembers where they were. I was in Rimmington. | I'm sorry about 2006. No I'm not. | Green suits me. It wasn't even mine.
"""

    private const val DICK = """
APPEARS | Go on. Laugh at the name. | It was cold in that bag, okay?!
PUT_AWAY | I'll just make myself small. Smaller. | Fine! Shove me back in!
FIGHTS | Size doesn't matter! I'll SHOW you! | Small but bloody dangerous!
FIGHTS_PLAYER | You're about to get beaten by Lil' Dick, noob! | Drop your loot and nobody hears who killed you!
PLAYER_ATTACKS | He's laughing at me, isn't he?! KILL HIM! | Hit my master again, dickhead! I dare you!
NPC_ATTACKS | Stop poking him! | It's bigger than me. Everything is. I'm used to it.
BOSS | I used to be THAT big! BIGGER!
OWNER_ZERO | Zero. It happens to every man, master. | Zero again. Maybe you're just nervous. | You came, you swung, you disappointed.
OWNER_BIG_HIT | Now that was a BIG one! | He'll be walking funny after that!
OWNER_HURT | That looked rough! | He's giving it to you hard, master! | You're taking a hell of a pounding!
OWNER_LOW | EAT! Don't go soft on me now! | You're shrinking, master! EAT! | Stay up! STAY UP, DAMMIT!
NO_FOOD | Nothing left in the bag. I know that feeling.
BOTH_LOW | We're both going down! And nobody's laughing! | Don't put my name on the gravestone!
OWNER_EATS | Get it all down, master! | Good. Eat. One of us should grow.
ENEMY_EATS | Oi! No snacks! I'm trying to be scary! | He's stuffing his face! Kick him!
ENEMY_PRAYS | Those prayers look tasty.
ENEMY_RUNS | Running from Lil' Dick! Tell your friends, noob!
PET_MISSES | That never happens. I swear. | I'm tired, okay? | It's the cold weather.
EFFECT | Mmm. I'll have those prayers. | Slurp. There goes your protection!
SPECIAL | NOT SO LITTLE NOW, AM I?! | Feel my full... whatever I have!
WEAK | I'm drooping... | This is NOT how I want to be remembered!
DEFEATED | It was... average... | Nobody... tell... the other revenants...
KILL_PLAYER | You just got owned by Lil' Dick! LOL! | Screenshot that, bitch!
WINS | Big finish! | Who's little now?!
OWNER_DIES | Well, that was over quickly.
OWNER_DIES_PLAYER | You beat him. Don't touch me with those hands.
OWNER_DIES_WEAK | That was tiny, master. And I know tiny.
TELEPORT | Pulling out? Good call.
PRAYER_OUT | It wasn't me! This time it wasn't me!
SKULL | A skull! Finally something draws attention off my name!
RUN_OUT | Finished already?
GOOD_DROP | Ooh, that's a big one! | We're loaded! Buy me a bigger name!
BAD_DROP | I've seen bigger. And I say that to nobody.
LEVEL | You grew! Some of us can't! | Another level! Still bigger than mine!
BANK | All that space and you put me in a sock.
AFK | He's gone limp. | Hello? Is this about my name?
SKILL | Is this what you do with your hands all day? | Wake me when you're finished rubbing that.
CARRY | People stare enough without a backpack, master.
RANDOM | I was the terror of the Revenant Caves. Now look. | It's short for Richard. It's short for everything. | Stop asking if I'm fully grown! | The other revenants have nicknames too. Better ones.
"""

    private const val MARK = """
APPEARS | Ta-daa! *hic* | Is this your card? No? Damn.
PUT_AWAY | And for my next trick, I vanish! | One for the road? No? Cruel.
FIGHTS | Pick a card. Any card. Now bleed. | Ooh, a fresh bottle!
FIGHTS_PLAYER | Watch closely, noob. Your loot will disappear! | O positive? O PLEASE!
PLAYER_ATTACKS | A volunteer from the audience! | Don't spill him, master! That's good stuff!
NPC_ATTACKS | It bites? Amateur. | Careful, that thing's blood is corked.
BOSS | That's not an enemy, that's a wine cellar!
OWNER_ZERO | And the damage has... vanished! Boo! | Zero! Worst trick in the show, master! | I've pulled better hits out of a hat.
OWNER_BIG_HIT | What a pour! Lovely! | That one sprayed all the way up here!
OWNER_HURT | You're leaking the good stuff! | Hold still, let me get a glass! | A bit cheap, your blood. Sorry.
OWNER_LOW | Eat, you silly bastard! You're nearly empty! | One more hit and I turn you into a corpse! | You're pale! Even I'm less pale!
NO_FOOD | Nothing up your sleeves? Nothing at ALL?!
BOTH_LOW | We're both on our last drops! Cheers! | The show's going to shit, master!
OWNER_EATS | Good. It improves the flavour. | Iron-rich, I hope?
ENEMY_EATS | He's topping himself up for me! Charming! | Yes, eat! Fatten the bottle!
ENEMY_PRAYS | Prayer? Mine's a better act.
ENEMY_RUNS | My drink is running away! STOP THAT DRINK!
PET_MISSES | I'm not drunk. The floor is. | I pulled the wrong rabbit. | I aimed at the one in the middle.
EFFECT | Mmm. Notes of fear and cheap shark. | Cheers, noob! Down the hatch!
SPECIAL | For my grand finale: YOU, INSIDE OUT! | Abra-ca-bloody-dabra!
WEAK | I've got more holes than my act! | Somebody saw me in half! For real!
DEFEATED | And now... I... disappear... | Ladies and... gentlemen... shit...
KILL_PLAYER | And he's GONE! Thank you, thank you! | Empty. Next bottle, please!
WINS | Drained it. | A round of applause, please.
OWNER_DIES | For my next trick I need a new master.
OWNER_DIES_PLAYER | Bravo! Do you have a glass I could borrow?
OWNER_DIES_WEAK | Killed by that? Even my rabbit laughed.
TELEPORT | And that, folks, is how you skip a bill!
PRAYER_OUT | Dry? Oh, that's the saddest word I know.
SKULL | A skull! Shall I pull a rabbit out of it?
RUN_OUT | Sit down. Have a drink. Have two.
GOOD_DROP | I made that appear! That was ME! | We're rich! Drinks are on master!
BAD_DROP | I've pulled better crap out of my sleeve.
LEVEL | A level! That deserves a toast! | You learned a new trick! Finally!
BANK | So this is where the wine should be.
AFK | He's been hypnotised. That was NOT me. | Don't mind me. I'm just checking his pulse. *sip*
SKILL | I once turned water into... more water. | A dull trick, master. Where's the blood?
CARRY | Nothing up my sleeve. Everything on my BACK.
RANDOM | I used to be big. BIG Mark. Then I drank. | My rabbit left me. Took the hat. | Want to see a trick? Lend me a million. | I'm not a vampyre. I'm a hobby drinker.
"""

    private const val DSCIM = """
APPEARS | 1v1 me n00b! | w00t im back!!1
PUT_AWAY | omg lag... dc... | brb mum says dinner
FIGHTS | pwn time! | lol watch dis
FIGHTS_PLAYER | gimme ur stuff pl0x! or i dscim u! | no arm no safe no food, n00b! wild now!
PLAYER_ATTACKS | rofl he thinks hes l33t! | omg a pker!!! hide my dscim!!!
NPC_ATTACKS | lol pwned by a monster | omg report it for macroing!
BOSS | omfg its huge... u tank k?
OWNER_ZERO | lol 0 | lol 0 again u noob | roflmao buy a dscim
OWNER_BIG_HIT | OMG HAX!!! | nice 1 m8!
OWNER_HURT | ouch lol | omg stop getting hit | u suck so bad lmao
OWNER_LOW | EAT U IDIOT!!!11 | omg ur red!!! RED!!! | eat eat eat eat eat
NO_FOOD | who goes wild with no food lmao noob
BOTH_LOW | WE R SO DEAD OMG | shit shit shit tele tele tele!!!
OWNER_EATS | nom nom lol | dont waste em they were 1k ea
ENEMY_EATS | safer!!! he eats!!! SAFER!!! | omg food noob
ENEMY_PRAYS | pray noob!!! PRAY NOOB!!!
ENEMY_RUNS | runner!!! omg u runner!!! come bak!!!
PET_MISSES | lag!!! | my mouse is broke | my brother was playing
EFFECT | pwnt | haha owned
SPECIAL | PRAY THIS U PRAY NOOB!!! | sever lol! wheres ur prayer now?!
WEAK | omg im like 10hp | need surge pot!!! any1 selling?!
DEFEATED | hax... i report u... | gf... (not rly gf)
KILL_PLAYER | SIT KID!!! GET REKT!!! | pwned!!! free stuff!!! w00t!!!
WINS | ez | lol next
OWNER_DIES | lmaooo can i hav ur stuff
OWNER_DIES_PLAYER | gf m8 he was a noob. need a pet?
OWNER_DIES_WEAK | u died to THAT?! uninstall lol
TELEPORT | omg u tele noob... good idea tho
PRAYER_OUT | lol no pray. now u r a real pker
SKULL | skulled!!! omg dont lose my dscim!!!
RUN_OUT | 0 run lol my nan is faster
GOOD_DROP | OMG OMG OMG SPLIT PL0X!!! | rich!!! can i lend 100k? il pay bak
BAD_DROP | lol bones. pick em up tho
LEVEL | gz | gz n00b only 98 more
BANK | omg nice bank! doubling money btw!!!
AFK | hello? u bot? | hes afk lol trim his armour quick
SKILL | nerd alert | lol skiller. go wild u wimp
CARRY | im a pker not a bank omg
RANDOM | buying gf 10k | selling cut lobs 100ea!!! | i trim armour 4 free. trust me | type ur password backwards, it blocks it! lol jk
"""

    private const val COW = """
APPEARS | Cow1337 online. Any cows? | I smell milk. Suspicious.
PUT_AWAY | They're out there. Chewing. Plotting. | If a cow asks, you never saw me.
FIGHTS | Is it a cow? Doesn't matter! | Tip it over! TIP IT!
FIGHTS_PLAYER | You look like a cow person, noob! | Milk him, master! Take the lot! HAHA!
PLAYER_ATTACKS | He's got leather boots! He's one of THEM! | That noob's all bull, master!
NPC_ATTACKS | Does it have udders? CHECK FOR UDDERS! | You're losing to farm animals now?!
BOSS | That is one big ugly cow!
OWNER_ZERO | Zero! Even a calf would feel insulted! | Zero! Were you trying to pet him? | A cow hits a 1, master. A COW!
OWNER_BIG_HIT | That's a prime cut! | 1337 hit, master! Straight to the bone!
OWNER_HURT | He's tenderising you! | You're being milked, master! | MOOOVE, you useless lump!
OWNER_LOW | Eat a burger! EAT A DAMN BURGER! | You're nearly minced meat! EAT! | Don't die! The cows will hear about it!
NO_FOOD | No food?! There's a whole FIELD of food!
BOTH_LOW | We're going to the slaughterhouse! | Don't let the cows win, master!
OWNER_EATS | Is that beef? Tell me that's beef. | Good! One less of them!
ENEMY_EATS | He's grazing! GET HIM! | If that's cheese, I'm killing him twice!
ENEMY_PRAYS | Pray to the big cow in the sky, noob!
ENEMY_RUNS | STAMPEDE! After him!
PET_MISSES | He mooed at me. I panicked. | My greataxe smells of milk. | That was a warning swing. For the herd.
EFFECT | Beef! | MOO THAT, you filthy grass-muncher!
SPECIAL | 1337 MODE! NO COW IS SAFE! | Welcome to the butcher shop!
WEAK | I hear bells... COWBELLS... | They got to me, master! The herd got to me!
DEFEATED | Moo... never... | They'll put me... on a milk carton...
KILL_PLAYER | Medium rare, bitch! | You've been BUTCHERED, noob!
WINS | Another one for the grinder. | Not a cow, but it'll do.
OWNER_DIES | Killed. Was it a cow? It's always a cow.
OWNER_DIES_PLAYER | You fight well, noob. How do you feel about cows?
OWNER_DIES_WEAK | Please, PLEASE tell me that wasn't a calf.
TELEPORT | We left?! There could have been cows there!
PRAYER_OUT | No prayer! Now you know how a burger feels!
SKULL | Is that a cow skull? It should be a cow skull.
RUN_OUT | You run like you've got four stomachs!
GOOD_DROP | HOLY COW! Sorry. HOLY SHIT! | Sell it! Buy a field! Burn the field!
BAD_DROP | That's bullshit. And I know bullshit.
LEVEL | Level up! 1336 to go! | Stronger! Now fight the herd!
BANK | How many cowhides? That's my boy!
AFK | He's staring at nothing. LIKE A COW. | Blink, or I'm checking you for udders.
SKILL | You could be killing cows right now. | What did that ever do to you? COWS did something!
CARRY | You turned me into a pack animal. Like a COW.
RANDOM | They have four stomachs. What are they hiding? | A cow looked at me once. I moved house. | I've killed 1337 cows. It wasn't enough. | Milk is just cow juice, people! WAKE UP!
"""

    private const val PERDU = """
APPEARS | What did you break THIS time? | I was on my lunch break, you animal.
PUT_AWAY | Finally. My shift is over. | You're not getting a receipt for this.
FIGHTS | THIS is for every broken platebody! | Out of the way! I'm off the clock!
FIGHTS_PLAYER | Your gear breaks, you pay ME, dumbass! | I'm taking your stuff! Lost property, my arse!
PLAYER_ATTACKS | Watch the armour! I JUST FIXED THAT! | He's scratching my work! KILL THE BASTARD!
NPC_ATTACKS | Don't let it chew on that! That's 400k in repairs! | Do you know how hard blood is to get out?!
BOSS | No. No no no. My insurance does not cover that.
OWNER_ZERO | Zero. Should I repair your arms next? | Zero! I've had complaints that hit harder! | That weapon isn't broken. YOU are.
OWNER_BIG_HIT | HA! Bring me THAT bill! | Now somebody ELSE needs repairs!
OWNER_HURT | That's a dent! That's a DENT! | Do you think plate legs grow on trees?! | I can't glue you back together, genius!
OWNER_LOW | EAT! I don't do refunds on corpses! | Eat, moron! You still owe me money! | You're falling apart! I'd know!
NO_FOOD | No food, no plan, no money. My typical customer.
BOTH_LOW | We're both beyond repair! | I should have stayed at the Grand Exchange!
OWNER_EATS | Crumbs. On the armour I polished. Lovely. | Don't get sauce in the chainmail!
ENEMY_EATS | Yes, take your time! I'm paid by the hour! | He's having lunch! I NEVER HAD LUNCH!
ENEMY_PRAYS | Prayer won't fix that breastplate, pal.
ENEMY_RUNS | They always run when the bill comes!
PET_MISSES | Do you KNOW how heavy this thing is?! | My back! My bloody back! | Fine! That one's on the house!
EFFECT | Out of warranty! | That's coming out of your deposit!
SPECIAL | I'VE HAD ENOUGH OF YOU ALL! | COMPLAIN ABOUT THIS, YOU PRICK!
WEAK | My glasses! Mind the GLASSES! | I don't get paid enough for this shit!
DEFEATED | I want... to speak... to my manager... | Closed... until... further notice...
KILL_PLAYER | That'll be five million. Plus tax, bitch! | Collect your crap from my counter!
WINS | Next customer! | And it was STILL cheaper than repairing it.
OWNER_DIES | Great. Another box of your junk to sort.
OWNER_DIES_PLAYER | Kill him again tomorrow. I'm on commission.
OWNER_DIES_WEAK | How do I even write THAT on the form?!
TELEPORT | Leaving without paying? Typical.
PRAYER_OUT | I repair armour. Not faith.
SKULL | A skull?! Do you know what that does to my workload?!
RUN_OUT | Worn out. Like everything you own.
GOOD_DROP | THERE'S my payment! Hand it over! | Lovely! That covers about half your debt!
BAD_DROP | Not even I would charge you for that rubbish.
LEVEL | Congratulations. Now break things faster. | A level up! My prices went up too!
BANK | Oh, so you DO have money!
AFK | Excuse me, sir? The shop is closing. | Hello? Fine. I'm charging you for the waiting time.
SKILL | You're ruining that tool. I can hear it. | Oh good, more things for you to break.
CARRY | Oh, now I'm the DELIVERY service too?!
RANDOM | You people die on purpose. I can tell. | One more broken cape and I SNAP. | I had dreams once. Then I learned to repair. | Who loses the same helmet FOUR TIMES?!
"""

    private const val SARA = """
APPEARS | Behold! The righteous have arrived! | Kneel. Properly. Straighten that back.
PUT_AWAY | You will be judged for this. | I shall pray for your tiny manners.
FIGHTS | In the name of order: STAND STILL! | Your punishment has been approved!
FIGHTS_PLAYER | Donate your loot to a holy cause, noob! Us! | Repent! And drop the gear while you're at it!
PLAYER_ATTACKS | He strikes the chosen idiot! Smite him! | Violence! How dreadful! Hit him back harder!
NPC_ATTACKS | Unclean! UNCLEAN! | It didn't even say hello before biting you.
BOSS | An abomination. It isn't even wearing trousers.
OWNER_ZERO | Zero. Even my patience hits harder. | A miss. I shall note it in the big book. | You swing like a drunk monk.
OWNER_BIG_HIT | DIVINE! I take full credit! | Yes! Smack the sin right out of him!
OWNER_HURT | Suffering builds character. You had none. | Turn the other cheek! No! The OTHER one! | That bruise is a blessing. Probably.
OWNER_LOW | EAT, you holy moron! | Do not make me write your funeral speech! | This is not your time! It's Tuesday!
NO_FOOD | You brought no food?! Damn it! Forgive my language!
BOTH_LOW | We shall be martyrs! I hate being a martyr! | The light! I see the light! BLOODY HELL, THE LIGHT!
OWNER_EATS | You did not wash your hands. | Bless this shark. Swallow, you heathen!
ENEMY_EATS | Gluttony! That's a sin! | Look at him stuff himself. No table manners.
ENEMY_PRAYS | Wrong number, noob. He's on MY side.
ENEMY_RUNS | You may run from me, but not from ORDER!
PET_MISSES | The sun was unholy. | A test of your faith. You failed. | I meant to smite the ground.
EFFECT | Smitten! | That was for your own good!
SPECIAL | YOUR PRAYERS HAVE BEEN CANCELLED! | I shall take those prayers back, thank you!
WEAK | My robe is stained! MY WHITE ROBE! | This is highly inappropriate!
DEFEATED | I shall... file... a complaint... | White... was a mistake...
KILL_PLAYER | Forgiven! Now give me your bank! | Go and sin no more, bitch! Oh dear. Sorry.
WINS | Order is restored. | Another soul saved. Well, removed.
OWNER_DIES | He was a good... he was a... he was there.
OWNER_DIES_PLAYER | Congratulations on the murder. Shall we pray?
OWNER_DIES_WEAK | I will tell them it was a dragon. You're welcome.
TELEPORT | We did not flee. We retreated with dignity.
PRAYER_OUT | OUT OF PRAYER?! In front of ME?!
SKULL | A skull! Take that filthy thing off your head!
RUN_OUT | Laziness! Also a sin!
GOOD_DROP | A gift from above! Ten percent is mine! | Praise the loot! I mean the light!
BAD_DROP | Be grateful. No, you're right, it's crap.
LEVEL | You have grown! From hopeless to nearly hopeless! | A level! I prayed for two!
BANK | So much gold! So few donations!
AFK | Meditating? I'm proud. Oh. He's just gone. | Wake up! It's time for the second sermon!
SKILL | Honest work! How rare for you! | Idle hands steal. Keep going.
CARRY | I am a holy man, not a donkey!
RANDOM | I have written down everything you did today. | My staff has a star on it. What have YOU got? | Zammy borrowed my cape. It came back on fire. | Swear again and I'll wash your mouth, damn it.
"""

    private const val ZAMMY = """
APPEARS | Did somebody order CHAOS? | I'm here to make everything worse!
PUT_AWAY | I'll burn a hole in this bag! | You can't lock up evil! Hey! HEY!
FIGHTS | BURN, BABY, BURN! | I'll set it on fire and see what happens!
FIGHTS_PLAYER | We'll rob you blind and torch the rest! HAHA! | Pay up, noob, or your eyebrows go first!
PLAYER_ATTACKS | Ooh, a fight! I put money on HIM! | Stab him in the back! No? Can I?
NPC_ATTACKS | Let it live. I like its attitude. | Set your trousers on fire! It'll let go!
BOSS | I think I dated that.
OWNER_ZERO | Zero! I'd fire you, but I'm keeping it literal! | Zero! Cheat! Kick sand in his face! | Pathetic! I LOVE it! No, wait, I don't!
OWNER_BIG_HIT | SCREAM FOR ME, BABY! | Evil! Pure evil! I'm so proud!
OWNER_HURT | Ha! That looked painful! Do it again! | Bleed on HIM! It stains! | Being on fire hurts more, trust me!
OWNER_LOW | EAT! I'm not done ruining your life! | Eat, arsehole! I hate job interviews! | Your soul is slipping out! TUCK IT IN!
NO_FOOD | No food! Eat HIM!
BOTH_LOW | WE'RE BOTH GOING TO HELL! Mine has a pool! | Quick, betray each other! Oh, we're a team?
OWNER_EATS | Steal HIS food next time, coward! | You bought that? With MONEY? Weak.
ENEMY_EATS | I poisoned that one! No? I SHOULD HAVE! | Let me season that with FIRE!
ENEMY_PRAYS | Aww, he's praying! I'm going to laugh SO hard!
ENEMY_RUNS | Run, little noob! I like my meat warm!
PET_MISSES | I burned his shadow. | I was distracted by my own evil. | Whoops. There goes the scenery.
EFFECT | Crispy! | Smells like burnt noob!
SPECIAL | I'LL BURN THE MAGIC RIGHT OUT OF YOU! | YOUR SPELLBOOK IS ASHES NOW, BITCH!
WEAK | Is that MY smoke?! | I'm being out-evilled! OUTRAGEOUS!
DEFEATED | See you... downstairs... | Tell Sara... I keyed... his chapel...
KILL_PLAYER | BURN IN YOUR OWN LOOT! HAHAHA! | Another soul for the barbecue!
WINS | Well done. Extra crispy. | That was naughty. More.
OWNER_DIES | Finally! I'm FREE! ...Now what?
OWNER_DIES_PLAYER | You're evil! I like you! Got room for one more?
OWNER_DIES_WEAK | Hell just called. They're laughing too.
TELEPORT | You ran! Deceitful! Cowardly! I approve!
PRAYER_OUT | Good! Now sell your soul instead! Fair price!
SKULL | Red skull, black heart! You're one of us now!
RUN_OUT | Shall I light a fire under your arse? It helps!
GOOD_DROP | Hide it! Tell nobody! Lie to your friends! | MONEY! THE ROOT OF ALL FUN!
BAD_DROP | Burn it. Burn the thing that dropped it too.
LEVEL | More power! Now abuse it! | A level! Use it for evil! Or tax fraud!
BANK | One spark in here and it all goes up. Just thinking.
AFK | He's away. Shall I sell his kidneys? | Psst. Anyone want to buy a master?
SKILL | Burning it is a skill too! | Honest work? You disgust me!
CARRY | I put something of mine in your bag. It ticks.
RANDOM | I didn't start the fire. This time. | Sara cries when you touch his robe. Try it. | I have a plan. It's mostly arson. | Your soul is worth 12 coins. I checked.
"""

    private const val GUTHIX = """
APPEARS | Who dares wake the forest? | I was asleep. I was SO nicely asleep.
PUT_AWAY | Good. Back to my nap. | Mind the moss on my back.
FIGHTS | Nature is pissed off! | You stepped on a flower. DIE.
FIGHTS_PLAYER | Your loot upsets the balance! Hand it over! | I'll compost you, noob!
PLAYER_ATTACKS | He hits you. You hit him. See? Balance. | Go away, noob! You're standing on a mushroom!
NPC_ATTACKS | Don't hurt it! It's endangered! Oh, it bites? KILL IT! | It's only hungry, master. Give it a finger.
BOSS | That thing eats whole forests. I hate it already.
OWNER_ZERO | Zero. The balance leans heavily to HIS side. | Another zero. A leaf falls harder. | Be one with the target. No. HIT it.
OWNER_BIG_HIT | WHOA! Even the squirrels looked up! | That tipped the scales! And him!
OWNER_HURT | Pain is natural. So is getting your arse kicked. | You bend like a reed. A stupid reed. | Rub some mud on it!
OWNER_LOW | EAT! Something green for once! | You're withering, you daft weed! EAT! | I am NOT planting a tree on you today!
NO_FOOD | No food! Lick the moss! It's mostly safe!
BOTH_LOW | We return to the soil, master! BLOODY EARLY! | Bury me under an oak! A nice one!
OWNER_EATS | That fish had a family. | At least throw the bones to the badgers.
ENEMY_EATS | Overfishing! That's what this is! | Chew quietly! There's an owl asleep!
ENEMY_PRAYS | You could also just hug something, noob.
ENEMY_RUNS | He flees like a deer! An ugly, heavy deer!
PET_MISSES | I yawned. | The wind asked me not to. | I didn't want to hit the butterfly.
EFFECT | Thorns, bitch! | Nature always collects!
SPECIAL | YOUR ARMOUR ROTS AWAY! | CLAWS OUT! LEAVES OFF! DEFENCE DOWN!
WEAK | I'm shedding leaves! That's BAD! | I need sunlight and a nap!
DEFEATED | Back... to... bed... | Water my... plants...
KILL_PLAYER | Balance restored! Your bank is now ours! | You'll make lovely fertiliser!
WINS | The worms say thanks. | Quiet again. Lovely.
OWNER_DIES | He's part of the soil now. Bit salty.
OWNER_DIES_PLAYER | You killed him. Now plant something. It's only fair.
OWNER_DIES_WEAK | The food chain has a floor. You found it.
TELEPORT | We migrated. Like geese. Cowardly geese.
PRAYER_OUT | You ran dry. You should have rained more.
SKULL | A skull is just a flowerpot, master.
RUN_OUT | Trees don't run. Trees live a thousand years.
GOOD_DROP | Ooh! Does it grow if we bury it? | Wealth! Buy a forest! Sack the loggers!
BAD_DROP | It's biodegradable. That's all I can say for it.
LEVEL | You've grown a ring! | A new level! Slow and steady, you old stump!
BANK | Are those LOGS?! How many did you MURDER?!
AFK | He has taken root. How beautiful. | A bird landed on him. Nobody move.
SKILL | Leave some for the squirrels! | Did you ask nature first? No. You never ask.
CARRY | I'm a druid, not a wheelbarrow, you muppet.
RANDOM | Zzz... what? I'm balanced. I'm awake. | I hugged a cactus once. Balance has a price. | Sara and Zammy are fighting again. I hid. | You smell like chopped yew. I'm watching you.
"""

    private const val STRANGER = """
APPEARS | You didn't see me. | Psst. Got any diamonds?
PUT_AWAY | I was never here. | Good. It's dark in there. Perfect.
FIGHTS | Nothing personal. | He'll never know. Well, now he will.
FIGHTS_PLAYER | Your diamonds or your kidneys, noob. | Don't scream. It spoils the mood.
PLAYER_ATTACKS | Somebody paid him. Wasn't me. This time. | Amateur. He attacked you from the FRONT.
NPC_ATTACKS | I know a guy who can make it disappear. Me. | It has seen my face. It must die.
BOSS | For that one I charge double.
OWNER_ZERO | Zero. Did you stab his shadow? | Zero again. You're blowing our cover. | Pointy end first, genius.
OWNER_BIG_HIT | Clean. Quiet. Professional. Well, two of those. | Remind me never to turn my back on you.
OWNER_HURT | Try not to bleed on the evidence. | You're supposed to dodge the knives. | That's going to leave a trail.
OWNER_LOW | Eat, fool! Dead men don't pay! | EAT! You still owe me four diamonds! | You look like one of my targets! EAT!
NO_FOOD | No food. No exit. Who planned this shit?
BOTH_LOW | We're compromised! Burn the papers! | If we die, we die anonymous!
OWNER_EATS | Did you check that for poison? I know I did. | Eat fast. Someone's watching. It's me.
ENEMY_EATS | Enjoy it, noob. I touched it earlier. | A last meal. How convenient.
ENEMY_PRAYS | Nobody up there knows my name either.
ENEMY_RUNS | He knows too much! Don't let him leave!
PET_MISSES | A distraction. All part of the plan. | You saw nothing. | He moved. They never move.
EFFECT | Feeling green, noob? | It's in your blood now. Bye.
SPECIAL | One for the money. One for the diamonds! | Stab stab, motherfucker!
WEAK | They're onto me! | Damn. That's MY blood on the floor.
DEFEATED | I was... never... here... | Tell nobody... my name... is Kev...
KILL_PLAYER | Accident. He fell on my knife. Twice. | Check his pockets. Then his other pockets.
WINS | Job done. Send the bill. | No witnesses.
OWNER_DIES | Wasn't me. I have an alibi.
OWNER_DIES_PLAYER | Nice work, noob. Looking for a partner?
OWNER_DIES_WEAK | I'm changing my name again. For shame.
TELEPORT | Good escape. Did you wipe the fingerprints?
PRAYER_OUT | Nobody's protecting you now. Just saying.
SKULL | A skull. So much for keeping a low profile.
RUN_OUT | You breathe like a cow in a library. Shh!
GOOD_DROP | That fell off a cart. If anyone asks. | Split it. I hold the knife, you hold the rest.
BAD_DROP | I've stolen better shit from beggars.
LEVEL | Congratulations. Now you're worth more dead. | Stronger. I'll need a bigger dagger. For... work.
BANK | Interesting. What time do the guards change?
AFK | He's asleep. Check him for diamonds. | Act natural. He might be a guard.
SKILL | A cover job? Smart. Very boring, very smart. | Keep doing that. I'm robbing the place.
CARRY | What's in the bag? No. Don't tell me. Less to deny.
RANDOM | Has anyone been asking about me? Good. | This hood is not a disguise. It's a lifestyle. | I had four diamonds once. Some hero got them. | If I disappear, it was the vampyre.
"""

    private const val HOPELESS = """
APPEARS | You called? I was busy being dead. | I crawled all the way here. For you.
PUT_AWAY | Back in the dark, then. | It's fine. Everybody leaves me.
FIGHTS | Let me hold you. Forever. | Come lie down with me. It's cold here.
FIGHTS_PLAYER | You smell of hope, noob. I'll fix that. | Give me your legs. I lost mine.
PLAYER_ATTACKS | Another one who thinks he'll win. How sad. | He'll break your heart, master. I'll break his feet.
NPC_ATTACKS | Let it bite you. It won't help. | It wants you, master. I wanted you first.
BOSS | I've died in front of bigger things.
OWNER_ZERO | Zero. I know that feeling. | Zero again. Lie down on the floor with me. | Even I am losing hope in you, master.
OWNER_BIG_HIT | For a second I felt something. | He cracked! Did you hear that? CRACK!
OWNER_HURT | Does it hurt? Good. Then you're not me yet. | You're leaking, master. | Every wound brings you closer to me.
OWNER_LOW | Eat... or stay with me... your choice. | The floor is nice, master. You'll see. | EAT! I don't want to share my grave!
NO_FOOD | No food. No hope. Finally, somebody like me.
BOTH_LOW | We're both dying! It's so romantic! | Hold my hand, master. The other one. That's it.
OWNER_EATS | You chew so loud. | Eating won't fill the hole. I tried.
ENEMY_EATS | Yes. Eat. What he swallows, I taste. | Thank you for the meal, you stupid bastard.
ENEMY_PRAYS | I prayed too. Look at me now.
ENEMY_RUNS | Run. I'm slow. But I never, ever stop.
PET_MISSES | I'll just crawl a bit closer. | Missed. Story of my life. All three of them. | Stand still, please. My arms are tired.
EFFECT | Mmm. Is that shark? | I ate that before you did.
SPECIAL | GIVE UP! GIVE UP LIKE I DID! | Look under my hair, noob. LOOK!
WEAK | I can feel the third one coming. | Not again. I've only just got up.
DEFEATED | Finally... no... I'm coming back... | Three times... was enough... for today...
KILL_PLAYER | He looks so peaceful. I hate it. | Lie still, noob. The first night is the worst.
WINS | Everything ends. That one ended first. | It stopped moving. They always do.
OWNER_DIES | Welcome, master. I kept a place for you.
OWNER_DIES_PLAYER | He killed you! Do you want to crawl back too?
OWNER_DIES_WEAK | You died to THAT? Even I feel bad.
TELEPORT | You can go anywhere. I'm already there.
PRAYER_OUT | They stopped listening to you as well?
SKULL | A skull. It suits you. You look like my mother.
RUN_OUT | Crawl, master. It's easier. I'll show you.
GOOD_DROP | Something beautiful. It'll break. Everything breaks.
BAD_DROP | That's what hope gets you. Junk.
LEVEL | Higher. So you can fall further. | You grew. I only ever get smaller.
BANK | All that gold and nobody to hold it.
AFK | Are you dead? Move over. | I'm right behind you, master. Don't look.
SKILL | You work so hard. It will not matter. | I'll just watch. With both eyes. Under here.
CARRY | Put it on my back. I'm used to carrying weight.
RANDOM | It's cold at the bottom of the rift. | Can you comb my hair? Nobody ever dares. | I died twice before breakfast. | Shh. It heard us.
"""

    private const val REAPER = """
APPEARS | BOO! Hahaha! Look at your face! | AAAAAH! Scared you, didn't I?
PUT_AWAY | I'll be under your bed. | Check your wardrobe tonight.
FIGHTS | Look at me. LOOK AT ME! | I know what you're afraid of. It's me.
FIGHTS_PLAYER | I can hear your heart from here, noob! | Go on, scream. They all scream!
PLAYER_ATTACKS | He isn't brave, master. He just hasn't seen me yet! | Turn off the light. I'll handle him.
NPC_ATTACKS | It's afraid! I can smell it! It stinks! | Let it look me in the mouth.
BOSS | So big. And it still checks under its bed.
OWNER_ZERO | Zero? Try making a scary face! | Zero again. Your hands are shaking! | Boo! ...No? Just trying to help you hit something.
OWNER_BIG_HIT | THAT made him jump! | He nearly wet his robes!
OWNER_HURT | You screamed! I heard it! Do it again! | That one gave me goosebumps. I don't even have skin! | Careful, only I get to scare you to death!
OWNER_LOW | Your heart's skipping, master! EAT! | EAT! I'm not done frightening you! | One more hit and I'll have to haunt your corpse!
NO_FOOD | No food left! Now THAT'S a horror story!
BOTH_LOW | We're going to die! AAAAAAH! For real this time! | I'm scared too, all right?! ARE YOU HAPPY NOW?!
OWNER_EATS | Is it dead? Did you check? | There was an eye in that. I saw it blink.
ENEMY_EATS | He's eating with his hands shaking! Look! | I hope he chokes on his own scream!
ENEMY_PRAYS | He's praying. They always do, near the end.
ENEMY_RUNS | YES! RUN! I LOVE IT WHEN THEY RUN!
PET_MISSES | He flinched! That still counts! | I was only stretching my jaw. | You ducked. You PEED a bit, but you ducked.
EFFECT | Look at him shake! He can't hold his sword! | That's the smell! That's FEAR, baby!
SPECIAL | AAAAAAAAAAAAAAAAH! | LOOK BEHIND YOU! No, HERE!
WEAK | You can't kill fear! ...Can you? | Ow! OW! That's not in the story!
DEFEATED | I'll see you... in your sleep... | The light... turn off... the light...
KILL_PLAYER | Scared to death! Literally! Hahaha! | He died with his eyes open. My favourite.
WINS | Its heart just stopped. Lovely. | Next! Who's next? Anyone behind that door?
OWNER_DIES | Master? Master?! Ha. Good one. ...Master?
OWNER_DIES_PLAYER | He scared you to death! That's MY job!
OWNER_DIES_WEAK | That thing isn't even scary! I'm insulted!
TELEPORT | Poof! I love it when they think I've gone.
PRAYER_OUT | Nobody's watching over you now. Only me.
SKULL | Ooh, a skull! We match! Now everybody can hunt you.
RUN_OUT | Never stop running, master. Haven't you seen the films?
GOOD_DROP | EEEEK! Look at that! LOOK AT THAT!
BAD_DROP | The real horror is this drop.
LEVEL | You're harder to frighten now. I like a challenge. | Another level! I was hiding behind it!
BANK | A dark vault full of old bones? Can we live here?
AFK | He's not looking. Now. NOW! | I've been standing behind you for ten minutes.
SKILL | You're so quiet. It's TOO quiet. | Did you hear that? Keep working. It was probably nothing.
CARRY | What's in there? Is it a head? Tell me it's a head.
RANDOM | There's something behind you. | Did you lock the door, master? Are you sure? | Don't blink. | Somebody just said your name. Not me.
"""

    private const val SPOOKY = """
APPEARS | Rise, my darlings. Your queen is here. | Kneel, or be raised kneeling.
PUT_AWAY | A queen does not go in a BAG! | I'll be in my crypt, then.
FIGHTS | I need some fresh bones. | You will look lovely without the skin.
FIGHTS_PLAYER | I'll put your skull on my staff, noob! | Your mother will clap when I make you dance!
PLAYER_ATTACKS | Kill him quickly, master. I like them fresh. | Ooh, he brought me his bones himself.
NPC_ATTACKS | Down, beast. You may serve me when you're dead. | Don't break its ribs! I need those!
BOSS | What a spine! I want it over my fireplace.
OWNER_ZERO | Zero. My dead grandmother hits harder. I'd know. | Another zero! My hand could do that! | Shall I replace you with a skeleton?
OWNER_BIG_HIT | I heard a rib go! Delicious! | Oh, master. Do that again. Slower.
OWNER_HURT | Careful with that body. It's mine later. | You're bleeding on my robes! | Don't damage the skull, please!
OWNER_LOW | Eat, fool, or work for me forever! | EAT! You make a terrible corpse! | One foot in the grave, master. I dug it myself.
NO_FOOD | Out of food? Then I'll start measuring you.
BOTH_LOW | If I fall, every grave here opens! | Nobody buries a queen twice!
OWNER_EATS | Leave the bones for me. | You eat like the living. Disgusting.
ENEMY_EATS | Fattening himself up. How thoughtful. | Swallow well. It's your last supper, bastard.
ENEMY_PRAYS | The gods don't answer my calls either, dear.
ENEMY_RUNS | The dead are very fast, noob. Keep running!
PET_MISSES | You moved. Corpses don't move. Well, mine do. | I meant to open that grave behind you. | The hand did that. Bad hand!
EFFECT | Hold him, my little hand! Hold him tight! | Did something touch your ankle? Hihihi!
SPECIAL | RISE! RISE AND FEAST! | Come up, my children! Dinner is served!
WEAK | You cut my robe! That was Karl's skin! | You dare make a queen bleed?!
DEFEATED | I will... rise... I always do... | Bury me... shallow...
KILL_PLAYER | Welcome to the family, noob. You start on Monday. | Such a pretty skull. Hand, fetch!
WINS | Another one for the choir. | Up you get. No? Later, then.
OWNER_DIES | Finally! I've got such plans for you, master!
OWNER_DIES_PLAYER | Nice kill. Can I keep the body?
OWNER_DIES_WEAK | I won't raise you for that. I'm embarrassed.
TELEPORT | The hand didn't hold on! Wait, there it is.
PRAYER_OUT | Good. All that praying gave me a headache.
SKULL | Now THAT is a crown.
RUN_OUT | You're out of breath? I stopped breathing years ago.
GOOD_DROP | Fit for a queen. Hand it over. | A treasure! Did anybody die for it? Good.
BAD_DROP | I've pulled better things out of coffins.
LEVEL | Stronger bones already. I'm so proud of you. | You're getting better. You'll make a fine skeleton.
BANK | So many vaults and not one body. What a waste.
AFK | He's cold. He's stiff. He's MINE! | Don't wake him. I'm nearly done measuring.
SKILL | A queen doesn't work. She watches. | My skeletons could do that, you know. For free.
CARRY | Is somebody in there? Knock if you're dead.
RANDOM | Something's knocking under the floor. It's for me. | Where's my hand? No, the other one. | I had a king once. He's the staff now. | It's far too sunny here. Kill something.
"""

    private const val GHOST = """
APPEARS | Whooooo called me? | Did you feel that cold? That was me.
PUT_AWAY | I'll go through the wall, thank you. | You'll still hear me at night.
FIGHTS | I'll be the last thing you don't see. | Come here. It only hurts once.
FIGHTS_PLAYER | Boo, you son of a bitch! | I've got a ballista and nothing left to lose!
PLAYER_ATTACKS | He walks right through me. How rude. | Shoot first, master. Haunt later.
NPC_ATTACKS | It looked straight through me! They all do! | Pup! Bite! Good dead boy!
BOSS | It'll make a big ghost. I hope it's housetrained.
OWNER_ZERO | Zero. Are you sure YOU'RE not the ghost? | Zero again. Your sword goes through him like I do. | I've seen curtains hit harder.
OWNER_BIG_HIT | I felt that one, and I can't feel anything! | His soul nearly came out!
OWNER_HURT | Stay on that side, master. It's crowded here. | You're turning as pale as me! | Hey! Hands off my living one!
OWNER_LOW | I can see your soul, master! PUT IT BACK! | Don't go into the light! EAT! | EAT! There's only room for one ghost here!
NO_FOOD | No food? I haven't eaten in four hundred years.
BOTH_LOW | We're fading, master! Both of us! | See you on the other side! It's awful there!
OWNER_EATS | I miss food. I miss having a stomach. | Let me smell it. ...Nothing. Damn.
ENEMY_EATS | Go on, make me jealous, you living prick! | Enjoy your last warm meal.
ENEMY_PRAYS | Wrong number, noob. I checked.
ENEMY_RUNS | You can't outrun a draught!
PET_MISSES | It went right through him. That's MY trick! | This thing weighs more than I do. | I sneezed. Ghosts sneeze. Shut up.
EFFECT | Fetch, my pup! Bring it to master! | Good boy! Who's a good dead boy?
SPECIAL | Now you see me... | Hit THIS, noob! Oh wait. You can't!
WEAK | You put a hole in my sheet! | I'm already dead! Why does this HURT?!
DEFEATED | I'm... fading... for real... | Look after... my pup...
KILL_PLAYER | Mind the step, noob. Everybody trips on it. | He's a ghost now. Poor thing. He'll be so bored.
WINS | One more soul. Pup, leave it. LEAVE it. | It's lighter now. I know the feeling.
OWNER_DIES | You see? It's not so bad. A bit draughty.
OWNER_DIES_PLAYER | I'll haunt him for you. All night. Every night.
OWNER_DIES_WEAK | You'll be famous over here. As a joke.
TELEPORT | I could've just floated there, you know.
PRAYER_OUT | The line is dead. I'd know.
SKULL | Now they can all see you. I wish they could see me.
RUN_OUT | Have you tried not having legs?
GOOD_DROP | Oh! I almost had a heartbeat! | Pup dug that up. I'm sure of it.
BAD_DROP | I've left better things behind when I died.
LEVEL | Ooh! I got a chill. And I AM the chill. | You keep growing. I've been thirty for centuries.
BANK | I walked through that vault once. Nice shoes in there.
AFK | Has he died? Pup, sniff him. | It's so quiet. Almost like home.
SKILL | I used to have hobbies. Then I had a funeral. | I'd help, but my hands go through it.
CARRY | Careful with that. It's got my sheets in it.
RANDOM | I left the candles on when I died. It bothers me. | Somebody is standing on my grave. I can tell. | Don't whistle at night, master. I'll think it's for me. | Pup buried a bone. It was his own.
"""

    private const val AMLODD = """
APPEARS | The general has arrived! At ease! | Who scratched my boots? I'll have him shot!
PUT_AWAY | This is not a retreat. It's a storage strategy. | Generals don't fit in bags! I outrank this bag!
FIGHTS | Chaaarge! You first, master! | I have a plan. It starts with you getting hit.
FIGHTS_PLAYER | Surrender your loot and I may spare your boots! | Noob at twelve o'clock! FIRE AT WILL!
PLAYER_ATTACKS | We're under attack! Somebody hold my horn! | An ambush by ONE noob? I'm insulted!
NPC_ATTACKS | Enemy contact! It smells worse than our kitchen! | It bit you, master. Write that in the report.
BOSS | Plan A: you die. Plan B: you die slower.
OWNER_ZERO | Zero. I'm taking away one of your medals. | Zero again! I'm demoting you to potato peeler! | That's it. You're a potato now.
OWNER_BIG_HIT | Medal! Give that lunatic a medal! | Textbook! I shall say it was my idea!
OWNER_HURT | Hold the line, master! You ARE the line! | The line is bleeding! Hold it anyway! | I'm drafting a letter to your mother.
OWNER_LOW | EAT, SOLDIER! THAT'S AN ORDER! | Eat now or I'll court-martial your corpse! | Medic! MEDIC! Oh damn, I'm the medic!
NO_FOOD | Out of rations?! Who planned this war?! Oh. Me.
BOTH_LOW | Plan C, master! There is no plan C! | It has been an honour! No, it hasn't! RUN!
OWNER_EATS | An army marches on its stomach. You waddle on yours. | Rations confirmed. Back to being hit!
ENEMY_EATS | The enemy has a supply line! Cut his bloody fork! | He's got sharks! Why haven't WE got sharks?!
ENEMY_PRAYS | He's calling for backup! From the SKY!
ENEMY_RUNS | The enemy retreats! Chase him! I'll wave the flag!
PET_MISSES | That was a warning. The next one is also a warning. | I was shooting at his morale.
EFFECT | Direct hit! | Mark that one on the map!
SPECIAL | Behold, military genius! | FULL SALUTE!
WEAK | I've been hit! In the pride! | Tell my boots I polished them with love!
DEFEATED | Bury me... with my boots... | The war is lost... blame the cook...
KILL_PLAYER | Enemy destroyed! Loot him before he respawns! | Another noob for the war museum!
WINS | Victory! Put up a statue! Of me! | The battlefield is ours! It needs a mop.
OWNER_DIES | We lost one man today. The useless one.
OWNER_DIES_PLAYER | I surrender! What are the snacks like on your side?
OWNER_DIES_WEAK | Killed by THAT? I'm burning all the records!
TELEPORT | Tactical withdrawal! Brave, brave withdrawal!
PRAYER_OUT | Our air support is gone! Pray manually!
SKULL | A skull? Excellent. Now we're a target WITH a hat.
RUN_OUT | On your feet, soldier! No? Then crawl!
GOOD_DROP | War booty! Ten percent goes to my boots! | THIS is why we invade people!
BAD_DROP | We went to war for this crap?
LEVEL | Promoted! You now outrank the bucket! | Well done! You may carry my OTHER boots!
BANK | So this is the war chest. It's mostly junk.
AFK | Sentry asleep! I'm eating his rations! | Man down! Oh. He's making a sandwich.
SKILL | Labour duty. Exactly where I'd put you. | Work faster! Wars don't pay for themselves!
CARRY | I'm a general! Generals don't do luggage!
RANDOM | I've never lost a war. I've never finished one either. | Blue is the colour of victory. And of my toes. | One day they'll name a pigeon toilet after me. | Has anybody seen my horse? I haven't got one.
"""

    private const val CADARN = """
APPEARS | One word about my hair. ONE. WORD. | These are WAR pigtails.
PUT_AWAY | Careful! It took three hours to get them level! | If you flatten my hair I'll flatten you!
FIGHTS | Laugh at my hair and you die laughing! | My beard says no. My arrow says goodbye.
FIGHTS_PLAYER | What did you say about my pigtails, noob?! | Pink is your last colour, bitch!
PLAYER_ATTACKS | Did he just touch my master? Hold my hairbrush. | Nobody bullies my master! That's MY job!
NPC_ATTACKS | It's biting you! Has it got no manners?! | Get your claws off him, you ugly carpet!
BOSS | Look at the size of that! Imagine the shampoo!
OWNER_ZERO | Zero. And they laugh at ME? | Zero again? My ponytail hits harder! | Look! LOOK! I hit a fly with my left pigtail!
OWNER_BIG_HIT | THAT is how you ruin a haircut! | Grrraaah! I felt that in my beard!
OWNER_HURT | Hey! He's messing up your face! That's hard to do! | Block with your ugly side! Any side! | Right. I'm taking my earrings off.
OWNER_LOW | Eat, or I'll braid your intestines! | EAT! I'm not doing your funeral make-up! | Swallow something! ANYTHING! Not my brush!
NO_FOOD | No food?! You can have my beard crumbs!
BOTH_LOW | We're dying, master! How's my hair?! | If we die, we die FABULOUS!
OWNER_EATS | Good. Now wipe your chin, you animal. | That's it, big bites. Think of your thighs!
ENEMY_EATS | Go on, eat! You'll need the calories in hell! | He chews with his mouth open! Kill him twice!
ENEMY_PRAYS | Pray for a decent haircut while you're at it!
ENEMY_RUNS | Come back! We were bonding!
PET_MISSES | Hair in my eyes! Shut up! | The wind took my ponytail. The ponytail took my aim.
EFFECT | Did that tickle, sweetheart? | Right in the fringe!
SPECIAL | Unleash the pigtails! | This one's for the hairdresser!
WEAK | They cut a lock off! THEY CUT A LOCK OFF! | I'm bleeding on my conditioner!
DEFEATED | Tell them... it was... a wig... | Not... the hair...
KILL_PLAYER | Who looks stupid NOW, noob? You! Dead AND stupid! | I'm keeping his scalp. For extensions.
WINS | And I didn't lose a single hairpin! | Beaten by a man in pink. Tell your friends!
OWNER_DIES | You die and I have to walk home in THIS hair?!
OWNER_DIES_PLAYER | You killed him?! Fine. Can you do a French braid?
OWNER_DIES_WEAK | Killed by that little shit? And I'M embarrassing?
TELEPORT | Whoa! Static! Now they're standing up!
PRAYER_OUT | Out of prayer! Use bad language instead!
SKULL | Ooh, a skull! Bring me one with a little bow!
RUN_OUT | You're sweating like a pig! And I'd know a pigtail!
GOOD_DROP | Jackpot! That's a year of hairspray! | Gimme! I'll pin it to my cape!
BAD_DROP | Even I wouldn't wear that.
LEVEL | You grew! Now grow some hair on that chest! | A level! Come here, I'm giving you a ribbon!
BANK | All that money and THAT is your haircut?
AFK | If he doesn't move, I'm putting curlers in. | He's asleep. Pass me the lipstick.
SKILL | Mind your nails, love. | I used to do honest work. Then I bought ribbons.
CARRY | Watch the hair! WATCH the bloody hair!
RANDOM | I lost a bet in Lletya. I won everything since. | The last man who pulled my pigtail eats soup now. | It's not pink. It's 'raw meat'. | Real men brush a hundred times a side.
"""

    private const val CRWYS = """
APPEARS | You have no idea how powerful I am! Neither have I! | This isn't even my real hair colour!
PUT_AWAY | You can't bag this much POWER! | I'll train in here! In the dark! Between the socks!
FIGHTS | I've waited three weeks to throw this punch! | Finally! An opponent who can hold still!
FIGHTS_PLAYER | His power level is... wait... it's a bloody three! | I'll give you a head start, noob. To the grave.
PLAYER_ATTACKS | Fool! You've attacked my weakest friend! | Stand back, master! I'll shout for ten minutes first!
NPC_ATTACKS | It's strong! No, wait. You're just weak. | I sense great evil! And wet dog!
BOSS | At last! Somebody my size! Times forty!
OWNER_ZERO | Zero? You must be hiding your true power! | Zero again. You're hiding it REALLY well. | There's no true power, is there?
OWNER_BIG_HIT | INCREDIBLE! His muscles screamed! | So THAT'S your second form! It's sweaty!
OWNER_HURT | Good! Pain makes you stronger! Mostly deader! | Don't block! It's character development! | That's enough character. Block. BLOCK!
OWNER_LOW | EAT! The show isn't over yet! | Use your last strength! TO CHEW! | You can't die! You're not interesting enough!
NO_FOOD | No food?! Then we fight on friendship! We're screwed!
BOTH_LOW | This is it! The sad music is starting! | One of us must make a sacrifice! I vote you!
OWNER_EATS | Yes! YES! I can feel the carbohydrates! | Eat! Then we fight again like nothing happened!
ENEMY_EATS | He's healing! That's cheap! I respect it! | Finish the fish, noob. It's your last episode.
ENEMY_PRAYS | He's powering up! Oh. He's just praying. Boring.
ENEMY_RUNS | Running won't save you! I move faster than the camera!
PET_MISSES | That was my afterimage's fault. | I missed on purpose. To give him hope.
EFFECT | Did you even SEE that one? | One percent. That was ONE PERCENT!
SPECIAL | HAAAAAAAAAAAAAAAAAAAAAAAA! | OVER NINE! OVER... nine-ish!
WEAK | Impossible! He's stronger than my hair gel! | My hair is drooping! MY HAIR IS DROOPING!
DEFEATED | I'll be back... after the break... | Tell my rival... he still sucks...
KILL_PLAYER | He's dead! Nobody shout for eight hours! | You fought well, noob. No you didn't.
WINS | Too easy! I had my training weights on! | And that was only my left eyebrow!
OWNER_DIES | NOOOOOOO! Anyway. What's for lunch?
OWNER_DIES_PLAYER | You're my new rival! Follow me home!
OWNER_DIES_WEAK | Killed by a side character?! Skip this episode!
TELEPORT | Instant travel! I can do that too! I choose not to!
PRAYER_OUT | Your aura went out! Rub two sticks together!
SKULL | A skull! Now the strong ones will come! And the poor!
RUN_OUT | Out of breath? Take off your training weights!
GOOD_DROP | One of the seven! Wait, are there seven? | With this drop we can wish for a NEW master!
BAD_DROP | All that screaming. For a bone.
LEVEL | HE EVOLVED! Slightly! Round the edges! | A new form! It looks exactly the same!
BANK | Impressive. A thousand items and no protein.
AFK | He's meditating. Or dead. Same pose. | He's gathering energy! Any day now!
SKILL | A training montage! Somebody hum something! | A hundred more! With your eyebrows!
CARRY | Good! Weights! Put a boulder in as well!
RANDOM | I once stared at a man for six episodes. He moved out. | I sleep in a crater. It's very orthopaedic. | My hair isn't styled. It's FURIOUS. | I died twice. It was mostly paperwork.
"""

    private const val IORWERTH = """
APPEARS | Omigosh, hiiii! I'm, like, SO dead right now! | Did my pigtails survive the grave? Yay!
PUT_AWAY | Bags are, like, so coffin. Hard pass. | Fine! Me-time! Byeee!
FIGHTS | Can we not? No? 'Kay, I'll kill it. | Smile! It's the last photo you'll ever take!
FIGHTS_PLAYER | Your outfit is a crime, noob. I'm the punishment. | Ew. Drop the loot and we'll pretend you had taste.
PLAYER_ATTACKS | Excuse me?! We were having a conversation! | Rude! Master, scratch his eyes out! I've got none!
NPC_ATTACKS | Ew ew ew! It's touching you! Burn the arm! | That thing has, like, zero skincare.
BOSS | Okay wow, somebody skipped leg day never.
OWNER_ZERO | Zero? That's so cute. Try harder. | Another zero? It's giving corpse. | I'm literally a skeleton and I'm embarrassed for you.
OWNER_BIG_HIT | YAAAS! Break his face! | Omigosh, his ribs went everywhere!
OWNER_HURT | Aww, you're bleeding! Red is so your colour! | Seriously, that's a lot of red now. | Okay, stop accessorising with blood!
OWNER_LOW | EAT! Dying is, like, SO last season! | Eat something! I lost ALL my weight and look at me! | Do NOT become a skeleton! That's MY look!
NO_FOOD | No snacks?! I starved to death once. Zero stars.
BOTH_LOW | We're dying! Quick, last selfie! | Both of us? Dead? We'd be TWINS!
OWNER_EATS | I'd eat too, but it just falls out the bottom. | Chew, babe! You still have cheeks! Use them!
ENEMY_EATS | He's eating carbs! In THAT armour! | Ugh, close your mouth! I can see your loot!
ENEMY_PRAYS | Aww, he's talking to himself!
ENEMY_RUNS | Byeee! You run like you dress!
PET_MISSES | I haven't got eyes, okay?! Be NICE! | Oopsie! That was somebody's grandma.
EFFECT | Mmm, blood! It's basically a smoothie! | Slurp! Thanks, babe!
SPECIAL | Pigtail power, bitches! | Say 'cheese'! Say 'ow'!
WEAK | I'm falling apart! LITERALLY! That was a rib! | My jaw's loose! Finally some quiet, right?
DEFEATED | I can't even... | Bury me... somewhere cute...
KILL_PLAYER | And... unfollowed. | Aww, he looks so peaceful! Take his pants!
WINS | Slay! No, really. I slayed it. | We are SO going to brunch after this!
OWNER_DIES | You died without ME?! We had PLANS!
OWNER_DIES_PLAYER | New bestie! Hiii! He was super boring anyway!
OWNER_DIES_WEAK | You died to that? I'm telling the group chat.
TELEPORT | Wheee! I left my hip behind!
PRAYER_OUT | The gods left you on read, babe.
SKULL | Omigosh, a skull! Is that ME?! You got me a ME!
RUN_OUT | You're puffing! I haven't got lungs and I'm fine!
GOOD_DROP | SHUT UP! Shut UP! It's SO shiny! | We're rich! I'm buying SKIN!
BAD_DROP | Umm. Do you have the receipt?
LEVEL | You glowed up! A tiny bit! From behind! | Level up! Group hug! Mind the elbow bones!
BANK | Your bank is, like, a cry for help.
AFK | Is he dead? Omigosh, finally! We can share a grave! | I'm gonna braid his eyelashes. Shhh.
SKILL | You do manual labour? In public? | Mind your nails! They keep growing after you're dead!
CARRY | It's not a backpack, it's a STATEMENT. A heavy one.
RANDOM | I've got a face like a skull. Oh wait. It IS a skull. | My diet? I died. It works SO fast. | I'd roll my eyes but they'd end up under the couch. | Everybody's a skeleton on the inside. I'm just honest.
"""

    private const val MEILYR = """
APPEARS | Don't touch me. White stains. | What is that smell? Oh. Outside.
PUT_AWAY | Is this bag clean? IS THIS BAG CLEAN?! | At least fold me first!
FIGHTS | Please bleed the other way. | I'll do it from over here. Far from the mess.
FIGHTS_PLAYER | Filthy noob. I'm going to have to scrub after this. | You're a stain with a helmet. Goodbye.
PLAYER_ATTACKS | He's got mud on his boots! MASTER! MUD! | He attacked us with UNWASHED hands!
NPC_ATTACKS | It has fleas! I can hear them! | Don't let it drool on you! It's DROOLING!
BOSS | When was that thing last hosed down?
OWNER_ZERO | Zero. A very clean miss, I must say. | Zero again. At least you're not spilling anything. | Would you like me to dust him for you?
OWNER_BIG_HIT | Ugh! It got on my cape! IT GOT ON MY CAPE! | Good hit. Horrible splash.
OWNER_HURT | You're leaking on the floor, master. | Put a towel under yourself, for god's sake. | That will never come out of the carpet!
OWNER_LOW | EAT! Bodies are so hard to get out of linen! | Eat, damn it! But use a napkin! | Don't die here! I only just swept!
NO_FOOD | No food? I have a mint. It's my last mint.
BOTH_LOW | We're dying and I'm COVERED in it! | Bury us in something bright, master!
OWNER_EATS | Did you wash that? DID YOU WASH THAT?! | Crumbs! You're dropping crumbs, you pig!
ENEMY_EATS | He licked his fingers. I'm going to be sick. | He eats like a drain unblocking.
ENEMY_PRAYS | Pray for soap, you smelly noob.
ENEMY_RUNS | He's kicking up dust! DUST!
PET_MISSES | I had something in my eye. Dirt, probably. | Somebody sneezed on my arrow.
EFFECT | Scrubbed! | There. Spotless.
SPECIAL | DEEP CLEAN! | And now the hard-to-reach places!
WEAK | Is that MY blood? On WHITE?! | Cold water! Get cold water on it, quickly!
DEFEATED | I died... with a stain... | Dry clean... only...
KILL_PLAYER | Rubbish removed. | He's dead AND he's untidy. Look at that. Items everywhere.
WINS | Finished. Now nobody walk here for ten minutes. | That's one less germ in the world.
OWNER_DIES | You could have at least died neatly.
OWNER_DIES_PLAYER | You there! With the clean cape! Are you hiring?
OWNER_DIES_WEAK | Killed by that filthy little thing? Did you TOUCH it?
TELEPORT | I left my best sponge there!
PRAYER_OUT | You've run out of holy. Try bleach.
SKULL | You've got something on your head. It's disgusting.
RUN_OUT | You're sweating. Stay there. Further. Further!
GOOD_DROP | Beautiful! I'll boil it first. | Finally, something shiny! Don't breathe on it!
BAD_DROP | Don't pick that up! You don't know where it's been!
LEVEL | A level! You've almost reached 'house-trained'! | Congratulations. Now wash behind your ears.
BANK | This bank is a health hazard. Who stacks fish on robes?!
AFK | He's gathering dust. I can't watch this. | If he doesn't move, I'm vacuuming him.
SKILL | Your hands! Look at your HANDS! | I'll wait over here, with a cloth.
CARRY | Something in this bag is wet. WHY IS IT WET?!
RANDOM | I washed my hands forty times today. It's Tuesday. | Rain is just the sky spitting on me. | I once saw a goblin's bathroom. I still scream at night. | You smell of raw shark, master. You always smell of shark.
"""

    private const val TRAHAEARN = """
APPEARS | WHO TURNED THE MUSIC OFF?! | The party has arrived! I'm the party!
PUT_AWAY | Is this the VIP area? It smells of fish! | Aww! They were about to play my song!
FIGHTS | Dance battle! I brought a real weapon! | Five, six, seven, DIE!
FIGHTS_PLAYER | Loot on the bar, noob! We're drinking your bank! | You've got two left feet! I'll take one off!
PLAYER_ATTACKS | Oi! There's a queue for hitting my master! | Security! Throw him out! Through the wall!
NPC_ATTACKS | It's not on the guest list! KICK IT! | It stepped on your toes! Twice! Off beat!
BOSS | Now THAT is a bouncer!
OWNER_ZERO | Zero! You're off beat! | Another zero! Feel the rhythm! IT HATES YOU! | You're dancing like my dad. My dad's a rock.
OWNER_BIG_HIT | BASS DROP! | Ooooh! The whole floor felt that one!
OWNER_HURT | That's not how you spin, master! | You're supposed to DODGE to the music! | Ouch! That's going to hurt more in the morning!
OWNER_LOW | EAT! The night is young! You're not! | Eat, you party pooper! | If you die before the last song I'll KILL you!
NO_FOOD | Kitchen's closed! WE'RE GOING TO DIE SOBER!
BOTH_LOW | Last dance, master! LAST DANCE! | We're going down! In slow motion! With glitter!
OWNER_EATS | Kebab break! | Eat! Never drink on an empty stomach!
ENEMY_EATS | He brought his own snacks to MY party?! | He's at the buffet again! Greedy bastard!
ENEMY_PRAYS | He's praying for a slow song!
ENEMY_RUNS | You can't leave! You haven't paid your tab!
PET_MISSES | I'm not drunk! The FLOOR is drunk! | That was choreography.
EFFECT | And a one, and a two, and an OW! | Shake it!
SPECIAL | EVERYBODY ON THE FLOOR! NOW! | This is my jam!
WEAK | I've lost a bun! Has anybody seen my bun?! | The room's spinning! Am I bleeding or winning?
DEFEATED | Call me... a carriage... | Worst... afterparty... ever...
KILL_PLAYER | Somebody mop up that noob! We're still dancing! | He's out cold! Draw something on his face!
WINS | Encore! Send the next one! | And THAT'S how you clear a dance floor!
OWNER_DIES | He passed out! Lightweight!
OWNER_DIES_PLAYER | Great moves, killer! Afterparty at yours?
OWNER_DIES_WEAK | Knocked out by THAT? Water for this man. Only water.
TELEPORT | Next pub! NEXT PUB!
PRAYER_OUT | The gods have left the party!
SKULL | Ooh, a party hat! A bony one!
RUN_OUT | Tired? It's not even four in the morning!
GOOD_DROP | DRINKS ARE ON US! | Somebody dropped their wallet! Finders, drinkers!
BAD_DROP | That's a used straw. You killed him for a straw.
LEVEL | Another year older! Oh, a level! SAME THING! SHOTS! | Everybody sing! Nobody knows the words? LOUDER!
BANK | All that gold and not one disco ball?
AFK | He's asleep! Quick, the feather and the shaving cream! | Party's over when HE falls asleep standing up.
SKILL | Work? At this hour? It's only Wednesday! | Do it to the beat! And one, and two!
CARRY | I'm not the cloakroom! Two gold per item!
RANDOM | I haven't slept since the Second Age. I'm FINE. | I'm banned from every pub in Lletya. It has one. | Blue isn't my skin. It's my third day out. | They asked me to turn it down. I turned THEM down.
"""

    private const val ANNIHILATION = """
APPEARS | Darkness... has a new name. It's a long one. | I am the end of all things. Good afternoon.
PUT_AWAY | Ah. The void. It has a zip. | You cannot contain the end! Ow, my crown.
FIGHTS | Your suffering will be brief. Mine was in chapters. | Kneel before oblivion. Or stand. It's a free void.
FIGHTS_PLAYER | I will erase your name, noob. And your bank PIN. | Pathetic mortal. Your loot will scream too.
PLAYER_ATTACKS | You dare strike my master? Only the night may do that! | I shall write a poem about your death. It won't rhyme.
NPC_ATTACKS | A beast. As empty inside as I am. | It hungers. I know that hunger. It's nearly noon.
BOSS | At last. A darkness almost as dark as my cape.
OWNER_ZERO | Zero. The number of my friends. | Zero again. Even the void sighs. | The abyss looked at you. It looked away.
OWNER_BIG_HIT | YES! Feed the abyss! | Beautiful. I almost felt something.
OWNER_HURT | Pain is an old friend. He owes me money. | Embrace the agony, master. Not THAT tightly. | You are bleeding very loudly.
OWNER_LOW | Eat, mortal! Or join me in eternal night! It's damp! | EAT! I'm not good at goodbyes! | If you die, who feeds my cat?!
NO_FOOD | No food. No hope. No refunds.
BOTH_LOW | We fall together, master! How dramatic! | The end is here! I thought I'd be happier!
OWNER_EATS | Consume. Consume. Chew. | A shark. Even the sea bows to your stomach.
ENEMY_EATS | He clings to life with a fork. How sad. | Your last supper has bones in it, noob. Choke.
ENEMY_PRAYS | No light shall answer you. I unscrewed it.
ENEMY_RUNS | You can't run from the end! Slow down, my cape's caught!
PET_MISSES | I spared him. I am complicated. | My soul was elsewhere. So was my arrow.
EFFECT | Feel the cold hand of doom. | Your light flickers.
SPECIAL | TOTAL! ANNIHI... it's a long word. DIE! | The final chapter!
WEAK | At last I feel something! It's a broken rib! | My blood is black! No, wait. It's red. Damn it.
DEFEATED | The void... it's... beige... | Feed... Mister Whiskers...
KILL_PLAYER | Another soul for my collection. It's a small jar. | Sleep now, noob. I'll take your boots.
WINS | All things end. That one ended badly. | And so the darkness wins again. Yawn.
OWNER_DIES | He is gone. I told him everything ends. He laughed.
OWNER_DIES_PLAYER | You bring death. I bring luggage. Shall we?
OWNER_DIES_WEAK | Killed by THAT. There goes my poem.
TELEPORT | We vanish into the shadows! And purple sparkles.
PRAYER_OUT | Your light has gone out. Welcome to my world.
SKULL | You wear death above your head. It suits you. Slimming.
RUN_OUT | Rest. The end will wait for you. It always does.
GOOD_DROP | Treasure! Hollow, meaningless... GIVE IT HERE! | At last, a reason to go on! I mean... whatever.
BAD_DROP | This drop is as empty as my diary.
LEVEL | You grow stronger. So does your ego. | One step closer to doom. Congratulations. I baked.
BANK | So much wealth. So little black.
AFK | He stares into the abyss. The abyss is making tea. | Is he dead? I had such a good speech ready.
SKILL | You toil. Time passes. I approve of the misery. | Such pointless labour. I love it.
CARRY | I bear the weight of the world. And your cabbages.
RANDOM | I was born in shadow. My mum forgot the candles. | Nobody understands me. I mumble. | My heart is a tomb. My kitchen is quite nice. | I don't cry. My helmet leaks.
"""

    private const val MORRIGAN = """
APPEARS | WHAT? OH! HELLO! | WHY IS IT SO QUIET?! IS EVERYBODY DEAD?!
PUT_AWAY | IN THE FLAG? OH, THE BAG! | CAREFUL! IT'S STILL LOADED!
FIGHTS | FIRE IN THE HOLE! WHICH HOLE? HIS! | STAND BACK! NO, FURTHER! NO, FURTHER!
FIGHTS_PLAYER | YOUR LOOT OR YOUR LEGS, NOOB! WHAT? BOTH? FINE! | HE SAID SOMETHING ABOUT MY MOTHER! PROBABLY!
PLAYER_ATTACKS | HE HIT YOU! AT LEAST I THINK IT WAS A HIT! | DUCK! NO, NOT A DUCK! GET DOWN!
NPC_ATTACKS | IT'S BITING YOU! I'LL AIM FOR THE MIDDLE! | HOLD STILL! BOTH OF YOU!
BOSS | THAT'S BIG! I CAN'T MISS THAT! WATCH ME!
OWNER_ZERO | HERO? NO, HE SAID ZERO! | ZERO AGAIN! USE MORE GUNPOWDER! | HAVE YOU TRIED A BIGGER HOLE AT THE FRONT?
OWNER_BIG_HIT | NOW THAT ONE I HEARD! | BOOM! LOVELY! WHERE DID HIS HAT GO?
OWNER_HURT | YOU'RE BLEEDING! WHAT? YES, BLEEDING! | STOP SCREAMING! OH, THAT'S MY EARS! | PUT SOME GUNPOWDER ON IT! WORKS EVERY TIME!
OWNER_LOW | EAT! I SAID EAT! NOT FEET! EAT! | EAT SOMETHING OR I'LL SHOOT IT INTO YOU! | YOU'RE NEARLY DEAD! WHAT? NO, NOT NEARLY FED!
NO_FOOD | NO FOOD?! I'VE GOT A FUSE! IT'S CHEWY!
BOTH_LOW | WE'RE BOTH DYING! WHAT? FLYING? THAT TOO, SOON! | LIGHT THE BIG ONE, MASTER! WE'LL TAKE THE WHOLE HILL!
OWNER_EATS | IS THAT A SHARK? AIM IT AWAY FROM ME! | GOOD! SOAK UP THE SHRAPNEL!
ENEMY_EATS | HE'S EATING! I'LL SEASON IT! WITH LEAD! | KNOCK THAT FISH OUT OF HIS FACE!
ENEMY_PRAYS | IS HE TALKING? I CAN'T HEAR HIM! NOBODY CAN!
ENEMY_RUNS | COME BACK! IT'S NO FUN AT LONG RANGE!
PET_MISSES | I GOT HIM! WHAT DO YOU MEAN, THAT WAS A SHED? | THE BARREL'S BENT! SO IS MY BACK!
EFFECT | BANG! AGAIN! | HAHA! LOOK AT HIS EYEBROWS! HE HASN'T GOT ANY!
SPECIAL | THIS ONE GOES UP TO ELEVEN! | SAY HELLO TO THE WHOLE BARREL, NOOB!
WEAK | I'VE BEEN HIT! OR I SAT ON THE FUSE! | I CAN SEE THROUGH MY OWN LEG!
DEFEATED | WHO... TURNED OFF... THE BANGING... | BURY ME... IN SEVERAL PLACES...
KILL_PLAYER | HE'S GONE! NO, REALLY! WHERE IS HE?! | COLLECT HIS LOOT! AND HIS KNEES! CHECK THE ROOF!
WINS | NEXT! AND TELL HIM TO BRING A HELMET! | THAT'S ANOTHER HOLE IN THE LAWN!
OWNER_DIES | MASTER? MASTER?! SPEAK UP!
OWNER_DIES_PLAYER | YOU! KILLER! DO YOU LIKE FIREWORKS?
OWNER_DIES_WEAK | KILLED BY A WHAT?! THAT LITTLE THING?! HAHAHA!
TELEPORT | WAIT! I'D ALREADY LIT IT!
PRAYER_OUT | OUT OF PRAYER? OUT OF CARE? SAME HERE!
SKULL | THEY PUT A TARGET ON YOUR HEAD! I LOVE IT!
RUN_OUT | TIRED? SIT ON THE BARREL! I'LL LIGHT IT!
GOOD_DROP | IS THAT GOLD? OR IS IT ON FIRE? | WE'RE RICH! BUY ALL THE GUNPOWDER!
BAD_DROP | IT WAS PROBABLY NICE BEFORE I SHOT IT!
LEVEL | A DEVIL? WHERE?! OH, A LEVEL! | CONGRATULATIONS! TWENTY-ONE GUN SALUTE! RUN!
BANK | I DON'T DO BANKS! LAST TIME THE ROOF CAME OFF!
AFK | HE'S NOT MOVING! SHALL I WAKE HIM? HEHEHE! | HELLOOO! ANYBODY HOME? I'LL KNOCK! WITH THIS!
SKILL | THAT TAKES TOO LONG! LET ME BLOW IT UP! | YOU MISSED A BIT! I NEVER MISS BITS! I MAKE THEM!
CARRY | YOU PUT WHAT IN MY PACK? MATCHES?! IDEAL!
RANDOM | WHAT? | I USED TO HAVE TEN TOES! THEN I GOT CURIOUS! | THE DOCTOR SAYS I NEED QUIET! WHAT DID HE SAY? | I CAN PLAY THE DRUMS! ONCE PER DRUM!
"""

    private const val ZURIEL = """
APPEARS | You may begin. I've been ready since Tuesday. | Slowly, now. My knees arrive later.
PUT_AWAY | At last. A nap. | Wake me in a century. No sooner.
FIGHTS | Let us not rush this. He certainly won't. | Oh, very well. Hold this thought while I kill him.
FIGHTS_PLAYER | Take your time, noob. I've taken it already. | I shall have your loot, young man. Eventually.
PLAYER_ATTACKS | Somebody is hurting you. I'll look into it. | How impatient. The young always hit first.
NPC_ATTACKS | It's chewing on you. Most things do, I've noticed. | Back in my day the monsters knocked first.
BOSS | Ah. I knew his grandfather. Also a horrible man.
OWNER_ZERO | Zero. No hurry. We've only got one life. | Zero again. I've seen glaciers with more spirit. | Shall I come back when you've found the pointy end?
OWNER_BIG_HIT | Good heavens. That nearly woke me up. | Oh, splendid. Do that again next year.
OWNER_HURT | Careful. That bit was important. | You're losing blood. You'll want that later. | I had a master like you once. Briefly.
OWNER_LOW | Eat. And for once in your life, DO hurry. | EAT, you daft boy! I'm too old for a new master! | Chew first, die later!
NO_FOOD | No food? I have a toffee. It's from the God Wars.
BOTH_LOW | So this is how it ends. Louder than I'd hoped. | I'm too old for this, and you're too stupid!
OWNER_EATS | Thirty chews per bite. I'm counting. | Good lad. Sit up straight.
ENEMY_EATS | He's eating. I'll wait. It'll take him ages now. | Enjoy it, noob. Every last... slow... bite.
ENEMY_PRAYS | They won't answer. They never return my letters.
ENEMY_RUNS | Off he goes. Look at him. Like treacle.
PET_MISSES | My glasses are in my other robe. | Bah. In a hurry. That's what you get.
EFFECT | Slower... slower... there we are. | Why the rush? Stay a while.
SPECIAL | Miasma! Mind the smell! | This may take a moment. It will take all of yours.
WEAK | I appear to be dying. How very tiresome. | Ow. My hip. My OTHER hip.
DEFEATED | Finally... some peace... | I should have... retired...
KILL_PLAYER | There. He's stopped rushing about. | Dead at his age. What a waste. What a lovely cape.
WINS | Done already? I hadn't finished my sentence. | And I never even stood up straight.
OWNER_DIES | Hm? Oh. He's dead. When did that happen?
OWNER_DIES_PLAYER | You, young killer. Do you have a comfortable chair?
OWNER_DIES_WEAK | Killed by that? I've got older things in my beard.
TELEPORT | Ooh! My lunch stayed behind!
PRAYER_OUT | Out of prayer. We used to walk to the altar. Uphill.
SKULL | A skull. In my day you had to earn one of those.
RUN_OUT | Nobody ever died of walking. Well. One or two.
GOOD_DROP | Ooh! I'll have that buried with me. | Very nice. I had two of those. In the First Age.
BAD_DROP | I've picked better things out of my teeth.
LEVEL | Another level. You'll be adequate by next winter. | Well done. I reached that at the age of six.
BANK | You kept EVERYTHING? You remind me of my late wife.
AFK | Good idea. Let's all sit down. | He's asleep. Finally, a sensible hobby.
SKILL | That's the spirit. Slow and pointless. | An honest day's work. I had one once. Never again.
CARRY | At my age! With my back! You heartless little toad!
RANDOM | I'm not slow. You're all just very temporary. | What was I saying? What were YOU saying? Who are you? | I invented a spell to make mornings slower. | It's not a stick. It's a STAFF. And I need it to stand.
"""

    private const val DEADMAN = """
APPEARS | Deadman's open. Deposits only. | Let's see. Who's paying today?
PUT_AWAY | I'm keeping the key. | This bag is a safe zone. I hate safe zones.
FIGHTS | Business hours. | Nothing personal. It's about your stuff.
FIGHTS_PLAYER | You bring the loot, I bring the shovel. | Empty your pockets, noob. Now your bank.
PLAYER_ATTACKS | He hit you first. Now it's legal. I liked it illegal. | Ah, a volunteer!
NPC_ATTACKS | A monster. No bank, no interest. Kill it anyway. | It hits you for free? I'd charge.
BOSS | Big guy. Big pockets. Let's audit him.
OWNER_ZERO | Zero. That's coming off your wages. | Zero again? You're costing me money. | At this rate I'll have to loot YOU.
OWNER_BIG_HIT | Cha-ching! | There goes his down payment!
OWNER_HURT | Mind the armour. It's worth more than you. | You're losing value, master. | Bleed next to your items, not ON them.
OWNER_LOW | EAT! You're not insured! | Eat, you broke bastard! I know what's in your bank! | One more hit and half your bank is HIS! EAT!
NO_FOOD | No food. Right. Tell me your bank PIN. Quickly.
BOTH_LOW | We're going under! Hide the good stuff! | If we drop, we drop EVERYTHING! Think of the items!
OWNER_EATS | That shark was eight hundred coins. Chew properly. | Eat. A dead customer never pays.
ENEMY_EATS | He's eating my profit! | Every shark you eat is one I don't get, noob.
ENEMY_PRAYS | He's asking for credit. Denied.
ENEMY_RUNS | You can't run from debt!
PET_MISSES | First one's free. | That was a sample. The real one costs you.
EFFECT | A little interest for me. | I take a cut. Of you.
SPECIAL | FINAL NOTICE! | Payment due! ALL OF IT!
WEAK | I'm losing blood AND money! | Who gets my keys if I die? Not YOU!
DEFEATED | Closed... until further notice... | Don't... open... the chest...
KILL_PLAYER | Sit, noob. Your bank is under new management. | Five keys? Happy bloody birthday to me!
WINS | Paid in full. | Account closed.
OWNER_DIES | There goes your bank. I hope you kept the receipts.
OWNER_DIES_PLAYER | Congratulations! I come with the loot!
OWNER_DIES_WEAK | You lost it all to THAT? I need to sit down.
TELEPORT | Running from the bill, are we?
PRAYER_OUT | Out of prayer. The gods want cash up front.
SKULL | Skulled. My favourite kind of customer.
RUN_OUT | Out of energy? Time is money. You're out of both.
GOOD_DROP | NOW we're in business! | Mine. I mean ours. I mean mine.
BAD_DROP | I'm not even writing that down.
LEVEL | A level! That raises your bounty! | Growth! Shareholders love it!
BANK | Mm-hm. Mm-hm. I could be out of here in four trips.
AFK | He's not moving. Does that count as abandoned property? | Unattended items may be removed. Items include HIM.
SKILL | Honest work? In THIS economy? | Fine. But I want ten percent.
CARRY | Storage fee: everything I like.
RANDOM | I sleep with one eye open. The other one counts coins. | There are safe zones for people who like being poor. | I've got a key for every noob I've met. It's a big ring. | They call me Deadman because of my smile.
"""

    private const val COLD = """
APPEARS | Somebody called for a job? | It just got colder in here. That's me.
PUT_AWAY | Fine. I'll wait. I'm good at waiting. | Leave it open. I like the draught.
FIGHTS | Hold still. This is the easy part. | One bolt. Maybe two. I'm paid either way.
FIGHTS_PLAYER | Your name is on my list, noob. In pencil. For now. | Say goodbye to your legs first.
PLAYER_ATTACKS | He picked you. That was his last good idea. | Oh good. A volunteer for the freezer.
NPC_ATTACKS | A monster. No contract. I'll do it for practice. | It bites. How rude. I don't bite. I aim.
BOSS | Big target. I could do this with my eyes shut. I have no eyes.
OWNER_ZERO | Zero. I've seen corpses hit harder. | Another zero. Are you doing this on purpose? | Give me that. No, really. Give it to me.
OWNER_BIG_HIT | Clean. I'd have hired you. | That one will leave a hole.
OWNER_HURT | You're leaking all over my crime scene. | Try not getting hit. It works for me. | That's your blood, master. Put it back.
OWNER_LOW | Eat. Now. I don't do rescues. | Eat, you bloody idiot! I haven't been paid! | One more and you're joining my skeletons!
NO_FOOD | No food. Then make it a pretty death.
BOTH_LOW | We're both nearly dead. I've done it before. It's quiet. | If you go first, I'm taking the boots.
OWNER_EATS | Chew slowly. Panic is for amateurs. | Good. Warm food. I remember warm.
ENEMY_EATS | Last meal. Enjoy it, noob. | Eat up. Frozen food keeps longer.
ENEMY_PRAYS | He's praying. They all do, near the end.
ENEMY_RUNS | Run. I love a moving target. Then I love a frozen one.
PET_MISSES | Warning shot. | The wind. There is no wind. Shut up. | I was measuring.
EFFECT | Say hello to the hand. | That grip never lets go.
SPECIAL | Boys! Dig yourselves out! We've got work! | Rise and shine, you lazy bones!
WEAK | I felt that. I hate feeling things. | My ribs! I only have twenty-four!
DEFEATED | So this is... how the others felt... | Cold... finally...
KILL_PLAYER | Crossed off the list. Next noob. | Dead on time. I'm a professional.
WINS | Cold case closed. By me. | Didn't even need the second bolt.
OWNER_DIES | You died? Who signs my invoice now?
OWNER_DIES_PLAYER | Nice shot, noob. I'm not for hire. Well. How much?
OWNER_DIES_WEAK | Killed by THAT? I'm not putting that on my record.
TELEPORT | Leaving the scene. Very professional.
PRAYER_OUT | Out of prayer. Now you're just a man with bad armour.
SKULL | A skull. I wear mine on the inside.
RUN_OUT | Tired? Walk. Killers never run.
GOOD_DROP | That will do as a deposit. | Pretty. I'll take it in unmarked coins.
BAD_DROP | I've been insulted by better.
LEVEL | You improved. I almost felt something. | A level. Your prices can go up now.
BANK | This is where people keep things? Interesting. Very interesting.
AFK | He's not moving. Did somebody else get him first? | I once waited nine days in a cupboard. Take your time.
SKILL | Honest work. Disgusting. | Is this what people do when nobody pays them to kill?
CARRY | I carry bodies, usually. This is worse.
RANDOM | I had a heart once. I used it as bait. | I don't hold grudges. I hold a crossbow. | Smile. It makes the face easier to hit. | My skeletons and I get along. They never talk back.
"""

    private const val SMOKE = """
APPEARS | Is something burning? Oh. It's me again. | Mind the carpet. MIND THE CARPET!
PUT_AWAY | You're putting a fire in a BAG? Genius. | Who's going to smell your smoke now?
FIGHTS | Light him up! | I hope you like it well done!
FIGHTS_PLAYER | You're about to be the hottest loot in town, noob! | Hold this for me, noob. It's fire.
PLAYER_ATTACKS | He started it! I'll finish it! With flames! | You hit him? Do you know what I had for breakfast? COAL!
NPC_ATTACKS | Ooh, meat! Who brought the sauce? | Step back, master. I'm going to season it.
BOSS | We're going to need a bigger grill.
OWNER_ZERO | Zero! I've seen wet matches do more! | Again zero! Are you hitting him with a pillow? | That was so weak it put me OUT.
OWNER_BIG_HIT | THAT'S what I call a barbecue! | Ooh, that one sizzled!
OWNER_HURT | You're getting roasted, master! That's MY job! | You're bleeding on my flames! It stinks! | Duck! No, not that duck! GET DOWN!
OWNER_LOW | EAT! Or I start your funeral fire right here! | Eat, you half-baked bastard! EAT! | You're one hit from ashes! And I own a brush!
NO_FOOD | No food? I could cook something. I've got... no. I've got nothing.
BOTH_LOW | We're going out! Literally! | If I go, master, I'm taking the furniture with me!
OWNER_EATS | It's raw! Hold it near me next time! | You call that a cooked shark? I'm insulted.
ENEMY_EATS | Eat it before I burn it, noob! | That's my shark! I cooked it from here!
ENEMY_PRAYS | He's asking for rain! Cheater!
ENEMY_RUNS | Run! It only feeds the flames!
PET_MISSES | Smoke got in my eyes. The holes. Whatever. | I was drawing in the air. Look, a horse! | My sword's too shiny. I blinded myself.
EFFECT | Hot, hot, hot! Look at him dance! | Whoops. You're on fire. Not sorry.
SPECIAL | Thunder AND smoke! Best day ever! | From the top! CRACK!
WEAK | I'm down to a candle here! | Who opened a window? I'm going out!
DEFEATED | Pfffff... | Save... the... coals...
KILL_PLAYER | Extra crispy, noob! Next order! | That's how you burn a bank, noob!
WINS | Smoked him. | Stick a fork in him. He's done.
OWNER_DIES | You're dead? I was gone for ONE cigarette!
OWNER_DIES_PLAYER | You killed him cold! You could have used ME!
OWNER_DIES_WEAK | THAT killed you? I'm burning up with shame!
TELEPORT | Hey! I left a candle on back there! It was me!
PRAYER_OUT | Your prayer's out. So is the oven. Bad day.
SKULL | A skull! Welcome to the family! Now set it on fire!
RUN_OUT | Out of breath? I haven't had lungs in years!
GOOD_DROP | Red hot loot! Careful, I just touched it! | Beautiful! Is it flammable?
BAD_DROP | Kindling. Lovely. Give it here.
LEVEL | You're on fire! No wait, that's me! | A level! Somebody get him a cake. I'll do the candles.
BANK | So much wood in there. Let me in. Five minutes.
AFK | He's asleep. Shall I warm his feet? | If he's not moving in a minute, I'm lighting him.
SKILL | Are those logs? Are those LOGS?! | Watching you work is like watching paint burn. Slower.
CARRY | You gave the burning guy your PAPERS?
RANDOM | I quit smoking once. Worst ten seconds of my life. | They said I couldn't cook. Now they say nothing. | Everybody loves me in winter. | I've been thrown out of forty-one libraries.
"""

    private const val PECKER = """
APPEARS | Fear not! I have descended! | Tweet! Kneel, or at least duck.
PUT_AWAY | I shall ascend. Into a bag. | Mind the feathers. They're holy.
FIGHTS | I shall peck the evil out of you! | Surrender! Or hold still, that's fine too!
FIGHTS_PLAYER | Your crimes are many, and so are my pecks! | Apologise, noob! APOLOGISE!
PLAYER_ATTACKS | He strikes the righteous! PECK HIS EYES! | How rude! And with a sword!
NPC_ATTACKS | Unhand my perch, foul beast! | Leave him! He's under my wing!
BOSS | I've read about this one. Nobody survives chapter two.
OWNER_ZERO | Zero. Even my statue looked away. | I asked for a hit. A HIT. Not a hug. | You missed him, the wall AND the point!
OWNER_BIG_HIT | GLORIOUS! What a smack! | The heavens felt that one!
OWNER_HURT | Bandage that! I faint at blood! | A test of faith! And of your ribs! | He hits you like a dinner bell!
OWNER_LOW | EAT! I'm not ready to sing at your funeral! | I see the light! No! EAT, it's YOUR light! | Don't float off without me!
NO_FOOD | No food? Then we fast. Forever, probably.
BOTH_LOW | We're about to meet him in person! | Quick! Do something holy! Or RUN!
OWNER_EATS | Chew nobly! | One for you, crumbs for the bird. Good.
ENEMY_EATS | Greedy! And with his mouth open! | He eats! And he didn't even wash his hands!
ENEMY_PRAYS | Praying to WHOM, exactly?!
ENEMY_RUNS | You can't outrun justice! Or me!
PET_MISSES | A warning peck. Merciful, that's me. | The sun was in my eye. The other one winked. | I forgave him halfway.
EFFECT | Blessed be the beak! | Holy, holy, OUCHIE!
SPECIAL | BE HEALED! | Light upon us! Darkness upon THAT guy!
WEAK | My halo's flickering... | I'm moulting holiness here!
DEFEATED | I go... to a better... birdbath... | Tell them... I was... magnificent...
KILL_PLAYER | Rest in pieces, villain! | Justice! Sweet, crunchy justice!
WINS | Another win for wisdom. You're welcome. | Good manners. Now check his pockets.
OWNER_DIES | He was a good man. Fairly good. He tried.
OWNER_DIES_PLAYER | I'll remember your face, murderer. And your hat.
OWNER_DIES_WEAK | Killed by THAT? I can't tell Saradomin that!
TELEPORT | A miracle! Also, I think I left an egg! | Ascended! Sideways, but still!
PRAYER_OUT | Out of prayer?! You had ONE bar to watch!
SKULL | A skull?! What did you DO, you naughty boy?
RUN_OUT | Rest, hero. Your knees are weeping.
GOOD_DROP | A GIFT FROM ABOVE! Holy shit! Pardon me! | Ten percent for the bird! I am the bird!
BAD_DROP | Wisdom is knowing when to leave it there.
LEVEL | You have been lifted up! By one! | Growth! Glory! Tweet!
BANK | So much gold. And still no perch for me.
AFK | Is he meditating? He's drooling. Deep meditation. | Wake, sleeper! Wake!
SKILL | Honest work is noble. And smelly. | I shall supervise. It's a calling.
CARRY | A hero carries his burden. I carry YOURS.
RANDOM | I blessed your boots. From above. | Icyene are just people with bird envy. | I sang to a rat. It moved out. | White goes with everything, especially glory.
"""

    private const val WING = """
APPEARS | SCREECH! Who wants third-degree burns? | I'm out! Lock up your picnic!
PUT_AWAY | Fine! I'll nibble a hole in this bag! | You can't cage chaos! Oh. You can.
FIGHTS | I'll have your eyes for starters! | Feathers and FURY, baby!
FIGHTS_PLAYER | I pooped on your helmet! Now you die! | Run, noob! I like my meat warm!
PLAYER_ATTACKS | Oh, he's ASKING for a scorched arse! | Mine! I saw his liver first!
NPC_ATTACKS | Get off! Only I scratch him! | It started it! I'm ending it!
BOSS | Finally, somebody with proper horns!
OWNER_ZERO | Zero! I've had worms fight back harder! | Zero! Stop tickling him, it's weird! | Was that a slap or an apology?!
OWNER_BIG_HIT | YES! Make him cry gravy! | That one had a bit of ME in it!
OWNER_HURT | Ha! That looked spicy! | Bleed on HIM, not on me! | You're leaking, boss! It suits you!
OWNER_LOW | Eat something, you crispy idiot! | You're one slap from a barbecue! EAT! | Not yet! I haven't robbed you yet!
NO_FOOD | No food. Don't look at me like that. DON'T.
BOTH_LOW | We're cooked! And not the fun way! | Let's go out screaming! You first!
OWNER_EATS | Needs more chilli. | Chew faster! I'm bored!
ENEMY_EATS | Choke on it! | I spat in that, just so you know!
ENEMY_PRAYS | Wrong god, loser! Mine bites!
ENEMY_RUNS | Yes! RUN! It makes the legs juicier!
PET_MISSES | I let him live! For fun! | Wind! It was the bloody wind! | I was aiming for his mother.
EFFECT | Feel the burn! | That'll leave a claw mark!
SPECIAL | ICE from a FIRE bird! Didn't see THAT coming! | CHILL OUT, SUCKER!
WEAK | They're plucking me! Do something! | I'm running a bit mild here...
DEFEATED | Served... with fries... | I'll be back... hotter...
KILL_PLAYER | Burn in hell! Say hi to my mum! | EXTRA CRISPY, BITCH!
WINS | Dead. Next! | I call the crunchy bits!
OWNER_DIES | Dead already? I'd only just stopped hating him!
OWNER_DIES_PLAYER | Nice kill! Want a bird? He's not using his!
OWNER_DIES_WEAK | Oh, that's EMBARRASSING! I'm telling Zamorak!
TELEPORT | Whee! Did anyone else smell burning? | I was in the middle of stealing something!
PRAYER_OUT | Empty? Good. Praying's for pigeons.
SKULL | A skull! Now we're both wanted!
RUN_OUT | Out of puff? Flap harder, fatty!
GOOD_DROP | HOLY HELL! Sell it before he wakes up! | That's my retirement on fire!
BAD_DROP | I've laid better than that!
LEVEL | Level up! Now sin harder! | Oooh, somebody's getting dangerous!
BANK | Let's burn it all for the insurance!
AFK | He's gone. I'm taking his eyebrows. | Hello? Fire? FIRE! Nothing. Wow.
SKILL | Work? WORK? I didn't leave hell for this! | You could've stolen that by now!
CARRY | Is this full of rocks?! Did you pack ROCKS?!
RANDOM | I set fire to a duck once. Best Tuesday ever. | They put my cousins in a bucket. A BUCKET! | I'm red because I'm FAST. | Knock knock. Who's there? CHAOS!
"""

    private const val TWEET = """
APPEARS | Hello. I'm neither happy nor sad. | Tweet. There. That's my speech.
PUT_AWAY | All things return to the bag. | In. Out. In. Such is balance.
FIGHTS | I don't take sides. Except yours. For now. | One peck for you, one for the universe.
FIGHTS_PLAYER | Nothing personal. The scales are hungry. | You had too many hitpoints. I'm fixing it.
PLAYER_ATTACKS | He started it. That's only mostly bad. | An imbalance! With a sword!
NPC_ATTACKS | It bites you, I bite it. Neat and tidy. | Shoo. You're upsetting the average.
BOSS | Big one. We shall need more balance.
OWNER_ZERO | Zero. The most balanced number of all. | Not a hit, not a miss. No wait, a miss. | He gave nothing and received nothing. Lovely.
OWNER_BIG_HIT | That was too much. Do it again. | The scales just fell off the table!
OWNER_HURT | You lose some, you lose some. | Red is winning over green. Heal, please. | Balance hurts. Mostly you.
OWNER_LOW | You're nearly nothing. Eat, for symmetry. | One half dead, one half alive. EAT! | The scales tip! They TIP! Food, now!
NO_FOOD | No food. Full bag of junk. Not balanced.
BOTH_LOW | We're equally doomed. How fair. | Perfect harmony! In dying! FLY!
OWNER_EATS | A bite for you, a crumb for the grass. | Vegetables too, please.
ENEMY_EATS | He heals, you hurt. I must intervene. | Fair is fair. But stop that.
ENEMY_PRAYS | A shield on one side. How lopsided.
ENEMY_RUNS | He leaves. Everything leaves. PECK HIM!
PET_MISSES | A miss makes the next one sweeter. | I hit the air. The air had it coming. | Half my pecks land. That's the point.
EFFECT | A little less for you. | Nature is healing. You're not.
SPECIAL | CLAWS OF GUTHIX! Sorry. I got excited. | The roots remember your ankles!
WEAK | More dead than alive. That's uneven. | I'm wilting, friend...
DEFEATED | I return... to the compost... | Every tweet... must end...
KILL_PLAYER | He was born, he died. All square, bitch. | The worms say thank you.
WINS | Something ends, something drops. | One less. Somewhere an egg hatches.
OWNER_DIES | He becomes a tree now. A small one.
OWNER_DIES_PLAYER | You took one life. I'm counting, you know.
OWNER_DIES_WEAK | The mouse ate the lion. Beautiful, really.
TELEPORT | Here, there. It's all the same grass. | I left my worm behind. It is free now.
PRAYER_OUT | Your spirit is empty. Mine's a bit peckish.
SKULL | White bone over a red face. Good contrast.
RUN_OUT | You ran, now you walk. The scales nod.
GOOD_DROP | Too lucky! Something awful must follow! | Oh, bloody hell, that's a LOT of balance!
BAD_DROP | Rubbish. To balance out last time.
LEVEL | You went up. Somebody went down. | One step closer to the middle!
BANK | So full in there. So empty out here.
AFK | He has become a rock. I admire it. | Stillness. Finally. Don't ruin it.
SKILL | Take one, plant one. Please. | You take from the world. It keeps receipts.
CARRY | Heavy on the left. Move the lobster.
RANDOM | I stood on one leg all night. Then the other. | Broccoli is a friend, not a food. | The gods argue. I eat their crumbs. | If a bird tweets alone, is it still annoying?
"""

    private const val SCRAP = """
APPEARS | WOOF! Where's the food? | Sniff. You again. Good. | I was asleep in there!
PUT_AWAY | Wake me when it's dinner. | Back in the bag? It smells of fish!
FIGHTS | Grrr! Is it edible? | I'll take the ankles!
FIGHTS_PLAYER | I'm going for the trousers! | Bad human! BAD HUMAN!
PLAYER_ATTACKS | Hey! Only I may bite my master! | GRRR! Wrong dog, pal!
NPC_ATTACKS | Get off him! He's holding the snacks! | WOOF! That's MY human!
BOSS | That is NOT a cat.
OWNER_ZERO | Zero? I've licked harder than that! | You missed. I saw it. I'm telling everyone. | Bite it! Like THIS!
OWNER_BIG_HIT | Who's a good human? YOU are! | WOOF! Do that again!
OWNER_HURT | Don't bleed on my bed! | Lick it! That's what I do! | Ouch! Even I felt that!
OWNER_LOW | Eat! Or can I have it? | EAT! I can't open the food bag alone! | Don't you dare leave me with the neighbours!
NO_FOOD | No food left? What do you mean NO FOOD?!
BOTH_LOW | We're both going to the vet! | Tail between the legs, master! RUN!
OWNER_EATS | Are you going to finish that? | Crumb! Crumb on the floor! MINE!
ENEMY_EATS | He's eating without sharing! | Drop it! DROP IT!
ENEMY_PRAYS | Praying? I roll over. It works better.
ENEMY_RUNS | A CHASE! I LOVE A CHASE!
PET_MISSES | I bit my own tongue. | I sneezed. Doesn't count. | My teeth are a bit loose, alright?
EFFECT | Got your leg! | Mmmf! Not letting go!
SPECIAL | WOOF! WOOF! CHOMP! | WHO'S A GOOD BOY?!
WEAK | *Whimper* ...ow... | My paw! Not the good paw!
DEFEATED | Play... dead... | Tell the cat... I hate her...
KILL_PLAYER | I'm burying him in the garden! | Fetch THAT, bitch!
WINS | Can we keep the bones? | Good dog. Me. I'm the good dog.
OWNER_DIES | He's playing dead. He's really good at it.
OWNER_DIES_PLAYER | He threw no ball. He threw you.
OWNER_DIES_WEAK | You lost to THAT? I've eaten bigger things!
TELEPORT | I just found the perfect tree! | Woof! My tail is still back there!
PRAYER_OUT | Out of prayer? Try begging. Big eyes, like this.
SKULL | You've got a bone on your head! CAN I HAVE IT?
RUN_OUT | Out of breath? On two legs? Pathetic!
GOOD_DROP | HOLY SHIT! Is it a sausage? | That's worth a LOT of bones!
BAD_DROP | I've dug up better turds.
LEVEL | Level up! Do we get a biscuit? | Good human! Sit! Stay! Level!
BANK | All that space and no dog food? | I buried a coin here once. Dig!
AFK | He's asleep. I'm having his lunch. | Hello? Throw something!
SKILL | Is this work? It doesn't look like walkies. | I'll watch. With my eyes shut.
CARRY | I'm a dog, not a donkey! | Your stuff is on my back. So are the fleas.
RANDOM | Woof! They got BIGGER dogs in that Store! | I was free. You get what you pay for. | I ate your left sock. | Something died here. I rolled in it. | Can we look at the Store? Just LOOK?
"""

    private const val JACK = """
APPEARS | GO GO GO! Where are we going?! | Jack's here! Who's first?! WHO'S FIRST?!
PUT_AWAY | No! NO! I was just warming up! | I'll be out of here in three seconds! Two! One!
FIGHTS | RUSH HIM! | No plan! Plans are slow!
FIGHTS_PLAYER | Drop it all, noob! I haven't got all night! | Knock knock, noob! Too late, I'm IN!
PLAYER_ATTACKS | He touched you! RUSH! RUUUSH! | One noob, three swings! Do the maths!
NPC_ATTACKS | It's got more meat than I can cut! YES! | Out of the way! I'm harvesting!
BOSS | THREE HITS! THREE HITS! He's fat enough for THREE HITS!
OWNER_ZERO | Zero! You're thinking! Stop thinking! | Zero again! Swing FASTER, you snail! | I've carved better things out of vegetables!
OWNER_BIG_HIT | SPLAT! Right in the pumpkin patch! | WOOO! Do it again! DO IT AGAIN!
OWNER_HURT | Less bleeding! More rushing! | He's carving you! That's how I got this face! | Hit him back! Now! NOW! Why not NOW?!
OWNER_LOW | EAT FAST! EAT FASTER! | Eat, you slow son of a turnip! | You're nearly soup, master! SOUP!
NO_FOOD | No food?! Eat my hat! It's my head! DON'T eat my hat!
BOTH_LOW | Both nearly dead! This is the BEST part! | All in! ALL IN! What's the worst that can happen?
OWNER_EATS | Swallow! Chewing is for quitters! | Hurry up! He's not going to rob himself!
ENEMY_EATS | He's having a picnic! Kick it over! | Eat this, noob! It's a scythe!
ENEMY_PRAYS | He's holding still to pray! Never hold still!
ENEMY_RUNS | A race! I LOVE a race!
PET_MISSES | Too fast! I was already past him! | I swung before he got there! | The candle in my head went out for a second.
EFFECT | Mmmh! Fresh juice! | Slurp! Top me up!
SPECIAL | HARVEST TIME! | Off with everything!
WEAK | My seeds are falling out! | I'm cracked! More than usual!
DEFEATED | Smashed... like every... November... | Tell them... I was... first...
KILL_PLAYER | Rushed you to bits, noob! NEXT! | Sit down, noob! New record! Eleven seconds!
WINS | Too slow! | Done! Bored! What's next?!
OWNER_DIES | You died FIRST?! That's MY thing!
OWNER_DIES_PLAYER | You only won because I was ahead of schedule, noob!
OWNER_DIES_WEAK | THAT got you? I've been beaten up by crows and I'm fine!
TELEPORT | YES! FASTER! Do it again!
PRAYER_OUT | No prayer! No safety! Finally a proper fight!
SKULL | Skulled! Now it's a PARTY!
RUN_OUT | Tired?! We only ran for an hour!
GOOD_DROP | Grab it! GRAB IT! Before somebody rushes US! | Trick or treat? That's a TREAT!
BAD_DROP | A trick. Definitely a trick.
LEVEL | Faster! Stronger! Orange! No, that's just me! | You levelled! Took you long enough!
BANK | A queue. I don't do queues. I rush queues.
AFK | He stopped. WHY did he stop?! MOVE! | I've counted to a thousand. Twice. In one breath.
SKILL | This takes HOW long?! Per log?! | Can't we rob somebody who already did this?
CARRY | You're slowing me down! With TROUSERS!
RANDOM | I have no brain. Just a candle and some very bad ideas. | One day I'll rush the whole Wilderness. Tuesday, maybe. | Never look at the scythe. Look at the smile. | I was in a field for a year. NEVER AGAIN.
"""

    private const val SUSHI = """
APPEARS | Fresh! Fresh! FRESH! | Table for two? No? Then a fight! | The kitchen is open!
PUT_AWAY | Kitchen is closed! | Keep me cold or I go off!
FIGHTS | One enemy, thinly sliced! | Raw or very raw? | I ordered FRESH! This one still has legs! | Don't move! Crooked slices cost extra!
FIGHTS_PLAYER | You look like a fourteen-piece menu! | Hold still! I'm portioning! | Today's special: YOUR BUTT, very thin! | I've gutted smarter fish than you!
PLAYER_ATTACKS | No reservation, no fighting! | You insult my boss, you insult my rice! | Touch my boss and you're tomorrow's soup!
NPC_ATTACKS | Out of my kitchen! | This one is not even peeled! | IT'S ALIVE! Who undercooked this?!
BOSS | I'm going to need a bigger plate.
OWNER_ZERO | You cut like you're buttering bread! | Zero! Even the tuna saw that coming. | My grandmother slices harder. She's a cucumber. | I've seen soup hit harder!
OWNER_BIG_HIT | THAT is a clean cut! | Restaurant quality, master! | He felt that one in his leftovers!
OWNER_HURT | You're leaking on my clean floor! | That's medium rare! Careful! | Pressure on it! Or soy sauce!
OWNER_LOW | Eat something! I KNOW a chef! | You're almost a fillet, master! | Eat! It's fresh! Mostly!
NO_FOOD | No food?! You have a CHEF and no FOOD?!
BOTH_LOW | We are both today's special!
OWNER_EATS | COOKED?! You monster! | You didn't even use chopsticks!
ENEMY_EATS | He eats cooked fish! KILL HIM! | No outside food in my restaurant!
ENEMY_PRAYS | He prays before dinner. How polite.
ENEMY_RUNS | HE HASN'T PAID! STOP HIM! | Sir! You forgot your doggy bag! And your leg!
PET_MISSES | That was decoration. | The hat slipped! It's a big hat! | I was aiming for the garnish. | I can't see a THING under this hat!
EFFECT | Just a LITTLE wasabi! | Green means spicy, idiot! | You'll feel that again tomorrow morning!
SPECIAL | ALL! YOU! CAN! EAT! | Chop! Chop! CHOP! | Service is NOT included!
WEAK | I'm... past my best before date... | Somebody put me on ice!
DEFEATED | Send my knife... to my mother... | Tell them... it was never... real crab...
KILL_PLAYER | One noob roll, extra ginger! | Bill, please! Oh wait, he dropped it! | Take him away! Table four is free again!
WINS | Compliments to me! | Next plate, please! | Clean up on table six! And seven! And the wall!
OWNER_DIES | Waiter! There's a master on my floor!
OWNER_DIES_PLAYER | You ruined him! He was still fresh!
OWNER_DIES_WEAK | Killed by THAT? That's an appetizer!
TELEPORT | My soup! We forgot my soup!
PRAYER_OUT | Out of prayer! Try rice. Rice helps.
SKULL | A skull. That's a health inspection problem.
RUN_OUT | Out of breath? Fewer noodles, master!
GOOD_DROP | HOLY MACKEREL! | That buys a LOT of rice!
BAD_DROP | I wouldn't serve that to a goblin.
LEVEL | A new level! Free miso soup! | You get a star! One! Out of three!
BANK | Who put boots next to the fish?!
AFK | He's marinating. | Hello? Your order is getting warm!
SKILL | Patience. It took me nine years to learn rice. | Fold it. Everything is better when you fold it.
CARRY | I am a chef! Not a delivery boy!
RANDOM | My sword cost more than your house. | The secret ingredient is a second fish. | I fought a crab once. We both walked sideways. | Never ask what's in the spring roll. | This hat is also a wok.
FIGHT_JOKE | Is that your face or did I drop the squid? | Stop wobbling! You're not jelly! Well, a bit. | I washed this sword once. In soup. | You smell like a Tuesday buffet! | Scream quieter! People are eating! | I'd trim the fat, but then there's nothing left! | This is the toughest chicken I've ever sliced! | Is that sweat or did you bring your own sauce? | One star! Terrible enemy! Would not fight again! | My knife is stuck WHERE?! Keep it! KEEP IT! | An oyster put up a better fight. It was dead. | Don't cry on the food! It's salty enough!
"""

    private const val BOB = """
APPEARS | Pull my finger! | DING DING! Round one! | Did somebody order a black eye?
PUT_AWAY | No! It stinks in there! Because of ME! | Saved by the bell!
FIGHTS | Put your dukes up! Not that high! | I float like a brick! | Mouthguard in! Wait... that's a whoopee cushion!
FIGHTS_PLAYER | Nice face! Can I rearrange it? | I'll make you laugh till it HURTS! | I've seen better faces on a dartboard!
PLAYER_ATTACKS | Hey! I do the punchlines here! | He hit you! Without a drum roll! | Get behind me, boss! No wait, NOT behind me!
NPC_ATTACKS | Ugly AND rude! I like him! | Is that thing real or a costume?
BOSS | I want my mummy. And clean trousers.
OWNER_ZERO | Even my jokes land better! | Zero! Was that a punch or a wave? | You hit like a wet balloon! | My granny hits harder, and she's a puppet!
OWNER_BIG_HIT | KAPOW! Right in the giggles! | Now THAT was funny! | I felt that one in MY trousers!
OWNER_HURT | Is that ketchup? Please say ketchup! | Roll with it! ROLL! You're not rolling! | He's using your face as a drum!
OWNER_LOW | Eat! Or it's curtains! | Don't die! You're my only audience! | EAT! Beans! They work for me!
NO_FOOD | No food?! I'd offer you my pie, but I sat on it!
BOTH_LOW | Two clowns, zero hitpoints!
OWNER_EATS | Save me the beans! | Chew! That's what teeth are for! I had some!
ENEMY_EATS | Snack break?! In MY ring?! | Was that a pie? Give me that pie!
ENEMY_PRAYS | Prayers won't help against the smell!
ENEMY_RUNS | Come back! I haven't told the good one yet! | You can run, but the smell is faster!
PET_MISSES | These shoes are size fifty-two! | My gloves are on the wrong hands! | I tripped over my own trousers! | I was aiming for the fly! It had it coming!
EFFECT | Honk honk! | Got your nose! No, really!
SPECIAL | Sorry, that was me! | Silent? NO! Deadly? YES! | FIRE IN THE HOLE! | Uh-oh. That one wasn't just air.
WEAK | I see three of him! Hit the middle one! | My nose fell off! Nobody move!
DEFEATED | Worst... punchline... ever... | Tell my wife... I farted...
KILL_PLAYER | Knock knock! Who's there? NOT YOU! | And stay down! The show's over! | I didn't even hit him! He just INHALED!
WINS | And the winner is... the big trousers! | Thank you! I'm here all week! | I WON! Quick, somebody check my pulse!
OWNER_DIES | Tough crowd.
OWNER_DIES_PLAYER | BOO! BOO! Refund!
OWNER_DIES_WEAK | You lost to THAT? And I'M the clown?
TELEPORT | I left something behind. Don't go back.
PRAYER_OUT | No prayer? Hold your nose and hope!
SKULL | You're skulled! I'm just ugly!
RUN_OUT | You run like my car. All the doors fall off.
GOOD_DROP | JACKPOT! I nearly pooped! No, wait... | Ladies and gentlemen, we're RICH!
BAD_DROP | And THAT, folks, is the real joke.
LEVEL | Ding! Was that you or the bell? | You levelled! I let one go to celebrate!
BANK | Everybody in here is holding their breath.
AFK | He's out cold! Eight! Nine! TEN! | Hello? Is this thing on?
SKILL | I once trained for a whole minute. | I'd help, but look at these gloves.
CARRY | Forty clowns fit in here. Your stuff doesn't.
RANDOM | I've been knocked out ninety times. Undefeated in falling. | Why is everybody standing upwind? | My doctor says no more beans. I hit my doctor. | That wasn't thunder. | I ran away from the circus. They helped me pack.
FIGHT_JOKE | OW! I punched myself again! Who's winning? | Time out! My wig is on backwards! | Hit me again! I think you fixed my back! | Don't squeeze me! I had beans TWICE today! | I can't feel my face! Is it still funny? | One wrong punch and these trousers come down! | That one came out the wrong end! Keep fighting! | Is it warm in here or did I sit on something? | Left! Right! Left! No, MY left! | My trainer is a balloon and he says GO HOME! | I know your face! It was on a plunger! | Uppercut! Lowercut! HAIRCUT! | Somebody stop the fight! I need the toilet!
"""

    private const val STEVE = """
APPEARS | Ook ook! I mean, hello! | Who called for a hero with extra potassium? | Nobody look at my bottom! It's a monkey thing!
PUT_AWAY | Back in the bunch! | I'll be ripe when you need me!
FIGHTS | Time to go bananas! | Junior, hold my hat! No, don't eat it! | Prepare to be PEELED!
FIGHTS_PLAYER | You're about to slip up, friend! | I'll split you like a sundae! | Smell that? That's fear. And fruit.
PLAYER_ATTACKS | Hey! He's bruising the boss! | Junior! Bite him! No? Fine, I'll do it! | You mess with one banana, you get the bunch!
NPC_ATTACKS | Is that thing after my lunch?! | Back off! This fruit is TAKEN!
BOSS | That's a big one. Is there a small one?
OWNER_ZERO | Even Junior hits harder, and he's asleep! | Was that a hit or a hint? | Zero! Like the days since I last slipped! | You swing like a wet noodle!
OWNER_BIG_HIT | OOK OOK OOK! | THAT'S a smoothie! | Junior is clapping! With his FEET!
OWNER_HURT | You've got a brown spot! | Boss, you're leaking juice! | He's turning you into jam!
OWNER_LOW | Eat something! ANYTHING! Not me! | You look overripe! EAT! | Boss! You're going black! That's the last stage!
NO_FOOD | No food? ...Don't look at my hat like that.
BOTH_LOW | We're both mush, boss!
OWNER_EATS | Five a day, boss! | Needs more banana!
ENEMY_EATS | He's eating! And he's not SHARING! | Swallow the peel too, coward!
ENEMY_PRAYS | Praying? Nobody prays against fruit!
ENEMY_RUNS | Watch your step! I dropped something! | Run! It only makes the slipping funnier!
PET_MISSES | I slipped! On my own weapon! | It's a banana! It BENDS! | Junior covered my eyes again! | That was a warning wobble!
EFFECT | Potassium, baby! | Peel the pain!
SPECIAL | BANANA SPLIT! | One for you, one for the monkey! | LEFT PEEL! RIGHT PEEL! | This is BANANAS!
WEAK | I'm getting soft! Put me in a cake! | Junior... tell the others... I was a pineapple...
DEFEATED | I finally... slipped... | Bury me... in custard...
KILL_PLAYER | He slipped on a Steve! | Clean up in the Wilderness! | And THAT is why you watch the floor!
WINS | Fruit always wins! | Junior, write that down! | Beaten by a banana! Tell everyone!
OWNER_DIES | Boss? ...Can Junior have your boots?
OWNER_DIES_PLAYER | He peeled my boss!
OWNER_DIES_WEAK | Killed by THAT? I've been hurt worse by yoghurt!
TELEPORT | Whee! Junior threw up in my hat!
PRAYER_OUT | Out of prayer! Try a banana. I always do.
SKULL | A skull on your head! Mine's fruit. Mine's better.
RUN_OUT | Tired? I have four legs when I want to.
GOOD_DROP | Is it a banana? NO? Still good! | Shiny! Junior wants to lick it!
BAD_DROP | I'd throw that at people.
LEVEL | You levelled! I'd clap, but I'm holding a banana! | Ripe! You're getting RIPE!
BANK | Three thousand items and not one bunch. Sad.
AFK | He's not moving. Junior, poke him. | I'm not crazy, I'm a-peeling!
SKILL | You train like that. I train hanging upside down. | Work, work, work. When is it nap in a tree?
CARRY | I hid your stuff under the bananas. Junior sat on it.
RANDOM | I'm not lost. The jungle is. | Junior isn't a pet. He's my lawyer. | People stare. It's the trousers. | They told me not to touch the cursed one. I touched it. | Some men have a plan. I have a banana.
FIGHT_JOKE | He's got a real weapon! Why don't I have a real weapon?! | Hold on! Junior needs the toilet! | Hit him where it's bruised! | Ow! That was my good banana! | I learned this move from a gibbon! | Stop hitting my hat! It's a FAMILY hat! | Junior says go left! Junior is an idiot! | My trousers are splitting! Banana split! GET IT?! | Is anybody else hungry? | Don't make me open the second banana! | One more hit and I'm fruit salad! | I'd surrender, but I don't know how to in monkey!
"""

    private const val NANA = """
APPEARS | Dinner is served. | Who wants seconds? | Out of the way! No brakes!
PUT_AWAY | Fine! But I'm leaving the oven on! | It's past my bedtime anyway.
FIGHTS | Come here and get your dinner! | You look thin. Let me fix that. | Hold still, sweetie. This one's hot!
FIGHTS_PLAYER | Does your mother know you're out here? | I've swatted bigger flies than you, dear! | Take that hat off at my table!
PLAYER_ATTACKS | You leave my grandchild ALONE! | Oh, you have done it now, young man! | Hands off! That child hasn't had dessert!
NPC_ATTACKS | Shoo! SHOO! | Not on my clean floor!
BOSS | My, what a big boy. I'll need a bigger pan.
OWNER_ZERO | Put your back into it, dear! | Zero! And you had such a big breakfast! | My knitting hits harder! | Is that how your grandfather taught you? He was useless too!
OWNER_BIG_HIT | That's my little angel! | Ooh! Right in the dentures! | I'll put that one on the fridge!
OWNER_HURT | You're bleeding on your nice shirt! | Walk it off, sweetie! | Come here, I'll spit on a hanky!
OWNER_LOW | You haven't touched your food! EAT! | EAT! There are hungry goblins out there! | One more bite, dear! For Nana! NOW!
NO_FOOD | No food?! And who said they weren't hungry?!
BOTH_LOW | Neither of us is seeing dessert, dear!
OWNER_EATS | Good. Now your vegetables. | Elbows off the table!
ENEMY_EATS | Is that shop-bought? Disgusting. | He chews with his mouth open!
ENEMY_PRAYS | You can pray, dear, but you're still getting dinner!
ENEMY_RUNS | I've got a sled, sweetie. Run faster. | You haven't finished your plate!
PET_MISSES | I left my glasses in the oven! | Stand still! Nana's hip is bad! | I meant to hit the one on the left! | It's heavy! YOU swing it!
EFFECT | A dash of salt! | Extra crispy!
SPECIAL | EAT IRON, YOUNG MAN! | Pancake time! | Mind your head, dear! | WHO WANTS PAN?!
WEAK | My hip! No, the other hip! | Fetch my pills, dear. And a bigger pan.
DEFEATED | You're out... of the will... | Turn off... the oven...
KILL_PLAYER | He's sleeping now. How sweet. | And no leftovers! | Next time, wipe your feet!
WINS | All done! Who's washing up? | They just don't cook them like that any more. | Clean plate! Good boy!
OWNER_DIES | I told you to wear a scarf.
OWNER_DIES_PLAYER | I'm telling his mother!
OWNER_DIES_WEAK | You died to THAT? I'm telling everyone at bingo.
TELEPORT | My hat! My teeth! Go back!
PRAYER_OUT | Out of prayer? I've got a cough drop.
SKULL | What's that on your head? Take it off. We have guests.
RUN_OUT | Out of breath? I'm eighty-four, dear.
GOOD_DROP | Ooh! That'll pay for the bingo! | Lovely! Put it with the good silver!
BAD_DROP | It's the thought that counts, dear. It was a bad thought.
LEVEL | Look how big you're getting! | A level! I'll knit you a sweater! An itchy one!
BANK | You keep EVERYTHING. Just like your grandfather.
AFK | Don't slouch, dear. | He's asleep with his eyes open. Just like at church.
SKILL | Hard work never killed anyone. This pan did. | In my day we did that uphill. In the snow. Twice.
CARRY | I put a sandwich in with your things, dear.
RANDOM | I got this sled for a fiver. The boy was still on it. | Don't tell the others, but you're my favourite. | The pan runs in the family. So does the running. | I'm not speeding, officer. I'm falling. | You look pale. Are you eating?
FIGHT_JOKE | Tuck your shirt in while I'm hitting you! | This hurts me more than... no, it doesn't! | Who taught you to stand like that?! | I had my hair done for this! | Stop crying or I'll give you soup! | I've buried two husbands and a goat, sweetie! | Say please before you hit me! | My teeth! Nobody step on my teeth! | That's no way to treat a lady with a pan! | You missed a spot! So did I! Come here! | When I'm done you can lick the pan! | You call that a punch? I call that a tickle, dear!
"""

    private const val ROBBER = """
APPEARS | Nobody move! This is a robbery! | He said the bank was open! | Keep the engine running! We have an engine, right?
PUT_AWAY | I want to call my lawyer! | You'll never take me ali... oh, it's you.
FIGHTS | Give me all your hitpoints! | Nobody gets hurt! Except you! | Hands up! No, higher! No, that's silly!
FIGHTS_PLAYER | Your money or your life! I'm taking both! | Nice gear. It'd look better in my sack. | This won't take long. I'm parked on a banker!
PLAYER_ATTACKS | Hey! I was robbing him FIRST! | You picked the wrong gang! | Witness! We've got a WITNESS!
NPC_ATTACKS | Is he security?! | You're not on the plan!
BOSS | That's one big guard. Did we plan for this?
OWNER_ZERO | Zero? That's my bank balance! | You couldn't crack an egg! | Subtle. Too subtle. Hit him! | Were you trying to pick his pocket?
OWNER_BIG_HIT | Now THAT'S a withdrawal! | You cracked him like a safe! | With interest!
OWNER_HURT | You're losing funds, boss! | Boss! There's a hole in you! | That's coming out of YOUR share!
OWNER_LOW | You're nearly bankrupt! EAT! | EAT, or I get your half! | Abort the heist! EAT SOMETHING!
NO_FOOD | I packed for a robbery, not a picnic!
BOTH_LOW | We're both in the red!
OWNER_EATS | Is that evidence? Good, eat it! | Chew faster! The guards are coming!
ENEMY_EATS | He's making a deposit! | That fish was mine! I stole it first!
ENEMY_PRAYS | No prayers! This is a cash business!
ENEMY_RUNS | He's getting away! That's MY job! | Stop, thief! Ha! Always wanted to say that!
PET_MISSES | I've got a whole bank on my back! | These eye holes don't line up! | The banker kicked me! | I was aiming for your wallet!
EFFECT | Finders keepers! | I'll take that!
SPECIAL | DOUBLE WITHDRAWAL! | That's the fee! And THAT'S the tax! | Closing time! TWICE! | Insert face here!
WEAK | They got me! Hide the sack! | Tell the banker... he can get down now...
DEFEATED | It was... an inside job... | The money... is under... the...
KILL_PLAYER | Account closed! | Check his pockets! Check his OTHER pockets! | We were never here!
WINS | Easy money! | Like taking candy from a banker! | Split it! Ninety for me, ten for you!
OWNER_DIES | More for me!
OWNER_DIES_PLAYER | He robbed ME of my boss!
OWNER_DIES_WEAK | Beaten by that? I'm changing gangs.
TELEPORT | The perfect getaway! Did we get everything?
PRAYER_OUT | You're overdrawn on prayer!
SKULL | A skull? You're wanted! WELCOME TO THE GANG!
RUN_OUT | Run! RUN! Why aren't you RUNNING?!
GOOD_DROP | In the sack! Quick! Before anyone sees! | We're RICH! I mean, YOU'RE rich! Wink!
BAD_DROP | I risked prison for that?
LEVEL | Promoted! You're now chief lookout! | Level up! Bigger banks for us!
BANK | Act natural. ACT NATURAL! | Ooh. This one has no roof camera.
AFK | Is he casing the place? Good boy. | Psst! The guard is looking at us!
SKILL | Honest work? I feel ill. | You could just steal that, you know.
CARRY | Your stuff's in the sack. What stuff? Exactly.
RANDOM | I only wanted a small loan. | The banker says he likes it up there. He says it a lot. | I tried robbing a poor man once. He gave me a coin. | It's not stealing if you run fast enough. | Plan A failed. Plan B is also Plan A.
FIGHT_JOKE | Mind the glass! That's a deposit! | The banker would like to say something! No? Good! | Can we do this in small notes? | My mask itches! Time out! | I should have robbed a bakery! | Hit the sack! No, not MY sack! | He's seen my face! Oh wait. He hasn't. | Is this going to be on my record? | Stand behind the line, sir! | Who's guarding my horse?! | I'm not fat! It's all cash! | Your call is important to us! Please HOLD!
"""

    private const val FIRED = """
APPEARS | 15 years. No goodbye cake. | Is this the new job? | I kept the stapler. They'll never find it.
PUT_AWAY | Let go. Again. | Right. I'll clear my desk.
FIGHTS | I have fifteen years of ANGER in this box! | Let's take this outside! I live there now! | Per my last email: DIE!
FIGHTS_PLAYER | You look just like my manager! | Do you have an appointment for this beating? | Let's talk about your performance!
PLAYER_ATTACKS | This is going in my report! | That's a hostile work environment! | HR! Somebody call HR!
NPC_ATTACKS | I don't even work here! | Take a number!
BOSS | A boss? A BOSS?! I hate bosses!
OWNER_ZERO | That does not meet expectations. | Zero. We'll discuss it in your review. | I've seen printers work better than that! | Let's circle back to that swing.
OWNER_BIG_HIT | Employee of the month! | That deserves a bonus! Not that I ever got one! | Outstanding results this quarter!
OWNER_HURT | Take a sick day! | Is that covered by our insurance? | You're bleeding on my paperwork!
OWNER_LOW | Lunch break! NOW! | You're about to be terminated! EAT! | EAT! I can't lose two bosses in one week!
NO_FOOD | Somebody stole our lunch from the fridge! It was Dave!
BOTH_LOW | We're being downsized!
OWNER_EATS | Lunch is thirty minutes. Unpaid. | Microwaving fish? In an open office?
ENEMY_EATS | Is that my yoghurt? It had my NAME on it! | No eating at your desk!
ENEMY_PRAYS | Prayer isn't in your job description!
ENEMY_RUNS | You can't resign! I'm firing you! | Leaving early? On a TUESDAY?
PET_MISSES | I need glasses. I had no dental either. | It's hard with a box in your flippers! | That was a pilot project! | Error! Paper jam!
EFFECT | You're on thin ice! | Consider this a written warning!
SPECIAL | YOU'RE FIRED! | Clear your desk! | HOT OFF THE PRESS! | This is my two weeks' notice!
WEAK | I'm burning out! | I can feel my pension leaving my body...
DEFEATED | Out... of... office... | Kind regards... me...
KILL_PLAYER | Position closed! | We've decided to go in another direction! | Security will escort your corpse out!
WINS | Case closed! File it under D! | Meeting adjourned! | That could have been an email!
OWNER_DIES | Great. Unemployed again.
OWNER_DIES_PLAYER | Hostile takeover! HOSTILE TAKEOVER!
OWNER_DIES_WEAK | Outsourced. To THAT.
TELEPORT | Business trip! Who's paying?
PRAYER_OUT | Your prayer budget has been cut.
SKULL | That skull is not in the dress code.
RUN_OUT | You're out of energy. I've been out since year three.
GOOD_DROP | A raise! A REAL raise! | Put it on the company account! MY company!
BAD_DROP | It's a pen. After fifteen years, it's a pen.
LEVEL | Promoted! I waited fifteen years for that! | Congratulations. The cake was cut from the budget.
BANK | Look at them. Desks. Chairs. A PENSION.
AFK | Paid by the hour, I see. | He's in a meeting with himself.
SKILL | Look busy! He's walking past! | I put that on my CV once. It was a lie.
CARRY | Your things are in the box, next to my shattered dreams.
RANDOM | I trained the guy who replaced me. He's a mop. | My wife thinks I'm at work. | Fifteen years on ice and they gave me the cold shoulder. | I was in charge of the coffee. THE COFFEE. | The plant in this box is plastic. It still died.
FIGHT_JOKE | Can you sign here for this beating? | I'm not angry! I'm just DISAPPOINTED! And angry! | Watch the box! That's my whole life in there! | My tie! You touched my TIE! | I used to do this with a keyboard! | Let's take this offline! | You hit like a Monday! | One moment! I'm on hold! | Who scheduled this fight at lunchtime?! | Fifteen years without a scratch and now THIS! | I can't fly! I can't even get a reference! | Hit me again and I'm adding you to the group email!
"""

    private const val BROKE = """
APPEARS | Spare some gp? ...Please? | Is it warm out here? No. Of course not. | I used to have trousers, you know.
PUT_AWAY | Back in the barrel. | Is there a roof? Then I'm happy.
FIGHTS | I need money or a miracle! Give me one! | I've got nothing to lose! Look at me! | Do you take credit? I don't have any!
FIGHTS_PLAYER | You look rich! Drop something! | I staked it all! Now I want YOURS! | I had that same cape once! ONCE!
PLAYER_ATTACKS | Hey! He's my only income! | Not the boss! He owes me a sandwich! | Leave him! He's all I haven't lost!
NPC_ATTACKS | I have no money! LOOK AT ME! | Join the queue! Everybody's after me!
BOSS | Does he carry change?
OWNER_ZERO | Zero. That's what I have in the bank! | That's how my last stake went! | I bet on you. I always do this. | Nothing! Story of my life!
OWNER_BIG_HIT | JACKPOT! | THAT'S the hit I needed last Tuesday! | Double or nothing! DOUBLE!
OWNER_HURT | Take it from me: it gets worse! | I've been lower! Much lower! | You're losing! I know that feeling!
OWNER_LOW | Quit while you're ahead! You're not ahead! EAT! | EAT! I'd kill for that fish! | All in on food! ALL IN!
NO_FOOD | No food? Welcome to my world.
BOTH_LOW | We've both lost our shirts now!
OWNER_EATS | You going to eat that bit? That bit there? | Crumbs! Drop me some crumbs!
ENEMY_EATS | He's eating! A whole one! ALONE! | I haven't eaten since the duel!
ENEMY_PRAYS | I prayed too. Then I lost my shoes.
ENEMY_RUNS | Come back! Spare a coin! | That's what my wife did!
PET_MISSES | My barrel slipped! Don't look! | I'm too hungry to aim! | Best of three? | The odds were against me!
EFFECT | Alms for the angry! | One coin! Just ONE!
SPECIAL | WAAAH! Give me your MONEY! | I'm so sad! TAKE THIS! | Sniff... sniff... BONK! | These tears are free! The bowl is not!
WEAK | I've got one splinter left to my name... | Sell my bowl... keep the coin...
DEFEATED | Lost again... | At least... burials are... free...
KILL_PLAYER | Did he have change? CHECK! | I won? I WON?! I never win! | Finally! A return on investment!
WINS | A win! Quick, bet it all! | My luck is turning! | I'd like to thank my barrel!
OWNER_DIES | Everything I touch, I swear.
OWNER_DIES_PLAYER | He took everything! I know a support group!
OWNER_DIES_WEAK | You were the favourite! I had COINS on you!
TELEPORT | Is it free here? Then I like it.
PRAYER_OUT | Out of prayer. I sold mine.
SKULL | Risking it all? That's how it started for me.
RUN_OUT | You're tired? Try running in a barrel.
GOOD_DROP | Stake it! Trust me! STAKE IT! | Can I hold it? Just for a second?
BAD_DROP | I'll take it! PLEASE!
LEVEL | You levelled! I lost a level once. In a bet. | Up you go! Remember us little people!
BANK | I had a bank once. It was beautiful.
AFK | Is he broke too? He's gone quiet. | Knock on wood. I always can.
SKILL | A job? They said I need trousers for that. | Is that paid? Asking for me.
CARRY | I'll guard it with my life. Don't check my barrel.
RANDOM | It was a sure thing. They're all a sure thing. | The barrel was his idea. The winner's. | I once had ten million. For eleven seconds. | You know what's free? Rain. | I still have one coin. I'm saving it for a comeback.
FIGHT_JOKE | Careful! I'm only renting this barrel! | Splinters! SPLINTERS! You don't want to know where! | I'll let you win for five gp! | Is it cold or did I lose another plank? | Two to one says I cry! | Hit me! I need the insurance! | My backpack is just full of sadness! | Nobody bet on me! I can hear you not betting! | Stop! I found a coin! Okay, continue! | I used to own a sword like that! Then dice happened! | I'm not losing! I'm investing! | Would you like to buy a slightly used bowl?!
"""

    private const val HEADLESS = """
APPEARS | I bet my head. I lost. | Hold on, I'm facing the wrong way! | Has anyone seen my body? Oh. There.
PUT_AWAY | Mind my nose! | Pack me the right way up this time!
FIGHTS | Let's go head to... oh. | Heads up! | I'm going to use my head for this one!
FIGHTS_PLAYER | You've got a nice head! Can I borrow it? | Don't lose your head! It's not as fun as it looks! | I'll win this one hands down! And head down!
PLAYER_ATTACKS | Oi! Pick on somebody with a neck! | He's behind you! Or me! Which way am I looking?! | Leave my boss! I'm warning you, I'm two against one!
NPC_ATTACKS | Aim for the head! NOT THIS ONE! | What's that? I can't see past my thumb!
BOSS | He's got a head on his shoulders. Show-off.
OWNER_ZERO | Use your head! I do! | That made no sense, and I'm the headless one! | You had one job! I have one arm free! | I shook my head at that. It's still spinning.
OWNER_BIG_HIT | You nearly took his head off! Welcome to the club! | That was MENTAL! | I nodded so hard I hit my knee!
OWNER_HURT | Keep your head! Trust me on this! | You're bleeding! From the TOP! Been there! | Duck! I can't, but YOU can!
OWNER_LOW | You're one hit from being me! EAT! | EAT! You've still got a throat for it! | Don't lose it now! I mean it! Literally!
NO_FOOD | No food? I've got a mouth and nowhere to send it.
BOTH_LOW | We're both a neck short of a corpse!
OWNER_EATS | Swallowing. I miss swallowing. | Give me a bite! It falls out, but still!
ENEMY_EATS | Sure, show off your stomach! | He's got it all connected! No fair!
ENEMY_PRAYS | I'd bow my head, but it rolls away!
ENEMY_RUNS | Come back! I'll throw it! I'll throw my head! | I've got my eye on you! And my hand on my eye!
PET_MISSES | I was blinking! | My own thumb was in my eye! | I hit him with my chin! It's a weak chin! | It slipped! You try gripping a bald head!
EFFECT | Kiss! Ew! | That's going to leave a face mark!
SPECIAL | HEADBUTT! From down here! | Waaah! Catch! | Two heads are better than one! BONK! | I'm sobbing AND swinging!
WEAK | I'm feeling light-headed. Which one of us said that? | My neck is cold...
DEFEATED | I'm... falling... apart... | At least... this time... all of me...
KILL_PLAYER | HEADSHOT! With an actual head! | That's what I call getting ahead! | Now he looks worse than me!
WINS | I'm head of the class! | I'd take a bow, but it'd roll off! | Quick thinking! From down here!
OWNER_DIES | You too, huh? Check your neck.
OWNER_DIES_PLAYER | Give that back! He needed that!
OWNER_DIES_WEAK | Heads will roll for this! Not mine, please!
TELEPORT | Did both of me arrive?
PRAYER_OUT | No prayer left. And I had my eyes shut and everything.
SKULL | A skull above your head! I'd love EITHER of those!
RUN_OUT | Out of breath? I haven't had a windpipe in years!
GOOD_DROP | My eyes popped out! Help me look! | WOW! I could lose my head! Again!
BAD_DROP | I'm shaking my head. Watch. Whee.
LEVEL | It's gone to your head! Lucky you! | A level! I'd give you a nod, hold on!
BANK | Do they have a lost and found?
AFK | Hello? Anyone in there? I know the feeling. | My arm's asleep. My head's in it. So am I.
SKILL | I've got a good head for this. Here, hold it. | I'd whistle while you work, but the air comes out my neck.
CARRY | I packed your things. I put my head in there first to check.
RANDOM | I sleep on my side. And on the shelf. | My hat budget is zero. | I keep dreaming I have shoulders. | Never bet your head. Bet your leg. You have two. | The barber does me in the lobby while I wait outside.
FIGHT_JOKE | Stop spinning me! I'm getting dizzy! | Who's winning? I'm looking at my armpit! | OW! He hit me! No, the OTHER me! | Turn me round! I want to see! | I bit my own finger! | My ear itches and I've no free hand! | You can't hit what isn't there! | Somebody scratch my neck! What's left of it! | I've got a head start! And a body finish! | Left! No, I'm upside down! RIGHT! | I'll swallow you whole! It'll fall straight out! | Nobody kick anything round! It might be me!
"""

    private const val DEATH = """
APPEARS | You called. They'll regret it. | Relax. I'm here. It's already over. | Death doesn't knock. | I was never gone. You just couldn't see me. | Somebody's day just got a lot shorter.
PUT_AWAY | They got lucky. For now. | Fine. The world may breathe again. | I'll be close. I'm always close.
FIGHTS | This won't take long. | I've already seen how this ends. | Stand still. It makes no difference, but it's polite. | He's already dead. He just hasn't fallen over yet. | Count to three. You won't need four. | Oh good. A volunteer.
FIGHTS_PLAYER | I know your name. I wrote it down this morning. | Look at me. I'm the last thing you'll see. | You brought armour. That's adorable. | You look surprised. They always do. | I've met braver. They're behind me, underground. | You should have logged out this morning.
PLAYER_ATTACKS | You just touched what's mine. Goodbye. | Bold. Stupid, but bold. | He attacked you with ME standing here? | You had one chance to walk past. That was it. | Let him swing. It's the last thing he'll do.
NPC_ATTACKS | It doesn't know who I am. It will. | Shh. Let it come. | Animals usually know better. | It has teeth. I have a schedule.
BOSS | They call THAT a boss? I've buried bigger. | Big ones just make a louder noise when they fall.
OWNER_ZERO | Step aside. Watch how it's done. | You missed. I don't know what that feels like. | Take your time. I have eternity. He doesn't. | Zero. I'll pretend I didn't see that. | Breathe. Aim. Or let me. | You scratched the air. The air is fine.
OWNER_BIG_HIT | Good. You're learning from me. | Beautiful. Almost as clean as mine. | I taught you that. | There it is. That's why I chose you. | He felt that. I saw it leave his eyes.
OWNER_HURT | You're fine. I decide when you're not. | Bleed quietly. I'm aiming. | A scratch. Your time isn't today. | Don't look at the blood. Look at him. | He'll pay for that one. With everything.
OWNER_LOW | Eat. I haven't given you permission to die. | You're close to my side now. Go back. EAT. | Not today. I said NOT TODAY. Eat. | Death is right here, and she says NO. Eat. | I can hear your heart. It's too slow. EAT.
NO_FOOD | No food? Then don't get hit. I never do. | Nothing to eat? Then we end this quickly.
BOTH_LOW | Two of us, one hit left each. I like our odds. | I've won with less.
OWNER_EATS | Good. Live a little longer. | Finish it. I'll finish him. | Good. I need you breathing.
ENEMY_EATS | Enjoy it. It's your last meal. | Chew slowly. It's all the time you have. | You can't eat your way out of this.
ENEMY_PRAYS | Pray louder. Nobody's coming. | Nobody up there is stronger than me. | On your knees already? We've only just met.
ENEMY_RUNS | Run. I love it when they run. | You can't outrun me. Nobody ever has. | Go on. I'll give you a head start. | Every road ends at me.
PET_MISSES | I missed on purpose. I wanted to see your face. | That was mercy. It won't happen again. | I gave you one second. You wasted it. | I don't miss. I warn. | That one was for your shadow. | Now you know what the wind of it feels like.
EFFECT | Cold? That's just me. | Don't move. You can't anyway. | Feel that? That's your legs giving up. | I bring the winter with me.
SPECIAL | Rise. I have work for you. | You've met me. Now meet the others I met. | They all stood where you're standing. | Wake up, boys. One more for the collection. | Dig yourselves out. She's calling. | You're outnumbered. You always were.
WEAK | Is that all of it? I'm still standing. | Pain is something other people have. | I've been dead before. It didn't last. | You're only making me interested.
DEFEATED | I'll allow it. Once. | You can't kill Death. You can only make her wait. | Remember my face. I'll be back for yours.
KILL_PLAYER | On time. As always. | Nothing personal. You were never going to win. | Next. | You did well. You lasted longer than most. | Lie still. That's it. Perfect. | I told you how this ends.
WINS | Was there ever any doubt? | One bolt would've done. I like to be thorough. | Easy. It's always easy. | Next time, bring friends. I have room. | I didn't even move my hat.
OWNER_DIES | Not you. Get up. I didn't sign for this. | You're the only one I ever send back.
OWNER_DIES_PLAYER | He took you without asking me. I'll remember that face. | Enjoy it, whoever you are. I'm patient.
OWNER_DIES_WEAK | Beaten by that? We'll never speak of this. | I'll tell people it was a dragon.
TELEPORT | Wherever you go, I'm already there. | Distance means nothing to me.
PRAYER_OUT | Out of prayer? You have me. That's better. | No more prayer. Good. I work better without witnesses.
SKULL | A skull. Finally, you're dressed properly. | Now everyone wants you dead. They'll have to ask me.
RUN_OUT | Walk. Death never runs, and she's never late. | Rest. Whoever's chasing us should be the one worried.
GOOD_DROP | They won't be needing it. Take it. | Naturally. I only hunt the rich ones. | I told him he couldn't take it with him.
BAD_DROP | He died for that? Embarrassing. For him. | Leave it. We're better than that.
LEVEL | Stronger. Good. Stay near me. | I knew you would. I know everything that's coming. | Every level, a little closer to me. That's a compliment.
BANK | All that gold, and not one coin buys me off. | Keep it safe. Your next owner will thank you.
AFK | Take your rest. Nothing dares come near me. | I can wait. I'm very, very good at it. | Shh. My favourite sound. Nothing.
SKILL | Work if you like. I never have to try. | You practise. I was born finished. | Calm hands. That's the whole secret.
CARRY | Your things are safe. Nobody steals from Death. | Two crossbows, one monkey, and your bags. Still faster than you.
RANDOM | I don't have enemies. Not for long. | Everyone meets me once. You should feel special. | Two crossbows. One would be unfair to the other hand. | The monkey asked nicely. He's the only one I ever brought back. | I've never lost an argument. They always go so quiet. | They say nobody is perfect. They haven't met me. | I sleep perfectly. Why wouldn't I? | I was here before the Wilderness had a name. | Fear is just good judgement. | I never raise my voice. I've never had to. | People change when they see me. Mostly temperature. | I don't get lucky. I get what I came for. | Kings have begged me. It's very boring. | You're safe with me. Nobody else is.
FIGHT_JOKE | I could do this asleep. I AM asleep. | You're shaking. That's normal. Most people faint. | Left hand or right hand? Your choice. | I'd say it won't hurt, but I don't lie. | You fight like you have tomorrow. Cute. | Was that your best? Take a moment. Try again. | I've had scarier breakfasts. | My monkey's yawning. That's a bad sign for you. | Smile. I like to remember them happy. | Your ghost is going to be so angry at you. | I'm not even using the good crossbow. | Say hello to the last one for me. He stood there too. | Mind the hat. It's worth more than you. | I've already picked your spot in the line. | You blinked. That's twice I let you live. | Fall to the left, please. My boots are clean. | Don't take it badly. Everybody loses to me. | You're sweating. I'm not even warm yet. | I had plans after this. I still do. You don't. | I'd tell you to run, but I like you here.
"""

    private val TEXTS: Map<UniquePet, String> =
        mapOf(
            UniquePet.LIL_CHICKEN to CHICKEN,
            UniquePet.CRAZY_GNOME to GNOME,
            UniquePet.DURIAL321 to DURIAL,
            UniquePet.LIL_DICK to DICK,
            UniquePet.SMALL_MARK to MARK,
            UniquePet.I_DSCIM_YOU to DSCIM,
            UniquePet.COW1337 to COW,
            UniquePet.ENRAGED_PERDU to PERDU,
            UniquePet.BATTLEMAGE_SARA to SARA,
            UniquePet.BATTLEMAGE_ZAMMY to ZAMMY,
            UniquePet.BATTLEMAGE_GUTHIX to GUTHIX,
            UniquePet.STRANGER to STRANGER,
            UniquePet.HOPELESS_CREATURE to HOPELESS,
            UniquePet.FEAR_REAPER to REAPER,
            UniquePet.SPOOKY_QUEEN to SPOOKY,
            UniquePet.GHOST_QUEEN to GHOST,
            UniquePet.AMLODD to AMLODD,
            UniquePet.CADARN to CADARN,
            UniquePet.CRWYS to CRWYS,
            UniquePet.IORWERTH to IORWERTH,
            UniquePet.MEILYR to MEILYR,
            UniquePet.TRAHAEARN to TRAHAEARN,
            UniquePet.ANNIHILATION to ANNIHILATION,
            UniquePet.MORRIGAN to MORRIGAN,
            UniquePet.ZURIEL to ZURIEL,
            UniquePet.DEADMAN to DEADMAN,
            UniquePet.COLD_BLOODED to COLD,
            UniquePet.HOLY_SMOKE to SMOKE,
            UniquePet.JACK to JACK,
            UniquePet.SCRAP to SCRAP,
            UniquePet.SUSHI_CHEF to SUSHI,
            UniquePet.KNOCKOUT_BOB to BOB,
            UniquePet.SLIPPERY_STEVE to STEVE,
            UniquePet.NANA to NANA,
            UniquePet.BANK_ROBBER to ROBBER,
            UniquePet.YOURE_FIRED to FIRED,
            UniquePet.BROKE_BILLY to BROKE,
            UniquePet.HEADLESS_BILLY to HEADLESS,
            UniquePet.DEATH to DEATH,
            UniquePet.HOLY_PECKER to PECKER,
            UniquePet.HOT_WING to WING,
            UniquePet.TWEET to TWEET,
        )

    val LINES: Map<FightingPet, Map<Moment, List<String>>> = TEXTS.entries.associate { (pet, text) -> pet to BarrowsPetLines.parse(text) }

    val EXAMINES: Map<FightingPet, String> =
        mapOf(
            UniquePet.LIL_CHICKEN to "He remembers every noob from Lumbridge.",
            UniquePet.CRAZY_GNOME to "Do not call him a child.",
            UniquePet.DURIAL321 to "He should really bank that party hat.",
            UniquePet.LIL_DICK to "It's a perfectly normal size.",
            UniquePet.SMALL_MARK to "Smells of blood runes and cheap wine.",
            UniquePet.I_DSCIM_YOU to "Lives on surge potions. Owes everybody 100k.",
            UniquePet.COW1337 to "The cows talk about him at night.",
            UniquePet.ENRAGED_PERDU to "One broken cape too many.",
            UniquePet.BATTLEMAGE_SARA to "He is judging your outfit.",
            UniquePet.BATTLEMAGE_ZAMMY to "Keep him away from the curtains.",
            UniquePet.BATTLEMAGE_GUTHIX to "In perfect balance. Mostly asleep.",
            UniquePet.STRANGER to "You didn't see him.",
            UniquePet.HOPELESS_CREATURE to "It died twice today. It doesn't seem to help.",
            UniquePet.FEAR_REAPER to "AHHHHH!",
            UniquePet.SPOOKY_QUEEN to "She is measuring you for a coffin.",
            UniquePet.GHOST_QUEEN to "You can see right through her. She has a ballista.",
            UniquePet.AMLODD to "He has never lost a war. He has never finished one either.",
            UniquePet.CADARN to "Whatever you do, do not mention the pigtails.",
            UniquePet.CRWYS to "This isn't even his final form.",
            UniquePet.IORWERTH to "Dead for centuries. Still fabulous.",
            UniquePet.MEILYR to "Wipe your feet before you pet him.",
            UniquePet.TRAHAEARN to "The party has been going on since the Second Age.",
            UniquePet.ANNIHILATION to "The end of all things. He knits.",
            UniquePet.MORRIGAN to "WHAT?",
            UniquePet.ZURIEL to "In no hurry whatsoever.",
            UniquePet.DEADMAN to "He knows exactly what's in your bank.",
            UniquePet.COLD_BLOODED to "You won't hear him coming. You'll hear the bolt.",
            UniquePet.HOLY_SMOKE to "He's been on fire for years. He likes it.",
            UniquePet.JACK to "All smile, no brakes.",
            UniquePet.SCRAP to "Free, fat and full of fleas.",
            UniquePet.SUSHI_CHEF to "He has never once cooked anything.",
            UniquePet.KNOCKOUT_BOB to "Big shoes, big gloves, big problem downwind.",
            UniquePet.SLIPPERY_STEVE to "He says the monkey is in charge.",
            UniquePet.NANA to "Nobody leaves her table hungry. Or awake.",
            UniquePet.BANK_ROBBER to "He took the whole bank. The banker came with it.",
            UniquePet.YOURE_FIRED to "Fifteen years of loyal service, all in one box.",
            UniquePet.BROKE_BILLY to "He bet it all. The barrel is on loan.",
            UniquePet.HEADLESS_BILLY to "He always keeps a cool head in hand.",
            UniquePet.DEATH to "She has never lost. Ask the skeletons.",
            UniquePet.HOLY_PECKER to "Blessed is the beak.",
            UniquePet.HOT_WING to "Extra spicy. Do not eat.",
            UniquePet.TWEET to "Perfectly balanced, on one leg.",
        )

    /** Two of them who meet; pairs without a row say hello ([BarrowsPetTalk.Script.greets]). */
    val QUARRELS: List<Quarrel> =
        listOf(
            quarrel(
                UniquePet.HOLY_PECKER, UniquePet.HOT_WING,
                "Your nest smells of sulphur.", "Yours smells of soap.", "That is called CLEAN!",
            ),
            quarrel(
                UniquePet.HOT_WING, UniquePet.TWEET,
                "Pick a side, broccoli!", "I sit on the fence. I'm a bird.", "...Damn. That's fair.",
            ),
            quarrel(
                UniquePet.TWEET, UniquePet.HOLY_PECKER,
                "One seed for you, one for me.", "I should get two. I'm holy.", "And that is how wars start.",
            ),
            quarrel(
                UniquePet.HOLY_PECKER, UniquePet.LIL_CHICKEN,
                "Oh look. A bird that can't fly.", "I can kick, choirboy!", "Heavens! Such language!",
            ),
            quarrel(
                UniquePet.SUSHI_CHEF, UniquePet.SCRAP,
                "Is that dog organic?", "Is that fish finished?", "...I like this one.",
            ),
            quarrel(
                UniquePet.KNOCKOUT_BOB, UniquePet.SUSHI_CHEF,
                "Something smells fishy!", "That is my tuna.", "Phew! I thought it was me!",
            ),
            quarrel(
                UniquePet.BROKE_BILLY, UniquePet.HEADLESS_BILLY,
                "Brother! Lend me a coin!", "Lend me a neck!", "...We're a mess.",
            ),
            quarrel(
                UniquePet.NANA, UniquePet.BANK_ROBBER,
                "Wipe your feet, young man.", "This is a robbery, lady!", "Not before supper it isn't.",
            ),
            quarrel(
                UniquePet.YOURE_FIRED, UniquePet.DEATH,
                "Are you hiring?", "I don't hire. I collect.", "Is there a pension?", "...I like him.",
            ),
            quarrel(
                UniquePet.SLIPPERY_STEVE, UniquePet.DEATH,
                "Ook! A lady with a monkey!", "Careful. Mine bites.", "Junior! Behind me!",
            ),
            quarrel(
                UniquePet.BROKE_BILLY, UniquePet.BANK_ROBBER,
                "Is that a BANK?", "Get your own!", "I had one. In a way.",
            ),
            quarrel(
                UniquePet.SCRAP, UniquePet.LIL_CHICKEN,
                "Hello, lunch.", "I'm a WARRIOR!", "Hello, angry lunch.",
            ),
            quarrel(
                UniquePet.SCRAP, UniquePet.COLD_BLOODED,
                "You're all bones.", "Don't.", "Just one. A small one.", "I said DON'T.",
            ),
            quarrel(
                UniquePet.CADARN, UniquePet.IORWERTH,
                "Who said you could wear pigtails?", "Omigosh, who said YOU could?", "...Yours are nicer.",
            ),
            quarrel(
                UniquePet.MORRIGAN, UniquePet.ZURIEL,
                "LOVELY WEATHER, ZURIEL!", "I've been dead inside since the First Age.", "YES! VERY SUNNY!",
            ),
            quarrel(
                UniquePet.MEILYR, UniquePet.TRAHAEARN,
                "You've got something on your cape.", "That's last night.", "It's MOVING.",
            ),
            quarrel(
                UniquePet.AMLODD, UniquePet.CRWYS,
                "You there! Join my army!", "I fight alone!", "So does my army, sadly.",
            ),
            quarrel(
                UniquePet.ANNIHILATION, UniquePet.IORWERTH,
                "I am death itself.", "Hiii! I'm, like, actual death?", "...I am mostly death.",
            ),
            quarrel(
                UniquePet.HOLY_SMOKE, UniquePet.COLD_BLOODED,
                "Come here, you look frozen!", "Touch me and you're smoke.", "I'm ALREADY smoke!",
            ),
            quarrel(
                UniquePet.JACK, UniquePet.COLD_BLOODED,
                "RUSH HIM! RUSH HIM!", "Wait for the shot.", "WAIT?! What's WAIT?!",
            ),
            quarrel(
                UniquePet.HOLY_SMOKE, UniquePet.JACK,
                "Nice head. Is there a candle in there?", "YES! Why?!", "Just feeling a connection.",
            ),
            quarrel(
                UniquePet.COLD_BLOODED, UniquePet.SPOOKY_QUEEN,
                "Those are my skeletons.", "Darling, I buried them.", "I put them there.",
            ),
            quarrel(
                UniquePet.DEADMAN, UniquePet.MORRIGAN,
                "Nice cannon. What is it worth?", "THURSDAY!", "...I'll give you Thursday for it.",
            ),
            quarrel(
                UniquePet.DEADMAN, UniquePet.ZURIEL,
                "That staff. Is it insured?", "Against what, young man?", "Me.",
            ),
            quarrel(
                UniquePet.TRAHAEARN, UniquePet.ANNIHILATION,
                "Smile! It's a party!", "I am smiling. Under the helmet.", "I KNEW it!",
            ),
            quarrel(
                UniquePet.CRWYS, UniquePet.CADARN,
                "Your hair has great power!", "Finally, somebody who gets it!", "Mine is bigger, though.",
            ),
            quarrel(
                UniquePet.AMLODD, UniquePet.MEILYR,
                "Soldier! Why are you hiding?", "There's MUD out there!", "It's a TRENCH, soldier!",
            ),
            quarrel(
                UniquePet.MORRIGAN, UniquePet.GHOST_QUEEN,
                "DID SOMEBODY SAY 'BOO'?", "I've been screaming for an hour.", "NO? MUST BE THE WIND!",
            ),
            quarrel(
                UniquePet.DEADMAN, UniquePet.DURIAL321,
                "I like your work.", "It was a bug.", "It was BEAUTIFUL.",
            ),
            quarrel(
                UniquePet.SPOOKY_QUEEN, UniquePet.GHOST_QUEEN,
                "There can only be one queen here.", "Then why do I have the bigger weapon?", "Because you've got no hands to clap with, dear.",
            ),
            quarrel(
                UniquePet.FEAR_REAPER, UniquePet.HOPELESS_CREATURE,
                "BOO!", "I know.", "...You're no fun at all.",
            ),
            quarrel(
                UniquePet.SPOOKY_QUEEN, UniquePet.HOPELESS_CREATURE,
                "Get up! I can make you walk again!", "Please don't.", "They always say that the first time.",
            ),
            quarrel(
                UniquePet.GHOST_QUEEN, UniquePet.FEAR_REAPER,
                "Did you just try to scare a ghost?", "Did it work?", "The pup peed. So, a bit.",
            ),
            quarrel(
                UniquePet.BATTLEMAGE_SARA, UniquePet.BATTLEMAGE_ZAMMY,
                "Give me back my cape.", "Which part of it?", "...What do you mean, part?",
            ),
            quarrel(
                UniquePet.BATTLEMAGE_GUTHIX, UniquePet.BATTLEMAGE_ZAMMY,
                "Did you burn down my tree?", "Define 'tree'.", "Tall. Green. MINE.", "Then yes.",
            ),
            quarrel(
                UniquePet.BATTLEMAGE_SARA, UniquePet.BATTLEMAGE_GUTHIX,
                "Wake up! It's time for the sermon!", "It's always time for the sermon.", "That is the spirit!",
            ),
            quarrel(
                UniquePet.COW1337, UniquePet.LIL_CHICKEN,
                "Are you a cow?", "I'm a CHICKEN, you idiot!", "That is exactly what a cow would say.",
            ),
            quarrel(
                UniquePet.DURIAL321, UniquePet.I_DSCIM_YOU,
                "Nice scimitar. Can I see it?", "omg ok!!! wait... NO!!!", "Damn. Worked in 2006.",
            ),
            quarrel(
                UniquePet.DURIAL321, UniquePet.ENRAGED_PERDU,
                "Got any of my lost things?", "Lost?! You STOLE all of it!", "So... is that a yes?",
            ),
            quarrel(
                UniquePet.CRAZY_GNOME, UniquePet.LIL_DICK,
                "FINALLY! SOMEONE SMALLER THAN ME!", "I'm not small! I'm far away!", "HE'S STANDING RIGHT HERE!",
            ),
            quarrel(
                UniquePet.SMALL_MARK, UniquePet.STRANGER,
                "Pick a card, my friend.", "I already have your wallet.", "Now THAT is a good trick.",
            ),
            quarrel(
                UniquePet.LIL_CHICKEN, UniquePet.CRAZY_GNOME,
                "Out of my way, child!", "WHAT DID YOU CALL ME?!", "Bawk. I said bawk.",
            ),
            quarrel(
                UniquePet.STRANGER, UniquePet.BATTLEMAGE_SARA,
                "I have nothing to confess.", "I haven't asked anything yet.", "...Then why are you looking at my bag?",
            ),
            quarrel(
                UniquePet.I_DSCIM_YOU, UniquePet.ENRAGED_PERDU,
                "omg can u trim my armour 4 free", "I will trim YOU for free.", "k nvm",
            ),
            quarrel(
                UniquePet.SMALL_MARK, UniquePet.LIL_CHICKEN,
                "I need a rabbit for my act.", "I'm a chicken!", "Put these ears on.",
            ),
            quarrel(
                UniquePet.LIL_DICK, UniquePet.I_DSCIM_YOU,
                "Don't say it.", "lol", "I said DON'T!", "lil dick lol",
            ),
            quarrel(
                UniquePet.COW1337, UniquePet.BATTLEMAGE_GUTHIX,
                "Cows are destroying your forest.", "Cows are my FRIENDS.", "I knew it. Traitor.",
            ),
            quarrel(
                UniquePet.STRANGER, UniquePet.DURIAL321,
                "I kill people quietly.", "I kill people in front of everyone.", "...Show-off.",
            ),
            quarrel(
                UniquePet.COW1337, BarrowsPets.Brother.GUTHAN,
                "I've got 1337 steaks in my freezer.", "Will you marry me?", "They're all evidence!",
            ),
            quarrel(
                UniquePet.LIL_CHICKEN, BarrowsPets.Brother.GUTHAN,
                "Why is he looking at me like that?", "Do you come with gravy?", "MASTER! MASTER!",
            ),
            quarrel(
                UniquePet.CRAZY_GNOME, BarrowsPets.Brother.DHAROK,
                "I'M THE ANGRY ONE!", "NO! I'M THE ANGRY ONE!", "I LIKE HIM!",
            ),
            quarrel(
                UniquePet.ENRAGED_PERDU, BarrowsPets.Brother.TORAG,
                "I've repaired your hammers forty times.", "They speak very highly of you!", "...Really? Nobody ever does.",
            ),
            quarrel(
                UniquePet.BATTLEMAGE_SARA, BarrowsPets.Brother.VERAC,
                "You hit through my prayers! Twice!", "You left the door open.", "That is NOT how it works!",
            ),
            quarrel(
                UniquePet.SMALL_MARK, BarrowsPets.Brother.AHRIM,
                "A fellow magician!", "Forty years of study. You have a rabbit.", "I HAD a rabbit.",
            ),
            quarrel(
                UniquePet.STRANGER, BarrowsPets.Brother.KARIL,
                "You always miss.", "You always get caught.", "Fair.",
            ),
        )

    /** [one] speaks first, then each in turn. */
    private fun quarrel(
        one: FightingPet,
        two: FightingPet,
        vararg lines: String,
    ): Quarrel = Quarrel(one, two, *lines.mapIndexed { i, text -> (if (i % 2 == 0) one else two) to text }.toTypedArray())
}
