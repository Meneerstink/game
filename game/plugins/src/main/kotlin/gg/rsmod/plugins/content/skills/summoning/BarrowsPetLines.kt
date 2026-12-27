package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.content.skills.summoning.BarrowsPets.Brother
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk.Moment

/**
 * BARROWS-PETS-2 (owner 2026-12-26: "nog meer grappige random shit", "zeker in gevechten bijvoorbeeld master eat or you die", "master we
 * are dying", "we need all your loot haha"): what the brothers shout above their heads, per [Moment]. Cheeky towards their master, pk talk
 * towards everybody else; every brother has one habit that runs through a whole fight:
 *
 *  Ahrim is tired of his family and keeps resigning, Dharok wants to be almost dead, Guthan counts your food, Karil never misses (it was
 *  the wind), Torag introduces his hammers, Verac phones the gods.
 *
 * One row per moment: `MOMENT | line | line`. The lines of a [Moment.inOrder] moment follow each other within one fight, the others start
 * anywhere. `{food}` = the food left in the backpack.
 */
object BarrowsPetLines {
    private const val AHRIM = """
APPEARS | Six brothers. One brain. Today it's my turn. | Who opened the lid? | Oh. It's you again, master.
PUT_AWAY | Finally. Silence. | Wake me when you've improved.
FIGHTS | Stand back, master. Further. Perfect. | I studied magic for forty years. For this.
FIGHTS_PLAYER | Hello, noob. We need ALL your loot. HAHA! | Drop your gear and nobody burns!
PLAYER_ATTACKS | Master, are you dying to this noob?! | You're losing to THAT outfit? | A noob! Master, hide the good stuff!
NPC_ATTACKS | It has one brain cell, master. And it's winning. | It bit you. I would bite you too.
BOSS | That is very large, master. Whose idea was this?
OWNER_ZERO | Zero. The sharp end goes in the noob, master. | Zero again. Have you tried hitting it? | I could do this. I'm TWO FEET TALL.
OWNER_BIG_HIT | Who are you, and what did you do with my master? | Good hit! I'm keeping my resignation, though.
OWNER_HURT | That's it. I'm writing my resignation. | Dear master. You are terrible at this. | PS: MOVE!
OWNER_LOW | MASTER! EAT OR YOU DIE! | EAT! EAT! Not the cabbage! EAT! | EAT, YOU ABSOLUTE TURNIP!
NO_FOOD | No food?! What is in that bag, master? HOPE?!
BOTH_LOW | MASTER, WE ARE DYING! | We are dying, master! AGAIN! | I blame you. I want that on my gravestone!
OWNER_EATS | Good. Chew faster. | Eat with your mouth closed, master. We're being watched.
ENEMY_EATS | He's eating! Somebody take that fork away! | How many sharks does this noob OWN?
ENEMY_PRAYS | Praying? To whom? I've met them. They're useless.
ENEMY_RUNS | He's running! Master, use your little legs!
PET_MISSES | A warning shot. | I was aiming at his feelings.
EFFECT | Feel your muscles leave you. | You look tired, noob.
SPECIAL | FIRE SURGE! And there goes your gym membership! | Burn, noob! Politely!
WEAK | Master, I'm dying. AGAIN. | My robe is on fire. My ROBE, master!
DEFEATED | I quit. Effective immediately. | Forty years of magic... and this...
KILL_PLAYER | Sit, noob. | Take everything, master. Even the socks. | ...Fine. I'll stay till Friday.
WINS | Elementary. | Next. And bring a bigger one.
OWNER_DIES | Forty years of magic, and I serve THIS.
OWNER_DIES_PLAYER | Hey noob! You with the loot! Do you need a pet?
OWNER_DIES_WEAK | Killed by THAT?! I'm telling everyone. EVERYONE.
TELEPORT | A tactical retreat. Also called running away.
PRAYER_OUT | Your prayer is gone, master. So is my hope.
SKULL | A skull! Now everyone wants to meet us. How lovely.
RUN_OUT | Out of breath? I'm dead and I'm faster.
GOOD_DROP | Beautiful! Sell it and buy a personality! | We're rich, master! Don't tell my brothers.
BAD_DROP | We risked our lives. For THIS.
LEVEL | A level! Only took you your whole life. | Congratulations. You are now slightly less awful.
BANK | You call that a bank? I've seen richer goblins.
AFK | Master? ...If he's dead, I get the hat. | Blink once if you're alive.
SKILL | A wizard's apprentice does this for free, master. | Fascinating. Wake me when it's over.
CARRY | I once carried forbidden knowledge. Now I carry your logs.
RANDOM | Master, about your outfit. We need to talk. | I had a dream you were good at this. | Being the eldest means everything is my fault. | We were turnip farmers. The turnips were smarter than Dharok.
"""

