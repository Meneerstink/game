package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk.Line
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk.Script

/**
 * PETS-9-2712: the conversations of the unique pets (their characters: [UniquePetLines]). One row per conversation; the sentences are split
 * by `|`, `>` in front means that the player says it, `(angry)` and the like is the pet's face. HURT when he is wounded, HOME at the place he comes
 * from, WEARING when his owner wears what he cares about, FIRST and LAST for the two items that can be used on him ([FightingPet.props]),
 * STRANGER to somebody else, GREET to another pet, HUSH and LOUD when he is asked to be quiet and allowed to shout again.
 */
object UniquePetTalk {
    private const val CHICKEN = """
CHAT | Do you know who I am? | >A chicken? | (angry)The EVIL Chicken. There is a certificate. | >Where is it? | (sad)I ate it.
CHAT | >Why did the chicken cross the road? | (evil)To burn down the farm on the other side. | >That's not how the joke goes. | (evil)It isn't a joke.
CHAT | (sad)I've lost forty thousand cousins in Lumbridge. | >I'm so sorry. | (angry)You have got their feathers in your bank. Don't you 'sorry' me.
CHAT | >Can you fly? | (angry)Can YOU? | >No. | Then stop asking a god stupid questions.
CHAT | (happy)I used to have a lair. With a portal. And dragons! | >What happened to it? | (angry)Noobs. Noobs happened. They came for my LEGS.
CHAT | >Do you lay eggs? | (angry)I'm a boy, you bloody idiot. | >Then whose egg is this? | (worried)...I would like to change the subject.
CHAT | One day I shall rule all of Gielinor. | >And then what? | (evil)Corn. Free corn. And every cook in chains.
CHAT | (think)You smell of fried chicken. | >That's my new perfume. | (angry)Sleep lightly, master.
HURT | (worried)I'm losing feathers here! | >You look half plucked. | (angry)Say 'plucked' again. I dare you.
HOME | (sad)This is where it happened. The farm. | >You used to live here? | (angry)My whole family did. Then a man with a bronze sword needed 'training'.
WEARING | (angry)Is that... are those... FEATHERS? | >It's fashion! | (evil)It's my uncle.
FIRST | (worried)Give me that. GIVE ME THAT. | >It's just an egg. | (sad)It's little Kevin!
LAST | (worried)Is that... raw? | >I was going to cook it. | (angry)THAT'S AUNT BRENDA!
STRANGER | (angry)Kneel or walk on, peasant. BAWK.
GREET | (angry)Bow, you worthless creature. BAWK.
HUSH | Fine. I shall glare instead.
LOUD | (happy)BAWK! Oh, that feels good. BAWK!
HOMES | 12851 12850 9774
WORN | Chicken | Rooster | Feather
"""

    private const val GNOME = """
CHAT | (angry)WHAT ARE YOU STARING AT? | >Your sword is bigger than you. | (angry)AND IT'S STILL SMALLER THAN MY ANGER!
CHAT | >Aren't you a gnome child? | (angry)SAY THAT AGAIN. | >Aren't you a gnome chi... OW! | (happy)Ankle. Every time.
CHAT | >Where did you get a godsword? | I climbed up a very big bird man. | >And he gave it to you? | (evil)He dropped it when I got to his ear.
CHAT | (angry)They said I couldn't join the gnomeball team. | >Because of your height? | (think)Because of the stabbing.
CHAT | >Have you tried counting to ten? | (angry)ONE! TWO! THREE! FOU... NO! STILL ANGRY! | >It was worth a try. | (angry)FIVE!
CHAT | (happy)I like you, you know. | >Really? | (evil)Your ankles are very easy to reach.
CHAT | >What makes you happy? | (think)Hmm. | (happy)When tall people fall over. | (laugh)It's so LOUD!
CHAT | (sad)Sometimes I feel small inside. | >That's very honest of you. | (angry)TELL ANYONE AND I'LL TAKE YOUR TOES.
HURT | (laugh)LOOK! BLOOD! IS IT MINE? | >Yes, it's yours. | (angry)THEN SOMEBODY IS GOING TO PAY FOR IT!
HOME | (angry)The Stronghold. They threw me out of this tree. | >Out of the tree house? | (angry)Out of the TREE.
WEARING | (happy)Now THAT is a proper hat! | >Do you like it? | (angry)NO! IT MAKES YOU TALLER!
FIRST | (laugh)HA! Yours is a toothpick! Hold it next to mine! | >They're exactly the same size. | (angry)MINE IS ANGRIER!
LAST | (worried)Is that... a gnomeball? | >Do you want to play? | (evil)Throw it. See if you get your hand back.
STRANGER | (angry)WALK ON, BEANPOLE!
GREET | (angry)WANT TO FIGHT? NO? COWARD!
HUSH | (angry)I'LL BE FURIOUS IN SILENCE THEN!
LOUD | (laugh)RAAAAAAH! THANK YOU!
HOMES | 9781 9782 9525 9526 9527 9780
WORN | Gnome | Goblin mail
"""

    private const val DURIAL = """
CHAT | >Are you THE Durial321? | Depends. Are you a mod? | >No. | (evil)Then yes. Nice hat, by the way.
CHAT | >What really happened in 2006? | There was a house party. It got crowded. | >And then? | (evil)And then it got a lot less crowded.
CHAT | (sad)Everybody talks about the massacre. Nobody asks how I felt. | >How did you feel? | (laugh)RICH! For about an hour!
CHAT | >Do you ever feel guilty? | (think)I gave most of it away, you know. | >To the victims? | (laugh)God, no. To my friends.
CHAT | Can I hold your weapon for a second? | >Why? | (think)Research.
CHAT | >Why is your party hat green? | (happy)Finders keepers. | >Where did you find it? | (evil)On a head.
CHAT | (worried)Was that a mod? Behind the tree? | >I don't see anybody. | (worried)That's what they WANT you to say.
CHAT | >What did you learn from it all? | (think)Never kill people in front of witnesses. | >And that killing people is wrong? | (confused)What? No. Why?
HURT | (worried)They're hitting me. ME! And I'm not even bugged! | >Welcome to the normal game. | (sad)It's horrible here.
HOME | (happy)Ahh. This is where I became famous. | >People died here. | (laugh)People died, items dropped. Good times.
WEARING | (evil)Ooh. A party hat. And you just... wear it outside? | >You're my pet. You wouldn't. | (evil)Sleep well tonight, master.
FIRST | (happy)My old friend! | >You used it on half the server. | (laugh)It has seen more hats than a hatstand.
LAST | (happy)Is that mine? | >No, it's MINE. | (think)Funny. That's what the last guy said.
STRANGER | (evil)Nice gear. Do you come here often? Alone?
GREET | Relax. I'm harmless now. Mostly.
HUSH | Sure. That's how I did it back then too.
LOUD | (laugh)Good, I was running out of new nicknames for you.
HOMES | 11826 11828 11829 11827 12084
WORN | Green partyhat | Red partyhat | Blue partyhat | Purple partyhat | White partyhat | Yellow partyhat | Partyhat
"""

    private const val DICK = """
CHAT | >Why do they call you Lil' Dick? | (angry)It's short for Richard. | >Lil' Richard? | (sad)...That would have been SO much better.
CHAT | (angry)What are you smiling at? | >Nothing! | (angry)It's the name again, isn't it? | >...It's a good name.
CHAT | I used to be enormous, you know. | >What happened? | (sad)I went swimming in the cold. | >Really? | (angry)NO! You made me a PET!
CHAT | >Does size matter? | (angry)Ask the noob I killed yesterday. | >What did he say? | (laugh)He said 'ow'. And then he laughed. And then 'ow' again.
CHAT | (sad)Nobody ever shouts my name with respect. | >I do! | (think)Go on then. | >LIL' DICK! | (sad)...You see? They're all staring now.
CHAT | >What do you eat? | Prayers, mostly. | >What do they taste like? | (happy)A bit like chicken. Desperate chicken.
CHAT | (worried)Do you talk about me when I'm in the bag? | >Never. | (angry)I can hear through the leather, master.
CHAT | >You're actually quite cute. | (angry)I am a GHOST of WAR. | >With tiny hooves. | (sad)...With tiny hooves.
HURT | (sad)Don't look at me. I'm not at my best right now. | >It happens to everybody. | (angry)STOP SAYING THAT!
HOME | (happy)The Revenant Caves! Home! | >Do the others know your nickname? | (worried)Don't you DARE.
WEARING | (happy)Revenant gear! You've got taste. | >Is it from a friend of yours? | (sad)It's from Gary. Gary never made fun of me.
FIRST | (confused)Is that a joke about my name? | >It's a bone for your dinner. | (angry)...I'm watching you.
LAST | (angry)I'm not a DOG. | >You don't want it? | (worried)I didn't say that. Leave it there. Look away.
STRANGER | (angry)Not a word about my name. NOT A WORD.
GREET | Before you ask: it's short for Richard.
HUSH | (sad)Fine. I'll keep it small.
LOUD | (laugh)Finally! I'm coming out loud and proud of my VOICE!
HOMES | 12701 12702 12703 12957 12958 12959
WORN | Craw's | Viggora's | Thammaron's | Amulet of avarice | Bracelet of ethereum | Webweaver | Ursine | Accursed
"""

    private const val MARK = """
CHAT | (happy)Pick a card! Any card! | >The seven of swords? | (confused)No, that's my last one. Pick another. | >You only have one card? | (sad)It's been a hard year.
CHAT | >Weren't you called Magic Mark? | (sad)I had to cut costs. | >You cut the magic? | I cut the 'big'.
CHAT | (happy)I can make a coin disappear. Give me one. | >Here. | (happy)Gone! | >Where did it go? | (laugh)To the pub.
CHAT | >Is that wine? | (think)It's red. | >That's not an answer. | (evil)It was somebody. Now it's red.
CHAT | (think)What blood type are you, master? | >Why do you ask? | (happy)No reason. | (evil)Do you bruise easily?
CHAT | >What was your best show ever? | (happy)I sawed a man in half in Varrock. | >And then you put him back together? | (confused)You're supposed to put them back together?
CHAT | (sad)My rabbit left me. | >What did it say? | (sad)It said I was all smoke and no mirrors.
CHAT | >Are you drunk? | (happy)Only on life! | >Whose life? | (laugh)Some fellow from Draynor.
HURT | (worried)I'm spilling the good stuff everywhere! | >Is that your own blood? | (think)Mostly. | (sad)Such a waste.
HOME | (happy)Edgeville! The best open bar in the world! | >There's no bar here. | (evil)There are so many noobs here, master. So many.
WEARING | (happy)A wizard's hat! We could be a double act! | >What would I do? | (evil)You'd be the one in the box.
FIRST | (happy)Oh! A little nibble before dinner! | >It's a rune. | (laugh)It's a RAISIN, master. A raisin.
LAST | (happy)A proper wand! Look at the size of it! | >Can you do something with it? | (think)I can lean on it when I've had a few.
STRANGER | (happy)Free tickets! Front row! Bring your neck!
GREET | (happy)Pick a card, colleague.
HUSH | And for my next trick: silence. Ta-da.
LOUD | (laugh)And the voice... REAPPEARS!
HOMES | 12342 12343 12086
WORN | Wizard hat | Blue wizard | Mystic | Ahrim's | Magician | Vyre | Blood
"""

