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

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Standing;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;


/**
 * Splendour and perceived threat: what a polis looks like to the local
 * peoples near its colonies, season by season.
 */
public final class PolisStanding {

    /** Grain-fed warriors that come with the customs of Greece. */
    private static final int ARMS_AT_LEVEL_TWO = 40;
    private static final int HORSES_AT_LEVEL_THREE = 30;

    private PolisStanding() {}


    /** @return The splendour and threat a colony stands for. */
    private static int monuments(Colony colony) {
        int levels = Community.academyLevel(colony);
        if (colony.getBuilding(colony.getSpecification()
                .getBuildingType("model.building.cathedral")) != null) {
            levels += 2;
        } else if (colony.getBuilding(colony.getSpecification()
                .getBuildingType("model.building.church")) != null) {
            levels += 1;
        }
        return levels;
    }

    /** Update the splendour of a polis from its colonies. */
    static void csSplendour(ServerPlayer polis) {
        double sum = 0.0;
        for (Colony c : polis.getColonyList()) {
            final Community community = c.getCommunity();
            if (community == null) continue;
            sum += Standing.colonySplendour(community.getPopulation(),
                community.getStrikeShare(), community.getTradeVolume(),
                monuments(c));
        }
        polis.setSplendour(Standing.next(polis.getSplendour(),
            Standing.target(sum, polis.getTechs().size())));
    }

    /** @return The share of a polis's people under arms, 0 to 1. */
    static double soldiers(ServerPlayer polis) {
        double people = 0.0, men = 0.0;
        for (Colony c : polis.getColonyList()) {
            final Community community = c.getCommunity();
            if (community == null) continue;
            people += community.getPopulation();
            men += community.getLevy();
        }
        return (people <= 0) ? 0.0 : Math.min(1.0, men / people);
    }

    /**
     * One season for a polis: splendour grows, and the local peoples near
     * its colonies fear its power and take up its customs.
     */
    static void csNewSeason(ServerPlayer polis, Random random, ChangeSet cs) {
        csSplendour(polis);
        final Specification spec = polis.getSpecification();
        final double soldiers = soldiers(polis);
        final Set<Player> afraid = new HashSet<>();
        for (Player nation : polis.getGame().getLiveNativePlayerList()) {
            if (!nation.hasContacted(polis)) continue;
            for (IndianSettlement s : nation.getIndianSettlementList()) {
                final Tension alarm = s.getAlarm(polis);
                if (alarm == null) continue;
                double pressure = 0.0;
                for (Colony c : polis.getColonyList()) {
                    final Community community = c.getCommunity();
                    if (community == null) continue;
                    pressure += Standing.pressure(community.getPopulation(),
                        s.getTile().getDistanceTo(c.getTile()));
                }
                if (pressure <= 0.0) continue;
                csFear(polis, s, alarm, pressure, soldiers, afraid, cs);
                csCustoms(polis, s, alarm, pressure, cs);
            }
        }
        for (Player nation : afraid) {
            cs.addMessage(polis, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                "model.standing.fear", polis)
                .addStringTemplate("%nation%", nation.getNationLabel()));
        }
    }

    /** The settlement grows warier, or calmer, of the polis. */
    private static void csFear(ServerPlayer polis, IndianSettlement s,
                               Tension alarm, double pressure,
                               double soldiers, Set<Player> afraid,
                               ChangeSet cs) {
        final int before = alarm.getLevel().ordinal();
        final int change = Standing.alarm(pressure, soldiers,
                                          s.getHellenisationLevel());
        if (change == 0) return;
        ((ServerIndianSettlement)s).csModifyAlarm(polis, change, change > 0, cs);
        if (s.getAlarm(polis).getLevel().ordinal() > before) {
            afraid.add(s.getOwner());
        }
    }

    /**
     * Braves of a hellenised village become citizen hoplites, a few each
     * season: half of them at the second level of Greek customs, all of
     * them at the third.
     *
     * @param s The settlement.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csCitizens(IndianSettlement s, ChangeSet cs) {
        final int level = s.getHellenisationLevel();
        final UnitType hoplite = s.getSpecification()
            .getUnitType("model.unit.nativeHoplite");
        if (hoplite == null || level < 2) return;
        final java.util.List<Unit> units = new java.util.ArrayList<>(
            s.getOwnedUnitList());
        int citizens = 0;
        for (Unit u : units) if (u.getType() == hoplite) citizens++;
        final int goal = (level >= 3) ? units.size() : units.size() / 2;
        int turn = (level >= 3) ? 2 : 1;
        for (Unit u : units) {
            if (citizens >= goal || turn <= 0) break;
            if (u.getType() == hoplite || u.getLocation() != s) continue;
            if (u.changeType(hoplite)) {
                cs.add(See.perhaps(), u);
                citizens++;
                turn--;
            }
        }
    }

    /** The settlement takes up a little more of the customs of Greece. */
    private static void csCustoms(ServerPlayer polis, IndianSettlement s,
                                  Tension alarm, double pressure,
                                  ChangeSet cs) {
        csCitizens(s, cs);
        final boolean hostile = alarm.getLevel().ordinal()
            >= Tension.Level.ANGRY.ordinal();
        final double gain = Standing.hellenise(polis.getSplendour(),
                                               pressure, hostile);
        if (gain <= 0.0) return;
        final int before = s.getHellenisationLevel();
        s.setHellenisation(s.getHellenisation() + gain);
        final int after = s.getHellenisationLevel();
        if (after == before) {
            return;
        }
        final Specification spec = polis.getSpecification();
        if (after >= 2 && before < 2) {
            arm(s, spec.getGoodsType("model.goods.muskets"), ARMS_AT_LEVEL_TWO);
        }
        if (after >= 3 && before < 3) {
            arm(s, spec.getGoodsType("model.goods.horses"),
                HORSES_AT_LEVEL_THREE);
        }
        cs.add(See.perhaps(), s);
        cs.addMessage(polis, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
            (after >= 3) ? "model.standing.dangerous"
                         : "model.standing.customs", s)
            .addName("%settlement%", s.getName())
            .addStringTemplate("%nation%", s.getOwner().getNationLabel())
            .addAmount("%level%", after));
    }

    private static void arm(IndianSettlement s, GoodsType type, int amount) {
        if (type != null) s.addGoods(type, amount);
    }
}
