/**
 *  Copyright (C) 2002-2024   The FreeCol Team
 *
 *  This file is part of FreeCol.
 *
 *  FreeCol is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  FreeCol is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with FreeCol.  If not, see <http://www.gnu.org/licenses/>.
 */

package net.sf.freecol.common.model.pop;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;


/**
 * The state of a polis as its assembly sees it: what decides which matters
 * are raised and how they are weighed.
 */
public final class Situation {

    /** Mean anger of each class, weighted by numbers, 0 to 10. */
    public final Map<Stratum, Double> anger = new EnumMap<>(Stratum.class);
    /** Mean awareness of each class. */
    public final Map<Stratum, Double> aware = new EnumMap<>(Stratum.class);
    /** Share of the people who go hungry, 0 to 1. */
    public double hunger;
    /** Share of the people who are newcomers (metics), 0 to 1. */
    public double strangers;
    /** Population weighted unrest, 0 to 10. */
    public double unrest;
    public double splendour;
    public double stasis;
    public int techs;
    public boolean lawsKnown;
    public Regime regime = Regime.OLIGARCHY;
    public Polis.Faction dominant = Polis.Faction.OLIGARCHS;
    /** The share of power held by the faction the regime answers to. */
    public double backing = 1.0;
    /** True if a friendly, partly hellenised neighbour could send envoys. */
    public boolean envoys;
    /** True if a frightened neighbour could be made to pay tribute. */
    public boolean tributary;
    /** True if a resentful neighbour could make demands of the polis. */
    public boolean demander;


    public double anger(Stratum s) {
        return this.anger.getOrDefault(s, 0.0);
    }

    /**
     * Take the situation of a polis.
     *
     * @param communities The settlements.
     * @param splendour Its splendour.
     * @param stasis Its pent-up discontent with its government.
     * @param regime Its government.
     * @param known The techs learned.
     * @return The {@code Situation}.
     */
    public static Situation of(Collection<Community> communities,
                               double splendour, double stasis,
                               Regime regime, Collection<Tech> known) {
        final Situation s = new Situation();
        final Polis polis = new Polis();
        double people = 0.0, hungry = 0.0, metics = 0.0;
        final Map<Stratum, Double> size = new EnumMap<>(Stratum.class);
        for (Community c : communities) {
            polis.add(c);
            people += c.getPopulation();
            for (Stratum st : Stratum.values()) {
                final PopGroup g = c.getGroup(st);
                if (g == null || g.getSize() <= 0) continue;
                size.merge(st, g.getSize(), Double::sum);
                s.anger.merge(st, g.getMilitancy() * g.getSize(), Double::sum);
                s.aware.merge(st, g.getConsciousness() * g.getSize(),
                              Double::sum);
                hungry += (1.0 - g.getFoodMet()) * g.getSize();
                if (st == Stratum.METICS) metics += g.getSize();
            }
        }
        for (Stratum st : Stratum.values()) {
            final double n = size.getOrDefault(st, 0.0);
            s.anger.put(st, (n <= 0) ? 0.0 : s.anger.getOrDefault(st, 0.0) / n);
            s.aware.put(st, (n <= 0) ? 0.0 : s.aware.getOrDefault(st, 0.0) / n);
        }
        s.hunger = (people <= 0) ? 0.0 : hungry / people;
        s.strangers = (people <= 0) ? 0.0 : metics / people;
        s.unrest = polis.getUnrest();
        s.splendour = splendour;
        s.stasis = stasis;
        s.regime = regime;
        s.techs = known.size();
        s.lawsKnown = known.contains(Tech.WRITTEN_LAWS);
        if (people > 0) {
            s.dominant = polis.getDominantFaction();
            final Double mine = (regime.getBacker() == null) ? null
                : polis.getPower().get(regime.getBacker());
            s.backing = (mine == null) ? 0.5 : mine;
        }
        return s;
    }

    /**
     * How much the people of a polis want its government changed: the
     * pent-up discontent grows when the faction it answers to holds
     * little power, and with great unrest under a tyrant, and drains away
     * when things are well.
     *
     * @return The change in stasis for a season.
     */
    public double stasisChange() {
        if (this.regime == Regime.TYRANNY) {
            return Math.max(-0.5, 0.5 * (this.unrest - 3.0));
        }
        return (this.backing < STASIS_LINE)
            ? 10.0 * (STASIS_LINE - this.backing) : -0.5;
    }

    /** Below this share of power a regime is felt to be illegitimate. */
    public static final double STASIS_LINE = 0.35;

    /** Seasons a matter waits before the assembly settles it itself. */
    public static final int PATIENCE = 4;

    /** Seasons that must pass between changes of government. */
    public static final int REFORM_QUIET = 10;

    /** At this stasis the assembly splits. */
    public static final double STASIS_BREAK = 7.0;
}