    private const val DSCIM = """
CHAT | hey m8 can i borrow 100k | >You already owe me 100k. | (laugh)lol so its 200k then. ez maths
CHAT | (happy)omg i trim armour 4 free!!! | >I know that trick. | (sad)ye every1 does now. ruined my business m8
CHAT | >Why do you talk like that? | like wot | >Like it's 2005. | (confused)wait. its not 2005???
CHAT | (angry)some1 hacked me omg!!! | >Did you give him your password? | (angry)NO!!! | (worried)...i said it backwards
CHAT | >What's your combat style? | (happy)strength only m8. pure!!! | >You have a scarf, a mask and gloves. | (angry)its called fashun noob
CHAT | (happy)wanna b in my clan? | >How many members? | (happy)me n my bro | >Is he online? | (sad)no he has skool
CHAT | >Do you ever use anything but a dragon scimitar? | (confused)there is other weapons?? | >Lots. | (laugh)lol nice try noob
CHAT | (evil)double ur money m8! gimme 1k i giv u 2k | >Here's 1k. | (happy)k n1 here is 2k | >It works! | (evil)now giv me ur bank
HURT | (worried)omg i need a surge pot so bad | >How about some food? | (confused)food?? im a dscimer not a cook lol
HOME | (happy)EDGE!!! best place in the world!!! | >Shall we go in? | (worried)u first m8. im right behind u. like far behind
WEARING | (happy)OMG U GOT 1 TOO!!! dscim bros!!! | >Shall we be friends? | (angry)no. 1v1 me
FIRST | (happy)omg my precious!!! | >I didn't know you could be gentle. | (laugh)lol i sleep next 2 it
LAST | (angry)ew a whip. rich kid wep | >It's a lot better, you know. | (sad)i kno. i cant afford it ok
STRANGER | hey u! buying ur stuff 5gp
GREET | sup noob. 1v1?
HUSH | (sad)k ill type quieter
LOUD | (laugh)CAPS LOCK IS BACK BABY!!!
HOMES | 12342 12343 12087
WORN | Dragon scimitar
"""

    private const val COW = """
CHAT | (think)Have you ever really LOOKED at a cow? | >Sure. | (worried)And it looked back, didn't it? | >I suppose so. | (angry)THAT is how it starts.
CHAT | >Why do you hate cows so much? | (sad)One of them killed me at level 3. | >That happens to everyone! | (angry)She LAUGHED, master.
CHAT | >How many cows have you killed? | (happy)1337. | >You should stop counting. | (evil)I can't. They're counting too.
CHAT | (think)Four stomachs. FOUR. | >So? | (worried)What do they need the other three for?
CHAT | >Would you like a glass of milk? | (angry)Would YOU like to drink from the enemy? | >It's good for your bones. | (worried)That's what they told you to say.
CHAT | (happy)I wrote a book about cows! | >What's it called? | (evil)'Burgers'. It's a cookbook.
CHAT | >Have you ever met a nice cow? | (think)Once. In a bun.
CHAT | (worried)They sleep standing up, you know. | >I think that's horses. | (angry)That's what the horses want you to think. | (worried)Oh gods. The horses are in on it.
HURT | (sad)I've been through worse. A calf once had me against a fence. | >A calf? | (angry)A BIG calf!
HOME | (angry)The field. The headquarters. | >It's just a cow field. | (evil)Stay low. Follow my lead. Kill everything that moos.
WEARING | (happy)Cowhide! You're wearing their skin! | >It's just cheap leather armour. | (evil)It's a MESSAGE.
FIRST | (happy)Long handle, big blade. Do you know why? | >So you can hit from a distance? | (worried)So I don't have to smell them.
LAST | (angry)Where did you get that? | >I milked a cow. | (sad)You touched one. | (angry)You TOUCHED one!
STRANGER | (think)Quick question: do you own any bells?
GREET | (think)Are you a cow? Be honest.
HUSH | (evil)Good idea. They have big ears.
LOUD | (happy)Good. I have a LOT to say about cows.
HOMES | 12851 12850 12595 11313 11314
WORN | Leather | Hard leather | Studded | Cow | Dharok's greataxe
"""

    private const val PERDU = """
CHAT | (angry)Fourteen thousand. | >Fourteen thousand what? | (angry)Capes. I have repaired fourteen thousand capes. | >That's impressive! | (sad)They were all FIRE capes. Do you know how hot those are?
CHAT | >You seem a bit stressed. | (angry)STRESSED? | >Maybe take a holiday? | (laugh)Ha! HAHAHA! | (sad)...I don't know what that is.
CHAT | >Why did you pick up a sword? | A customer asked me: 'can you do it any faster?' | >And then? | (evil)I did it faster.
CHAT | (angry)Do you people read the sign? | >Which sign? | (angry)THERE IS A SIGN!
CHAT | >What's the strangest thing you ever got back? | (think)A leg. | >Plate legs? | (sad)No.
CHAT | (sad)I wanted to be a dancer, you know. | >What went wrong? | (angry)Somebody handed me a broken helmet and said 'quick question'.
CHAT | >Can I get a discount? | (angry)Can I get your kidney? | >So that's a no? | (think)Let's call it an opening offer.
CHAT | (happy)Today a customer said 'thank you'. | >That's nice! | (sad)Then he broke it again. In front of the counter.
HURT | (angry)Look at my shirt! LOOK AT IT! | >I can pay for that. | (happy)...I'm feeling a bit better already.
HOME | (worried)No. Not here. They'll see me. | >Who? | (worried)The CUSTOMERS. They never stop coming. Hide me.
WEARING | (think)That's one of mine. I know those stitches. | >You do lovely work. | (angry)And you do your best to ruin it.
FIRST | (evil)Careful. It's heavier than your debts. | >How do you even lift it? | (angry)Twenty years of other people's platebodies.
LAST | (angry)Oh, you brought me a HAMMER. | >I thought you'd like it. | (angry)Do you bring a fisherman a fish? | (sad)...Leave it on the pile.
STRANGER | (angry)We're CLOSED. Read the sign.
GREET | (angry)Take a number and wait.
HUSH | (think)Peace and quiet. Is this what lunch is like?
LOUD | (angry)Good! I have a list of complaints. Page one!
HOMES | 12598 12597 12600 12344
WORN | Fire cape | Infernal cape | Fighter torso | Void knight | Elite void | Dragon defender | Avernic defender | Barrows gloves
"""

    private const val SARA = """
CHAT | (think)You were four seconds late this morning. | >Late for what? | Breakfast prayer. | >I didn't know there was one. | (angry)There is ALWAYS one.
CHAT | >Do you ever have fun? | (happy)On Thursdays I polish the candlesticks. | >That's fun? | (happy)Twice if I've been good.
CHAT | >Why is your robe so white? | (happy)Purity of heart. | >Really? | (worried)And a great deal of bleach.
CHAT | (angry)Zammy put a frog in my bed. | >What did you do? | I forgave him. | (evil)Then I set his eyebrows straight. With a hammer.
CHAT | >Did you just swear? | (worried)I certainly bloody did not. | >You did it again! | (sad)...I shall go and wash my mouth.
CHAT | I keep a list of all your sins. | >How long is it? | (think)Can you carry a table? | >Why? | It needs a second table.
CHAT | >What is the meaning of life? | (happy)Order! Discipline! Clean fingernails! | >Not happiness? | (confused)How would clean nails not make you happy?
CHAT | (sad)Nobody ever invites me to a party. | >Would you come? | (happy)Of course! At eight! With a book! | (happy)And I'd leave at nine!
HURT | (worried)There is a stain. THERE IS A STAIN. | >You're bleeding! | (angry)And it won't come OUT!
HOME | (angry)The Mage Arena. Listen to them. Shouting. Swearing. | >You used to shout here too. | (happy)I shouted POLITELY.
WEARING | (happy)At last! Somebody who is properly dressed! | >Thank you! | (think)Your collar is crooked. | (worried)Don't move. I can't look at it.
FIRST | (happy)A holy staff! Hold it upright. UPRIGHT! | >Like this? | (angry)You're holding it like a broom, you heathen.
LAST | (angry)Take that thing away from me! | >It's only a cape. | (angry)It's RED. With my skin tone?!
STRANGER | (think)Stand up straight when a holy man ignores you.
GREET | Good day. Your shoes are dirty.
HUSH | Silence is golden. Like my staff.
LOUD | (happy)Wonderful! We'll begin with a short hymn. Forty verses.
HOMES | 12349 12350 10042
WORN | Saradomin | Holy | Initiate | Proselyte | Monk's | White
"""

    private const val ZAMMY = """
CHAT | (evil)Do you want to do a crime? | >What kind of crime? | (happy)Ooh, there are KINDS! I love this one!
CHAT | >What's your evil plan? | (evil)Step one: chaos. | >And step two? | (confused)...People have a step two?
CHAT | (happy)I set fire to a bucket of water today. | >That's impossible! | (sad)I know. I sat there for hours.
CHAT | >Why do you wear a mask? | (evil)So that nobody recognises me. | >You're wearing a big red cape. | (angry)Nobody recognises me IN THE FACE.
CHAT | (evil)I would sell your soul for a sandwich. | >That's a bit rude. | (think)You're right. | (evil)A sandwich and a drink.
CHAT | >Have you ever done anything nice? | (worried)Who told you? | >Told me what? | (angry)It was ONE kitten and it was STUCK.
CHAT | (happy)I spat in Sara's holy water. | >That's disgusting! | (laugh)He says it has never tasted so blessed!
CHAT | >Are you really evil? | (evil)I put the milk in first. | >You MONSTER.
HURT | (laugh)Ha! Pain! I love pain! | >Really? | (sad)No. It hurts. It really hurts.
HOME | (happy)The Mage Arena! I burned that wall! And that one! | >And the third one? | (evil)Give me five minutes.
WEARING | (happy)Red and black! Now you look like a proper villain! | >I just like the colours. | (evil)That's how it begins.
FIRST | (happy)Ooh! Point it at something dry! | >I don't think I should. | (evil)Point it at Sara, then.
LAST | (laugh)Is that Sara's cape? Give it here! | >What will you do with it? | (evil)I'm all out of toilet paper.
STRANGER | (evil)Psst. Your master's back is flammable.
GREET | (evil)Is that hair real? Is it flammable?
HUSH | (evil)Whispering is even creepier. Good.
LOUD | (laugh)MUAHAHAHA! I've been holding that one in!
HOMES | 12349 12350 11831
WORN | Zamorak | Unholy | Black | Infernal cape
"""

