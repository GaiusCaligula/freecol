# Population model

Population groups replace FreeCol's individual colonists, along the lines
of Victoria 2. In an Apoikia game the groups do all of a settlement's
producing. Nobody is assigned to a job: the groups work by themselves and
the player steers them. The colony screen shows the groups, the government's
orders and the public works in place of FreeCol's buildings and tiles.
Colonist units in residence are shown as settlers, to be dragged in or out.
Armies are raised from the groups. The model lives
in `net.sf.freecol.common.model.pop` and can also run alone:

    java -cp FreeCol.jar net.sf.freecol.tools.PopulationSimulator

## Groups

| Group | Citizen | Hoplite | Political weight | Mainly does |
|---|---|---|---|---|
| Aristocrats | yes | yes | 5 | owns land |
| Farmers | yes | yes | 3 | grain |
| Artisans and traders | yes | no | 2 | workshops |
| Thetes (poor labourers) | yes | no | 1 | land if free, otherwise cash crops |
| Metics | no | no | 0 | workshops, arrive with trade |
| Hellenised locals | no | no | 0 | land |
| Slaves | no | no | 0 | land |

Each group has a size, militancy and consciousness (0 to 10), and its food
and comforts met last season.

## Each season

1. Work: grain (autumn is the main harvest), raw goods, then workshops,
   where artisans make what is shortest. Levied men do not work. Strikers still sow their own fields but do no other
   work. After anyone has gone hungry, the land is sown with grain only.
2. Tax: the state takes its share of that work for the warehouse.
3. Barter: surplus goods for missing ones, the rest for grain.
4. Consumption, in order of rank.
5. Mood: hunger, missing comforts, landlessness, newcomers, slavery, taxes.
6. Numbers: births, famine, movement between groups, immigration, flight
   of slaves.

Above militancy 4 a growing share of a group stops working, though they
still grow some food for themselves.

Above militancy 6 a group riots instead of merely refusing work. Each
season of rioting kills some rioters and some of those keeping order (the
citizens grieve for them), loots 15% of the stores in proportion, and burns
down or damages buildings at random, about six at full intensity: a damaged
building drops a level, and a basic one is lost. Spilt blood cools the
rioters a little. The owner gets a message naming the group that leads it.

Levied men standing in the city put the riot down: they hold off up to
three quarters of it, which cuts the burning and looting by that share, and
more rioters fall. Men of a rioting group hang back and do not count. The
garrison takes losses, paid from its home city, and the shooting hardens the
rioters' anger instead of cooling it. Computer players raise a levy at home
when more than a tenth of the city is on strike, and keep it while any
sizeable unrest lasts. A polis-wide
view weighs citizens into oligarchs, hoplites and demos, and gives an
overall war support.

All figures are first guesses for tuning, not historical estimates.

## The player's orders

| Order | Choices | Effect |
|---|---|---|
| Tax on rich, middle, poor | 5, 15 or 30% | above 15% angers that class; more goods to the warehouse |
| Trade | closed, regulated, open | more barter and more immigrants |
| National focus | none, farmers, artisans, aristocrats, metics | encourages movement into that group |

Rich are the aristocrats; middle are farmers, artisans and metics; poor are
thetes and the unfree.

## The warehouse

