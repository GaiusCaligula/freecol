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

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.XMLStreamWriter;

/**
 * The population and stores of one settlement.  Call {@link #step} once a
 * season.  The model is deterministic: the same orders give the same result.
 */
public class Community {

    public enum Season { SPRING, AUTUMN }

    // Rates are per 100 people per season.
    private static final double FOOD_EATEN = 1.0;
    private static final double SPRING_YIELD = 0.8;
    private static final double AUTUMN_YIELD = 2.6;
    private static final double RAW_YIELD = 6.0;
    private static final double CRAFT_YIELD = 4.0;
    private static final double GRAIN_PER_EXPORT = 1.0;
    /** Goods received for each unit of goods sent abroad. */
    private static final double BARTER_RATE = 0.8;
    private static final double SPOILAGE = 0.05;

    private final Map<Stratum, PopGroup> groups = new EnumMap<>(Stratum.class);
    private final Map<Good, Double> stores = new EnumMap<>(Good.class);
    private final Map<Good, Double> shortfall = new EnumMap<>(Good.class);

    /** How well the land suits each raw good; the shares sum to 1. */
    private final Map<Good, Double> resources = new EnumMap<>(Good.class);
    /** How many people the farmland can employ. */
    private double farmLand;
    /** How open the settlement is to trade, 0 (closed) to 1. */
    private double openness = 0.5;
    /** Men away under arms, by the class they came from. */
    private final Map<Stratum, Double> levy = new EnumMap<>(Stratum.class);
    private double tradeVolume = 0.0;
    /** The colonist units already counted into the population. */
    /** Raw goods grown and finished goods made this season. */
    private final Map<Good, Double> season = new EnumMap<>(Good.class);
    private final Set<String> colonists = new LinkedHashSet<>();

    /** People brought by each colonist unit. */
    public static final double HOUSEHOLD = 500.0;

    /** The classes that are taxed separately. */
    public enum Tier { RICH, MIDDLE, POOR }

    /** The tax rate that neither angers nor soothes. */
    public static final double FAIR_TAX = 0.15;

    /** Warehouse units for each unit of goods taken in tax. */
    private static final double WAREHOUSE_SCALE = 10.0 * 100 / HOUSEHOLD;

    /** Public works are reckoned per household, however big it is. */
    private static final double PER_HEAD = 100 / HOUSEHOLD;

    /** Share by which a well fed group grows each season. */
    private static final double BIRTH_RATE = 0.007;

    /** People for each place on the land at which a city stops growing. */
    private static final double CROWDED = 1.3;

    /** Militancy above which a group turns from refusing work to rioting. */
    public static final double RIOT_THRESHOLD = 6.0;

    /** What a season of rioting did, for the server to carry out. */
    public static final class Riot {
        /** The group whose anger is greatest. */
        public final Stratum leaders;
        /** The share of the city in the streets, 0 to 1. */
        public final double intensity;
        /** The dead among the rioters. */
        public final double rioters;
        /** The dead among everyone else. */
        public final double others;
        /** The share of the riot the garrison put down, 0 to 1. */
        public final double suppressed;
        /** The garrison's dead. */
        public final double garrisonDead;

        Riot(Stratum leaders, double intensity, double rioters,
             double others, double suppressed, double garrisonDead) {
            this.leaders = leaders;
            this.intensity = intensity;
            this.rioters = rioters;
            this.others = others;
            this.suppressed = suppressed;
            this.garrisonDead = garrisonDead;
        }
    }

    /** What the owner has learned, set by the server before each season. */
    private Set<Tech> techs = EnumSet.noneOf(Tech.class);
    /** The level of the best academy, not saved. */
    private int academy = 0;

    /** How splendid the polis looks, which draws newcomers. */
    private double splendour = 0.0;

    /** How the polis is governed. */
    private Regime regime = Regime.OLIGARCHY;

    /** Research points that each level of academy makes in a season. */
    private static final double[] RESEARCH = { 0.0, 2.0, 4.0, 8.0 };

    /** Levied men standing in the city, by class, not saved. */
    private final Map<Stratum, Double> garrison = new EnumMap<>(Stratum.class);

    /** The last season's riot, not saved. */
    private Riot riot = null;

    private final Map<Tier, Double> taxes = new EnumMap<>(Tier.class);
    /** The stratum the government encourages, or null. */
    private Stratum focus = null;
    /** Extra output from improved workshops, for each finished good. */
    private final Map<Good, Double> workshops = new EnumMap<>(Good.class);
    private boolean hasOre = false;
    /** What reached the warehouse this season, by goods type identifier. */
    private final Map<String, Double> output = new TreeMap<>();

    public static final String TAG = "community";
    private static final String GROUP_TAG = "popGroup";
    private static final String STORE_TAG = "popStore";
    private static final String COLONIST_TAG = "popColonist";
    private static final String OUTPUT_TAG = "popOutput";