    private const val GUTHIX = """
CHAT | (worried)Shh. The tree is telling a story. | >What's it about? | (sad)A man with an axe. It doesn't end well.
CHAT | >What does balance mean, exactly? | (think)For every nap there is another nap.
CHAT | >How old are you? | (think)Do you see that oak? | >Yes? | I knew it when it was a nut. | (sad)So did the squirrel that forgot it.
CHAT | (angry)Somebody cut down a yew in Edgeville. | >That happens all the time. | (angry)I KNOW. I haven't slept since. | (worried)Well. A bit. This morning. And after lunch.
CHAT | >Are you on Sara's side or Zammy's? | (think)Both. Neither. Yes. | >That's not an answer. | That's balance.
CHAT | >Did you just yawn in the middle of a fight? | (think)I inhaled strategically.
CHAT | (happy)I made you a tea. From the forest. | >What's in it? | (think)Forest.
CHAT | >What do you want for your birthday? | (happy)A seed. | >Just one? | (evil)You'd be surprised what one seed can do to a castle.
HURT | (sad)A leaf fell off. | >That's your ear bleeding. | (worried)Oh. That's a different season altogether.
HOME | (angry)Mage Arena. Not a single tree. | >It's the Wilderness. | (angry)Nothing wild about it. It's just MUD.
WEARING | (happy)Green suits you. You look like a healthy shrub. | >Thanks? | Don't let a goat see you.
FIRST | (happy)Ah. Good wood. Good grain. | >You can tell? | (sad)Her name was Willow.
LAST | (happy)My blanket! | >It's a holy cape. | (think)It's a holy BLANKET. Give.
STRANGER | (think)You're standing on an ant. It had plans.
GREET | (think)Hello. Quietly, please.
HUSH | (happy)Oh, thank you. Good night.
LOUD | (sad)Already? I was having such a lovely dream.
HOMES | 12349 12350 11575
WORN | Guthix | Druid | Green | Splitbark
"""

    private const val STRANGER = """
CHAT | You look like someone who owns diamonds. | >I don't. | (think)That is what someone who owns diamonds would say.
CHAT | >Who are you? | (evil)Nobody. | >What's your name? | (evil)Also Nobody. It's a family name.
CHAT | >Didn't you once attack me in the desert? | (worried)What desert? | >The big one. With the sand. | (think)Never heard of it. Is it nice?
CHAT | (worried)Don't turn around. | >Why not? | I'm not finished with your backpack.
CHAT | >What are you hiding under that hood? | (evil)Another hood. | >And under that one? | (sad)A very bad haircut.
CHAT | (think)I once robbed a man who was robbing me. | >Who won? | (confused)We both came home with our own wallet.
CHAT | >Who do you work for? | (evil)I could tell you, but then I'd have to kill you. | >You always say that. | (angry)And I've been very patient about it.
CHAT | (happy)I bought you a present. | >That's so kind! Where did you buy it? | (think)'Bought' was the wrong word.
HURT | (worried)Somebody sold us out. | >You were hit by the monster in front of you. | (angry)And who told the monster we were coming, hm?
HOME | (worried)The desert. I've never been here. | >Then why is your name carved in that wall? | (angry)It says 'Nobody'. That proves NOTHING.
WEARING | (happy)A proper dark cloak. You learn fast. | >Do I look mysterious? | (laugh)You look like a curtain. But a mysterious curtain.
FIRST | (evil)Lovely balance. It goes in like butter. | >How do you know? | (worried)...I bake.
LAST | (happy)A DIAMOND! | >Hands off. | (evil)Of course. Close your eyes for a second.
STRANGER | (evil)You never saw me. And I never saw what's in your bag.
GREET | (evil)We have never met. Keep it that way.
HUSH | (happy)Now you're talking. I mean, now I'm not.
LOUD | (think)Fine. But I'm using a different voice.
HOMES | 12845 12590 12589 12846 13878
WORN | Ghostly | Black desert | Desert | Shadow | Dragon dagger | Ring of visibility
"""

    private const val HOPELESS = """
CHAT | >Why do you crawl? | (sad)My legs gave up. | >When? | (evil)Just before the rest of me did.
CHAT | >What's under all that hair? | (think)Do you want to see? | >Yes? | (evil)That's what the last one said. | >What happened to him? | (evil)He saw.
CHAT | (sad)I've died so many times, master. | >How many? | Today?
CHAT | >Where do you come from? | (sad)From a hole near Varrock. A boy cried there for years. | >And you were his friend? | (evil)I was what he cried about.
CHAT | >Can I do anything to make you happy? | (confused)What does that word mean? | >It's when you smile. | (evil)Oh. I can smile. | >Please stop smiling.
CHAT | >There's a bug on your back. | (happy)That's my parasite. He never leaves. | >Doesn't it hurt? | (sad)Of course it does. It's love.
CHAT | (worried)Do you hear that dripping? | >No. | (evil)Good. It isn't for you yet.
CHAT | >Were you at the foot of my bed last night? | (think)Not at the foot. | >Are you sure? | (evil)I was under it.
HURT | (sad)It's only a body. I've got two more. | >You could rest. | (evil)I tried that. They dug me up again.
HOME | (worried)This is where the ground opened. | >Do you want to go back? | (sad)It never closed, master. It's still open. It's looking at you.
WEARING | (think)Black. You're dressed for a funeral. | >It's just my gear. | (evil)It's just your funeral.
FIRST | (think)Eat it. In front of me. | >Why? | (evil)I can taste it through you.
LAST | (happy)Oh! For my hair? | >You want a haircut? | (worried)...No. There's something behind the hair that shouldn't get out.
STRANGER | (evil)Lie down next to me. Just for a minute.
GREET | (sad)You've still got legs. How nice for you.
HUSH | (evil)Quiet is worse, master. You'll see.
LOUD | (sad)You missed me. Nobody has ever missed me.
HOMES | 13109
WORN | Black | Ghostly | Shade | Skeleton | Mourner
"""

    private const val REAPER = """
CHAT | (evil)Guess what I'm wearing under this cloak. | >What? | (laugh)NOTHING! There's nothing under here! Look!
CHAT | >Do you ever get scared? | (think)Once. I walked past a mirror. | >And? | (worried)I screamed. It screamed back. We don't talk about it.
CHAT | >What's your real job? | (happy)I live in dark holes and jump out of them. | >That's a job? | (angry)It's a CAREER.
CHAT | (evil)Knock knock. | >Who's there? | ... | >Who's there? | (evil)That's what makes it scary.
CHAT | >Why is your mouth so big? | (evil)To make people stop asking.
CHAT | (happy)I counted your hairs while you slept! | >That's really creepy. | (think)You've lost four since Tuesday.
CHAT | >What's the scariest thing you know? | (think)A big empty house at night. | >That's not that bad. | (evil)And then one of the chairs is warm.
CHAT | >Could you not scream in my ear? | (sad)It's the only thing I'm good at. | >You're good at hitting things too. | (happy)You're just saying that because you're scared.
HURT | (worried)That hurt! Is it dark in here or is it me? | >It's daytime. | (worried)Oh no.
HOME | (happy)My hole! My lovely dark hole! | >You used to live down there? | (evil)Go on, put your head in. I'll count to three.
WEARING | (laugh)A mask! You scared me! | >Did I really? | (evil)No. But look who's standing next to you.
FIRST | (worried)Put that down. Turn it round. TURN IT ROUND! | >It's only a mirror. | (worried)It's got a FACE in it, master!
LAST | (angry)Blow that out. | >It's just a candle. | (evil)The dark is so much closer when it goes out. Try it.
STRANGER | (laugh)BOO! Ha! Your knees went!
GREET | (evil)Did you see me coming? No? Good.
HUSH | (evil)Fine. I'll just stand very close and breathe.
LOUD | (laugh)AAAAAAAH! Oh, I needed that!
HOMES | 13109
WORN | Mask | Reaper | Death | Scythe | Slayer helmet
"""

    private const val SPOOKY = """
CHAT | >Who's that on your staff? | (happy)My husband. | >I'm sorry for your loss. | (evil)I'm not. He finally listens.
CHAT | >There's a hand following you. | (happy)Isn't he sweet? | >Whose hand is it? | (think)I asked for his hand in marriage. He misunderstood.
CHAT | >How do you raise the dead? | You shout at the ground until somebody complains. | >That works? | (evil)Try it at a graveyard. At midnight. Alone.
CHAT | (think)What size is your ribcage, master? | >Why do you want to know? | (happy)No reason! | (evil)Breathe in for me.
CHAT | >Why do you float? | (angry)A queen does not touch the ground. The ground is for staff. | >Your staff? | (evil)Under the ground, dear. My staff is under it.
CHAT | >Did you bind that book yourself? | (happy)Skin, every page of it. | >Which animal? | (laugh)Animal! You're adorable.
CHAT | (happy)I'm throwing a party tonight. Everybody will be there. | >Everybody? | (evil)The whole cemetery.
CHAT | >Why are your eyes red? | (sad)I cried for a week when my cat died. | >I'm sorry. | (evil)Then I remembered what I do for a living. He's fine now. Mostly.
HURT | (angry)Someone get a needle and thread. | >Do you want a bandage? | (evil)A bandage? I want the arm of the one who did this.
HOME | (happy)Draynor Manor! I had my first grave here! | >You were buried here? | (evil)No, dear. I DUG here.
WEARING | (happy)Bones! You're finally dressing up for me! | >Do I look scary? | (think)You look like Tuesday's leftovers. I love it.
FIRST | (happy)Oh, that's Gerald! Where did you find him? | >On the ground. | (angry)Gerald! I told you to stay in the box!
LAST | (happy)A second one? For my other hand? | >You haven't got another hand free. | (evil)I've got one on the floor, dear.
STRANGER | (evil)What good posture. I could use a spine like that.
GREET | (happy)Alive or dead, dear? I can't tell with you.
HUSH | (evil)As silent as the grave. I'll go and check on them.
LOUD | (laugh)HAHAHAHA! Wake up, everybody! And I do mean everybody!
HOMES | 12340
WORN | Skeleton | Necromancer | Bone | Skull | Dragonbone | Zamorak
"""

