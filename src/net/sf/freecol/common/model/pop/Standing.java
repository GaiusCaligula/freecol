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


/**
 * The rules of splendour and perceived threat.
 *
 * Trade makes a polis splendid, and the splendour of the polis draws the
 * local peoples near its colonies toward Greek customs.  Power makes a
 * polis look dangerous to the same neighbours.  The two pull against each
 * other: a settlement that has taken up Greek ways is friendlier, but it
 * also fights like a Greek.
 */
public final class Standing {

    /** How far a colony's presence is felt, in tiles. */
    public static final int RANGE = 10;

    /** Hellenisation points (0 to 100) at which a new level is reached. */
    public static final double[] LEVELS = { 25.0, 50.0, 75.0 };

    public static final double MAX_HELLENISATION = 100.0;

    /** The most the customs of Greece add to fighting, per level. */
    public static final double FIGHT_PER_LEVEL = 0.15;

    /** How much of its distance from the target splendour closes a season. */
    private static final double INERTIA = 0.2;

    /** The most alarm a settlement can gain, or lose, in a season. */
    public static final int MAX_FEAR = 12;
    public static final int MAX_CALM = 30;

    private Standing() {}


    /**
     * The splendour a colony shows.
     *
     * @param people The people of the colony.
     * @param strike The share of them on strike.
     * @param trade Goods bartered away this season.
     * @param monuments Levels of temples and schools in the colony.
     * @return The splendour it adds.
     */
    public static double colonySplendour(double people, double strike,
                                         double trade, int monuments) {
        final double households = people / Community.HOUSEHOLD;
        final double size = 2.0 * Math.log(1.0 + households);
        final double barter = (households <= 0) ? 0.0
            : 4.0 * Math.min(1.0, trade / (households * 0.5 + 1.0) / 20.0);
        return (size + barter + 0.5 * monuments) * (1.0 - strike);
    }

    /** @return The splendour a polis is moving toward. */
    public static double target(double colonies, int techs) {
        return colonies + 1.5 * techs;
    }

    /** @return The splendour after one more season. */
    public static double next(double splendour, double target) {
        return splendour + INERTIA * (target - splendour);
    }

    /**
     * How strongly a colony presses on a native settlement.
     *
     * @param people The people of the colony.
     * @param distance Tiles between them.
     * @return The pressure, 0 beyond the range.
     */
    public static double pressure(double people, int distance) {
        if (distance >= RANGE || people <= 0) return 0.0;
        return Math.sqrt(people / Community.HOUSEHOLD)
            * (1.0 - distance / (double)RANGE);
    }

    /**
     * How much alarm a settlement feels in a season.
     *
     * @param pressure The summed pressure of nearby colonies.
     * @param soldiers The share of the polis under arms (0 to 1).
     * @param level The Greek customs of the settlement.
     * @return A change to its alarm, which may be negative.
     */
    public static int alarm(double pressure, double soldiers, int level) {
        final double fear = pressure * (3.0 + 12.0 * soldiers);
        final double calm = 4.0 + 12.0 * level;
        return (int)Math.max(-MAX_CALM, Math.min(MAX_FEAR, Math.round(fear - calm)));
    }

    /**
     * How far a settlement moves toward Greek customs in a season.
     *
     * @param splendour The splendour of the polis.
     * @param pressure The summed pressure of nearby colonies.
     * @param hostile True if the settlement is angry with the polis.
     * @return Points to add to its hellenisation.
     */
    public static double hellenise(double splendour, double pressure,
                                   boolean hostile) {
        if (hostile) return 0.0;
        return 0.15 * splendour * Math.min(1.0, pressure);
    }

    /** @return The level of Greek customs, 0 to 3, for a hellenisation. */
    public static int level(double hellenisation) {
        int level = 0;
        for (double limit : LEVELS) {
            if (hellenisation >= limit) level++;
        }
        return level;
    }

    /** @return What multiplies the fighting of a settlement's men. */
    public static double fight(int level) {
        return 1.0 + FIGHT_PER_LEVEL * level;
    }
}