    public Community(double farmLand) {
        this.farmLand = farmLand;
        for (Stratum s : Stratum.values()) groups.put(s, new PopGroup(s));
        setResources(0.25, 0.25, 0.25, 0.25);
        for (Tier t : Tier.values()) this.taxes.put(t, FAIR_TAX);
    }

    public double getTax(Tier t) { return this.taxes.get(t); }

    public void setTax(Tier t, double rate) {
        this.taxes.put(t, Math.max(0.0, Math.min(0.5, rate)));
    }

    public Stratum getFocus() { return this.focus; }

    public void setFocus(Stratum focus) { this.focus = focus; }

    public void setWorkshop(Good finished, double bonus) {
        this.workshops.put(finished, Math.max(0.0, bonus));
    }

    public void setOre(boolean hasOre) { this.hasOre = hasOre; }

    /** @return The warehouse goods of the last season, by identifier. */
    public Map<String, Double> getOutput() {
        return Collections.unmodifiableMap(this.output);
    }

    public static Tier tierOf(Stratum s) {
        switch (s) {
        case ARISTOCRATS: return Tier.RICH;
        case FARMERS: case ARTISANS: case METICS: return Tier.MIDDLE;
        default: return Tier.POOR;
        }
    }

    /** @return The share of produce taken, weighted by wealth. */
    public double getTaxShare() {
        double weight = 0.0, sum = 0.0;
        for (PopGroup g : groups.values()) {
            final Tier t = tierOf(g.getStratum());
            final double w = g.getSize()
                * ((t == Tier.RICH) ? 6.0 : (t == Tier.MIDDLE) ? 2.0 : 1.0);
            weight += w;
            sum += w * getTax(t);
        }
        return (weight <= 0) ? 0.0 : sum / weight;
    }

    /** Set how the land divides between the four raw goods. */
    public void setResources(double grapes, double olives, double wool,
                             double clay) {
        final double total = grapes + olives + wool + clay;
        if (total <= 0) return;
        this.resources.put(Good.GRAPES, grapes / total);
        this.resources.put(Good.OLIVES, olives / total);
        this.resources.put(Good.WOOL, wool / total);
        this.resources.put(Good.CLAY, clay / total);
    }

    public PopGroup getGroup(Stratum s) { return this.groups.get(s); }
    public double getStore(Good g) { return this.stores.getOrDefault(g, 0.0); }
    public double getFarmLand() { return this.farmLand; }
    public double getOpenness() { return this.openness; }
    public double getTradeVolume() { return this.tradeVolume; }

    public void setTechs(Collection<Tech> known) {
        this.techs = EnumSet.noneOf(Tech.class);
        this.techs.addAll(known);
    }

    /** @return The level of the best school in a colony, 0 for none. */
    public static int academyLevel(net.sf.freecol.common.model.Colony colony) {
        int level = 0;
        for (net.sf.freecol.common.model.Building b : colony.getBuildings()) {
            final String id = b.getType().getId();
            level = Math.max(level,
                "model.building.university".equals(id) ? 3
                : "model.building.college".equals(id) ? 2
                : "model.building.schoolhouse".equals(id) ? 1 : 0);
        }
        return level;
    }

    public void setRegime(Regime regime) {
        this.regime = regime;
    }

    public void setSplendour(double splendour) {
        this.splendour = splendour;
    }

    public void setAcademy(int level) {
        this.academy = Math.max(0, Math.min(RESEARCH.length - 1, level));
    }

    /** @return What a tech adds to something, in this city. */
    private double tech(Tech.Effect effect) {
        return Tech.bonus(this.techs, effect);
    }

    /** @return The share of a class that will serve without resentment. */
    public double getTolerated(Stratum s) {
        return s.getToleratedService() + tech(Tech.Effect.TOLERANCE)
            + this.regime.tolerance();
    }

    /**
     * The learning made this season: the academy's work, helped by the
     * educated and hindered by unrest.
     *
     * @return The research points.
     */
    public double getResearch() {
        final double lettered = getGroup(ARISTOCRATS).getSize()
            + getGroup(ARTISANS).getSize() + 0.5 * getGroup(METICS).getSize();
        return RESEARCH[this.academy] * Math.sqrt(lettered / 500.0)
            * (1.0 - getStrikeShare()) * this.regime.research();
    }

    /** Say what men under arms are in the city to keep order. */
    public void setGarrison(Map<Stratum, Double> men) {
        this.garrison.clear();
        this.garrison.putAll(men);
    }

    public double getGarrison() {
        return this.garrison.values().stream()
            .mapToDouble(Double::doubleValue).sum();
    }

    /** Anger a group, as an event or a policy might. */
    public void agitate(Stratum s, double amount) {
        getGroup(s).changeMilitancy(amount);
    }

