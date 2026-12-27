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
 * creature has given up on everything but you, the Fear reaper lives for the moment you jump, Lil' Spooky Queen measures everybody for a
 * coffin, Lil' Ghost Queen is lonely, bored and heavily armed.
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
PET_MISSES | He mooed at me. I panicked. | My halberd smells of milk. | That was a warning swing. For the herd.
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
        )

    val LINES: Map<FightingPet, Map<Moment, List<String>>> = TEXTS.entries.associate { (pet, text) -> pet to BarrowsPetLines.parse(text) }

    val EXAMINES: Map<FightingPet, String> =
        mapOf(
            UniquePet.LIL_CHICKEN to "He remembers every noob from Lumbridge.",
            UniquePet.CRAZY_GNOME to "Do not call him a child.",
            UniquePet.DURIAL321 to "I should really bank my party hat.",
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
        )

    /** Two of them who meet; pairs without a row say hello ([BarrowsPetTalk.Script.greets]). */
    val QUARRELS: List<Quarrel> =
        listOf(
            quarrel(
                UniquePet.SPOOKY_QUEEN, UniquePet.GHOST_QUEEN,
                "There can only be one queen here.", "Then why do I have the bigger crossbow?", "Because you've got no hands to clap with, dear.",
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