    private const val DHAROK = """
APPEARS | I'M AWAKE! WHO ARE WE HITTING? | GOOD MORNING, MASTER! CAN SOMEONE HURT ME?
PUT_AWAY | BUT I ONLY JUST GOT ANGRY! | NOOO! FIVE MORE FIGHTS!
FIGHTS | ME FIRST! ME FIRST! | COME HERE AND HIT ME!
FIGHTS_PLAYER | GIVE US ALL YOUR LOOT! ALL OF IT! HAHAHA! | I'm not short, noob! THE AXE IS LONG!
PLAYER_ATTACKS | That's your max hit? My nan hits harder! | YES! A NOOB! Hit us harder, noob!
NPC_ATTACKS | HIT IT BACK! IT'S RIGHT THERE! | Let it hit you a bit. Builds character.
BOSS | IT'S HUGE! I LOVE IT! DON'T HEAL ME!
OWNER_ZERO | You hit the air, master! THE AIR IS FINE! | ZERO! AGAIN! IMPRESSIVE! | Want to borrow my axe? NO! MINE!
OWNER_BIG_HIT | HE FELT THAT IN HIS BANK! | THAT'S MY MASTER! THAT ONE! THERE!
OWNER_HURT | YES! LOWER! LOWER! | OH THAT LOOKED PAINFUL! AGAIN! | KEEP GOING! YOU'RE ALMOST DEAD!
OWNER_LOW | 1 HP? NOW you're playing properly! | DON'T EAT! TRUST ME! DON'T EAT! | THIS IS THE BEST DAY OF MY DEATH!
NO_FOOD | NO FOOD LEFT! FINALLY! A REAL FIGHT!
BOTH_LOW | WE ARE DYING, MASTER! ISN'T IT GREAT?! | BOTH ALMOST DEAD! BEST. MASTER. EVER.
OWNER_EATS | NOOO! WHAT ARE YOU DOING?! | SPIT IT OUT! SPIT IT OUT!
ENEMY_EATS | HE'S HEALING! WHAT A COWARD! | PUT THE FISH DOWN AND FIGHT!
ENEMY_PRAYS | IS HE PRAYING? I'LL GIVE HIM A REASON!
ENEMY_RUNS | COME BACK! WE WEREN'T DONE HITTING YOU!
PET_MISSES | THE AXE SLIPPED! | HE DUCKED! THAT'S CHEATING!
EFFECT | HARDER! | THAT WAS MY SOFT ONE!
SPECIAL | THE LESS I LIVE, THE HARDER I HIT! | ONE HEALTH, ONE AXE, ONE NOOB!
WEAK | I'M NEARLY DEAD! IT'S HAPPENING! | DON'T YOU DARE HEAL ME!
DEFEATED | WORTH IT! | ONE MORE HIT WOULD'VE... oh. Never mind.
KILL_PLAYER | GG! CRY ABOUT IT IN LUMBRIDGE! | SIT DOWN! STAY DOWN! GIVE US THE LOOT!
WINS | TOO EASY! | DID YOU SEE THAT?! I SAW THAT!
OWNER_DIES | I told you not to eat. My bad.
OWNER_DIES_PLAYER | GOOD FIGHT, NOOB! WANT AN AXE THAT TALKS?
OWNER_DIES_WEAK | THAT KILLED YOU?! ...Okay, that one was embarrassing.
TELEPORT | WE WERE WINNING! ...Okay, we weren't.
PRAYER_OUT | PRAYER'S GONE! NOW IT'S FAIR!
SKULL | A SKULL! EVERYBODY COME AND GET US!
RUN_OUT | STOP RUNNING AND FIGHT SOMETHING!
GOOD_DROP | SHINY! CAN IT KILL SOMEONE? | WE'RE RICH! BUY MORE ENEMIES!
BAD_DROP | BONES! WE ALMOST DIED FOR BONES!
LEVEL | LEVEL UP! NOW GO DIE STRONGER! | YOU'RE BIGGER! I'M STILL SMALL!
BANK | IS THERE AN ENEMY IN THAT BANK? THEN WHY ARE WE HERE?
AFK | MASTER! WAKE UP! NOBODY HAS HIT US IN MINUTES! | HE'S FROZEN! HIT HIM! GENTLY!
SKILL | THAT ISN'T FIGHTING BACK! BORING! | WHY ARE WE BEING NICE TO A TREE?
CARRY | I'M A WARRIOR! NOT A WARDROBE!
RANDOM | I felt healthy this morning. Awful. | CAN WE GO PK SOMEONE? ANYONE? HIM? | WHOEVER WROTE 'REST IN PEACE' NEVER MET ME! | My healer quit. Best day of my life.
"""