    /** @return What rioting there was last season, or null. */
    public Riot getRiot() { return this.riot; }
    public double getLevy() {
        return this.levy.values().stream().mapToDouble(Double::doubleValue).sum();
    }

    public double getLevy(Stratum s) { return this.levy.getOrDefault(s, 0.0); }

    public void setOpenness(double openness) {
        this.openness = Math.max(0.0, Math.min(1.0, openness));
    }

    public void addPeople(Stratum s, double people) {
        final PopGroup g = getGroup(s);
        g.add(people, (s == SLAVES) ? 3.0 : 1.0, 1.0);
    }

    public void addStore(Good good, double amount) {
        this.stores.put(good, Math.max(0.0, getStore(good) + amount));
    }

    public double getPopulation() {
        return groups.values().stream().mapToDouble(PopGroup::getSize).sum();
    }

    public double getCitizens() {
        return groups.values().stream()
            .filter(g -> g.getStratum().isCitizen())
            .mapToDouble(PopGroup::getSize).sum();
    }

    /** @return Militancy averaged over all people, 0 to 10. */
    public double getUnrest() {
        final double pop = getPopulation();
        return (pop <= 0) ? 0.0 : groups.values().stream()
            .mapToDouble(g -> g.getMilitancy() * g.getSize()).sum() / pop;
    }

    /** @return The share of the workforce refusing to work. */
    public double getStrikeShare() {
        final double pop = getPopulation();
        return (pop <= 0) ? 0.0 : groups.values().stream()
            .mapToDouble(g -> g.getStrikeShare() * g.getSize()).sum() / pop;
    }

    // Colonists, while the game still has individual colonist units

    /**
     * Note a colonist unit and bring its household in if it is new.
     *
     * @param id The unit identifier.
     * @param kind The stratum of the whole household, or null for a
     *     household of settlers of mixed rank.
     */
    public void addColonist(String id, Stratum kind) {
        if (!this.colonists.add(id)) return;
        if (kind != null) {
            addPeople(kind, HOUSEHOLD);
        } else {
            addPeople(ARISTOCRATS, 0.05 * HOUSEHOLD);
            addPeople(FARMERS, 0.55 * HOUSEHOLD);
            addPeople(THETES, 0.25 * HOUSEHOLD);
            addPeople(ARTISANS, 0.15 * HOUSEHOLD);
        }
    }

    /** Take away the households of colonists no longer present. */
    public void retainColonists(Collection<String> present) {
        final Set<String> gone = new HashSet<>(this.colonists);
        gone.removeAll(present);
        if (gone.isEmpty()) return;
        this.colonists.removeAll(gone);
        final double pop = getPopulation();
        if (pop <= 0) return;
        final double leaving = Math.min(pop, gone.size() * HOUSEHOLD);
        for (PopGroup g : groups.values()) {
            g.remove(g.getSize() * leaving / pop);
        }
    }

    // Saving

    public void toXML(XMLStreamWriter xw) throws XMLStreamException {
        xw.writeStartElement(TAG);
        xw.writeAttribute("farmLand", String.valueOf(this.farmLand));
        xw.writeAttribute("openness", String.valueOf(this.openness));
        for (Map.Entry<Stratum, Double> e : this.levy.entrySet()) {
            xw.writeAttribute("levy" + e.getKey().name(),
                              String.valueOf(e.getValue()));
        }
        xw.writeAttribute("trade", String.valueOf(this.tradeVolume));
        for (Tier t : Tier.values()) {
            xw.writeAttribute("tax" + t.name(), String.valueOf(getTax(t)));
        }
        if (this.focus != null) {
            xw.writeAttribute("focus", this.focus.name());
        }
        for (Good raw : this.resources.keySet()) {
            xw.writeAttribute("land" + raw.name(),
                              String.valueOf(this.resources.get(raw)));
        }
        for (PopGroup g : this.groups.values()) {
            xw.writeStartElement(GROUP_TAG);
            xw.writeAttribute("stratum", g.getStratum().name());
            xw.writeAttribute("size", String.valueOf(g.getSize()));
            xw.writeAttribute("militancy", String.valueOf(g.getMilitancy()));
            xw.writeAttribute("consciousness",
                              String.valueOf(g.getConsciousness()));
            xw.writeAttribute("foodMet", String.valueOf(g.getFoodMet()));
            xw.writeAttribute("comfortMet", String.valueOf(g.getComfortMet()));
            xw.writeEndElement();
        }
        for (Map.Entry<Good, Double> e : this.stores.entrySet()) {
            xw.writeStartElement(STORE_TAG);
            xw.writeAttribute("good", e.getKey().name());
            xw.writeAttribute("amount", String.valueOf(e.getValue()));
            xw.writeEndElement();
        }
        for (Map.Entry<String, Double> e : this.output.entrySet()) {
            xw.writeStartElement(OUTPUT_TAG);
            xw.writeAttribute("good", e.getKey());
            xw.writeAttribute("amount", String.valueOf(e.getValue()));
            xw.writeEndElement();
        }
        for (String id : this.colonists) {
            xw.writeStartElement(COLONIST_TAG);
            xw.writeAttribute("unit", id);
            xw.writeEndElement();
        }
        xw.writeEndElement();
    }

