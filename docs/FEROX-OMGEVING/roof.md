# SPELER-20261210-4

Bij (3141,3635) is hoogte 0 gevlagd met 4. Op hoogte 1 staat er een vloer. Alle dakvlaggen binnen de Ferox-importgrens zijn gelijk aan de OSRS-cache. In de westelijke hal loopt de bovenverdieping echter over tegels zonder onderliggende dakvlag. De meting `roof-probe.py` controleert dit met `build/ferox-tiles.tsv`. Zelfs met alle diagonalen toegestaan en zonder blokkades door dakranden bereikt de spelersflood de tegel (3134,3637) niet. Op hoogte 1 heeft die tegel overlay 41 en vlag 0. Het 667-pad in `Static276` gebruikt daarnaast een cameraflood met een limiet op de camerahoek. Daardoor kan de tweede flood de ontbrekende dekking slechts onder bepaalde camerastanden aanvullen.

De OSRS-afgeleide Near Reality-donor zet met verborgen daken direct de tekenhoogte op de hoogte van de speler, ongeacht de camera (`VarpDefinition.java`, BSD-2-Clause, snapshot f577de7d929513a46661d4cc7f4f036f87e0395c). RuneLite voegt afzonderlijke triggers toe voor speler, doel, cursor en de lijn naar de camera (`RoofRemovalPlugin.java`, BSD-2-Clause, 06b65dc29131b8e3eb831b4443fb9ab1bb90ee8f). Er is geen donorcode overgenomen.

De client gebruikt in Ferox de bestaande markering voor echte bovenverdiepingen wanneer selectief Remove roofs actief is. De markering geldt binnen de rechthoek van FeroxImportTool voor een speler en camera op de begane grond. Tegels met vlag 8 blijven beschikbaar op de grondlaag. In `Static294` gaat hetzelfde masker naar de normale en orthografische tekenpaden, vóór de selectie van de tekenaar. De bestaande dakflood blijft voor alle gebieden actief.

Het scenario maakt vier foto's bij (3141,3635,0) en controlefoto's boven in Ferox en bij Kasteel Lumbridge. Start het met selectieve daken en draai het daarna met daken uit en `DAKEN=uit`.