    private const val GUTHAN = """
APPEARS | Finally! I ate everything in there. | Is it dinner yet? | Something smells alive.
PUT_AWAY | Wait! There's no fridge in there! | Okay, but I'm taking a shark.
FIGHTS | Lunch! | I call the leg! | Careful! Don't bruise dinner!
FIGHTS_PLAYER | We need all your loot, noob! Mostly the sharks! HAHA! | Kill this noob, I want his sharks!
PLAYER_ATTACKS | If you die, master, who gets the food? | Ooh! A noob with a full backpack!
NPC_ATTACKS | Master, stop being its lunch! | It's eating you! That's MY job!
BOSS | That thing would feed us for a YEAR!
OWNER_ZERO | You missed! Are you hungry? I'm hungry. | Zero. That's also what's left of the pies. | Hit it! It's getting cold!
OWNER_BIG_HIT | Ooh, nicely tenderised! | Now THAT'S how you cook!
OWNER_HURT | He took a bite out of you! Lucky him. | You're losing gravy, master! | At this point you're a buffet.
OWNER_LOW | EAT! What are you saving the food for?! | Eat, master! Or I will! | EAT OR GET EATEN!
NO_FOOD | It's all gone. Master... how do you taste?
BOTH_LOW | WE'RE DYING, MASTER! Split the last shark? | We're dying! On an EMPTY STOMACH!
OWNER_EATS | {food} left. I'm not worried. YOU'RE worried. | You ate one! {food} left. I'm counting. | {food}. We could have shared that. We won't.
ENEMY_EATS | He's eating in front of me! RUDE! | He eats my future lunch!
ENEMY_PRAYS | He's saying grace! Dinner's ready!
ENEMY_RUNS | Dinner is running away! AFTER IT!
PET_MISSES | My spear was full of gravy. | I missed. I was thinking about pie.
EFFECT | Mmm. Better. | Tastes like noob.
SPECIAL | One for me, one for you, master! | Second breakfast!
WEAK | Need... a bite... | I'm fading, master! Bring soup!
DEFEATED | Tell the sharks... I loved them... | I died hungry. AGAIN.
KILL_PLAYER | Loot the food first! | Nobody touch the sharks! They're MINE!
WINS | Tasted like chicken. | Still hungry.
OWNER_DIES | So... nobody wants those sharks?
OWNER_DIES_PLAYER | Hi noob! Nice kill! What's for dinner?
OWNER_DIES_WEAK | You got killed by a SNACK, master!
TELEPORT | We left the food behind! GO BACK!
PRAYER_OUT | Out of prayer? I'm out of pie. We all suffer.
SKULL | That skull on your head... is there soup in it?
RUN_OUT | Out of breath? You ran six steps!
GOOD_DROP | WE'RE RICH! I mean, I'M rich! | How many pies is that? ALL the pies?
BAD_DROP | We can't even EAT that!
LEVEL | Level up! That calls for cake! | You grew! Does that mean more meat?
BANK | Open the food tab. I just want to look.
AFK | He stopped moving. Do we eat him now? | Master? I'll wait. Next to your lunch.
SKILL | Can we eat it yet? How about now? | You're burning it. I can smell it from here.
CARRY | Your bag is safe with me. The food was not.
RANDOM | You had 14 sharks. Don't count them. | I'm not healing. I'm snacking. | I tried a diet once. Then I died. Coincidence? | Is that cat somebody's? Asking for my stomach.
"""