    /** Read from a reader positioned on the start of a community. */
    public static Community fromXML(XMLStreamReader xr)
        throws XMLStreamException {
        final Community c = new Community(number(xr, "farmLand"));
        c.openness = number(xr, "openness");
        for (Stratum s : Stratum.values()) {
            final double n = number(xr, "levy" + s.name());
            if (n > 0) c.levy.put(s, n);
        }
        c.tradeVolume = number(xr, "trade");
        for (Tier t : Tier.values()) {
            if (xr.getAttributeValue(null, "tax" + t.name()) != null) {
                c.taxes.put(t, number(xr, "tax" + t.name()));
            }
        }
        final String focused = xr.getAttributeValue(null, "focus");
        if (focused != null) c.focus = Stratum.valueOf(focused);
        for (Good raw : c.resources.keySet()) {
            c.resources.put(raw, number(xr, "land" + raw.name()));
        }
        // Every child element is empty, and so is read in two steps.
        while (xr.nextTag() == XMLStreamReader.START_ELEMENT) {
            final String tag = xr.getLocalName();
            if (GROUP_TAG.equals(tag)) {
                c.getGroup(Stratum.valueOf(xr.getAttributeValue(null, "stratum")))
                    .restore(number(xr, "size"), number(xr, "militancy"),
                             number(xr, "consciousness"),
                             number(xr, "foodMet"), number(xr, "comfortMet"));
            } else if (STORE_TAG.equals(tag)) {
                c.stores.put(Good.valueOf(xr.getAttributeValue(null, "good")),
                             number(xr, "amount"));
            } else if (OUTPUT_TAG.equals(tag)) {
                c.output.put(xr.getAttributeValue(null, "good"),
                             number(xr, "amount"));
            } else if (COLONIST_TAG.equals(tag)) {
                c.colonists.add(xr.getAttributeValue(null, "unit"));
            }
            xr.nextTag();
        }
        return c;
    }

    private static double number(XMLStreamReader xr, String name) {
        final String v = xr.getAttributeValue(null, name);
        return (v == null) ? 0.0 : Double.parseDouble(v);
    }

    // War

    /** @return The number of one class who could still be called up. */
    public double getAvailableMen(Stratum s) {
        return Math.max(0.0,
            s.getMaximumService() * getGroup(s).getSize() - getLevy(s));
    }

    /** @return The share of one class that is under arms. */
    public double getServiceShare(Stratum s) {
        final double size = getGroup(s).getSize();
        return (size <= 0) ? 0.0 : getLevy(s) / size;
    }

    /**
     * Call up men of one class.  They stay away until disbanded.
     *
     * @return The number raised.
     */
    public double raiseLevy(Stratum s, double men) {
        final double n = Math.max(0.0, Math.min(men, getAvailableMen(s)));
        if (n > 0) this.levy.merge(s, n, Double::sum);
        return n;
    }

    /**
     * The men a careful government would call up now: as many of each
     * class as it bears, or when the enemy is near, half way to all it
     * could give.  Slaves are only armed in that emergency.
     *
     * @param urgent True if the settlement is threatened.
     * @return The number to raise from each class.
     */
    public Map<Stratum, Double> draft(boolean urgent) {
        final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        for (Stratum s : Stratum.values()) {
            if (s == SLAVES && !urgent) continue;
            double share = getTolerated(s);
            if (urgent) share += (s.getMaximumService() - share) / 2;
            final double n = Math.floor(Math.min(getAvailableMen(s),
                    share * getGroup(s).getSize() - getLevy(s)));
            if (n >= 1) men.put(s, n);
        }
        return men;
    }

    /**
     * Call up farmers and aristocrats in proportion to their numbers.
     *
     * @return The number raised.
     */
    public double raiseLevy(double men) {
        final double farmers = getAvailableMen(FARMERS);
        final double best = getAvailableMen(ARISTOCRATS);
        final double available = farmers + best;
        if (available <= 0) return 0.0;
        final double n = Math.max(0.0, Math.min(men, available));
        return raiseLevy(FARMERS, n * farmers / available)
            + raiseLevy(ARISTOCRATS, n * best / available);
    }

    /** Set who is under arms, as known from the armies in being. */
    public void setLevy(Map<Stratum, Double> men) {
        this.levy.clear();
        this.levy.putAll(men);
    }

