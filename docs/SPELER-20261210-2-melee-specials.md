# SPELER-20261210-2 — melee-specials

De tabel volgt de servercode op `c1703481b` vanaf de registraties onder `combat/specialattack/weapons`, plus Granite maul en de hybride staff-special. De animatie speelt op de aanvaller tenzij anders vermeld. Gfx-hoogte is de waarde die de server naar de client stuurt. `Pawn.graphic` gebruikt standaard hoogte 0 en vertraging 0. De tabel bevat de afzonderlijk gestuurde gfx, inclusief voorwaardelijke effecten. Een animatie kan daarnaast zelf een effect bevatten.

| Special | Animatie-ID (667) | Gfx-ID (667) | Hoogte | Op wie | Vergelijking |
|---|---:|---|---|---|---|
| Abyssal dagger (alle gifvarianten) | 15413 | 3003 | 0 | Aanvaller | OSRS 3300 / 1283. Kronos gebruikt dezelfde plaatsing en hoogte. |
| Abyssal tentacle | 1658 (`CombatConfigs`) | 341 | 96 | Tegenstander | Kronos gebruikt dezelfde animatie, gfx en hoogte op het doel. |
| Abyssal whip (incl. kleurvarianten) | 1658 | 341 | 96 | Tegenstander | Gameval noemt gfx 341 als whip-special. |
| Abyssal vine whip | 11971 | 2108, 2109 | 0, 0 | Aanvaller, tegenstander | 667-wapen. Novite is referentie voor de Vine Call-hits. |
| Ancient godsword | 15438 | 3025, 3531 | 0, 0 | Aanvaller, tegenstander bij de uitgestelde hit | OSRS 9171 / 1996 en 2003. |
| Ancient mace | 6147 | 1052 | 0 | Aanvaller | 667-serverwaarden. |
| Armadyl godsword | 11989 / 15510 (ornament) | 2113 | 0 | Aanvaller | Ornamentanimatie OSRS 7645. |
| Bandos godsword | 11991 / 15508 (ornament) | 2114 | 0 | Aanvaller | Ornamentanimatie OSRS 7643. |
| Barrelchest anchor | 5870 | 1027 | 0 | Aanvaller | 667-serverwaarden. |
| Blue moon spear | 15521 / 15522 / 15520 volgens stijl | — | — | — | OSRS aanvalsanimaties 1711 / 1712 / 1710. |
| Bone dagger (alle gifvarianten) | 4198 | 704 | 0 | Aanvaller | 667-serverwaarden. |
| Brine sabre | 6118 | 1048 | 0 | Aanvaller | 667-serverwaarden. |
| Burning claws | 15435 | 3042 | 0 | Aanvaller | OSRS 11140 / 2814. |
| Darklight / Arclight | 2890 | 483 | 0 | Aanvaller | Gedeelde serverroute. |
| Dinh's bulwark | 17695 | — | — | — | OSRS 7511, via `data/cfg/cox/ids.tsv`. |
| Dogsword | 17953 | 3526–3530, 2104, 3531 | 0 | Aanvaller voor trails, tegenstander voor effecten | Eerste vier trails tegelijk, vijfde na één tick wegens vier gfx-slots. Trails OSRS 3048–3052. |
| Dragon 2h sword | 3157 | 1225 | 0 | Aanvaller | 667-serverwaarden. |
| Dragon battleaxe | 1056 | 246 | 0 | Aanvaller | Activeert op de drager. |
| Dragon claws | 10961 | — | — | — | Kronos stuurt OSRS-animatie 7514 en gfx 1171 op de aanvaller. 667 gebruikt de animatie met het eigen model. |
| Dragon dagger (alle gifvarianten) | 1062 | 252 | 92 | Aanvaller | Kronos gebruikt dezelfde IDs en hoogte 96. |
| Dragon halberd | 1203 | 282 | 96 | Aanvaller | Kronos gebruikt 1203 en gfx 1231 op hoogte 100. |
| Dragon hatchet / 3rd age axe | 2876 | 479 | 96 | Aanvaller | Skilling-special. |
| Dragon longsword | 12033 | 2117 | 92 | Aanvaller | Kronos gebruikt 1058 en gfx 248 op hoogte 96. |
| Dragon mace | 1060 | 251 | 96 | Aanvaller | Gelijk aan Kronos. |
| Dragon pickaxe / ornamenten / 3rd age pickaxe | 12031 | 2109 | 0 | Aanvaller | Skilling-special. |
| Dragon scimitar (incl. ornament) | 12031 | 2118 | 0 | Aanvaller | Kronos gebruikt 1872 en gfx 347 op hoogte 96. |
| Dragon spear / Zamorakian spear | 1064, 424 (reactie tegenstander) | 253, 80 | 96, 96 | Aanvaller, tegenstander bij succesvolle duw | Kronos gebruikt 1064 en 253 op hoogte 100, gevolgd door 245 op hoogte 124 op het geraakte doel. |
| Dragon warhammer | 15433 | 3004 | 0 | Aanvaller | OSRS 1378 / 1292. |
| Dual macuahuitl | 15439 | 3030 | 0 | Aanvaller | OSRS normale aanval 10989 / special-gfx 2792. |
| Elder maul | 17725 | 3456, 3457 | 0, 0 | Aanvaller, tegenstander bij de treffer | OSRS 11124 / 2804 en 2805, via `data/cfg/cox/ids.tsv`. |
| Emberlight | 15436 | 3041 | 0 | Aanvaller | OSRS 11138 / 2810. |
| Excalibur / Enhanced Excalibur | 1057 | 247 | 0 | Aanvaller | Activeert op de drager. |
| Granite maul (beide varianten) | 1667 | 340 | 96 | Aanvaller | 667 Quick Smash-look in `GraniteMaul.smash`. |
| Korasi's sword | 14788 | 1729 | 0 | Aanvaller | 667-wapen. |
| Noxious halberd | 15463 | 3007 | 0 | Aanvaller | OSRS 11514 / 2930. |
| Osmumten's fang | 15429 | 3043 | 0 | Aanvaller | OSRS 11222 / 2833. |
| Rune claws | 923 | 274 | 96 | Aanvaller | 667-serverwaarden. |
| Saradomin godsword | 12019 / 15506 (ornament) | 2109 | 0 | Aanvaller | Ornamentanimatie OSRS 7641. |
| Saradomin sword | 11993 | 2115, 1194 | 0, 0 | Aanvaller, tegenstander | Kronos gebruikt 1132 en 1213 op hoogte 0, gevolgd door 1196 op hoogte 30 op het doel. |
| Staff of the dead-familie / Staff of light-familie | 12804 | 2982 / 2319 | 0 | Aanvaller | Gfx 2982 is OSRS 1228. Animatie 12804 is lokaal hergebruik. |
| Statius's warhammer | 10505 | 1840 | 0 | Aanvaller | 667-serverwaarden. |
| Thunder khopesh | 17731 | 3458, 3461 | 0, 0 | Aanvaller, vastgelegde tegel van de tegenstander | OSRS 11812 / 3030 en 3033, via `data/cfg/dmm2/ids.tsv`. |
| Ursine chainmace | 15846 | 3183 | 0 | Aanvaller | OSRS 9963 / 2342. |
| Vesta's longsword | 10502 | — | — | — | 667-serverwaarden. |
| Vesta's spear | 10499 | 1835 | 0 | Aanvaller | 667-serverwaarden. |
| Voidwaker | 15434 | 3006, 3005 | 0, 0 | Aanvaller, tegenstander | OSRS 11275 / 2834 en 2363. |
| Zamorak godsword | 7070 / 15504 (ornament) | 1221, 2104 | 0, 0 | Aanvaller, tegenstander bij freeze | Ornamentanimatie OSRS 7639. |