    private const val KARIL = """
APPEARS | It smells like shark in that bag. | I was sniping. In my sleep. Never missed.
PUT_AWAY | Not the bag! It smells in there! | I had a PERFECT shot, master!
FIGHTS | Watch this. No, watch HIM. Now watch this. | I'll cover you from here. Far, far over here.
FIGHTS_PLAYER | Hands up, noob! We need all your loot! HAHA! | Run in a straight line, noob! No reason!
PLAYER_ATTACKS | Did you just get hit by THAT guy? | I see one noob. No, two. One is you, master.
NPC_ATTACKS | Dodge! ...Oh. Too late. | I had a clear shot. Then you moved.
BOSS | Even I can't miss that one. Probably.
OWNER_ZERO | Zero. Are you hitting him or petting him? | Zero. Watch me and take notes. | You miss like a man with no excuses.
OWNER_BIG_HIT | I loosened him up for you. | Decent. For someone without a crossbow.
OWNER_HURT | I would have dodged that. | And that. | Honestly, a WALL would have dodged that.
OWNER_LOW | Eat, master! I'm not carrying your stuff home! | EAT! I can see through you! | You're red, master! Red is BAD!
NO_FOOD | No food? I'd offer you a bolt, but... it's a bolt.
BOTH_LOW | We're dying, master! And it's NOT MY AIM! | WE ARE DYING! Quick, blame Dharok!
OWNER_EATS | Slowly, master. I'm only fighting for my life here. | Lunch break? NOW?
ENEMY_EATS | He's eating! I'll shoot the fish! | Snipe the snack! SNIPE THE SNACK!
ENEMY_PRAYS | Protect from Missiles? He's scared of ME!
ENEMY_RUNS | Run, noob! I shoot better at backs!
PET_MISSES | Wind. | The sun was in my eyes. | He's lagging. I'm lagging. You're lagging. | I didn't miss. I warned the wall.
EFFECT | Steady your hand. Oh. You can't. | SKILL!
SPECIAL | Try aiming now, noob! | This bolt has your name on it. Spelled wrong.
WEAK | Too close! TOO CLOSE! | Master! They're touching me!
DEFEATED | I ran... out of... excuses... | Lag! That was LAG!
KILL_PLAYER | My kill. You helped. | One bolt, one noob. Fine, forty bolts.
WINS | One bolt too many. | Called it.
OWNER_DIES | "Dodge." It's ONE word, master.
OWNER_DIES_PLAYER | Nice shot, noob. Looking for a REAL marksman?
OWNER_DIES_WEAK | It walked up to you. SLOWLY. And you died.
TELEPORT | I had him! I HAD him! ...I didn't have him.
PRAYER_OUT | Out of prayer. Try hiding behind me. I'm two feet tall.
SKULL | A skull. Great. A target on MY master.
RUN_OUT | You run like you shoot, master.
GOOD_DROP | I shot that loot. You just picked it up. | Shiny! Aim for more of those!
BAD_DROP | All those bolts. For THAT.
LEVEL | A level? In what, missing? | You improved! I noticed. From very far away.
BANK | I've met bots with better banks.
AFK | He hasn't moved. Finally, an easy target. | Master? Hold that pose. PERFECT target.
SKILL | Four hundred trees, master. What did they do to you? | I've met bots with more personality than you.
CARRY | A marksman with a backpack. My aim is weeping.
RANDOM | I didn't miss yesterday either. That was a tree's fault. | Torag snores. He's DEAD and he snores. | I counted my bolts. One is missing. Sit carefully. | Quiet. I'm lining up a shot. On what? Quiet.
"""

