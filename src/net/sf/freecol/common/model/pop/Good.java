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

/** The goods the population model produces and consumes. */
public enum Good {
    GRAIN("model.goods.food"),
    GRAPES("model.goods.sugar"),
    OLIVES("model.goods.tobacco"),
    WOOL("model.goods.cotton"),
    CLAY("model.goods.furs"),
    WINE("model.goods.rum"),
    OIL("model.goods.cigars"),
    TEXTILES("model.goods.cloth"),
    POTTERY("model.goods.coats");

    /** The FreeCol goods type this stands for. */
    private final String goodsId;

    Good(String goodsId) {
        this.goodsId = goodsId;
    }

    public String getGoodsId() {
        return this.goodsId;
    }

    /** @return The finished good made from this raw one, or null. */
    public Good getProduct() {
        switch (this) {
        case GRAPES: return WINE;
        case OLIVES: return OIL;
        case WOOL: return TEXTILES;
        case CLAY: return POTTERY;
        default: return null;
        }
    }
}
