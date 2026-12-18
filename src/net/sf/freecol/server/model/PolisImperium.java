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

package net.sf.freecol.server.model;

import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Good;
import net.sf.freecol.common.model.pop.Goodwill;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;


/**
 * Gift and favour between a polis and the local peoples: what they owe
 * for what was given is repaid in kind, friends become clients, and an
 * unpaid debt turns into resentment.
 */
public final class PolisImperium {

    private PolisImperium() {}


    /** @return The colony with a community that is nearest to a settlement. */
    static Colony nearest(ServerPlayer polis, IndianSettlement s) {
        Colony best = null;
        int distance = Integer.MAX_VALUE;
        for (Colony c : polis.getColonyList()) {
            if (c.getCommunity() == null) continue;
            final int d = s.getTile().getDistanceTo(c.getTile());
            if (d < distance) {
                best = c;
                distance = d;
            }
        }
        return best;
    }

    /** One season of favours. */
    static void csNewSeason(ServerPlayer polis, Random random, ChangeSet cs) {
        double repaid = 0.0;
        int clients = 0;
        for (Player nation : polis.getGame().getLiveNativePlayerList()) {
            for (IndianSettlement s : nation.getIndianSettlementList()) {
                final Tension alarm = s.getAlarm(polis);
                final double owed = s.getGoodwill(polis);
                if (alarm == null || owed == 0.0) continue;
                final ServerIndianSettlement sis = (ServerIndianSettlement)s;
                final double back = Goodwill.repayment(owed);
                final Colony colony = nearest(polis, s);
                if (back > 0.0 && colony != null) {
                    final Community c = colony.getCommunity();
                    c.addStore(Good.GRAIN, Goodwill.grain(back,
                        c.getPopulation() / Community.HOUSEHOLD));
                    colony.invalidateCache();
                    cs.add(See.only(polis), colony);
                    repaid += back;
                    s.addGoodwill(polis, -back);
                }
                if (Goodwill.isClient(owed)) {
                    clients++;
                    if (alarm.getLevel().ordinal()
                        > Tension.Level.CONTENT.ordinal()) {
                        sis.csModifyAlarm(polis, -10, true, cs);
                    }
                }
                final int sour = Goodwill.resentment(owed);
                if (sour > 0) sis.csModifyAlarm(polis, sour, true, cs);
                s.setGoodwill(polis, Goodwill.fade(s.getGoodwill(polis)));
                cs.add(See.perhaps(), s);
            }
        }
        if (repaid >= 1.0) {
            cs.addMessage(polis, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                "model.imperium.repaid", polis)
                .addAmount("%amount%", (int)Math.round(repaid))
                .addAmount("%clients%", clients));
        }
    }
}