    /**
     * Record the dead of a battle.  They are lost for good.
     *
     * @return The number who died.
     */
    public double takeCasualties(Map<Stratum, Double> fallen) {
        final double citizens = Math.max(1.0, getCitizens());
        double total = 0.0, mourned = 0.0;
        for (Map.Entry<Stratum, Double> e : fallen.entrySet()) {
            final Stratum s = e.getKey();
            final double n = getGroup(s).remove(e.getValue());
            this.levy.put(s, Math.max(0.0, getLevy(s) - e.getValue()));
            total += n;
            // Citizens grieve for their own far more than for others.
            mourned += s.isCitizen() ? n : 0.25 * n;
        }
        final double blow = 40.0 * mourned / citizens;
        groups.values().stream().filter(g -> g.getStratum().isCitizen())
            .forEach(g -> g.changeMilitancy(blow));
        return total;
    }

    /** As {@link #takeCasualties(Map)}, spread over all who are serving. */
    public double takeCasualties(double men) {
        final double serving = getLevy();
        if (serving <= 0) return 0.0;
        final double share = Math.min(1.0, men / serving);
        final Map<Stratum, Double> fallen = new EnumMap<>(Stratum.class);
        this.levy.forEach((s, n) -> fallen.put(s, n * share));
        return takeCasualties(fallen);
    }

    public void disband() {
        this.levy.clear();
    }

    /** What it costs to take more of a class than it will bear. */
    private void strain() {
        final double citizens = Math.max(1.0, getCitizens());
        double serving = 0.0;
        for (PopGroup g : groups.values()) {
            if (g.getStratum().isCitizen()) serving += getLevy(g.getStratum());
        }
        // Any war wearies the citizens, the more of them are away.
        for (PopGroup g : groups.values()) {
            if (g.getStratum().isCitizen()) {
                g.changeMilitancy(0.8 * serving / citizens);
            }
        }
        for (Stratum s : Stratum.values()) {
            final double excess = getServiceShare(s) - getTolerated(s);
            if (excess <= 1e-9) continue;
            final PopGroup g = getGroup(s);
            g.changeMilitancy(4.0 * excess);
            switch (s) {
            case ARISTOCRATS:
                // The great houses will not risk every heir.
                g.changeMilitancy(6.0 * excess);
                break;
            case FARMERS:
                // Neglected farms fall into debt.
                move(FARMERS, THETES, 0.15 * excess);
                break;
            case ARTISANS:
                // Idle workshops leave everyone short.
                for (PopGroup o : groups.values()) {
                    if (o != g) o.changeMilitancy(2.0 * excess);
                }
                break;
            case METICS:
                // Foreigners did not come here to die: some leave.
                g.remove(g.getSize() * 0.2 * excess);
                break;
            case THETES:
                // The armed poor learn their worth.
                g.changeConsciousness(8.0 * excess);
                break;
            case HELLENISED:
                // Locals slip home, taking Greek warfare with them.
                g.remove(g.getSize() * 0.2 * excess);
                g.changeConsciousness(3.0 * excess);
                break;
            case SLAVES:
                // Armed slaves desert, and the rest grow dangerous.
                g.remove(g.getSize() * 0.2 * excess);
                g.changeMilitancy(10.0 * excess);
                break;
            default:
                break;
            }
        }
    }

    // The season

    public void step(Season season) {
        final double strikeFree = 1.0 - getStrikeShare();
        produce(season);
        trade();
        consume();
        changeMood(strikeFree);
        riot();
        changeNumbers();
        strain();
        stores.replaceAll((g, v) -> v * (1.0 - SPOILAGE));
    }

