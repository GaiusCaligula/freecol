# Apoikia: design notes

A total conversion of FreeCol. The player leads a colonial polis during the
Great Greek Colonisation, 750-480 BC, through diplomacy, trade and war, with
all three intertwined.

## Pillars

1. **Trade is the main power.** It raises wealth, immigration, splendour and
   regional power, and each has a cost:
   - immigration brings unrest
   - power brings perceived threat
   - splendour spreads Greek customs among local tribes, making them ever
     more dangerous
2. **War and expansion are possible but costly.** Campaigns are seasonal and
   heavily affect popular support. There are no professional militaries, so
   every man killed in the field is a citizen lost to the city.
3. **The social situation matters greatly.** A population model in the spirit
   of Victoria 2: interest groups, events and interactions. Unrest paralyses
   the economy.
4. **Gift and barter economy.** No money until a late date. Goods are traded
   for other goods or for goodwill. A strong polis can use its resources to
   exert imperium over lesser groups.

## Fit with the FreeCol engine

First assessment, to be confirmed against the code as each system is built.

| Pillar | Existing FreeCol feature to build on | Likely new work |
|---|---|---|
| Goods, units, buildings | Ruleset XML | Mostly data and art |
| Immigration | Crosses produce migrants | Drive it from trade and splendour |
| Local tribes | Native settlements with alarm levels | Hellenisation that strengthens them |
| Unrest | Liberty (Sons of Liberty) percentage | Too simple for interest groups: new Java model and UI |
| Seasons | Several turns per year | Campaign season rules |
| Citizen soldiers | Colonists are armed to become soldiers, but can lose equipment and survive | Change combat results so deaths are common and felt |
| Barter and gifts | Native trade and gifts | Remove gold from prices and replace the Europe market: the largest change |
| Years BC | Year is an integer counting up from the start year | Java change to show "BC" |

## Suggested order

1. Reskin: poleis, goods, buildings, units, BC dates.
2. Seasons and citizen soldiers.
3. Barter economy.
4. Interest groups and unrest.
5. Splendour, perceived threat and Hellenisation.

## Open questions

- Which poleis are playable, and how do they differ?
- What map: the whole Mediterranean and Black Sea, or generated coasts?
- What is the metropolis' role, in place of Europe and the Crown?
- How does a game end, or get won, in 480 BC?

## Playable poleis (first pass)

| Polis | Advantage (inherited from FreeCol) | Leader |
|---|---|---|
| Miletus | Immigration | Thrasybulus |
| Corinth | Trade | Periander |
| Chalcis | Conquest | Amphidamas |
| Phocaea | Naval | Dionysius |

The leaders come from different dates and are placeholders until the game
has a timeline. Emblems are placeholder letter discs.

## Local peoples (first pass)

| People | Settlements | Aggression | Teaches (existing FreeCol skills) |
|---|---|---|---|
| Scythians | camps | average | farming, scouting, trapping |
| Thracians | villages | high | silver and ore mining, lumber |
| Sicels | villages | low | farming, fishing, planting |
| Gauls | villages | average | ore mining, lumber, trapping |

## Calendar

750 to 480 BC, spring and autumn turns, 540 turns in all. Negative years
are shown as BC. Founding-father weights change in 660 and 570 BC.

## Goods and units (renamed, same rules)

| FreeCol | Apoikia |
|---|---|
| Sugar, rum | Grapes, wine |
| Tobacco, cigars | Olives, oil |
| Cotton, cloth | Wool, textiles |
| Furs, coats | Clay, pottery |
| Muskets | Arms and armour |
| Lumber | Timber |
| Crosses, bells | Offerings, counsel |
| Caravel, merchantman | Penteconter, roundship |
| Frigate | Trireme |
| Soldier, dragoon | Hoplite, horseman |
| Artillery | Battering ram |

The full list is in `data/rules/apoikia/RulesetMessages.properties`, whose
entries replace standard names only while an Apoikia game is loaded.

Still to do: artwork, descriptive texts, terrain that suits the new goods
(clay still comes from forests), and dates for later units such as the
trireme.

Undecided: whether and how to represent slavery and the slave trade.
