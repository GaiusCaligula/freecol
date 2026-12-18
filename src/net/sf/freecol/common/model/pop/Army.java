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

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.XMLStreamWriter;

/**
 * Men called up from one settlement, by the class they came from.
 */
public class Army {

    public static final String TAG = "levy";
    private static final String MEN_TAG = "levyMen";

    /** Fighting worth of a tribal warrior, attack and defence. */
    public static final double WARRIOR_ATTACK = 0.9;
    public static final double WARRIOR_DEFENCE = 0.8;
    /** Warriors a brave of a tribe stands for. */
    public static final double WARRIORS_PER_BRAVE = 60.0;
    /** The fewest warriors that make an army. */
    public static final double MINIMUM_WARRIORS = 30.0;

    /** The fewest men that make an army. */
    public static final double MINIMUM = 100.0;

    /** Men for each point of combat strength. */
    private static final double MEN_PER_POINT = 125.0;

    private final String homeId;
    private final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
    /** Warriors of a client tribe, whose settlement is the home. */
    private double warriors = 0.0;
    /** The braves that left the settlement to make them. */
    private int braves = 0;


    public Army(String homeId, Map<Stratum, Double> men) {
        this.homeId = homeId;
        men.forEach((s, n) -> {
                if (n > 0) this.men.put(s, n);
            });
    }

    /**
     * An army of warriors lent by a client tribe.
     *
     * @param settlementId The tribal settlement they came from.
     * @param braves The braves who left it.
     * @param warriors The warriors they stand for.
     * @return The {@code Army}.
     */
    public static Army tribal(String settlementId, int braves, double warriors) {
        final Army army = new Army(settlementId, new EnumMap<>(Stratum.class));
        army.braves = braves;
        army.warriors = warriors;
        return army;
    }

    /** @return True if the men are warriors of a tribe. */
    public boolean isTribal() {
        return this.braves > 0;
    }

    public double getWarriors() { return this.warriors; }

    /** @return The braves that left their settlement for this army. */
    public int getBraves() { return this.braves; }

    /** @return The fewest men that keep this army in the field. */
    public double minimum() {
        return isTribal() ? MINIMUM_WARRIORS : MINIMUM;
    }

    /** @return The identifier of the settlement the men come from. */
    public String getHomeId() {
        return this.homeId;
    }

    public Map<Stratum, Double> getMen() {
        return Collections.unmodifiableMap(this.men);
    }

    public double getSize() {
        return this.warriors + this.men.values().stream()
            .mapToDouble(Double::doubleValue).sum();
    }

    public double getOffence() {
        return offenceOf(this.men)
            + this.warriors * WARRIOR_ATTACK / MEN_PER_POINT;
    }

    public double getDefence() {
        return defenceOf(this.men)
            + this.warriors * WARRIOR_DEFENCE / MEN_PER_POINT;
    }

    public static double offenceOf(Map<Stratum, Double> men) {
        return men.entrySet().stream()
            .mapToDouble(e -> e.getValue() * e.getKey().getAttack()).sum()
            / MEN_PER_POINT;
    }

    public static double defenceOf(Map<Stratum, Double> men) {
        return men.entrySet().stream()
            .mapToDouble(e -> e.getValue() * e.getKey().getDefence()).sum()
            / MEN_PER_POINT;
    }

    /**
     * Lose a share of the army.  The poorly protected die more often.
     *
     * @param share The share of all the men who fall.
     * @return The dead by stratum.
     */
    public Map<Stratum, Double> takeLosses(double share) {
        final Map<Stratum, Double> dead = new EnumMap<>(Stratum.class);
        final double fraction = Math.max(0.0, Math.min(1.0, share));
        this.warriors *= 1.0 - fraction;
        final double total = fraction * getSize();
        double weight = 0.0;
        for (Map.Entry<Stratum, Double> e : this.men.entrySet()) {
            weight += e.getValue() / e.getKey().getDefence();
        }
        if (weight <= 0) return dead;
        for (Map.Entry<Stratum, Double> e : this.men.entrySet()) {
            final double n = Math.min(e.getValue(), total
                * e.getValue() / e.getKey().getDefence() / weight);
            dead.put(e.getKey(), n);
            e.setValue(e.getValue() - n);
        }
        return dead;
    }

    public void toXML(XMLStreamWriter xw) throws XMLStreamException {
        xw.writeStartElement(TAG);
        xw.writeAttribute("home", this.homeId);
        if (this.braves > 0) {
            xw.writeAttribute("braves", String.valueOf(this.braves));
            xw.writeAttribute("warriors", String.valueOf(this.warriors));
        }
        for (Map.Entry<Stratum, Double> e : this.men.entrySet()) {
            xw.writeStartElement(MEN_TAG);
            xw.writeAttribute("stratum", e.getKey().name());
            xw.writeAttribute("number", String.valueOf(e.getValue()));
            xw.writeEndElement();
        }
        xw.writeEndElement();
    }

    /** Read from a reader positioned on the start of a levy. */
    public static Army fromXML(XMLStreamReader xr) throws XMLStreamException {
        final String home = xr.getAttributeValue(null, "home");
        final String braves = xr.getAttributeValue(null, "braves");
        final String warriors = xr.getAttributeValue(null, "warriors");
        final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        while (xr.nextTag() == XMLStreamReader.START_ELEMENT) {
            men.put(Stratum.valueOf(xr.getAttributeValue(null, "stratum")),
                Double.parseDouble(xr.getAttributeValue(null, "number")));
            xr.nextTag();
        }
        if (braves != null) {
            return tribal(home, Integer.parseInt(braves),
                          Double.parseDouble(warriors));
        }
        return new Army(home, men);
    }
}