    /**
     * Groups past breaking point take to the streets.  Fighting kills
     * some of them and some of those who stand against them, the mob
     * loots the warehouse, and the server burns buildings.
     */
    private void riot() {
        this.riot = null;
        final double pop = Math.max(1.0, getPopulation());
        double intensity = 0.0, best = 0.0;
        Stratum leaders = null;
        final Map<Stratum, Double> heat = new EnumMap<>(Stratum.class);
        final double line = RIOT_THRESHOLD + tech(Tech.Effect.RIOT_LINE)
            + this.regime.riotLine();
        for (PopGroup g : groups.values()) {
            final double h = Math.max(0.0, (g.getMilitancy() - line)
                / (PopGroup.MAX_MOOD - line));
            if (h <= 0 || g.getSize() < 1.0) continue;
            heat.put(g.getStratum(), h);
            intensity += h * g.getSize() / pop;
            if (h * g.getSize() > best) {
                best = h * g.getSize();
                leaders = g.getStratum();
            }
        }
        if (intensity < 0.005 || leaders == null) return;

        // Men under arms put down the riot, but not against their own
        // class: those of a rioting group hang back.
        final double crowd = intensity * pop;
        double willing = 0.0;
        for (Map.Entry<Stratum, Double> e : this.garrison.entrySet()) {
            willing += e.getValue() * (1.0 - heat.getOrDefault(e.getKey(), 0.0));
        }
        final double suppressed = Math.min(0.75, willing / (2.0 * crowd));
        final double garrisonDead = Math.min(getGarrison(),
            crowd * 0.03 * (1.0 - suppressed) * suppressed / 0.75);

        double rioters = 0.0;
        for (Map.Entry<Stratum, Double> e : heat.entrySet()) {
            final PopGroup g = getGroup(e.getKey());
            rioters += g.remove(g.getSize() * e.getValue()
                * 0.03 * (1.0 + 2.0 * suppressed));
            // Blood spent, the anger ebbs a little; blood spilt by the
            // soldiers hardens it.
            g.changeMilitancy((-0.4 + 1.2 * suppressed) * e.getValue());
        }
        // The defenders: those who keep order, among the citizens
        final double citizens = Math.max(1.0, getCitizens());
        double others = 0.0;
        for (PopGroup g : groups.values()) {
            if (!g.getStratum().isCitizen()) continue;
            others += g.remove(pop * intensity * 0.02
                * g.getSize() / citizens);
        }
        final double mourning = 20.0 * others / citizens;
        groups.values().stream().filter(g -> g.getStratum().isCitizen())
            .forEach(g -> g.changeMilitancy(mourning));
        final double looted = 1.0 - 0.15 * intensity * (1.0 - suppressed);
        stores.replaceAll((g, v) -> v * looted);
        this.riot = new Riot(leaders, intensity, rioters, others,
                             suppressed, garrisonDead);
    }

    /** People of a stratum who turn up to work. */
    private double workers(Stratum s) {
        final PopGroup g = getGroup(s);
        double n = g.getSize() * (1.0 - g.getStrikeShare());
        // A man under arms leaves his household short as well.
        n -= ((s == SLAVES) ? 1.0 : 2.0) * getLevy(s);
        return Math.max(0.0, n);
    }

    private void produce(Season season) {
        // Farmers, locals and slaves work the land first, thetes if room.
        double room = this.farmLand;
        double onLand = 0.0, spare = 0.0;
        // Nobody strikes against his own dinner: unrest stops the other
        // work, but the fields are still sown.
        for (Stratum s : new Stratum[] { FARMERS, HELLENISED, SLAVES, THETES }) {
            final double n = Math.max(0.0, getGroup(s).getSize()
                - ((s == SLAVES) ? 1.0 : 2.0) * getLevy(s));
            final double used = Math.min(n, room);
            room -= used;
            onLand += used;
            spare += (n - used) * (1.0 - getGroup(s).getStrikeShare());
        }
        // After anyone has gone hungry only grain is sown, or the city
        // starves a little every spring and never calms down.
        final boolean hungry = groups.values().stream()
            .anyMatch(g -> g.getSize() > 0.5 && g.getFoodMet() < 0.95);
        final double need = getPopulation() / 100 * FOOD_EATEN;
        final double cropShare = hungry ? 0.0
            : (getStore(Good.GRAIN) > 2 * need) ? 0.4 : 0.2;
        spare += onLand * cropShare * (1.0 - getStrikeShare());
        onLand *= 1.0 - cropShare;
        addStore(Good.GRAIN, onLand / 100 * (1.0 + tech(Tech.Effect.GRAIN_YIELD))
            * ((season == Season.AUTUMN) ? AUTUMN_YIELD : SPRING_YIELD));

        final Good[] raws = { Good.GRAPES, Good.OLIVES, Good.WOOL, Good.CLAY };
        this.season.clear();
        for (Good raw : raws) {
            final double grown = spare * this.resources.get(raw) / 100
                * RAW_YIELD * (1.0 + tech(Tech.Effect.RAW_YIELD));
            addStore(raw, grown);
            this.season.put(raw, grown);
        }
        craft(raws);
        collect(raws);
    }

    /** Artisans choose for themselves what is worth making. */
    private void craft(Good[] raws) {
        double capacity = (workers(ARTISANS) + workers(METICS)) / 100
            * CRAFT_YIELD * (1.0 + tech(Tech.Effect.WORKSHOP));
        // Effort goes where goods are scarce; a second round uses up
        // the time of those who ran out of materials.
        for (int round = 0; round < 2 && capacity > 1e-9; round++) {
            final Map<Good, Double> wish = new EnumMap<>(Good.class);
            double total = 0.0;
            for (Good raw : raws) {
                if (getStore(raw) <= 1e-9) continue;
                final Good made = raw.getProduct();
                final double w = 0.1
                    + Math.max(0.0, 2 * demand(made) - getStore(made))
                    + this.workshops.getOrDefault(made, 0.0);
                wish.put(raw, w);
                total += w;
            }
            if (total <= 0) break;
            final double offered = capacity;
            for (Map.Entry<Good, Double> e : wish.entrySet()) {
                final Good raw = e.getKey();
                final double used = Math.min(getStore(raw),
                    offered * e.getValue() / total);
                addStore(raw, -used);
                addStore(raw.getProduct(), used * (1.0
                    + this.workshops.getOrDefault(raw.getProduct(), 0.0)));
                this.season.merge(raw.getProduct(), used, Double::sum);
                capacity -= used;
            }
        }
    }