Each season the warehouse receives the state's share of raw and finished
goods (scaled up tenfold from the groups' own units), plus hammers from
labourers and artisans, tools from artisans where there is ore, counsel from
citizens and offerings from everyone. Construction is the only thing that
draws on it. Improved workshop buildings raise the output of their good.

## The army

The "The army" page of the colony screen has a slider for each group that can
be called up. The chosen men march out together as one Levy unit. It needs at
least 100 men, and replaces FreeCol's soldiers and riders: colonists can no
longer be armed, though units that start armed stay so.
Men under arms do no work, and they stay members of their group at home.

| Group | Attack | Defence | Bears up to | Most that can be taken |
|---|---|---|---|---|
| Aristocrats | 1.8 | 1.4 | 30% | 50% |
| Artisans and traders | 0.8 | 1.0 | 10% | 40% |
| Farmers | 1.0 | 1.4 | 20% | 50% |
| Metics | 0.9 | 0.7 | 15% | 50% |
| Thetes | 0.7 | 0.5 | 30% | 60% |
| Hellenised locals | 1.0 | 0.6 | 10% | 40% |
| Slaves | 0.3 | 0.3 | 5% | 30% |

The army's attack and defence are the sum of its men's values, divided by 125.
Serving at all brings war weariness among citizens. Taking more of a group
than it bears has its own price, growing with the excess:

| Group over-picked | Consequence, besides rising militancy |
|---|---|
| Aristocrats | the rich are angrier still |
| Artisans and traders | other groups grow restless too |
| Farmers | farms fail and families fall to thete status |
| Metics | some leave and no more arrive |
| Thetes | they become politically conscious |
| Hellenised locals | some go back to their people |
| Slaves | many run away |

A beaten army loses 35% of its men and is destroyed if fewer than 100 are
left. A victorious one loses 8%. Poorly protected men die first. The dead
come out of the home settlement's population, and citizen deaths bring grief.
Disbanding the unit sends the men home.

## In the game, for now

- Each colonist unit that joins a settlement brings a household of 500
  people, and takes 100 away on leaving. The units themselves no longer
  work or eat.
- The surrounding land sets how many can farm and which raw goods there are.
- The groups keep their own stores, separate from the colony's warehouse.
- Grain stays with the groups; the warehouse receives no food.
- Each 500 people counts as one for building requirements.
- Nothing creates slaves yet.
- Computer players leave their orders at the defaults.
- Computer players levy one army to a settlement, within what each group
  bears: at once if an enemy is within four tiles (then going further), else in
  spring while at war, unless a quarter of the city refuses to work. They send
  men home at peace, and in autumn if they are not in the field.
- Games saved before armies were added cannot raise them.

## Known weaknesses

- Food is rarely short, so spring and autumn campaigns come out almost the
  same.
- Trade still brings lasting unrest to small settlements, and war every
  autumn starves those last in line for food.
- No revolt, civil strife or events yet, and no perceived threat or
  splendour.

## Stages

1. Model and tests (done).
2. Settlements hold groups and save them; the model runs each turn (done).
3. Groups take over production from colonist units (done).
4. New colony screen (done).
5. Armies levied from the groups replace soldier units in combat (done).
6. Computer players, events and polis-wide politics.

## Size of settlements

A colonist brings 500 people. A fed group grows by 0.7% a season and trade
brings newcomers. Births slow as a settlement outgrows its land and stop at
1.3 people for each place on it, which is about 2,500 to 9,000 people for
most sites. Newcomers keep arriving, which is what unsettles a full trading
city.

## Research and techs

Schools make research points. The school chain (Workshop school, Gymnasium, Academy; the Academy is the renamed university) gives level 1, 2 or 3 and makes 2, 4 or 8 points a season, multiplied by the square root of the educated people (aristocrats, artisans and half the metics) per 500, and cut by the share of the city on strike. Every city's points go into the polis's pool.

Every academy you own adds to the one research pool of the polis. One tech is studied at a time. Open the tree from Report → Technology tree (or the Technology tree button on the colony screen): techs sit in columns by depth, a line runs from each tech to what it opens, and clicking an available tech studies it. The tree also lists what each academy makes. Points wait until you pick. A tech is learned when the pool reaches its cost, and the cost is subtracted. Computer players pick the cheapest available tech themselves.

| Branch | Techs (cost) and effects |
|---|---|
| Crafts and farming | Iron plough (30) +15% grain; Orchard grafting (40) +20% olives, grapes, wool, clay; Terracing (60) +20% room; Fast wheel and kiln (70) +30% workshops; Crop rotation (140) +20% grain |
| Seafaring and trade | Pilots' lore (30) +15% trade; Harbour works (70) +30% newcomers; Standard weights (90) +25% to the warehouse; Emporion (140) +30% trade |
| Warfare | Phalanx drill (40) +15% defence; Bronze panoply (60) +15% attack; Citizen militia (100) +5% tolerated levy; Siegecraft (160) +20% attack |
| Politics and law | Written laws (40) +20% calm; Council of elders (80) riot line +1; Grant of citizenship (100) −30% friction with strangers; Equal law (200) +30% calm |

Costs and amounts are first guesses and live in `Tech.java`.

## No king, no Founding Fathers

The Apoikia rules set `model.option.crown` to false and delete every Founding Father. A polis has no Monarch, so there are no tax raises, boycotts, mercenary offers, royal expeditionary force, intervention force or Declaration of Independence. The Declare Independence and Continental Congress menu items are hidden, and the status line leaves out the tax rate. Learning comes from the academies and the tech tree instead. Other rulesets are unchanged: `Specification.hasCrown()` is true unless the rules turn it off.

Still to do: Europe screen and its king's-ships vocabulary, Crown-flavoured text in the messages, and gold itself (the gift-barter economy).

## Splendour and perceived threat

Both are worked out each season in `PolisStanding` (server) from the rules in `Standing` (common).

**Splendour** belongs to the polis. Each colony shows `2·ln(1 + households)` for its size, up to 4 more for goods bartered away, and half a point per level of temples and schools (church 1, cathedral 2, Workshop school/Gymnasium/Academy 1/2/3), all multiplied by the share of the city that is not on strike. Every tech learned adds 1.5 to the polis's target. Splendour moves a fifth of the way toward that target each season, so a polis in unrest loses it quickly. It adds up to 50% to the newcomers trade draws (1% per point).

**Perceived threat** is felt by each local settlement within 10 tiles of a colony. A colony presses on it with `√households × (1 − distance/10)`. Each season the settlement's alarm toward you changes by `pressure × (3 + 12 × share under arms) − (4 + 12 × Greek level)`, no more than +12 and no less than −30 (only settlements with pressure are touched). Half of any rise goes up to the whole people, so the usual native anger rules (demands, raids, war) apply. A polis that stays small and unarmed is forgotten; a large one that keeps a levy is feared.

**Greek customs** (hellenisation, 0 to 100, level 1/2/3 at 25/50/75). A settlement that is not angry with you gains `0.15 × splendour × min(1, pressure)` a season. Level 1 makes it calmer (alarm falls faster). Level 2 gives it 40 muskets, level 3 30 horses, and its warriors fight 15% better per level (offence and defence). Trading closeness for safety: the friendlier a neighbour becomes, the more dangerous it is if it ever turns.

The Splendour and neighbours report (Report menu) lists splendour by colony and, for each local people, the settlements you know, their mood, the pressure your colonies put on them and how many have taken up Greek customs.

## Polis politics

Every polis has a **regime**, which backs one faction of its citizens:

| Regime | Backed by | Character |
|---|---|---|
| Oligarchy | Aristocrats | Tolerates heavy levies of the poor; research favoured |
| Timocracy | Hoplites (farmers) | Steady, tolerant of service, good newcomers |
| Democracy | Demos (artisans and thetes) | Best for trade and research; lowest tolerance for levies |
| Tyranny | none (one ruler) | Higher riot line; held by force, so unrest feeds discontent |

A regime shifts class moods each season, changes levy tolerance and the riot line, and multiplies trade credit, newcomers and research.

**Stasis (discontent)** grows each season in which the regime's faction holds less than 35% of the power (under tyranny, when unrest is high) and slowly falls otherwise. At 7 it breaks into a forced *Clash* affair.

**Affairs** are event cards with two or three options. After at least 6 quiet seasons one is raised with a 35% chance per season, weighted by the situation: Hunger, Debt, Lawgiver, Citizenship, Tyrant, Festival, Patron, Clash, Oracle. Options move class moods, grain, splendour, research, open the laws, change stasis or even the regime. If a human player does not answer within 4 seasons, the fallback option applies. Computer players answer at once with the best-scoring option.

**Reform** (Report → Polis politics) changes the regime. It needs 10 quiet seasons, costs 1 splendour, resets stasis and shifts class militancy by 1.5, towards the favoured classes and away from the opposed ones.

The Polis politics report opens by itself when an affair is waiting. Old saves lack these fields and start with the regime of their strongest faction.

### Native embassies

Once a neighbouring settlement has taken up the first level of Greek customs (hellenisation 25), is within range of one of your colonies and is not hostile, it may send envoys: the *Envoys from a neighbour* affair joins the others. The most hellenised such settlement is the one that comes. You can:

- **Receive them and exchange gifts**: their alarm falls by 20; costs a little grain; +0.5 splendour; trade a little more open.
- **Send tutors and priests home with them**: the settlement takes up 10 more points of Greek customs and you gain 1 splendour, but a more Greek neighbour fights better and arms itself (see hellenisation levels).
- **Turn them away**: alarm +10 and the hoplites are a little calmer.

Computer polises receive the envoys. A message names the settlement when envoys arrive and again when the matter is settled.

## Gift and barter

Under the Apoikia rules there is no coined money until the **Coinage** tech (Seafaring and trade, after Emporion) is learned. Until then:

- **Gold does not exist.** Whatever would have been sold for coin (sales in the mother polis, treasure) draws people to the polis instead: one point of immigration for every 8 gold of value. The status line shows no gold.
- **Goodwill replaces coin with the local peoples.** Each settlement keeps a balance of favour with each polis. Selling goods to a settlement adds their value to what it owes you; a gift adds 1.5 times its value; buying goods from a settlement spends the favour it owes you, so you can buy only up to that balance. The negotiation and haggling are unchanged, but the price is a value in favour. After Coinage the old coin trade returns.
- **Repayment in kind.** Each season a settlement owed more than 20 repays 10% of the balance as grain to your nearest colony, and 3% of any balance fades.
- **Clients.** A settlement that owes you 80 or more is a client: its alarm is calmed by 10 a season whenever it is above content, and it is never a tributary.
- **Debt.** If you owe a settlement more than 30 (negative balance), resentment adds 3 alarm every season.
- **Tribute.** A frightened settlement (no Greek customs, not hostile, not a client, more alarm from your strength than calm) can be made to pay: the *A fearful neighbour* affair. Demanding grain and hides gives grain and splendour but adds alarm and a debt; sparing them earns favour.
- **Demands.** A resentful (displeased, not yet hostile) settlement that owes you nothing makes demands when fewer than 2% of your people are under arms: *Demands at the gate*. Pay them off, send them away (more alarm) or give gifts for friendship.

The Splendour and neighbours report shows the favour owed each way and the number of clients for each people.

- **Client armies.** While you are at war (with anyone other than the client's own people), a client tribe within 10 tiles that is not hostile can be called to arms from the Army page of a colony (Client tribes, Call warriors). Half its braves leave the village, 60 warriors to each brave, and gather at the colony as an army of their own; the call costs 25 points of favour. The braves count as away from the village while the army stands. A tribal army has attack 0.9 and defence 0.8 per warrior, may be as small as 30 warriors, and takes losses like any army. When it is disbanded, or broken, the warriors who are left rejoin their village as braves (up to the village's size), and those who fell are lost to it. Computer polises send their tribal armies home when the war ends.

- **Buying land.** Land owned by a native people is paid for in goods and favour, not coin. The price (in points) is met first from the favour the owning settlement owes you, then from the warehouse of your nearest colony: goods count 8 points a unit (12 if they took working, 15 if made for trade), 25% to 50% more for what the settlement wants most, and never more than half of any store, nor food nor arms. The claim dialog says what will be given. The goods go to the settlement. After Coinage the price is in coin again.

- **Computer polises.** Each season a computer polis has a 30% chance to court the least friendly people near it (within 10 tiles, not hostile) that owes it less than 100 favour: it takes up to 10 units of its most valuable surplus goods from the nearest colony's warehouse (keeping 6 in store, never food or arms) and either gives them as a gift (favour 1.5 times their value, and some of the alarm is soothed) or trades them (favour equal to their value). At war it calls its client tribes to arms, as a human polis can. Computer polises still take land by force.

## Wording

Under the Apoikia rules the messages no longer address "Your Excellency" (the player is the **Oikist**, the founder), speak of the Crown or the New World (it is the mother polis and the colonial lands), or count plunder, treasure and reparations in gold (they are goods worth so much). The Colopedia hides the concept pages that belong to a crown: Taxes, Efficiency, Independence, Intervention Force and the Royal Expeditionary Force. Gold itself is still named where coin is really meant, after Coinage.

## A bare colony, and buildings from learning

A new colony starts with only its town hall, carpenter's house and fields.
The blacksmith, tobacconist, weaver, distiller and fur trader houses, the
chapel and the depot must be built with hammers like any other building.

Many buildings also wait on a tech (see `Tech.getUnlocks`): for example the
iron plough opens the smithy, terracing the lumber mill, standard weights the
depot, phalanx drill the stockade, written laws the church and printing
press. The schoolhouse, college and academy, docks and warehouse need no
tech, so research can always begin. The tech report's tooltips list what
each tech unlocks.

## Materials and multi-stage production

Bricks (the old "hammers") are the basic building material: the brick kiln
(old carpenter's house) fires clay into them, and clay is dug on plains,
grassland, prairie, savannah, marsh and swamp as well as in forests. Better
buildings add timber, tools and stone (quarried on hills and mountains; the
old silver). Chains now run several stages deep:

- clay -> bricks, or clay -> pottery
- ore + timber (charcoal) -> tools -> arms (with more timber for shafts)
- grapes or olives + pottery (amphorae) -> wine or oil
- wool -> textiles -> sails, which the ships need with timber and tools

`doc/apoikia/make_materials_spec.py` writes the costs and recipes into
`data/rules/apoikia/specification.xml`; edit the tables there and rerun it.
Spec extensions can now restart a building's cost list with
`<required-goods delete="true"/>`.