    private const val TORAG = """
APPEARS | Meet Hammer One and Hammer Two! | Be honest. You were hoping for Karil. | Hello, master! Nobody ever picks me!
PUT_AWAY | It's fine. I'm used to it. | Back in the box, Hammer Two.
FIGHTS | Hammer time! | Left! Right! Left! Which one is left?
FIGHTS_PLAYER | We need all your loot, noob! HAHA! Sorry! Not sorry! | Get ready to be HAMMERED, noob!
PLAYER_ATTACKS | Nice gear, noob! Did your mum pick it? | If he wins, he gets my hammers. That'll teach him.
NPC_ATTACKS | You're losing to something without a bank account! | Use a hammer! If that fails, I have another hammer!
BOSS | We're going to need a third hammer.
OWNER_ZERO | Zero! Don't feel bad! I feel bad enough for both of us! | Zero. Now you know what my price feels like. | Try a hammer! It has a big side!
OWNER_BIG_HIT | WOW! Hammer Two wants your autograph! | You hit like TWO hammers!
OWNER_HURT | I felt that. And I'm dead. | OUCH! Hammer One can't watch! | Master, please stop catching those with your face!
OWNER_LOW | Eat, you donkey! EAT! | EAT! I can't lose another master! They never pick me! | MASTER! FOOD! MOUTH! NOW!
NO_FOOD | No food?! Can you eat a hammer? DON'T EAT MY HAMMER!
BOTH_LOW | WE ARE DYING, MASTER! Hold my hammer! No, the other one! | We're dying! At least we're doing it TOGETHER!
OWNER_EATS | That's it! Big strong bites! | One for master, one for Hammer One!
ENEMY_EATS | He's eating! Hammer him in the lunch! | Did he bring enough for everyone?
ENEMY_PRAYS | He's praying! Pray for better armour, noob!
ENEMY_RUNS | They always run. Even from the hammers.
PET_MISSES | Hammer One is just shy. | Hammer Two blames Hammer One. | They're not talking to each other now.
EFFECT | Cracked it. | Your armour made a sad noise.
SPECIAL | DOUBLE HAMMER! Goodbye, armour! Goodbye, legs! | Hammer One takes the knees! Hammer Two takes the rest!
WEAK | Slowing... down... | Master? Take care of my hammers. Both of them.
DEFEATED | Nobody will pick up my hammers... | Tell Hammer Two... it was the favourite...
KILL_PLAYER | Get hammered, noob! | Hammer Two did that. Don't tell Hammer One.
WINS | Flat. | Good hammers.
OWNER_DIES | Can I have your bank?
OWNER_DIES_PLAYER | Dear noob. I come with two hammers. Please pick me.
OWNER_DIES_WEAK | It didn't even have hammers, master!
TELEPORT | WAIT! I dropped Hammer One! ...Never mind. Found it.
PRAYER_OUT | Prayer's empty! Just like my fan mail!
SKULL | Nice skull. Now everyone wants your stuff. Good plan.
RUN_OUT | Tired? Try running with TWO HAMMERS!
GOOD_DROP | Is it hammers? It's never hammers. | We're rich! Buy Hammer Three!
BAD_DROP | It's okay, bad drop. I know how you feel.
LEVEL | You did it! Group hug! Mind the hammers! | Level up! Hammer One is crying!
BANK | Is that all of it? Oh, master. | You kept my hammers? No? ...Okay.
AFK | Did I say something wrong? | Master? I'm still here. Nobody else is, but I am.
SKILL | Do you need a hammer for that? Please say yes. | We could build a shed! I have the hammers!
CARRY | I was a warrior. Now I'm a backpack. With hammers.
RANDOM | I saw your bank. Are you okay? | Two hammers. Zero nails. Zero friends. | Do you think master likes me? He's standing right there. | Someone paid full price for my helmet once. By accident.
"""