## Abyssal dagger

- RuneLite gameval koppelt `ABYSSAL_DAGGER_SPECIAL` aan animatie 3300 en `ABYSSAL_DAGGER_SPECIAL_SPOTANIM` aan gfx 1283. Cache 2686 bevat beide. De gfx verwijst naar model 5229 en animatie 4520. De lokale importkaart koppelt 3300 aan 15413 en 1283 aan 3003. De lokale gfx verwijst naar model 2868 en animatie 15385. De waarden zijn rechtstreeks uit de cache gelezen.
- OSRS-speleranimatie 3300 begint met bytes `10 08` (hex). De importdecoder leest opcode 16 als een getekende verticale offset van `+8` en zet deze in de lijst `dropped`. De 667-encoder neemt dit veld niet over in animatie 15413. De plaatsing van de spotanimatie op serverhoogte 0 staat hier los van. Het zichtbare effect van het ontbrekende veld op de steek is nog niet gemeten.
- In Kronos/Leif zet `AbyssalDagger.java` zowel animatie 3300 als gfx 1283 op de aanvaller. `Entity.graphics(int)` gebruikt hoogte 0. De donor biedt de twee hits samen aan bij het doel. De lokale code plant beide PvP-hits op tick 1 en gebruikt één nauwkeurigheidsrol. Bij een NPC liggen de lokale hits op ticks 1 en 2. De OSRS-beschrijving verifieert de twee snelle hits maar specificeert voor NPC's geen exacte ticks.
- De onderzochte serverwaarden ondersteunen geen wijziging van de PvP-plaatsing of gfx-hoogte. Voor de visuele melding blijft een opname per frame nodig, vanaf hetzelfde camerastandpunt in OSRS en de 667-testclient. Daarmee kan Claude het lokale spotmodel en de twee geïmporteerde sequenties vergelijken.
- De tabel meet de serveropdrachten. Voor oudere 667-animaties en effecten verschillen asset-ID's en soms hoogtes van de Kronos-waarden. Die verschillen vragen een vergelijking van de bijbehorende models en frames voordat een zichtbare afwijking vaststaat.

Bronnen: [Jagex — The Abyssal Sire](https://oldschool.runescape.wiki/w/Update:The_Abyssal_Sire), [OSRS Wiki — Abyssal dagger](https://oldschool.runescape.wiki/w/Abyssal_dagger), [OpenRS2 cache 2686](https://archive.openrs2.org/caches/runescape/2686), RuneLite gameval, `OSRS_IMPORT_MASTER.yml`, Kronos/Leif `AbyssalDagger.java` en `Entity.java`.