    private const val GHOST = """
CHAT | >How did you die? | (think)I leaned in to see if it was loaded. | >The ballista? | (sad)It was loaded.
CHAT | >Is that a ghost dog? | (happy)He's a good boy! He's been dead for years! | >Does he bite? | (laugh)He tries! It goes right through!
CHAT | (sad)I've been to all the castles. They're all the same. | >What do you do there? | (evil)I stand at the end of the corridor. That's all it takes.
CHAT | >Are you wearing a bed sheet? | (angry)It's a ROBE. | >It's got a label on it. | (sad)...It was a very nice bed.
CHAT | >What is it like on the other side? | (think)Like waiting for a boat. | >And then? | (evil)Then the lights go out, and you hear somebody else waiting too.
CHAT | (happy)Watch this! | >Watch what? | (happy)I walked through a wall! | >There's no wall here. | (worried)...Then what did I just walk through?
CHAT | >Why such a big weapon? | (angry)Have you ever tried to be taken seriously in white?
CHAT | (worried)Master? Who is the man behind you? | >There's no man behind me. | (think)Oh. He's gone now. | (evil)No. There he is.
HURT | (sad)I'm coming undone at the seams. | >I can sew. | (worried)Through ME?
HOME | (happy)Port Phasmatys! Finally some normal people! | >They're all dead here. | (angry)That's what I SAID.
WEARING | (happy)You look half dead! It's gorgeous! | >Is that a compliment? | (happy)Coming from me? The very best one.
FIRST | (worried)Careful! Don't look into the front of it! | >Why not? | (sad)Personal experience.
LAST | (happy)You can hear me without it, you know. | >I can? | (evil)You're a lot closer to our side than you think.
STRANGER | (evil)You just walked through me. Now I know everything.
GREET | (happy)Can you see me? Oh good. It gets lonely.
HUSH | (evil)Then I'll only move your furniture.
LOUD | (happy)WhoooOOOooo! Sorry. I've been saving that.
HOMES | 14646 14647 14645
WORN | Ghost | Ghostly | White | Ectoplasm | Robin hood | Bedsheet
"""

    private const val AMLODD = """
CHAT | (happy)Ah, soldier! Report! | >There's nothing to report. | (angry)Then INVENT something! How do you think I became a general?
CHAT | >How many battles have you won? | (think)Won, lost... these are civilian words. | >So none? | (worried)We came second in a lot of them.
CHAT | >Why are your boots so big? | (angry)They are COMMAND boots. | >But what's in them? | (happy)My spare boots.
CHAT | I've drawn a battle plan. Look. | >That's a picture of a horse. | (think)Yes. That's the plan. We need a horse.
CHAT | >What's the most important thing in war? | (happy)Morale! | >And courage? | (confused)God, no. Courage gets you to the front. I stand at the back.
CHAT | (sad)My army left me, you know. | >All of them? | (sad)He said he was going out for milk.
CHAT | >Can I be a general too? | (laugh)Ha! You? You'd have to start at the bottom. | >I'm your master. | (think)That IS the bottom.
HURT | (worried)I'm wounded, soldier! Write this down! | >Where does it hurt? | (sad)In my reputation.
HOME | (happy)Lletya! I defended this place for forty years! | >Against whom? | (think)Nobody came. That's how good I was.
WEARING | (happy)Crystal armour! Now THAT is a uniform! | >Do I look like an officer? | (think)You look like a chandelier. But a brave one.
FIRST | (happy)My crystal! Did you find it on the battlefield? | >I bought it. | (worried)We'll say the battlefield.
LAST | (happy)Is that a hat for ME? | >It's a party hat. | (angry)It's a VICTORY hat! Now find me a victory!
STRANGER | (angry)Stand up straight when you walk past a general!
GREET | At ease, recruit. You may admire the boots.
HUSH | Radio silence. Understood. I'll use my flags.
LOUD | (happy)Permission to shout? SPLENDID! ATTENTIOOON!
HOMES | 9265 8754 9009
WORN | Crystal | Imbued Saradomin | Saradomin
"""

    private const val CADARN = """
CHAT | >About your hair... | (angry)What about it? | >It's very... nice? | (happy)Thank you. It's the conditioner. | (angry)Tell anyone and you're dead.
CHAT | >Did you really lose a bet? | (angry)The bet was: 'I can shoot better with one eye closed'. | >And you lost? | (sad)I closed the wrong one.
CHAT | >What do you put in your beard? | (happy)Strawberry oil. | >And the pigtails? | (evil)The blood of people who ask about the pigtails.
CHAT | (think)Do these pigtails make me look soft? | >No! Not at all! | (angry)You said that very quickly.
CHAT | >Has anybody ever laughed at you? | Once. A big fellow. In a tavern. | >What happened? | (happy)We're friends now. I visit his grave every week.
CHAT | (sad)My father wanted me to be bald. | >Bald? | (sad)Like him. Like his father. Seven generations of shiny men. | (happy)And then ME.
CHAT | >Could you do MY hair? | (happy)Oh! Sit down! Sit down! | (think)...Hm. | (sad)I'm an elf, not a miracle worker.
HURT | (sad)They pulled it. They pulled my left one. | >Your arm? | (angry)My PIGTAIL!
HOME | (angry)Lletya. This is where the hairdresser lives. | >The one who did that? | (evil)Used to live. Used to.
WEARING | (happy)Look at us! Matching armour! | >Should I grow pigtails too? | (worried)One of us is enough. The world isn't ready.
FIRST | (worried)Put those scissors down. Slowly. | >They're for sheep! | (angry)And I'm NOT A SHEEP! PUT THEM DOWN!
LAST | (happy)Ooh. Is that 'Sunset Salmon'? | >It says 'pink'. | (angry)It says 'pink' to an AMATEUR.
STRANGER | (angry)Go on. Laugh. See what happens to your teeth.
GREET | Nice hair. Mine's better. Move along.
HUSH | (angry)Fine. But the hair will keep talking.
LOUD | (happy)Good! I've got nineteen new insults and a braiding tip!
HOMES | 9265 8754 9009
WORN | Crystal | Imbued Guthix | Guthix | Robin hood
"""

    private const val CRWYS = """
CHAT | (angry)Don't come closer! I'm charging my energy! | >How long does that take? | (think)Four days. Five with adverts.
CHAT | >Is that your natural hair? | (happy)It turned blue when I got angry. | >And before that? | (sad)I had a parting. Like an accountant.
CHAT | >Who trained you? | An old man on a tiny island. | >What did he teach you? | (think)To deliver milk. | (confused)I'm starting to think he was just a milkman.
CHAT | (evil)You haven't seen my final form. | >What does it look like? | (happy)The same. But the music is louder.
CHAT | >Can you fly? | (angry)Of course I can fly! | >Show me! | (worried)...Not on a full stomach.
CHAT | (sad)I had a rival. We fought every day for years. | >What happened? | (sad)He got a job. In insurance.
CHAT | >Why do you shout before you attack? | (happy)It makes the arrow stronger! | >Does it? | (think)No. But the enemy covers his ears. And THEN I shoot.
HURT | (angry)You think THIS hurts? | >Doesn't it? | (sad)Yes. Very much. I just wanted to say it dramatically.
HOME | (happy)I can sense a great power in this village! | >Really? | (think)No. That's soup.
WEARING | (happy)You're wearing the armour! The prophecy was true! | >What prophecy? | (worried)I'll write one tonight.
FIRST | (happy)Yellow power! GIVE IT TO ME! | >It's a banana. | (angry)It's a POWER banana!
LAST | (worried)Put that away. | >Is that how you got your hair blue? | (angry)It was ANGER! PURE ANGER! | (sad)And one bottle of that.
STRANGER | (evil)Your power level... oh dear. Do you want to sit down?
GREET | (happy)Finally, a worthy rival! No? Later then.
HUSH | I shall train in silence. Hnnnngh.
LOUD | (laugh)HAAAAAAAA! Oh, I needed that. My ears popped.
HOMES | 9265 8754 9009
WORN | Crystal | Dizana | Gilded | Black d
"""

    private const val IORWERTH = """
CHAT | (happy)Hiii! Do my pigtails look even? | >The left one's a bit lower. | (sad)That's my skull. It's, like, on wonky.
CHAT | >How did you die? | (sad)So I was running with a comb, right? | >That's it? | (happy)And then a dragon. But mostly the comb.
CHAT | >Aren't you cold without skin? | (laugh)Babe, I'm literally always cool. | >That was terrible. | (sad)My tongue fell out years ago. I'm doing my BEST.
CHAT | (happy)Truth or dare! | >Truth. | (evil)Will you miss your skin?
CHAT | >Do you miss anything about being alive? | (think)Noses. | >Noses? | (sad)You never notice how much your glasses need one.
CHAT | (worried)Omigosh. Don't look now. | >What is it? | (worried)That guy over there is wearing the SAME skeleton as me!
CHAT | >How do your pigtails stay on? | (happy)Glue! | >Glue? | (think)And, like, a curse. But mostly glue.
HURT | (sad)I chipped a tooth. And a hip. | >Does it hurt? | (happy)Not since, like, the funeral!
HOME | (happy)I used to hang out here ALL the time! | >With friends? | (sad)Yeah. They're, like, SO dead now. | (happy)So nothing's changed!
WEARING | (happy)Omigosh, TWINS! We match! | >You're a skeleton. | (evil)Give it time, babe.
FIRST | (happy)Is that a mirror?! Gimme! | (sad)...Where's my face? | >You've been dead for years. | (happy)Oh right! Cheekbones, though! Look at them!
LAST | (worried)Omigosh. Is that Brittany? | >It's just bones. | (sad)She was always losing her head.
STRANGER | (happy)Hiii! Love the skin! Is it real?
GREET | (happy)Besties? Besties! Don't touch the hair!
HUSH | (sad)Fine. I'll just, like, rattle.
LOUD | (happy)Yaaay! Okay so I have SO much gossip!
HOMES | 9265 8754 9009
WORN | Crystal | Ankou | Skeleton | Imbued Zamorak
"""

