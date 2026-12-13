# Population model

The aim is for population groups to replace FreeCol's individual colonists.
In an Apoikia game each settlement now has groups that are saved, update
every turn, warn of strikes and can be viewed with the **Population** button
on the colony screen. **They do not yet affect production or combat.** The
model lives in `net.sf.freecol.common.model.pop` and can also run alone:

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

1. Work: grain (autumn is the main harvest), raw goods, then workshops.
   Levied men and strikers do not work.
2. Barter: surplus goods for missing ones, the rest for grain.
3. Consumption, in order of rank.
4. Mood: hunger, missing comforts, landlessness, newcomers, slavery.
5. Numbers: births, famine, movement between groups, immigration, flight
   of slaves.

Above militancy 4 a growing share of a group stops working. A polis-wide
view weighs citizens into oligarchs, hoplites and demos, and gives an
overall war support.

All figures are first guesses for tuning, not historical estimates.

## In the game, for now

- Each colonist unit that joins a settlement brings a household of 100
  people, and takes 100 away on leaving.
- The surrounding land sets how many can farm and which raw goods there are.
- The groups keep their own stores, separate from the colony's warehouse.
- Trade is a fixed, moderate openness that the player cannot yet change.
- Nothing creates slaves or raises levies yet.
- Games saved before this change do not gain groups.

## Known weaknesses

- Food is rarely short, so spring and autumn campaigns come out almost the
  same.
- No revolt, civil strife or events yet, and no perceived threat or
  splendour.

## Stages

1. Model and tests (done).
2. Settlements hold groups and save them; the model runs each turn (done).
3. Groups take over production from colonist units.
4. New colony screen.
5. Hoplite levies replace soldier units in combat.
6. Computer players, events and polis-wide politics.