    private const val VERAC = """
APPEARS | Amen. Now, who's first? | Did somebody pray? I hate that.
PUT_AWAY | Bless this bag. It needs it. | Heaven said no. The bag said yes.
FIGHTS | Where is your god now? | Wake it up, master! ...You woke it up. You deal with it.
FIGHTS_PLAYER | Bless us with ALL your loot, noob! HAHA! | Pray, noob! Pray harder! Still dead!
PLAYER_ATTACKS | Protect from Melee? Aww. Bless. | A noob! The gods sent us a gift!
NPC_ATTACKS | Should I call your mum, master? | Bad monster! BAD!
BOSS | It's huge, master. You go first.
OWNER_ZERO | Zero. Even the gods looked away. | Zero. I'll say a prayer. LOL. No I won't. | You hit like a hymn, master.
OWNER_BIG_HIT | They heard that one UPSTAIRS! | Hallelujah! He CAN hit!
OWNER_HURT | Ouch. Shall I phone Saradomin? | Hello, Saradomin? He's getting beaten up. Yes, again. | He hung up on you, master.
OWNER_LOW | I can already see your gravestone, master! | EAT, or meet my colleagues! | Don't go into the light! It's MY turn!
NO_FOOD | No food, no prayer, no chance. Amen.
BOTH_LOW | WE'RE DYING, MASTER! Look busy, the gods are watching! | We are dying! I'm not even allowed in up there!
OWNER_EATS | Give thanks for the fish. The fish isn't thankful. | Holy mackerel! Literally!
ENEMY_EATS | He's eating! He's scared! Or hungry! | A last supper! How fitting!
ENEMY_PRAYS | Hello, Saradomin? He's praying again. LOL. Bye. | I left his prayers on read.
ENEMY_RUNS | You can't outrun judgement, noob! Or us!
PET_MISSES | An act of god. | The flail has its own beliefs.
EFFECT | Straight through! | Your prayers couldn't come to the phone!
SPECIAL | KNOCK KNOCK, HEAVEN! | No prayer covers THIS, noob!
WEAK | They don't fear me... | I'm dying! And they won't let me in!
DEFEATED | Hello? Yes, it's me. AGAIN. Open the gate. | Left... on... read...
KILL_PLAYER | Tell your god I said hi! | Should've stayed in the safe zone!
WINS | Bless you. | No one was listening.
OWNER_DIES | You had food. I SAW the food.
OWNER_DIES_PLAYER | Congratulations, noob! You won a slightly used pet!
OWNER_DIES_WEAK | Even the gods are laughing, master. Listen.
TELEPORT | A miracle! We chickened out!
PRAYER_OUT | Even the gods logged out on you.
SKULL | You have a skull on your head. Fashion or sin?
RUN_OUT | Your legs have lost their faith.
GOOD_DROP | A miracle! Quick, before they take it back! | Heaven must have dropped that by mistake!
BAD_DROP | The gods have a sense of humour.
LEVEL | A level! They'll have to update your gravestone! | Praise be! He learned something!
BANK | Blessed are the poor, master. You're VERY blessed.
AFK | Master? Hello? ...Can I have his stuff? | He's meditating. Or he's dead. I'll wait.
SKILL | Is this a punishment, master? What did you DO? | When did you last go outside, master?
CARRY | Bless this backpack, and all who are stuck carrying it.
RANDOM | I knocked on heaven's door. With a flail. | I can hear people praying. It's adorable. | Confess your sins, master. I have all day. | The gods sent me back. No refunds.
"""

    private val TEXTS: Map<Brother, String> =
        mapOf(
            Brother.AHRIM to AHRIM,
            Brother.DHAROK to DHAROK,
            Brother.GUTHAN to GUTHAN,
            Brother.KARIL to KARIL,
            Brother.TORAG to TORAG,
            Brother.VERAC to VERAC,
        )

    fun parse(text: String): Map<Moment, List<String>> =
        text.lines().filter { it.isNotBlank() }.associate { row ->
            val parts = row.split('|').map { it.trim() }
            Moment.valueOf(parts[0]) to parts.drop(1)
        }

    val LINES: Map<FightingPet, Map<Moment, List<String>>> = TEXTS.mapValues { parse(it.value) }

    fun of(pet: FightingPet): Map<Moment, List<String>> = LINES[pet] ?: UniquePetLines.LINES.getValue(pet)

    /** Two brothers who meet; who says what, one line after the other. */
    class Quarrel(
        val one: FightingPet,
        val two: FightingPet,
        vararg val lines: Pair<FightingPet, String>,
    )

