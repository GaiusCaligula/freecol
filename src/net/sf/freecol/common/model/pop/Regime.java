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

import static net.sf.freecol.common.model.pop.Stratum.*;


/**
 * How a polis is governed.  Each form of government has a faction it
 * answers to, which is calmer under it, and others that chafe.
 */
public enum Regime {

    /** The few: landed aristocrats. */
    OLIGARCHY(Polis.Faction.OLIGARCHS),
    /** The hoplites, who can afford their own armour. */
    TIMOCRACY(Polis.Faction.HOPLITES),
    /** The many: artisans and the poor vote in the assembly. */
    DEMOCRACY(Polis.Faction.DEMOS),
    /** One man, backed by his guards. */
    TYRANNY(null);

    private final Polis.Faction backer;

    Regime(Polis.Faction backer) {
        this.backer = backer;
    }

    /** @return The faction this regime answers to, or null. */
    public Polis.Faction getBacker() {
        return this.backer;
    }

    /** @return The regime that answers to a faction. */
    public static Regime of(Polis.Faction faction) {
        for (Regime r : values()) {
            if (r.backer == faction) return r;
        }
        return TYRANNY;
    }

    public String getNameKey() {
        return "model.regime." + name().toLowerCase() + ".name";
    }

    /**
     * How the regime moves the anger of a class each season.
     *
     * @param s The {@code Stratum}.
     * @return A change in militancy, negative where the class is content.
     */
    public double mood(Stratum s) {
        switch (this) {
        case OLIGARCHY:
            return (s == ARISTOCRATS) ? -0.15
                : (s == THETES) ? 0.1
                : (s == ARTISANS || s == METICS) ? 0.05 : 0.0;
        case TIMOCRACY:
            return (s == FARMERS) ? -0.15
                : (s == ARISTOCRATS || s == THETES) ? 0.05 : 0.0;
        case DEMOCRACY:
            return (s == THETES || s == ARTISANS) ? -0.15
                : (s == METICS) ? -0.1
                : (s == ARISTOCRATS) ? 0.15 : 0.0;
        default: // TYRANNY: order, of a kind
            return (s == ARISTOCRATS) ? 0.1 : (s == SLAVES) ? 0.0 : -0.05;
        }
    }

    /** @return What is added to the share of a class that will serve. */
    public double tolerance() {
        switch (this) {
        case TIMOCRACY: return 0.05;
        case DEMOCRACY: return -0.05;
        case TYRANNY: return 0.10;
        default: return 0.0;
        }
    }

    /** @return What is added to the level of anger at which riots start. */
    public double riotLine() {
        return (this == TYRANNY) ? 1.0 : 0.0;
    }

    /** @return A multiplier for goods bartered away. */
    public double trade() {
        return (this == OLIGARCHY) ? 1.10 : (this == TYRANNY) ? 0.90 : 1.0;
    }

    /** @return A multiplier for newcomers. */
    public double newcomers() {
        return (this == DEMOCRACY) ? 1.20 : (this == TYRANNY) ? 0.90 : 1.0;
    }

    /** @return A multiplier for research points. */
    public double research() {
        return (this == DEMOCRACY) ? 1.10 : (this == TYRANNY) ? 0.90 : 1.0;
    }

    /** @return The regime named, or oligarchy. */
    public static Regime parse(String name) {
        try {
            return (name == null) ? OLIGARCHY : valueOf(name);
        } catch (IllegalArgumentException iae) {
            return OLIGARCHY;
        }
    }
}
