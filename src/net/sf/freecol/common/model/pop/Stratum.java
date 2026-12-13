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

import static net.sf.freecol.common.model.pop.Good.*;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * The social strata of a polis.  Declared in the order in which they are
 * served when goods run short.
 */
public enum Stratum {
    // citizen, hoplite, political weight, comforts per 100 people a season
    ARISTOCRATS(true, true, 5.0, needs(0.5, 0.5, 0.5, 0.5)),
    ARTISANS(true, false, 2.0, needs(0.2, 0.2, 0.2, 0.0)),
    FARMERS(true, true, 3.0, needs(0.0, 0.2, 0.2, 0.1)),
    METICS(false, false, 0.0, needs(0.0, 0.2, 0.2, 0.0)),
    THETES(true, false, 1.0, needs(0.1, 0.0, 0.1, 0.0)),
    HELLENISED(false, false, 0.0, needs(0.2, 0.0, 0.0, 0.1)),
    SLAVES(false, false, 0.0, needs(0.0, 0.0, 0.05, 0.0));

    private final boolean citizen;
    private final boolean hoplite;
    private final double politicalWeight;
    private final Map<Good, Double> comforts;

    Stratum(boolean citizen, boolean hoplite, double politicalWeight,
            Map<Good, Double> comforts) {
        this.citizen = citizen;
        this.hoplite = hoplite;
        this.politicalWeight = politicalWeight;
        this.comforts = comforts;
    }

    private static Map<Good, Double> needs(double wine, double oil,
                                           double textiles, double pottery) {
        Map<Good, Double> m = new EnumMap<>(Good.class);
        if (wine > 0) m.put(WINE, wine);
        if (oil > 0) m.put(OIL, oil);
        if (textiles > 0) m.put(TEXTILES, textiles);
        if (pottery > 0) m.put(POTTERY, pottery);
        return Collections.unmodifiableMap(m);
    }

    public boolean isCitizen() {
        return this.citizen;
    }

    /** @return True if members can afford arms and serve as hoplites. */
    public boolean isHoplite() {
        return this.hoplite;
    }

    public double getPoliticalWeight() {
        return this.politicalWeight;
    }

    public Map<Good, Double> getComforts() {
        return this.comforts;
    }
}