    /** Take the state's share of the season's work for the warehouse. */
    private void collect(Good[] raws) {
        this.output.clear();
        final double share = getTaxShare();
        for (Map.Entry<Good, Double> e : this.season.entrySet()) {
            final double taken = Math.min(getStore(e.getKey()),
                                          e.getValue() * share);
            addStore(e.getKey(), -taken);
            deliver(e.getKey().getGoodsId(), taken * WAREHOUSE_SCALE
                    * (1.0 + tech(Tech.Effect.WAREHOUSE)));
        }
        deliver("model.goods.hammers",
                0.1 * PER_HEAD * (workers(THETES) + workers(ARTISANS)));
        if (this.hasOre) {
            deliver("model.goods.tools", 0.05 * PER_HEAD * workers(ARTISANS));
        }
        deliver("model.goods.bells", 0.03 * PER_HEAD * getCitizens());
        deliver("model.goods.crosses", 0.01 * PER_HEAD * getPopulation());
    }

    private void deliver(String goodsId, double amount) {
        if (amount > 0) this.output.merge(goodsId, amount, Double::sum);
    }

    /**
     * Barter surplus finished goods for those the settlement lacks, and
     * for grain with whatever is left over.
     */
    private void trade() {
        this.tradeVolume = 0.0;
        final Good[] finished = { Good.WINE, Good.OIL,
                                  Good.TEXTILES, Good.POTTERY };
        double credit = 0.0;
        for (Good g : finished) {
            final double surplus = getStore(g) - demand(g);
            if (surplus <= 0) continue;
            final double out = surplus * this.openness;
            addStore(g, -out);
            credit += out;
        }
        credit *= (1.0 + tech(Tech.Effect.TRADE)) * this.regime.trade();
        this.tradeVolume = credit;
        double lacking = 0.0;
        for (Good g : finished) lacking += Math.max(0, demand(g) - getStore(g));
        if (lacking > 0) {
            final double share = Math.min(1.0, credit * BARTER_RATE / lacking);
            for (Good g : finished) {
                addStore(g, share * Math.max(0, demand(g) - getStore(g)));
            }
            credit -= share * lacking / BARTER_RATE;
        }
        addStore(Good.GRAIN, Math.max(0.0, credit) * GRAIN_PER_EXPORT);
    }

    private double demand(Good good) {
        return groups.values().stream().mapToDouble(g -> g.getSize() / 100
            * g.getStratum().getComforts().getOrDefault(good, 0.0)).sum();
    }

    private void consume() {
        shortfall.clear();
        final Map<Stratum, Double> food = new EnumMap<>(Stratum.class);
        for (Stratum s : Stratum.values()) {
            final double want = getGroup(s).getSize() / 100 * FOOD_EATEN;
            final double got = Math.min(want, getStore(Good.GRAIN));
            addStore(Good.GRAIN, -got);
            food.put(s, (want <= 0) ? 1.0 : got / want);
        }
        for (Stratum s : Stratum.values()) {
            final PopGroup p = getGroup(s);
            double wanted = 0.0, received = 0.0;
            for (Map.Entry<Good, Double> e : s.getComforts().entrySet()) {
                final double want = p.getSize() / 100 * e.getValue();
                final double got = Math.min(want, getStore(e.getKey()));
                addStore(e.getKey(), -got);
                wanted += want;
                received += got;
                shortfall.merge(e.getKey(), want - got, Double::sum);
            }
            p.setNeeds(food.get(s), (wanted <= 0) ? 1.0 : received / wanted);
        }
    }

