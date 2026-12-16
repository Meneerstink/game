# Gear-trace voor 78legacy

## Automatisch testen

| Commando | Wat het doet |
| --- | --- |
| `::conform equipment inventory` | Schrijft de inventaris en de matrix voor alle lokale rijen. |
| `::conform equipment id=23128 lanes=1` | Probeert alleen lokaal item 23128, de Eclipse atlatl. |
| `::conform equipment name=eclipse` | Selecteert op deel van de naam. |
| `::conform equipment family=moon_sets variant=broken` | Selecteert één familie en variant. Gebruik underscores voor spaties. |
| `::conform equipment style=ranged slot=ammo` | Combineert gevechtsstijl en slot. `hybrid` selecteert rijen met meerdere getoonde stijlen. |
| `::conform equipment count=100 lanes=4 resume=gear-1212` | Werkt de volgende batch van maximaal 100 af, met vier testruimtes. Herhaal met dezelfde naam om verder te gaan. |
| `::conform equipment count=all lanes=4 resume=gear-1212` | Werkt alle resterende rijen voor de selectie af. |
| `::conform stop` / `::conform status` | Stopt na het huidige item per testruimte, of toont de voortgang. |
| `::conform systems eclipse` | Meet Eclipse aan de hand van de echte gevechtsroute, met volledige en onvolledige set en een special. |
| `::conform systems dizana` | Meet voor zes Dizana-quivers de gekozen munitiestapel, het verbruik per stapel en de Sunfire-bonus en -ladingen tijdens aanvallen. |
| `::conform combat blowpipe` / `::conform combat scorching` | Draait de afzonderlijke blowpipe- en Scorching bow-proeven. |

`count` is standaard 50. `from` is een positie in de gefilterde inventaris vóór het overslaan van checkpoints. Gebruik een vaste `resume`-naam zonder `from` voor een ronde die in batches verdergaat. De hervatmap bewaart een controlewaarde van de geladen build, lokale cache en bronbestanden. Een afwijkende controlewaarde vereist een nieuwe naam. Een item met een ontbrekende of onvolledige checkpointregel wordt opnieuw geselecteerd. Een checkpoint geeft aan dat de uitgevoerde proef is opgeslagen. Open controles bij dat item blijven in de matrix staan.

Rapporten staan onder `C:\RSPS\bugs\conformance\<domein>-<datum-tijd>\`.

- `gear-inventory.tsv` en `gear-inventory-summary.txt` geven de koppeling, variant, herkomst, draagbaarheid, spawnbeleid en bekende verkrijgingsroute. Een route in de winkelcatalogus geeft de configuratie weer. De aankoop zelf vereist afzonderlijk bewijs.
- `gear-coverage.tsv` geeft per controle de verwachting, bron, meting, opstelling, tijdlijn, bewijs en status. `gear-coverage-summary.tsv` telt per familie, variant en slot.
- `eclipse-full.tsv`, `eclipse-partial.tsv` en `eclipse-special.tsv` bevatten de actie-ID’s en ticks van de Eclipse-proef.
- `dizana-<lokaal-id>.tsv` bevat de aanvalstrace per quiver. Het testclientscenario `tools/testgereedschap/dizana-client.txt` controleert voor item 22660 het openen, laden en dragen. De clientcontrole meldt ook de afmetingen van lokaal venster 1150 en OpenRS2 2686 groep 592.
- `blowpipe-zero-accuracy.tsv` koppelt nulhits aan de nauwkeurigheidsworpen. De toepassing van venom op een echte OSRS-misser blijft onbevestigd zolang een expliciete bron ontbreekt.

`FAIL`, `UNSOURCED` en `NOT_TESTED` tellen als open. `NVT` staat alleen op regels met een opgegeven reden. Raadpleeg de tijdlijn bij gemeten uitslagen. De inventaris telt geladen definities en kan ook local-only items, placeholders, verwijderde items en minigamekopieën tonen.

## Handmatig traceren

| Commando | Wat het doet |
| --- | --- |
| `::traces gear start item=23128 target=current` | Traceert de Eclipse atlatl op je huidige gevechtsdoelwit. |
| `::traces gear start item=23128,23092,23093,23094 target=npc:662` | Selecteert een set en NPC-index in de huidige wereld. Vervang 662 door de index van je doelwit. |
| `::traces gear start target=player:Spelersnaam` | Traceert je acties met die speler en de inkomende aanvallen van die speler. Gebruik een underscore voor een spatie in de naam. |
| `::traces gear start` | Traceert je eigen acties en inkomende aanvallen zonder selectie op item of doelwit. |
| `::traces gear status` | Toont het bestand en het aantal geschreven regels. |
| `::traces gear stop` | Sluit het bestand af en geeft het pad terug. |

Start de trace vóór equip, aanval of cast. Stop pas nadat de laatste verwachte treffer en het laatste effect zijn verwerkt. De gekozen NPC-index hoort bij het huidige gespawnde exemplaar. Het doelwit moet binnen 32 tegels zijn. Het commando vereist adminrechten.

De handmatige opname gaat naar `C:\RSPS\bugs\gear-trace\gear-*.tsv`. `tick` is de servertick. `elapsed_ms` is de verstreken wandkloktijd van deze opname. Dezelfde `action_id` verbindt invoer vóór verwerking, de verwerking, ingeplande treffers, daadwerkelijke serverimpact en gekoppelde burn-bijdragen. Een impactregel toont doelwit, bron, splattype en HP vóór en na impact. Serveranimaties, GFX, projectielen en verstuurde synth-soundberichten staan onder de actie die ze inplande.

De clientcontroles in de matrix vereisen afzonderlijke beelden en afspeelbewijs. Een serverevent kan bewijzen welk ID is ingepland of verzonden. Gebruik clientframes voor zichtbaar resultaat en clientaudio voor playback. Zonder afsluitende `END`-regel is het bestand onvolledig.

## Gerichte test van de tester

`::conform systems eclipse bad-fixture` voert dezelfde Eclipse-proef uit en verwacht in één extra controle bewust de verkeerde uitkomst voor een gecontroleerde proc-worp. Die controle hoort rood te worden.