    private const val MEILYR = """
CHAT | (worried)Stop right there. Wipe your feet. | >We're outside. | (angry)Then wipe the OUTSIDE.
CHAT | >Why do you wear white in a fight? | (sad)So I know how badly it went.
CHAT | >Do you ever get dirty? | (worried)Once. In the spring. | >What happened? | (sad)I had to move house.
CHAT | (angry)Show me your hands. | >They're clean! | (angry)Turn them over. | >... | (worried)Oh no. Oh no no no.
CHAT | >What are you afraid of? | (think)Swamps. Goblins. Other people's cups. | >And death? | (happy)Death is fine. Everybody gets washed.
CHAT | (happy)I've alphabetised your bank. | >You did what? | (happy)And boiled the logs.
CHAT | >Would you like a hug? | (worried)Would I like a WHAT? | >A hug. | (worried)With your WHOLE body?!
HURT | (worried)It's red. Why is it red? I ordered WHITE! | >You're bleeding. | (angry)Then bleed for me, I've just done the laundry!
HOME | (happy)Home! Smell that? | >I don't smell anything. | (happy)EXACTLY.
WEARING | (happy)Oh, that armour is lovely. Is it polished? | >I spat on it and rubbed it. | (worried)I need to lie down.
FIRST | (happy)Water! Pour it! Pour it over everything! | >Over you? | (worried)Is it filtered?
LAST | (worried)WHAT is THAT?! | >It's my laundry. | (sad)It MOVED. I saw it move.
STRANGER | (worried)Two steps back, please. Three. You smell of cow.
GREET | No handshake. Don't take it personally. Do wash.
HUSH | (happy)Quiet AND clean. You're finally learning.
LOUD | (angry)Good, because I have a LIST about your boots!
HOMES | 9265 8754 9009
WORN | Crystal | White | Armadyl | Mythical
"""

    private const val TRAHAEARN = """
CHAT | (happy)Master! You made it! Did you bring ice? | >Ice for what? | (laugh)For my head! And the drinks! In that order!
CHAT | >How long have you been partying? | (think)What year is it? | >One hundred and sixty-nine. | (happy)Oh good. Only since Thursday then.
CHAT | >Can you teach me to dance? | (happy)Easy! Pretend there's a spider in your trousers! | >And then? | (evil)Then I put a spider in your trousers.
CHAT | (sad)I was going to be a miner, you know. Like my mother. | >Why didn't you? | (happy)The echo in there was AMAZING. I never did any digging.
CHAT | >Why two buns? | One for the left foot, one for the right. | >That makes no sense. | (laugh)It does after four stouts!
CHAT | (worried)Did I do anything stupid last night? | >You married a scarecrow. | (happy)Aww. How is she?
CHAT | >What's your favourite song? | (happy)It goes: boom, boom, boom, OI! | >And the words? | (confused)Those WERE the words.
HURT | (worried)I think I pulled something. | >A muscle? | (think)An arrow. Out of my leg.
HOME | (happy)Lletya! I'm not allowed in here! Quick, act normal! | >What did you do? | (laugh)I danced on a table. The table was full. Of soup.
WEARING | (happy)You came in the dress code! | >Is there a dress code? | (think)Shiny, or naked. You chose the good one.
FIRST | (happy)BREAKFAST! | >It's beer. | (happy)It's got bubbles! That's fruit!
LAST | (happy)Oh! Oh! Play it! PLAY IT! | >I can't play the lyre. | (laugh)Nobody can! Play it LOUD!
STRANGER | (happy)You look like you need a dance and a wash!
GREET | (happy)Plus one! You're on the list! Get in!
HUSH | (sad)Silent disco. Fine. I'll wiggle.
LOUD | (laugh)VOLUME! OH, I'VE MISSED YOU!
HOMES | 9265 8754 9009
WORN | Crystal | Imbued ancient | Party | Jester
"""

    private const val ANNIHILATION = """
CHAT | (evil)I am the shadow at the end of the hall. | >Which hall? | (think)Yours. Your light's broken, by the way.
CHAT | >Why are you called Annihilation? | (sad)My brother got 'Doom'. My sister got 'Despair'. | >And what did your parents call you? | (worried)...Kevin.
CHAT | (evil)Would you like to hear my poem? | >Is it long? | (sad)It is called 'Black'. It goes: black, black, black. | >And then? | (sad)Grey. That's where it gets personal.
CHAT | >Do you have any hobbies? | (evil)I sit in the dark. | >And? | (happy)...I knit. For the cat. He gets cold.
CHAT | >Are you ever happy? | (angry)Never. It clashes with the cape. | >Not even now? | (worried)Stop looking at my mouth.
CHAT | (evil)One day everything will end. | >That's sad. | (think)Not everything. Soup will probably be fine.
CHAT | >What do you do on your day off? | (evil)I destroy worlds. | >Really? | (sad)I move the furniture three inches. Everybody trips.
HURT | (sad)It hurts. Just like the poem said it would. | >Which poem? | (sad)All of them.
HOME | (think)I was forged in this village. | >Of darkness? | (angry)Of CRYSTAL. The darkness was extra.
WEARING | (evil)Black. A fine choice. | >It was the cheapest. | (sad)It always is.
FIRST | (happy)A candle! For my window! | >I thought you hated light. | (evil)It's BLACK light. It's fine.
LAST | (happy)Is that for Mister Whiskers?! | >Who's Mister Whiskers? | (angry)Nobody! A demon! A demon who likes wool!
STRANGER | (evil)I have seen how you end. There's a banana peel.
GREET | (evil)We shall all perish. You look well, though.
HUSH | (evil)Good. Silence is my first language.
LOUD | (sad)Then hear my sorrow. Volume one.
HOMES | 9265 8754 9009
WORN | Crystal | Black | Masori | Death
"""

    private const val MORRIGAN = """
CHAT | >Hello. | (confused)WHAT? | >I said HELLO! | (angry)NO NEED TO SHOUT!
CHAT | >Is that thing safe? | (happy)SAVED? YES! SAVED MY LIFE! TWICE! | >I said SAFE. | (laugh)OH! GOD, NO!
CHAT | >How did you lose your hearing? | (confused)EARRING? I NEVER WORE ONE! | >Your HEARING! | (think)OH! THAT WAS THE DAY I FOUND OUT WHICH END IS THE FRONT!
CHAT | (happy)DO YOU WANT TO HOLD IT? | >Yes! | (evil)THEN SIGN HERE! AND HERE! AND WHO GETS YOUR BOOTS?
CHAT | >Weren't you famous for your throwing axes? | (sad)I WAS! LOVELY AXES! SO QUIET! | (evil)THEN A DWARF SHOWED ME THIS!
CHAT | >What are you going to shoot next? | (happy)NEXT TUESDAY! | >No, WHAT are you going to shoot? | (laugh)YES! TUESDAY!
CHAT | >Did you ever miss? | (think)MY WIFE? EVERY DAY! | >I meant with the cannon. | (worried)SO DID I!
HURT | (worried)THERE'S A HOLE IN ME! | >Shall I get help? | (confused)KELP?! HOW WOULD KELP HELP?!
HOME | (happy)I HAD A HUT HERE! NICE LITTLE HUT! | >Where is it now? | (think)OVER THERE. AND THERE. AND A BIT OVER THERE.
WEARING | (happy)MY LEATHER! IT LOOKS GOOD ON YOU! | >It smells a bit burnt. | (happy)THAT'S HOW YOU KNOW IT'S REAL!
FIRST | (happy)OH, SHE'S BEAUTIFUL! WHAT'S HER NAME? | >It's a cannon. | (happy)SHANNON! LOVELY NAME!
LAST | (happy)IS THAT PEPPER? | >It's GUNPOWDER! | (happy)EVEN BETTER! PASS THE EGGS!
STRANGER | (confused)WHAT? DO I KNOW YOU? STAND IN FRONT OF THIS TUBE!
GREET | HELLO! DON'T STAND BEHIND ME! OR IN FRONT!
HUSH | (confused)GUSH? BRUSH? OH! HUSH! SORRY!
LOUD | (happy)I CAN SHOUT AGAIN? I NEVER STOPPED!
HOMES | 12342 12343 12598
WORN | Morrigan | Ava | Pegasian
"""

    private const val ZURIEL = """
CHAT | Sit down. This will take a while. | >What will? | (think)I've forgotten. But do sit down.
CHAT | >How old are you? | (think)I knew the sea when it was a puddle. | >That's impressive. | (sad)It was a rude puddle, too.
CHAT | >What does a miasma do? | (happy)It slows a man down. | >Isn't that useful in a fight? | (think)A fight? I use it on the neighbour's children.
CHAT | (angry)You young people. Rushing about. Dying. | >It's only been a minute! | (sad)And you've already wasted it talking to me.
CHAT | >Do you have any advice for me? | (think)Never fight on an empty stomach. | >And in magic? | (think)Same. Those robes don't have a toilet flap.
CHAT | (sad)I had three friends once. Statius, Vesta and Morrigan. | >What happened to them? | (think)Statius hit things. Vesta poked things. And Morrigan can't hear me any more.
CHAT | >Why is your hood always up? | (think)To keep the brain warm. | >And the beard? | (happy)To keep the soup.
HURT | (sad)Everything hurts. | >Is it bad? | (think)No, no. That's just age. The arrow in my back, now THAT is bad.
HOME | (happy)Ah, the old north. It was a lovely war. | >Lovely? | (think)Fresh air. Everybody was outside.
WEARING | (happy)My robes! Mind the left pocket. | >What's in the left pocket? | (worried)Lunch. From the God Wars.
FIRST | (happy)My staff! I've been leaning on nothing all this time! | >You're holding one already. | (worried)Then who's holding ME up?
LAST | (happy)Oh, bless you. Milk? | >No, sorry. | (angry)Then take it away and start again. PROPERLY.
STRANGER | (angry)Slow down, child. You're making my eyes tired.
GREET | Good morning. Is it morning? It feels like a century.
HUSH | (happy)Quiet at last. I shall close my eyes. Just the two.
LOUD | (think)Speak up again? Very well. Where was I? The Second Age...
HOMES | 12342 12343 12598
WORN | Zuriel | Ancient | Imbued ancient | Elidinis
"""

    private const val DEADMAN = """
CHAT | Let's talk about your bank. | >What about it? | (evil)Where is it, how big is it, and who else knows?
CHAT | >Did you really win a Deadman tournament? | (happy)Three times. | >How? | (evil)I hid in a cupboard until there were two people left. Then I came out with a bigger sword.
CHAT | >Do you have any friends? | (think)I had five hundred. | >And now? | (evil)Now I have five hundred keys.
CHAT | (think)What is your most valuable item? | >Why do you ask? | (happy)Insurance. | >You sell insurance? | (evil)I'm what you insure AGAINST.
CHAT | >What does the skull on your cape mean? | (happy)It means I accept all forms of payment.
CHAT | (happy)I made you a will. | >Who gets my things? | (evil)It's a very short will.
CHAT | >Do you ever sleep? | Once. In a safe zone. | >How was it? | (sad)When I woke up, somebody had stolen the safe zone.
HURT | (worried)I'm leaking. Do you know what this armour is worth? | >Are you all right? | (angry)The ARMOUR! Look at the ARMOUR!
HOME | (happy)Ah. The office. | >You work here? | (evil)Everybody who walks past here works for me. They just don't know it.
WEARING | (happy)Now you look like money. | >Thanks! | (evil)Don't thank me. Run.
FIRST | (happy)Careful with that. It cuts through anything. | >Even armour? | (evil)Even friendships.
LAST | (happy)Mm. Go on. A bit closer. | >You just want my money. | (worried)What? No! | (evil)I want ALL your money.
STRANGER | (evil)Hello, walking bank. Where are we off to?
GREET | (evil)Let's not fight. It's bad for the resale value.
HUSH | (think)Fine. Silence is golden. I charge for it.
LOUD | (happy)Good. Talk is cheap, and I love a bargain.
HOMES | 12342 12598 12343
WORN | Deadman | Dragon full | Voidwaker | Elysian
"""