    private void changeMood(double strikeFree) {
        final double crowding = landlessShare();
        // Friction grows with the share of people who are newcomers.
        final double strangers = getGroup(METICS).getSize()
            / Math.max(1.0, getPopulation())
            * (1.0 - tech(Tech.Effect.STRANGERS));
        for (PopGroup g : groups.values()) {
            if (g.getSize() <= 0) continue;
            // Hunger hurts most; comforts soothe or gall; anger cools.
            double d = 3.0 * (1.0 - g.getFoodMet())
                + 0.5 * (0.5 - g.getComfortMet())
                - 0.1 * g.getMilitancy() / 2.0 * (1.0 + tech(Tech.Effect.CALM));
            switch (g.getStratum()) {
            case THETES:
                // Newcomers compete for work and land is short.
                d += 0.4 * crowding + 1.2 * strangers;
                break;
            case FARMERS:
                d += 0.8 * Math.max(0.0, strangers - 0.15);
                break;
            case SLAVES:
                d += 0.35;
                break;
            case METICS:
                // The more of them there are, the more citizenship matters.
                d += 0.02 * g.getConsciousness() + 0.6 * strangers;
                break;
            case ARISTOCRATS:
                // New wealth and new people threaten old standing.
                d += 0.15 * this.openness + 0.8 * strangers;
                break;
            default:
                break;
            }
            // Heavy taxes are resented by those who pay them.
            if (g.getStratum() != SLAVES) {
                d += 1.5 * (getTax(tierOf(g.getStratum())) - FAIR_TAX);
            }
            d += this.regime.mood(g.getStratum());
            g.changeMilitancy(d);
            g.changeConsciousness(0.03 * this.openness
                + ((g.getMilitancy() > 5) ? 0.1 : 0.0) - 0.01);
        }
    }

    /** @return The share of thetes with no land to work. */
    private double landlessShare() {
        final double thetes = getGroup(THETES).getSize();
        final double onLand = getGroup(FARMERS).getSize()
            + getGroup(HELLENISED).getSize() + getGroup(SLAVES).getSize();
        return (thetes <= 0) ? 0.0 : Math.max(0.0, Math.min(1.0,
            (onLand + thetes - this.farmLand) / thetes));
    }

    private void changeNumbers() {
        // Births and hunger.  Families stay small and newcomers sail on as
        // the land fills up.
        final double room = CROWDED + tech(Tech.Effect.ROOM);
        final double space = Math.max(0.0, Math.min(1.0,
                (room * this.farmLand - getPopulation())
                / ((room - 1.0) * this.farmLand)));
        for (PopGroup g : groups.values()) {
            if (g.getFoodMet() >= 0.95) {
                if (g.getStratum() != SLAVES) {
                    g.add(g.getSize() * BIRTH_RATE * space,
                          g.getMilitancy(), g.getConsciousness());
                }
            } else {
                g.remove(g.getSize() * 0.03 * (1.0 - g.getFoodMet()));
            }
        }
        // Rise and fall between strata
        final PopGroup farmers = getGroup(FARMERS);
        if (farmers.getFoodMet() < 0.8) move(FARMERS, THETES, 0.03);
        if (farmers.getComfortMet() > 0.8) move(FARMERS, ARISTOCRATS, 0.001);
        if (getGroup(THETES).getComfortMet() > 0.6 && landlessShare() <= 0) {
            move(THETES, FARMERS, 0.01);
        }
        if (getGroup(ARTISANS).getComfortMet() < 0.2) {
            move(ARTISANS, THETES, 0.01);
        }
        if (getGroup(HELLENISED).getComfortMet() > 0.6) {
            move(HELLENISED, METICS, 0.005);
        }
        // National focus encourages people into one walk of life
        if (this.focus == FARMERS && landlessShare() <= 0) {
            move(THETES, FARMERS, 0.01);
        } else if (this.focus == ARTISANS) {
            move(THETES, ARTISANS, 0.01);
        } else if (this.focus == ARISTOCRATS) {
            move(FARMERS, ARISTOCRATS, 0.002);
        }
        // Trade draws newcomers, who unsettle the poor
        final double welcome = ((this.focus == METICS) ? 1.5 : 1.0)
            * (1.0 + tech(Tech.Effect.MIGRATION))
            * (1.0 + Math.min(0.5, 0.01 * this.splendour))
            * this.regime.newcomers();
        final double newcomers = Math.min(this.tradeVolume * welcome,
                                          getPopulation() * 0.01 * welcome);
        // Nobody comes to a city that is pressing its foreigners to fight
        if (newcomers > 0
            && getServiceShare(METICS) <= getTolerated(METICS)) {
            getGroup(METICS).add(newcomers, 1.0, 2.0);
            getGroup(THETES).changeMilitancy(40.0 * newcomers
                / Math.max(1.0, getPopulation()));
        }
        // Slaves who can bear no more run away
        final PopGroup slaves = getGroup(SLAVES);
        if (slaves.getMilitancy() >= 8) slaves.remove(slaves.getSize() * 0.02);
    }

    private void move(Stratum from, Stratum to, double share) {
        final PopGroup a = getGroup(from);
        final double n = a.remove(a.getSize() * share);
        getGroup(to).add(n, a.getMilitancy(), a.getConsciousness());
    }

    /** @return The comfort most short last season, or null. */
    public Good getMostWanted() {
        return shortfall.entrySet().stream()
            .filter(e -> e.getValue() > 0.01)
            .max(Map.Entry.comparingByValue())
            .map(Map.Entry::getKey).orElse(null);
    }
}
