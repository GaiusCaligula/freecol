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

/** The members of one stratum in one settlement. */
public class PopGroup {

    public static final double MAX_MOOD = 10.0;

    /** Militancy above which members begin to withhold their work. */
    public static final double STRIKE_THRESHOLD = 4.0;

    private final Stratum stratum;
    /** Number of people, fractional so that slow growth accumulates. */
    private double size;
    private double militancy = 1.0;
    private double consciousness = 1.0;
    /** Share of food and of comforts received last season, 0 to 1. */
    private double foodMet = 1.0;
    private double comfortMet = 0.5;

    PopGroup(Stratum stratum) {
        this.stratum = stratum;
    }

    public Stratum getStratum() { return this.stratum; }
    public double getSize() { return this.size; }
    public double getMilitancy() { return this.militancy; }
    public double getConsciousness() { return this.consciousness; }
    public double getFoodMet() { return this.foodMet; }
    public double getComfortMet() { return this.comfortMet; }

    /** @return The share of this group refusing to work, 0 to 1. */
    public double getStrikeShare() {
        return Math.max(0.0, (this.militancy - STRIKE_THRESHOLD)
            / (MAX_MOOD - STRIKE_THRESHOLD));
    }

    /**
     * Add people, blending their mood with that of the existing members.
     */
    void add(double people, double theirMilitancy, double theirConsciousness) {
        if (people <= 0) return;
        final double total = this.size + people;
        this.militancy = (this.militancy * this.size
            + theirMilitancy * people) / total;
        this.consciousness = (this.consciousness * this.size
            + theirConsciousness * people) / total;
        this.size = total;
    }

    /** @return The number actually removed. */
    double remove(double people) {
        final double n = Math.max(0.0, Math.min(people, this.size));
        this.size -= n;
        return n;
    }

    /** Restore a saved group. */
    void restore(double size, double militancy, double consciousness,
                 double foodMet, double comfortMet) {
        this.size = size;
        this.militancy = militancy;
        this.consciousness = consciousness;
        this.foodMet = foodMet;
        this.comfortMet = comfortMet;
    }

    void setNeeds(double food, double comfort) {
        this.foodMet = food;
        this.comfortMet = comfort;
    }

    public void changeMilitancy(double d) {
        this.militancy = clamp(this.militancy + d);
    }

    public void changeConsciousness(double d) {
        this.consciousness = clamp(this.consciousness + d);
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(MAX_MOOD, v));
    }
}
