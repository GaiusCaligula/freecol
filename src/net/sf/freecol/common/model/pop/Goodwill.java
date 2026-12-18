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
 * Goodwill: the favour a settlement owes a polis (or the polis owes it),
 * the balance of gifts and goods given and received.  It stands in for
 * money until coinage is learned.  What is owed is repaid in kind over
 * the seasons, strong friendship makes a settlement a client, and a debt
 * that is not honoured breeds resentment.
 */
public final class Goodwill {

    /** Largest balance in either direction. */
    public static final double LIMIT = 500.0;
    /** A gift counts for more than a sale. */
    public static final double GIFT_FACTOR = 1.5;
    /** Share of a balance that fades each season. */
    public static final double FADE = 0.03;
    /** Balances above this are repaid. */
    public static final double REPAY_LINE = 20.0;
    /** Share of the balance repaid each season. */
    public static final double REPAY_SHARE = 0.10;
    /** Grain per household for each point repaid. */
    public static final double GRAIN_PER_POINT = 0.02;
    /** A settlement owing this much is a client. */
    public static final double CLIENT_LINE = 80.0;
    /** A polis owing this much (negative) is resented. */
    public static final double RESENTMENT_LINE = -30.0;
    /** How far from a colony a client can be called to arms, in tiles. */
    public static final int CALL_RANGE = 10;
    /** Alarm added each season by an unpaid debt. */
    public static final int RESENTMENT = 3;

    private Goodwill() {}


    /** @return The balance after a season of fading. */
    public static double fade(double balance) {
        return balance * (1.0 - FADE);
    }

    /** @return Points a settlement repays this season. */
    public static double repayment(double balance) {
        return (balance > REPAY_LINE) ? balance * REPAY_SHARE : 0.0;
    }

    /** @return True if a balance makes the settlement a client. */
    public static boolean isClient(double balance) {
        return balance >= CLIENT_LINE;
    }

    /** @return The alarm that a debt adds this season. */
    public static int resentment(double balance) {
        return (balance < RESENTMENT_LINE) ? RESENTMENT : 0;
    }

    /** @return The grain a colony of the given households receives. */
    public static double grain(double points, double households) {
        return points * GRAIN_PER_POINT * households;
    }
}