    private const val COLD = """
CHAT | >Who are you, exactly? | A professional. | >A professional what? | (evil)You really don't want that on paper.
CHAT | >Why are you called Cold Blooded? | (think)I don't have any blood. | >So why? | (evil)They ran out of names for worse.
CHAT | Do you ever feel watched? | >No. Why? | (happy)Good. Then I'm still doing it right.
CHAT | >Where do your skeletons come from? | (happy)Old customers. | >They work for you now? | (evil)They never finished paying.
CHAT | (think)I froze a man once, just to hear the end of his story. | >Was it good? | (sad)It was about his bank tabs.
CHAT | >Can you take off that hood? | (worried)Not where people can see. | >Why not? | (evil)The last one who asked is third skeleton from the left.
CHAT | >That's a big crossbow. | It was a gift. | >From whom? | (happy)From Karil's shed. At night.
HURT | (worried)I have a hole in me. | >Does it hurt? | (angry)It whistles. Do you know how hard it is to hide when you WHISTLE?
HOME | (happy)Quiet. Dark. Smells of wet stone. | >You like it here? | (evil)I left some people here.
WEARING | (think)You look like somebody on my list. | >Is that bad? | (happy)Not yet. It's a long list.
FIRST | (happy)A crossbow! Just like my first one. | >What happened to it? | (evil)Evidence.
LAST | (happy)Ice. You remembered. | >You like the cold? | Bodies keep better.
STRANGER | (evil)Don't mind me. Keep walking. Nice and straight.
GREET | Evening. You didn't see me.
HUSH | (happy)Silence. My favourite sound.
LOUD | (think)You want me to talk? People usually beg for the opposite.
HOMES | 14131 14231 16217
WORN | Karil | Ghostly | Ancient | Imbued ancient
"""

    private const val SMOKE = """
CHAT | >Are you... on fire? | (happy)Only on the inside. And the outside. | >Doesn't it hurt? | (laugh)Doesn't WHAT hurt?
CHAT | (happy)I opened a restaurant once. | >How did it go? | (think)It went up. | >In price? | (evil)In flames.
CHAT | >How did you die? | I went looking for a gas leak. | >With what? | (sad)A candle.
CHAT | (think)Do I smell? | >A bit. Like bacon. | (happy)Thank you. I had bacon in my pocket when it happened.
CHAT | >Where did you get that sword? | (happy)Somebody blessed it. | >And the smoke? | (evil)That part was my idea.
CHAT | Do you know the best thing about fire? | >It's warm? | (happy)It never asks if it may come in.
CHAT | >Could you light my logs? | (happy)Which logs? | >The ones over... they're gone. | (laugh)You're welcome!
HURT | (worried)I'm flickering. | >Shall I blow on you? | (angry)NO! Nobody blows on ANYBODY!
HOME | (happy)Ah! Lava! | >You know this place? | (happy)Know it? I learned to swim here.
WEARING | (happy)Look at you! Red hot! | >You like it? | (evil)I'd burn for it. Again.
FIRST | (think)A sword without a single scorch mark. | >So? | (sad)So what have you been doing with it?
LAST | (happy)A tinderbox! For me?! | >I thought you'd like it. | (sad)I'm not crying. It's steam.
STRANGER | (happy)Hello! Do you have anything on you that burns?
GREET | (happy)Warm welcome! Get it? Because I'm... never mind.
HUSH | (sad)Fine. I'll just smoulder over here.
LOUD | (happy)YES! Where was I? The burning bakery!
HOMES | 9808 9551 11413
WORN | Fire cape | Infernal | Saradomin | Obsidian
"""

    private const val PECKER = """
CHAT | >Why are you called Holy Pecker? | (angry)Because I'm holy and I PECK. Why are you laughing?
CHAT | (happy)I blessed the bridge this morning. | >How? | (think)I flew over it. The rest came naturally.
CHAT | >Can you sing? | (happy)Like an angel! | >Go on then. | (worried)...An angel with a sore throat.
CHAT | (think)What do you think is the worst crime? | >Murder? | (angry)Not sharing BREAD!
CHAT | >Does Saradomin talk to you? | (happy)Every day! | >What does he say? | (sad)'Get off my statue.'
CHAT | (happy)I forgive you. | >For what? | (evil)Oh, you'll see. It's in your boots.
CHAT | >Do you ever do anything wrong? | (worried)I once ate a worm in front of his wife. | >That's awful. | (sad)She was next.
HURT | (sad)I bleed blue, you know. | >That's paint. | (angry)It's HOLY paint!
HOME | (happy)Ah, the big white halls! Look at those ledges! | >You want to pray? | (happy)I want to SIT on them.
WEARING | (happy)Look at you, all blue and proper! We match! | >It's just armour. | (angry)Don't you DARE sweat in it.
FIRST | (happy)The blade of the good! Careful, I shed on it.
LAST | (happy)A nest! For ME? | >There was a ring in it. | (evil)The bird keeps the ring.
STRANGER | (think)Kneel. No? Then at least share your bread.
GREET | (happy)Peace be with you, fellow creature!
HUSH | (sad)Silence. Very well. My noblest work.
LOUD | (happy)The silence is broken! LET US SING!
HOMES | 11828 12084 12340
WORN | Saradomin | White | Initiate | Proselyte | Holy
"""

    private const val WING = """
CHAT | >Why Hot Wing? | (evil)Touch one and find out. | >I'd rather not. | (laugh)COWARD!
CHAT | (happy)I did something bad! | >What? | (evil)Guess! There's smoke in the clue!
CHAT | >Were you hatched in hell? | (angry)Hell? HELL? | (sad)...Edgeville. Second floor.
CHAT | (think)Would you rather be on fire or be boring? | >Boring, please. | (angry)You already ARE!
CHAT | >How do you make ice if you're a fire bird? | (think)Spite. | >That's not an answer. | (evil)It's a very cold answer.
CHAT | (laugh)I swapped your potions around! | >Which ones? | (evil)Drink up!
CHAT | >Do you ever sleep? | (angry)Evil never sleeps! | (sad)Evil naps, though. After lunch.
HURT | (angry)They singed me! ME! | >I thought you liked fire. | (sad)MY fire. Mine is nice.
HOME | (happy)Home, stinking home! | >It's a ruin full of cultists. | (happy)I know! Smell the ambition!
WEARING | (happy)Red! At last, you've got taste! | >It was on sale. | (evil)Stolen would have been better.
FIRST | (happy)Give me that! I can lift it! | >You can't. | (angry)Then lift it NEAR someone!
LAST | (evil)Kindling! | >It's a nest! | (evil)Not for long!
STRANGER | (evil)Nice hair. Is it flammable?
GREET | (laugh)Got any matches?
HUSH | (angry)You can mute the bird, but not the BURN.
LOUD | (happy)I'M BACK! WHO MISSED ME? NOBODY? GOOD!
HOMES | 12599 12855 13105
WORN | Zamorak | Unholy | Dragonhide | Infernal | Fire cape
"""

    private const val TWEET = """
CHAT | >What's your name again? | (happy)Tweet of Guthix. | >Like the Tears of Guthix? | (think)He cried once. I tweet daily.
CHAT | (think)If I eat one worm, I must praise another. | >Why? | (worried)The worms keep a list.
CHAT | >Whose side are you on? | (think)The middle. | >There's a middle? | (happy)It's lovely. Nobody's here.
CHAT | (sad)A tree fell in the forest. | >Did it make a sound? | (angry)Yes! It said 'OW'!
CHAT | >Do you ever get angry? | (happy)On alternate days. | >And today? | (angry)You had to ask!
CHAT | (happy)I sat between Holy Pecker and Hot Wing once. | >How was it? | (sad)Half of me got blessed. Half caught fire.
CHAT | >Why do you stand on one leg? | (think)So the other one gets a turn being right.
HURT | (sad)I've lost feathers on one side. | >Does it hurt? | (worried)Worse. It's UNEVEN.
HOME | (happy)Listen! The grass is growing! | >I can't hear it. | (happy)You're standing on its head.
WEARING | (happy)Green suits you. It suits everything. | >Thank you. | (think)Even mould wears it.
FIRST | (happy)A stick with a good heart.
LAST | (think)An empty nest. | >Is that sad? | (happy)No. Somebody learned to fly.
STRANGER | (think)You're exactly as strange to me as I am to you.
GREET | (happy)Shall we both say hello at the same time?
HUSH | (happy)Silence. The other half of a tweet.
LOUD | (happy)Tweet! Tweet. Now it's even again.
HOMES | 9781 9782 11574
WORN | Guthix | Druid | Green | Robin
"""

    private const val SCRAP = """
CHAT | (happy)Woof! Did you know they sell pets in the Store? | >You are a pet. | (sad)I was FREE. They have some with swords.
CHAT | >Where did Death find you? | (think)Behind his office. I was eating something. | >What was it? | (evil)His lunch.
CHAT | >Why do they call you Scrap? | (happy)Because that's what I eat, what I start and what I'm worth!
CHAT | (happy)Woof! I brought you something! | >There's nothing here. | (think)I ate it on the way.
CHAT | >Do you know any tricks? | (happy)Sit, sleep and bite. | >In that order? | (evil)Depends who's asking.
CHAT | (worried)Is it bath day? | >No. | (happy)Good. The fleas were worried too.
CHAT | >Are you a guard dog? | (happy)Yes! I guard the food. | >From whom? | (angry)From YOU.
CHAT | (think)Those pets in the Store have armour, you know. | >You have fur. | (sad)Most of it.
HURT | (sad)Something bit me. | >You bit yourself, Scrap. | (angry)Then I bite HARD!
HOME | (worried)This is where it all began. The tall one with the scythe. | >Death? | (happy)Lovely man. Terrible at throwing sticks.
WEARING | (happy)You wear cheap stuff! Just like me! | >I'm only starting out. | (happy)Then we'll be cheap together! Woof!
FIRST | (happy)A BONE! Is it for me? | >Only if you sit. | (sad)I AM sitting. My legs are just short.
LAST | (happy)Meat! MEAT! | >It's my dinner. | (evil)It WAS your dinner.
STRANGER | (angry)Grrr! Have you got a sausage? No? Then GRRR!
GREET | (happy)Woof! You smell of another dog. Is he nice?
HUSH | (sad)Fine. I'll just whine very softly.
LOUD | (happy)WOOF! WOOF! Sorry. I saved those up.
HOMES | 12639 12850
WORN | Bronze | Iron | Leather | Wizard | Deadman's
"""

