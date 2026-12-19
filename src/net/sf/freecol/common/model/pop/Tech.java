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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.EnumSet;
import java.util.Set;


/** Things a polis can learn, by the academies it builds. */
public enum Tech {

    // Crafts and farming
    IRON_PLOUGH(Branch.CRAFTS, 30, Effect.GRAIN_YIELD, 0.15),
    ORCHARD_GRAFTING(Branch.CRAFTS, 40, Effect.RAW_YIELD, 0.20),
    TERRACING(Branch.CRAFTS, 60, Effect.ROOM, 0.20, IRON_PLOUGH),
    FAST_WHEEL(Branch.CRAFTS, 70, Effect.WORKSHOP, 0.30, ORCHARD_GRAFTING),
    CROP_ROTATION(Branch.CRAFTS, 140, Effect.GRAIN_YIELD, 0.20, TERRACING),

    // Seafaring and trade
    PILOTS_LORE(Branch.TRADE, 30, Effect.TRADE, 0.15),
    HARBOUR_WORKS(Branch.TRADE, 70, Effect.MIGRATION, 0.30, PILOTS_LORE),
    STANDARD_WEIGHTS(Branch.TRADE, 90, Effect.WAREHOUSE, 0.25, PILOTS_LORE),
    EMPORION(Branch.TRADE, 140, Effect.TRADE, 0.30, HARBOUR_WORKS),
    /** Coined money: until it is learned, trade is gift and barter. */
    COINAGE(Branch.TRADE, 200, Effect.TRADE, 0.10, EMPORION),

    // Warfare
    PHALANX_DRILL(Branch.WAR, 40, Effect.DEFENCE, 0.15),
    BRONZE_PANOPLY(Branch.WAR, 60, Effect.ATTACK, 0.15, PHALANX_DRILL),
    CITIZEN_MILITIA(Branch.WAR, 100, Effect.TOLERANCE, 0.05, PHALANX_DRILL),
    SIEGECRAFT(Branch.WAR, 160, Effect.ATTACK, 0.20, BRONZE_PANOPLY),

    // Politics and law
    WRITTEN_LAWS(Branch.LAW, 40, Effect.CALM, 0.20),
    COUNCIL_OF_ELDERS(Branch.LAW, 80, Effect.RIOT_LINE, 1.0, WRITTEN_LAWS),
    GRANT_OF_CITIZENSHIP(Branch.LAW, 100, Effect.STRANGERS, 0.30,
                         WRITTEN_LAWS),
    EQUAL_LAW(Branch.LAW, 200, Effect.CALM, 0.30,
              COUNCIL_OF_ELDERS, GRANT_OF_CITIZENSHIP);

    /**
     * The buildings a tech lets a colony raise.  Others, not named
     * here, may be built from the start.
     */
    private static final String[][] UNLOCKS = {
        {"IRON_PLOUGH", "blacksmithHouse"},
        {"ORCHARD_GRAFTING", "distillerHouse", "tobacconistHouse"},
        {"TERRACING", "lumberMill", "weaverHouse"},
        {"FAST_WHEEL", "blacksmithShop", "tobacconistShop", "weaverShop",
         "rumDistillery"},
        {"CROP_ROTATION", "ironWorks", "cigarFactory", "textileMill",
         "rumFactory"},
        {"PILOTS_LORE", "furTraderHouse"},
        {"HARBOUR_WORKS", "drydock"},
        {"STANDARD_WEIGHTS", "depot", "warehouseExpansion"},
        {"EMPORION", "furTradingPost", "furFactory", "shipyard",
         "customHouse"},
        {"PHALANX_DRILL", "stockade"},
        {"BRONZE_PANOPLY", "armory", "magazine"},
        {"CITIZEN_MILITIA", "fort", "stables"},
        {"SIEGECRAFT", "fortress", "arsenal"},
        {"WRITTEN_LAWS", "printingPress", "church"},
        {"COUNCIL_OF_ELDERS", "newspaper"},
        {"GRANT_OF_CITIZENSHIP", "cathedral"}
    };

