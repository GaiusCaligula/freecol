/**
 *  Copyright (C) 2026  The Apoikia authors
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

import static net.sf.freecol.common.model.pop.Stratum.*;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Politics across all the settlements of a polis.  Each settlement has its
 * own unrest; their combined citizens decide who holds sway.
 */
public class Polis {

    public enum Faction { OLIGARCHS, HOPLITES, DEMOS }

    private final List<Community> communities = new ArrayList<>();

    public void add(Community c) {
        this.communities.add(c);
    }

    public List<Community> getCommunities() {
        return this.communities;
    }

    /** @return Each faction's share of political power, summing to 1. */
    public Map<Faction, Double> getPower() {
        final Map<Faction, Double> power = new EnumMap<>(Faction.class);
        for (Faction f : Faction.values()) power.put(f, 0.0);
        double total = 0.0;
        for (Community c : this.communities) {
            for (Stratum s : Stratum.values()) {
                if (!s.isCitizen()) continue;
                final PopGroup g = c.getGroup(s);
                // The politically aware count for more.
                final double w = g.getSize() * s.getPoliticalWeight()
                    * (1.0 + g.getConsciousness() / 5.0);
                final Faction f = (s == ARISTOCRATS) ? Faction.OLIGARCHS
                    : (s == FARMERS) ? Faction.HOPLITES : Faction.DEMOS;
                power.merge(f, w, Double::sum);
                total += w;
            }
        }
        if (total > 0) {
            final double t = total;
            power.replaceAll((f, v) -> v / t);
        }
        return power;
    }

    public Faction getDominantFaction() {
        return getPower().entrySet().stream()
            .max(Map.Entry.comparingByValue()).get().getKey();
    }

    /** @return Population-weighted unrest, 0 to 10. */
    public double getUnrest() {
        double people = 0.0, sum = 0.0;
        for (Community c : this.communities) {
            people += c.getPopulation();
            sum += c.getUnrest() * c.getPopulation();
        }
        return (people <= 0) ? 0.0 : sum / people;
    }

    /** @return The citizens' appetite for war, 0 to 1. */
    public double getWarSupport() {
        double people = 0.0, sum = 0.0, levied = 0.0;
        for (Community c : this.communities) {
            for (Stratum s : Stratum.values()) {
                if (!s.isCitizen()) continue;
                final PopGroup g = c.getGroup(s);
                people += g.getSize();
                sum += g.getMilitancy() * g.getSize();
            }
            levied += c.getLevy();
        }
        if (people <= 0) return 0.0;
        return Math.max(0.0, Math.min(1.0,
            0.8 - sum / people / 10.0 - 3.0 * levied / people));
    }
}
