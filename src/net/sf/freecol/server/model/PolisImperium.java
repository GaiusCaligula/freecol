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
        if (polis.isAI()) csAiDiplomacy(polis, random, cs);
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

    /** Favour spent each time a client sends its warriors. */
    static final double FAVOUR_SPENT = 25.0;
    /** The reach of a call to arms, in tiles. */
    public static final int CALL_RANGE = Goodwill.CALL_RANGE;

    private static boolean atWarWithOthers(ServerPlayer polis, Player not) {
        for (Player p : polis.getGame().getLiveEuropeanPlayerList()) {
            if (p != polis && polis.getStance(p)
                == net.sf.freecol.common.model.Stance.WAR) return true;
        }
        for (Player p : polis.getGame().getLiveNativePlayerList()) {
            if (p != not && polis.getStance(p)
                == net.sf.freecol.common.model.Stance.WAR) return true;
        }
        return false;
    }

    /** @return True if a tribal army from the settlement is already out. */
    public static boolean isOut(ServerPlayer polis, IndianSettlement s) {
        for (net.sf.freecol.common.model.Unit u : polis.getUnitSet()) {
            if (!u.isDisposed() && u.getArmy() != null
                && u.getArmy().isTribal()
                && s.getId().equals(u.getArmy().getHomeId())) return true;
        }
        return false;
    }

    /** @return The braves a client would send: half of them. */
    public static int lent(IndianSettlement s) {
        return s.getOwnedUnitList().size() / 2;
    }

    /**
     * Can a client settlement be called to arms from a colony?
     *
     * @param polis The polis.
     * @param colony The colony the warriors would muster at.
     * @param s The settlement.
     * @return Null if it can, otherwise the reason it can not.
     */
    public static String whyNotCall(ServerPlayer polis, Colony colony,
                                    IndianSettlement s) {
        final Tension alarm = s.getAlarm(polis);
        if (alarm == null) return "unknown settlement";
        if (!Goodwill.isClient(s.getGoodwill(polis))) return "not a client";
        if (polis.getStance(s.getOwner())
            == net.sf.freecol.common.model.Stance.WAR
            || !atWarWithOthers(polis, s.getOwner())) return "no war to fight";
        if (alarm.getLevel().ordinal() >= Tension.Level.ANGRY.ordinal()) {
            return "hostile";
        }
        if (s.getTile().getDistanceTo(colony.getTile()) > CALL_RANGE) {
            return "too far";
        }
        if (isOut(polis, s)) return "already called";
        if (lent(s) < 1) return "too few braves";
        return null;
    }

    /**
     * A client tribe musters its own army: half its braves leave the
     * settlement and gather at the colony, and the favour owed is spent.
     * They return when the army is disbanded.
     *
     * @param polis The polis.
     * @param colony Where they gather.
     * @param s The client settlement.
     * @param cs A {@code ChangeSet} to update.
     * @return The army unit, or null if the call is refused.
     */
    public static ServerUnit csCall(ServerPlayer polis, Colony colony,
                                    IndianSettlement s, ChangeSet cs) {
        if (whyNotCall(polis, colony, s) != null) return null;
        final net.sf.freecol.common.model.UnitType type = polis.getGame()
            .getSpecification().getUnitType("model.unit.levyArmy");
        if (type == null) return null;
        final int lent = lent(s);
        final java.util.List<net.sf.freecol.common.model.Unit> braves
            = new java.util.ArrayList<>(s.getOwnedUnitList());
        for (int i = 0; i < lent; i++) {
            final net.sf.freecol.common.model.Unit brave = braves.get(i);
            ((ServerUnit)brave).csRemove(See.perhaps().always(polis),
                                         brave.getLocation(), cs);
        }
        s.addGoodwill(polis, -FAVOUR_SPENT);
        final ServerUnit unit = new ServerUnit(polis.getGame(),
            colony.getTile(), polis, type);
        unit.setArmy(net.sf.freecol.common.model.pop.Army.tribal(s.getId(),
            lent, lent * net.sf.freecol.common.model.pop.Army.WARRIORS_PER_BRAVE));
        unit.setMovesLeft(0);
        cs.add(See.perhaps(), colony.getTile());
        cs.add(See.perhaps(), s);
        cs.addMessage(polis, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
            "model.imperium.called", s)
            .addName("%settlement%", s.getName())
            .addStringTemplate("%nation%", s.getOwner().getNationLabel())
            .addAmount("%men%", (int)Math.round(unit.getArmy().getWarriors())));
        return unit;
    }

    /**
     * A tribal army is disbanded, or broken: the warriors who are left go
     * home and rejoin their settlement as braves.
     *
     * @param polis The polis whose army it was.
     * @param army The army.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csReturn(ServerPlayer polis,
            net.sf.freecol.common.model.pop.Army army, ChangeSet cs) {
        if (army == null || !army.isTribal()) return;
        final IndianSettlement s = polis.getGame()
            .getFreeColGameObject(army.getHomeId(), IndianSettlement.class);
        if (s == null || s.isDisposed()) return;
        final int home = Math.min(army.getBraves(), (int)Math.round(
            army.getWarriors()
            / net.sf.freecol.common.model.pop.Army.WARRIORS_PER_BRAVE));
        final int room = Math.max(0, s.getType().getMaximumSize() + 1
                                     - s.getOwnedUnitList().size());
        final int back = Math.min(home, room);
        if (back > 0) ((ServerIndianSettlement)s).addUnits(back);
        cs.add(See.perhaps(), s);
        cs.addMessage(polis, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
            "model.imperium.returned", s)
            .addName("%settlement%", s.getName())
            .addAmount("%back%", back)
            .addAmount("%lost%", army.getBraves() - back));
    }

    /** Chance in a season that a computer polis sends a gift or trades. */
    static final double AI_DEALINGS = 0.30;
    /** A computer polis gives or trades until a neighbour owes this much. */
    static final double AI_FRIENDSHIP = 100.0;
    /** Stock a computer polis keeps back from its warehouse. */
    static final int AI_RESERVE = 6;

    /**
     * A computer polis courts its neighbours: now and then it gives the
     * least friendly of the peoples near it a gift from its warehouse,
     * or trades with it, to build up the favour it is owed.  At war it
     * calls its clients to arms.
     *
     * @param polis The computer polis.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csAiDiplomacy(ServerPlayer polis, Random random,
                              ChangeSet cs) {
        IndianSettlement friend = null;
        IndianSettlement warrior = null;
        for (Player nation : polis.getGame().getLiveNativePlayerList()) {
            if (!nation.hasContacted(polis)) continue;
            for (IndianSettlement s : nation.getIndianSettlementList()) {
                final Tension alarm = s.getAlarm(polis);
                final Colony colony = nearest(polis, s);
                if (alarm == null || colony == null
                    || s.getTile().getDistanceTo(colony.getTile())
                        > Goodwill.CALL_RANGE
                    || alarm.getLevel().ordinal()
                        >= Tension.Level.ANGRY.ordinal()) continue;
                final double owed = s.getGoodwill(polis);
                if (owed < AI_FRIENDSHIP && (friend == null
                        || owed < friend.getGoodwill(polis))) friend = s;
                if (warrior == null
                    && whyNotCall(polis, colony, s) == null) warrior = s;
            }
        }
        if (warrior != null) {
            csCall(polis, nearest(polis, warrior), warrior, cs);
        }
        if (friend == null || random.nextDouble() >= AI_DEALINGS) return;
        final Colony colony = nearest(polis, friend);
        net.sf.freecol.common.model.GoodsType best = null;
        for (net.sf.freecol.common.model.GoodsType gt : polis.getSpecification()
                 .getGoodsTypeList()) {
            if (!gt.isStorable() || gt.getMilitary() || gt.isFoodType()
                || colony.getGoodsCount(gt) < 2 * AI_RESERVE) continue;
            if (best == null || colony.getGoodsCount(gt)
                    * net.sf.freecol.common.model.LandBarter.value(gt, friend)
                > colony.getGoodsCount(best)
                    * net.sf.freecol.common.model.LandBarter.value(best, friend)) {
                best = gt;
            }
        }
        if (best == null) return;
        final int units = Math.min(10,
            (colony.getGoodsCount(best) - AI_RESERVE) / 2);
        if (units < 1) return;
        final int worth = units * net.sf.freecol.common.model.LandBarter
            .value(best, friend);
        colony.removeGoods(best, units);
        friend.addGoods(best, units);
        final boolean gift = random.nextBoolean();
        friend.addGoodwill(polis, worth * (gift ? Goodwill.GIFT_FACTOR : 1.0));
        if (gift) {
            ((ServerIndianSettlement)friend).csModifyAlarm(polis,
                -Math.min(10, worth / 8), true, cs);
        }
        cs.add(See.perhaps(), friend);
        cs.add(See.only(polis), colony);
    }
}