    private const val SUSHI = """
CHAT | >What's on the menu? | (happy)Fish. | >And what else? | (think)Smaller fish.
CHAT | >Where did you learn to fight? | (think)In a kitchen, on a Saturday night. | (angry)You have no idea what people do for the last shrimp.
CHAT | >Is that a sword or a kitchen knife? | (evil)That depends on who's asking for seconds.
CHAT | >Can you make me a burger? | (angry)Say that word again and you ARE the burger.
CHAT | (sad)I cooked a lobster once. | >That's normal. | (sad)He had such kind eyes.
CHAT | >Why do you never take your hat off? | (worried)My lunch is under it. | >Since when? | (worried)...Tuesday.
CHAT | (happy)Try this! I made it myself! | >It's still moving. | (happy)That's how you know it's fresh!
CHAT | >Were you a real samurai? | (happy)Of course! I served a great lord. | >What did you serve him? | (happy)Salmon, mostly.
HURT | (worried)I cut myself. | >With your own sword? | (angry)NO! With a radish! Don't tell anyone!
HOME | (happy)Smell that! Catherby! Salt, fish and burnt lobster! | >You love it here. | (angry)Not the burnt lobster.
WEARING | (happy)At last! Somebody who dresses for dinner!
FIRST | (happy)Oh! What a beauty! Look at that belly! | >Thank you. | (confused)I was talking to the tuna.
LAST | (laugh)You call THAT a knife? | >It's quite sharp. | (laugh)So is my spoon!
STRANGER | (happy)Welcome! Sit! Take your boots off! No, put them back on!
GREET | (happy)Hello, colleague! Are you allergic to anything?
HUSH | (sad)Fine. I shall slice in silence.
LOUD | (happy)ORDER UP! I missed that!
HOMES | 11061 11317 12597
WORN | Chef's hat | Samurai | Angler | Fishing | Cooking
"""

    private const val BOB = """
CHAT | >Knock knock. | (happy)Who's there? | >Bob. | (confused)Bob who? | (worried)Wait... am I outside?
CHAT | >How many fights have you won? | (happy)One! | >And how many have you lost? | (happy)One! The same one! I hit myself first!
CHAT | >What's that smell? | (happy)Victory! | >It smells like eggs. | (think)Yesterday's victory.
CHAT | >Why did you leave the circus? | (sad)There was an accident with the cannon. | >You were hurt? | (worried)I wasn't IN the cannon. I was BEHIND it. With beans.
CHAT | (happy)What do you call a clown with one tooth? | >I don't know. | (sad)Bob. You call him Bob.
CHAT | >Are those your real feet? | (angry)Are those your real EARS? | >Yes. | (worried)Oh. I'm so sorry.
CHAT | (think)My trainer told me: hit him where it hurts. | >Good advice! | (sad)So I hit him in the bank account. He fired me.
CHAT | >Why are you called Knockout Bob? | (happy)Because I'm always knocked out! | >You should be the one knocking. | (confused)...Nobody TOLD me that!
HURT | (sad)How many fingers am I holding up? | >None. You're wearing gloves. | (worried)Then where did my fingers GO?!
HOME | (happy)The party room! My people! | >It went quiet when you came in. | (happy)That's respect! Or the beans!
WEARING | (happy)You look ridiculous! | >Thanks... | (happy)I mean it! I'm so PROUD!
FIRST | (happy)BEANS! For ME?! | >Maybe this was a mistake. | (evil)Oh, it was. Give me four minutes.
LAST | (happy)A pie dish! Where's the pie? | >There is no pie. | (sad)That's the saddest joke I've ever heard.
STRANGER | (happy)Smell my flower! No flower? Then smell ME!
GREET | (happy)Honk! Shake my hand! It only stings for an hour!
HUSH | (happy)I'll be quiet. My bottom makes no promises.
LOUD | (laugh)HONK! Testing! Testing! PFFFRT! Works!
HOMES | 12084 11319
WORN | Clown | Jester | Boxing gloves | Mime
"""

    private const val JACK = """
CHAT | >Why do they call you the Rusher? | (happy)NEXT QUESTION! | >But you didn't... | (angry)TOO SLOW! NEXT!
CHAT | (happy)Guess what's in my head! | >Seeds? | (sad)...Who told you?
CHAT | >Where did you get that scythe? | (happy)A field! | >Whose field? | (evil)Mine NOW!
CHAT | >Did somebody carve your face? | (happy)I did it myself! | >With a mirror? | (laugh)With my eyes shut! Can't you tell?
CHAT | Quick! Left or right?! | >Why? | (angry)WRONG! We both died! Always say LEFT!
CHAT | (think)I tried being patient once. | >And? | (happy)Longest four seconds of my life!
CHAT | >What do you do the rest of the year? | (evil)I practise. | >Practise what? | (happy)Doors.
HURT | (worried)There's a crack in my smile. | >I can glue it. | (angry)No time! Hold it shut and RUN!
HOME | (happy)Fields! Home! | >Shall we stay a while? | (angry)Stay?! Are you ILL?!
WEARING | (happy)Now THAT'S a costume! | >It's my armour. | (laugh)Even better! They'll never see it coming!
FIRST | (happy)A baby scythe! Did mine have children?!
LAST | (worried)That's my cousin. | >I'm sorry, I didn't... | (happy)Never liked him! Make soup!
STRANGER | (happy)Race you to the bank! GO! Ha! You didn't even MOVE!
GREET | (angry)THERE you are! I've been waiting for a whole second!
HUSH | (sad)Quiet AND still? You're a monster.
LOUD | (happy)FINALLY! So anyway, as I was SHOUTING...
HOMES | 12851 12083
WORN | Jack lantern | Scythe | Infernal | Pumpkin
"""

    private const val STEVE = """
CHAT | >Why do you walk like that? | (happy)Like what? | >Like a monkey. | (angry)Junior walks like ME!
CHAT | >Where did you find that banana? | (happy)In a tomb! With a big sign! | >What did the sign say? | (think)"Do not touch the banana."
CHAT | >Is that monkey yours? | (confused)I'm his. He has the papers.
CHAT | >Why are you called Slippery Steve? | (sad)It was a very long staircase.
CHAT | (happy)Ask me what my favourite food is! | >Bananas? | (worried)I would never eat FAMILY!
CHAT | >Are you all right? | (think)Yesterday I peeled my own sock and ate it. | >So... no? | (happy)It was DELICIOUS!
CHAT | (happy)Knock knock! | >Who's there? | (happy)Banana! | >Banana who? | (laugh)Banana ME! Ook ook!
CHAT | >Can you still talk to people normally? | (happy)Of course! Ook. | >You did it again. | (worried)Ook.
HURT | (sad)I'm all bruised. | >I'll get a bandage. | (sad)Get a blender. It's too late.
HOME | (happy)I can smell it! HOME! | >You were born here? | (happy)No! But look at all these TREES!
WEARING | (happy)You look good enough to peel! | >Is that a compliment? | (happy)The highest one there is!
FIRST | (worried)Uncle Bernard?! | >It's just a banana. | (angry)Say that to his WIFE!
LAST | (happy)Junior! Snacks! | >Those are monkey nuts. | (think)We do NOT say that word at the table.
STRANGER | (happy)Don't mind the smell! It's me!
GREET | (happy)Ook! That means hello. Or give me your hat.
HUSH | (sad)Fine. Junior will talk for me. In your sleep.
LOUD | (happy)OOK OOK OOK! Oh, that felt good!
HOMES | 11051 11569
WORN | Banana | Monkey | Cursed | Jungle
"""

    private const val NANA = """
CHAT | >Nana, what's for dinner? | (evil)Whoever asks.
CHAT | >Should you be driving at your age? | (happy)I don't drive, dear. I aim.
CHAT | >Where did you get that pan? | (happy)Wedding present. | >From whom? | (evil)From the late Mr Nana.
CHAT | (think)You look thin. | >I'm wearing full armour. | (angry)It looks HUNGRY!
CHAT | >Does that sled have brakes? | (confused)Brakes? | >To stop. | (laugh)Oh, people stop it for me, dear!
CHAT | (happy)I made you a sweater! | >It has three arms. | (angry)Then grow one! It took me all week!
CHAT | >Why the mask? | (evil)The bingo hall. | >What about it? | (happy)I always win, dear.
CHAT | >Tell me a story, Nana. | (happy)Once there was a boy who didn't finish his plate. | >And then? | (evil)That's the end, dear.
HURT | (sad)I've got a dent, dear. | >In your pan? | (angry)In my PRIDE! And my hip!
HOME | (happy)I used to live just round the corner! | >Shall we visit? | (worried)Better not. They've still got my picture up.
WEARING | (happy)Doesn't that look smart! | >Thanks, Nana. | (happy)Now stand up straight and it'll look smart on YOU!
FIRST | (happy)Oh, a baby one! | >It's a normal pan. | (laugh)For a normal egg, dear!
LAST | (happy)Cake! Who died? | >Nobody. | (evil)The night is young, dear.
STRANGER | (happy)Hello, dear! Have you eaten? You will.
GREET | (happy)There's my favourite! Tuck your shirt in!
HUSH | (sad)Fine. I'll just sit here. In the dark. Alone.
LOUD | (happy)Where was I? Oh yes! My knees! They...
HOMES | 12850 12338
WORN | Apron | Chef | Pan | Slippers
"""

    private const val ROBBER = """
CHAT | >What's in the sack? | (happy)Nothing! | >It's jingling. | (worried)Nothing with coins in it!
CHAT | >Why did you take the WHOLE bank? | (think)I didn't have time to fill in the form.
CHAT | >Is that banker all right? | (happy)He's fine! He even wished me a nice day! | >Really? | (confused)Eleven hours ago. He's been quiet since.
CHAT | >Do you ever feel guilty? | (sad)Every single day. | >Then stop! | (happy)On my days off, I mean every OTHER day.
CHAT | (think)Do I look suspicious? | >You have a bank on your back. | (worried)But apart from that?
CHAT | >How did you get it out of the door? | (confused)What door?
CHAT | >What was your first job? | (happy)Bank guard! | >And? | (happy)I was very good at finding the bank.
CHAT | >Can I get a loan? | (evil)Of course. | >What's the interest? | (happy)Oh, I'm VERY interested!
HURT | (worried)Don't call a doctor! | >Why not? | (sad)I robbed him too.
HOME | (worried)Act normal! | >There's an empty hole where the bank was. | (worried)I SAID ACT NORMAL!
WEARING | (happy)Now THAT'S a getaway outfit! | >It's just my clothes. | (evil)Sure. "Your" clothes.
FIRST | (happy)Oh, that's a nice one! | >You can have it. | (confused)HAVE it? But then it's not stealing!
LAST | (happy)Coins! | >They're mine. | (evil)Say hello to them from me later.
STRANGER | (evil)Which pocket do you keep it in? Just curious.
GREET | (worried)You weren't followed, were you?
HUSH | (happy)Silent mode. I do my best work in it.
LOUD | (happy)THIS IS A ROBB... sorry. Habit.
HOMES | 12597 12598
WORN | Rogue | Mask | Balaclava | Prison
"""