    /** @return The ids of the building types this tech unlocks. */
    public List<String> getUnlocks() {
        final List<String> ids = new ArrayList<>();
        for (String[] row : UNLOCKS) {
            if (row[0].equals(name())) {
                for (int i = 1; i < row.length; i++) {
                    ids.add("model.building." + row[i]);
                }
            }
        }
        return ids;
    }

    /**
     * Which tech is needed to build a type of building.
     *
     * @param buildingId The id of the building type.
     * @return The tech, or null if none is.
     */
    public static Tech unlockedBy(String buildingId) {
        for (String[] row : UNLOCKS) {
            for (int i = 1; i < row.length; i++) {
                if (("model.building." + row[i]).equals(buildingId)) {
                    return valueOf(row[0]);
                }
            }
        }
        return null;
    }

    /** @return How many steps of learning lie before this tech. */
    public int getTier() {
        int tier = 0;
        for (Tech n : this.needs) tier = Math.max(tier, n.getTier() + 1);
        return tier;
    }

    /** The four branches of learning. */
    public enum Branch { CRAFTS, TRADE, WAR, LAW }

    /** What a tech does, each a share added to something. */
    public enum Effect {
        /** More grain from the fields. */
        GRAIN_YIELD,
        /** More olives, grapes, wool and clay. */
        RAW_YIELD,
        /** A city holds more people before it stops growing. */
        ROOM,
        /** Workshops make more. */
        WORKSHOP,
        /** More trade from the same surplus. */
        TRADE,
        /** More newcomers from trade. */
        MIGRATION,
        /** More of what is taxed reaches the warehouse. */
        WAREHOUSE,
        /** Armies defend better. */
        DEFENCE,
        /** Armies attack better. */
        ATTACK,
        /** A larger share of a class will serve before it resents it. */
        TOLERANCE,
        /** Anger cools faster. */
        CALM,
        /** The militancy at which a group riots (an addition). */
        RIOT_LINE,
        /** Less friction with newcomers. */
        STRANGERS
    }

    private final Branch branch;
    private final double cost;
    private final Effect effect;
    private final double amount;
    private final Tech[] needs;

    Tech(Branch branch, double cost, Effect effect, double amount,
         Tech... needs) {
        this.branch = branch;
        this.cost = cost;
        this.effect = effect;
        this.amount = amount;
        this.needs = needs;
    }

    public Branch getBranch() { return this.branch; }

    /** @return The research points needed. */
    public double getCost() { return this.cost; }

    public Effect getEffect() { return this.effect; }

    public double getAmount() { return this.amount; }

    public Tech[] getNeeds() { return this.needs.clone(); }

    /** @return The message key of the name. */
    public String getNameKey() {
        return "model.tech." + name().toLowerCase() + ".name";
    }

    /** @return Can this be researched by one who knows these? */
    public boolean isAvailable(Collection<Tech> known) {
        if (known.contains(this)) return false;
        for (Tech t : this.needs) {
            if (!known.contains(t)) return false;
        }
        return true;
    }

    /** @return The sum of what the known techs add for an effect. */
    public static double bonus(Collection<Tech> known, Effect effect) {
        double sum = 0.0;
        for (Tech t : known) {
            if (t.effect == effect) sum += t.amount;
        }
        return sum;
    }

    /** Read a comma separated list of names, skipping unknown ones. */
    public static Set<Tech> parse(String names) {
        final Set<Tech> techs = EnumSet.noneOf(Tech.class);
        if (names != null) {
            for (String n : names.split(",")) {
                try {
                    techs.add(valueOf(n.trim()));
                } catch (IllegalArgumentException iae) {
                    // A tech from some other version
                }
            }
        }
        return techs;
    }

    /** Write as a comma separated list. */
    public static String format(Collection<Tech> techs) {
        final StringBuilder sb = new StringBuilder();
        for (Tech t : techs) {
            if (sb.length() > 0) sb.append(',');
            sb.append(t.name());
        }
        return sb.toString();
    }
}
