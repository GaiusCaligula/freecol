# Population model

Population groups replace FreeCol's individual colonists, along the lines
of Victoria 2. In an Apoikia game the groups do all of a settlement's
producing. Nobody is assigned to a job: the groups work by themselves and
the player steers them. The colony screen shows the groups, the government's
orders and the public works in place of FreeCol's buildings and tiles.
Colonist units in residence are shown as settlers, to be dragged in or out.
**The groups do not yet affect combat.** The model lives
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
   where artisans make what is shortest. Levied men and strikers do not work.
2. Tax: the state takes its share of that work for the warehouse.
3. Barter: surplus goods for missing ones, the rest for grain.
4. Consumption, in order of rank.
5. Mood: hunger, missing comforts, landlessness, newcomers, slavery, taxes.
6. Numbers: births, famine, movement between groups, immigration, flight
   of slaves.

Above militancy 4 a growing share of a group stops working, though they
still grow some food for themselves. A polis-wide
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

## In the game, for now

- Each colonist unit that joins a settlement brings a household of 100
  people, and takes 100 away on leaving. The units themselves no longer
  work or eat.
- The surrounding land sets how many can farm and which raw goods there are.
- The groups keep their own stores, separate from the colony's warehouse.
- Grain stays with the groups; the warehouse receives no food.
- Nothing creates slaves or raises levies yet.
- Computer players leave their orders at the defaults.

## Known weaknesses

- Food is rarely short, so spring and autumn campaigns come out almost the
  same.
- No revolt, civil strife or events yet, and no perceived threat or
  splendour.

## Stages

1. Model and tests (done).
2. Settlements hold groups and save them; the model runs each turn (done).
3. Groups take over production from colonist units (done).
4. New colony screen (done).
5. Hoplite levies replace soldier units in combat.
6. Computer players, events and polis-wide politics.
