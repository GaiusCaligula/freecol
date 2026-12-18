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

package net.sf.freecol.common.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * Buying land from the local peoples in goods, where there is no coin.
 *
 * Goods are valued at a fixed number of points a unit, more for what the
 * owning settlement wants, and what it already owes the polis in favour
 * counts first.  The goods come from the warehouse of the nearest colony,
 * never more than half of any kind, and never food or arms.
 */
public final class LandBarter {

    /** Points a unit of raw goods is worth. */
    static final int RAW = 8;
    /** Points a unit of goods that took working is worth. */
    static final int WORKED = 12;
    /** Points a unit of goods made to be traded is worth. */
    static final int TRADE = 15;

    private LandBarter() {}


    /** @return The colony that would pay, the nearest of the player's. */
    public static Colony source(Player player, Tile tile) {
        Colony best = null;
        int distance = Integer.MAX_VALUE;
        for (Colony c : player.getColonyList()) {
            final int d = c.getTile().getDistanceTo(tile);
            if (d < distance) {
                best = c;
                distance = d;
            }
        }
        return best;
    }

    /** @return The settlement that owns the tile, if it is a native one. */
    public static IndianSettlement owner(Tile tile) {
        final Settlement s = tile.getOwningSettlement();
        return (s instanceof IndianSettlement) ? (IndianSettlement)s : null;
    }

    /**
     * What one unit of goods is worth to the settlement that owns the land.
     *
     * @param type The {@code GoodsType}.
     * @param wants The settlement, or null if unknown.
     * @return The value in points.
     */
    public static int value(GoodsType type, IndianSettlement wants) {
        final int base = (type.isTradeGoods()) ? TRADE
            : (type.getInputType() != null) ? WORKED : RAW;
        int bonus = 100;
        if (wants != null) {
            final List<GoodsType> wanted = wants.getWantedGoods();
            final int i = wanted.indexOf(type);
            bonus = (i == 0) ? 150 : (i == 1) ? 125 : (i == 2) ? 110 : 100;
        }
        return base * bonus / 100;
    }

    /** @return The favour the owning settlement owes the player, in points. */
    public static int favour(Player player, Tile tile) {
        final IndianSettlement s = owner(tile);
        return (s == null) ? 0 : (int)Math.floor(
            Math.max(0.0, s.getGoodwill(player)));
    }

    /**
     * Work out what goods would pay a price, or whether they can.
     *
     * @param player The buyer.
     * @param tile The land.
     * @param price The price, in points.
     * @return The goods to give, empty if favour alone pays, or null if
     *     the price can not be met.
     */
    public static Map<GoodsType, Integer> plan(Player player, Tile tile,
                                               int price) {
        final Map<GoodsType, Integer> pay = new LinkedHashMap<>();
        int need = price - favour(player, tile);
        if (need <= 0) return pay;
        final Colony colony = source(player, tile);
        if (colony == null) return null;
        final IndianSettlement wants = owner(tile);
        final List<GoodsType> types = new ArrayList<>();
        for (GoodsType gt : player.getSpecification().getGoodsTypeList()) {
            if (gt.isStorable() && !gt.getMilitary() && !gt.isFoodType()
                && colony.getGoodsCount(gt) >= 2) types.add(gt);
        }
        types.sort((a, b) -> value(b, wants) - value(a, wants));
        for (GoodsType gt : types) {
            final int unit = value(gt, wants);
            final int units = Math.min(colony.getGoodsCount(gt) / 2,
                                       (need + unit - 1) / unit);
            if (units <= 0) continue;
            pay.put(gt, units);
            need -= units * unit;
            if (need <= 0) return pay;
        }
        return null;
    }

    /** @return True if the player can buy the land from goods and favour. */
    public static boolean canPay(Player player, Tile tile, int price) {
        return plan(player, tile, price) != null;
    }
}
