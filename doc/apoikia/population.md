# Population model

The aim is for population groups to replace FreeCol's individual colonists.
**The game does not use this model yet.** It lives in
`net.sf.freecol.common.model.pop` and can be run on its own:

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

## Known weaknesses

- Food is rarely short, so spring and autumn campaigns come out almost the
  same.
- Slaves who receive their textiles are entirely content.
- No revolt, civil strife or events yet, and no perceived threat or
  splendour.

## Stages

1. Model and tests (done).
2. Settlements hold groups and save them; the model runs each turn.
3. Groups take over production from colonist units.
4. New colony screen.
5. Hoplite levies replace soldier units in combat.
6. Computer players, events and polis-wide politics.