    private const val FIRED = """
CHAT | >Why did they fire you? | (sad)I asked for a raise. | >How much? | (sad)One herring.
CHAT | >What did you do there? | (think)In fifteen years nobody ever told me.
CHAT | >What's in the box? | (sad)A stapler. A mug. My youth.
CHAT | >Have you found a new job? | (happy)I had an interview! | >How did it go? | (sad)They asked where I see myself in five years. I cried.
CHAT | >Nice cape! | (happy)I set the office on fire and it came with me! | >WHAT? | (worried)I mean... it was a gift.
CHAT | >Did your colleagues say goodbye? | (sad)They sent a card. | >That's nice! | (angry)It said "Dear Kevin"! I'm not KEVIN!
CHAT | (think)Could you be my reference? | >What should I say? | (sad)That I exist.
CHAT | >You could start your own company! | (happy)I did! I'm the boss now! | >And? | (sad)I fired myself on Tuesday.
HURT | (sad)I'd like to call in sick. | >You don't have a job. | (sad)Let me have this.
HOME | (happy)The old neighbourhood! | >It's a block of ice. | (sad)It was open-plan.
WEARING | (think)Smart. Are you in management? | >No. | (happy)Then I like it!
FIRST | (happy)The job page! | >Anything good? | (sad)"Wanted: mop." That's how it starts.
LAST | (worried)A herring... that's all I asked for... | >You can have it. | (sad)Fifteen years, and you just... GIVE it?
STRANGER | (happy)Are you hiring? I'm good with boxes!
GREET | (happy)Good morning! You're late. I'm joking. Please keep me.
HUSH | (sad)A meeting without me. Just like old times.
LOUD | (happy)Can everybody hear me? You're on mute! No, YOU are!
HOMES | 10558 10559
WORN | Tie | Suit | Fire cape | Penguin
"""

    private const val BROKE = """
CHAT | >What happened to your clothes? | (happy)I doubled them! | >And then? | (sad)I doubled them again.
CHAT | >Why a barrel? | (think)It's a one-bedroom.
CHAT | (happy)Lend me a coin! I'll give you two back! | >When? | (think)How long do you live?
CHAT | >You should stop gambling. | (happy)I can stop any time! | >Really? | (happy)Want to bet?
CHAT | >What did you lose first? | (sad)My sword. | >And last? | (sad)My eyebrows. He wanted to see me do it.
CHAT | >There's one coin in your bowl. | (worried)Shh! That's my retirement!
CHAT | (think)You know what they say about money. | >What? | (sad)I don't know. I couldn't afford the book.
CHAT | >Do you want some clothes? | (happy)Really?! What are they WORTH?! | >Forget it.
HURT | (sad)I can't afford to die. | >I'll pay for the healer. | (happy)Can I have it in cash?
HOME | (worried)That's where it happened. | >Shall we leave? | (happy)One game! ONE! I can feel it!
WEARING | (sad)I used to dress like that. | >What happened? | (sad)A man called Lucky.
FIRST | (happy)A second bowl! Now I have a dinner set! | >You have no dinner. | (sad)One dream at a time.
LAST | (worried)Is that... are those... REAL ones? | >They're coins, yes. | (happy)Can I smell them?
STRANGER | (happy)Spare a coin? A button? Your boots?
GREET | (happy)Hello, my rich friend! How is my favourite wallet?
HUSH | (sad)Quiet is all I've got left. Here, take that too.
LOUD | (happy)ALMS! ALMS! Buy one, get none free!
HOMES | 13362 13363
WORN | Barrel | Rags | Beggar | Bowl
"""

    private const val HEADLESS = """
CHAT | >How did you lose your head? | (happy)Fair and square! Best of three!
CHAT | >How can you talk without a neck? | (confused)...I'd never thought about it. | (worried)Now I can't breathe! Why did you SAY that?!
CHAT | >Does it hurt? | (happy)Only when I laugh! | >Why then? | (sad)I drop it.
CHAT | >Is Broke Billy your brother? | (happy)My twin! He lost everything. I only lost this!
CHAT | (think)Can you hold this for a second? | >Your HEAD? | (happy)I want to know what I look like from behind!
CHAT | >Who won your head? | (think)Nice man. He gave it back. | >Why? | (sad)It kept talking.
CHAT | >Why not put it back on? | (happy)I did, once! | >And? | (worried)Backwards. I walked into the sea.
CHAT | >What do you miss the most? | (sad)Scarves.
HURT | (sad)I've got a splitting headache. | >And your body? | (confused)I'll ask. ...It's not answering.
HOME | (happy)Lovely old house! I lost my head over it! | >Really? | (laugh)No! At the dice! But it sounded nice!
WEARING | (happy)Nice helmet! | >Do you want to try it? | (think)Where would I put it? No, really. WHERE?
FIRST | (happy)Hello, you! | >That's a skull. | (sad)He's a good listener. No ears, though.
LAST | (happy)You're going to sew me back on?! | >I can try. | (worried)Have you ever sewn anything? | >No.
STRANGER | (happy)My eyes are down here!
GREET | (happy)Heads up! I'm here! And also a bit lower!
HUSH | (sad)I'll put a hand over my mouth. It's right there.
LOUD | (happy)FREE! Do you know what my own palm TASTES like?!
HOMES | 12340 12339
WORN | Headless | Pumpkin | Jack lantern | Skull
"""

    private const val DEATH = """
CHAT | >Are you really Death? | (evil)Look around you. Do you see anybody else still standing?
CHAT | >Aren't you afraid of anything? | Once I thought I was wrong about something. | >And? | (evil)I was wrong about that.
CHAT | >No scythe? | (evil)Scythes are for farmers. I have two of these.
CHAT | >Who are the skeletons? | They bet they could beat me. | >All of them? | (evil)There's always room for one more.
CHAT | >Why do you have a zombie monkey? | (happy)He bit me. I respected that.
CHAT | >Has anyone ever beaten you? | One man claimed he did. | >Where is he now? | (evil)Third skeleton from the left.
CHAT | >Why are you yellow? | Gold, darling. The word you're looking for is gold.
CHAT | >When will I die? | (think)Do you want the day or the hour? | >...Neither. | (evil)Good answer.
CHAT | >Do you ever get nervous? | What does it feel like? | >Your hands shake, your heart races... | (evil)Oh. So that's what they all have when I walk in.
CHAT | >What do you do on your day off? | (evil)People have a very good day.
CHAT | >Did you ever love anybody? | (think)Once. | >What happened? | He's second from the right.
CHAT | >Can I beat you in a duel? | (happy)You can lose to me in one. | >You didn't even think about it. | (evil)Neither did the last one.
CHAT | >Why do you follow me? | Everyone runs from me. You asked me to stay. | (happy)I like that.
CHAT | >You're very calm. | A storm is loud because it's afraid it will end. | (evil)I don't end.
CHAT | >Tell me a secret. | (evil)You were on my list last week. | >WHAT? | (happy)I crossed you off. Don't make me regret it.
CHAT | >How do you never miss? | I decide where it lands. Then I shoot.
CHAT | >Do people like you? | (think)They're all very quiet around me. I take that as respect.
HURT | >You're wounded! | It's red. It matches my amulet. | >Doesn't it hurt? | (evil)Ask him how it feels tomorrow.
HOME | (happy)Quiet. Cold. Full of people who lost to me. | >You like it here? | (evil)I filled it.
WEARING | (happy)Good choice. You almost look like you belong next to me.
FIRST | >Do you like my hat? | (think)It was a nice hat. Then I wore it better.
LAST | >Can you use this one too? | One crossbow? | (evil)What would I do with my other hand? Wave?
STRANGER | (evil)Not yet. But soon.
GREET | You're alive. You're welcome.
HUSH | (evil)Silence is what I'm best at.
LOUD | Good. They should hear me coming. It changes nothing.
HOMES | 12342 12854
WORN | Infinity | Third-age | Ascension | Mystic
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

    private val FACES =
        mapOf(
            "angry" to FacialExpression.ANGRY, "sad" to FacialExpression.SAD, "laugh" to FacialExpression.LAUGH, "think" to FacialExpression.THINK,
            "evil" to FacialExpression.EVIL, "worried" to FacialExpression.WORRIED, "confused" to FacialExpression.CONFUSED, "happy" to FacialExpression.HAPPY,
        )

    private val FACE = Regex("""^\((\w+)\)\s*(.+)$""")

    fun line(text: String): Line {
        if (text.startsWith(">")) return BarrowsPetTalk.p(text.drop(1).trim())
        val match = FACE.find(text) ?: return BarrowsPetTalk.n(text)
        val face = requireNotNull(FACES[match.groupValues[1]]) { "unknown face in '$text'" }
        return BarrowsPetTalk.n(match.groupValues[2], face)
    }

    fun parse(text: String): Script {
        val rows = text.lines().filter { it.isNotBlank() }.map { row -> row.split('|').map { it.trim() }.let { it[0] to it.drop(1) } }
        fun cells(name: String) = requireNotNull(rows.firstOrNull { it.first == name }) { "no $name row" }.second
        fun lines(name: String) = cells(name).map(::line)
        return Script(
            chats = rows.filter { it.first == "CHAT" }.map { row -> row.second.map(::line) },
            hurt = lines("HURT"),
            barrows = lines("HOME"),
            wearing = lines("WEARING"),
            stranger = lines("STRANGER").single(),
            weapon = lines("LAST"),
            greets = line(cells("GREET").single()).text,
            prop = lines("FIRST"),
            home = cells("HOMES").single().split(' ').map { it.toInt() }.toSet(),
            worn = cells("WORN"),
            hushed = lines("HUSH").single(),
            loud = lines("LOUD").single(),
        )
    }

    val SCRIPTS: Map<FightingPet, Script> = TEXTS.entries.associate { (pet, text) -> pet to parse(text) }
}