    val QUARRELS =
        listOf(
            Quarrel(
                Brother.KARIL, Brother.VERAC,
                Brother.KARIL to "I once shot an apple off Verac's head.", Brother.VERAC to "There was no apple.",
            ),
            Quarrel(
                Brother.GUTHAN, Brother.DHAROK,
                Brother.GUTHAN to "I'm starving.", Brother.DHAROK to "YOU'RE DEAD.", Brother.GUTHAN to "Starving AND dead.",
            ),
            Quarrel(
                Brother.TORAG, Brother.AHRIM,
                Brother.TORAG to "Do you think master likes me?", Brother.AHRIM to "Master sold your hammers.", Brother.TORAG to "...Which ones?",
            ),
            Quarrel(
                Brother.KARIL, Brother.DHAROK,
                Brother.KARIL to "I got the kill!", Brother.DHAROK to "YOU SHOT A TREE!", Brother.KARIL to "It was looking at me.",
            ),
            Quarrel(
                Brother.AHRIM, Brother.DHAROK,
                Brother.AHRIM to "Use your indoor voice, Dharok.", Brother.DHAROK to "THIS IS MY INDOOR VOICE!", Brother.AHRIM to "We're outdoors.",
            ),
            Quarrel(
                Brother.AHRIM, Brother.GUTHAN,
                Brother.AHRIM to "Guthan, where is my spellbook?", Brother.GUTHAN to "Define 'where'.", Brother.AHRIM to "You ATE it?!",
            ),
            Quarrel(
                Brother.AHRIM, Brother.KARIL,
                Brother.AHRIM to "Karil, you shot my hat.", Brother.KARIL to "You're welcome.", Brother.AHRIM to "I was wearing it.",
            ),
            Quarrel(
                Brother.AHRIM, Brother.VERAC,
                Brother.VERAC to "Bless you, brother.", Brother.AHRIM to "I didn't sneeze.", Brother.VERAC to "No. I saw your master.",
            ),
            Quarrel(
                Brother.GUTHAN, Brother.KARIL,
                Brother.GUTHAN to "Are you going to eat that?", Brother.KARIL to "That's my foot.", Brother.GUTHAN to "...So, no?",
            ),
            Quarrel(
                Brother.GUTHAN, Brother.TORAG,
                Brother.TORAG to "Guthan! Have you seen Hammer Two?", Brother.GUTHAN to "Was it crunchy?", Brother.TORAG to "GUTHAN!",
            ),
            Quarrel(
                Brother.GUTHAN, Brother.VERAC,
                Brother.VERAC to "Let us give thanks for this meal.", Brother.GUTHAN to "What meal?", Brother.VERAC to "Exactly.",
            ),
            Quarrel(
                Brother.DHAROK, Brother.TORAG,
                Brother.DHAROK to "TORAG! HIT ME!", Brother.TORAG to "With which one?", Brother.DHAROK to "BOTH!",
            ),
            Quarrel(
                Brother.DHAROK, Brother.VERAC,
                Brother.DHAROK to "PRAY FOR ME, BROTHER!", Brother.VERAC to "They blocked your number.", Brother.DHAROK to "GOOD!",
            ),
            Quarrel(
                Brother.KARIL, Brother.TORAG,
                Brother.TORAG to "Karil, everyone always wants your armour.", Brother.KARIL to "I know.", Brother.TORAG to "...You could say something nice back.",
            ),
            Quarrel(
                Brother.TORAG, Brother.VERAC,
                Brother.TORAG to "I prayed for a friend once.", Brother.VERAC to "Oh, that was YOU.", Brother.TORAG to "They laughed, didn't they?",
            ),
        )

    fun quarrel(
        a: FightingPet,
        b: FightingPet,
    ): Quarrel? = (QUARRELS + UniquePetLines.QUARRELS).firstOrNull { (it.one == a && it.two == b) || (it.one == b && it.two == a) }

    /** Four or more different brothers together: a family photo, one line for each who is there. */
    const val FAMILY = 4
    val FAMILY_PHOTO: List<Pair<Brother, String>> =
        listOf(
            Brother.AHRIM to "Family photo! Everyone stand still!",
            Brother.TORAG to "Who invited Karil?",
            Brother.KARIL to "I live here.",
            Brother.VERAC to "None of us live.",
            Brother.GUTHAN to "Is there catering?",
            Brother.DHAROK to "SAY 'AXE'!",
        )

    /** Barrows pet npc -> what Examine says (the Upgraded copy examines as its pet). */
    val EXAMINES: Map<FightingPet, String> =
        mapOf(
            Brother.AHRIM to "The eldest. He's disappointed in you too.",
            Brother.DHAROK to "Please stop healing him. He hates it.",
            Brother.GUTHAN to "Check your inventory.",
            Brother.KARIL to "Has never missed. Has hit many wrong things.",
            Brother.TORAG to "Nobody's favourite drop. Please don't tell him.",
            Brother.VERAC to "Left the gods on read.",
        )
}
