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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.pop.Standing;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.pop.Affair;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Good;
import net.sf.freecol.common.model.pop.Goodwill;
import net.sf.freecol.common.model.pop.Polis;
import net.sf.freecol.common.model.pop.Regime;
import net.sf.freecol.common.model.pop.Situation;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.model.pop.Tech;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;


/**
 * The politics of a polis: its government, the discontent that builds
 * when the government does not match who holds power, and the matters
 * that the assembly raises for its leader to decide.
 */
public final class PolisPolitics {

    /** Seasons between matters, at least. */
    static final int QUIET = 6;

    /** Chance each season of a matter once things have been quiet. */
    private static final double RAISED = 0.35;

    /** Seasons a matter waits before the assembly settles it itself. */
    public static final int PATIENCE = Situation.PATIENCE;

    /** Seasons that must pass between changes of government. */
    public static final int REFORM_QUIET = Situation.REFORM_QUIET;

    private PolisPolitics() {}


    private static List<Community> communities(ServerPlayer polis) {
        final List<Community> list = new ArrayList<>();
        for (Colony c : polis.getColonyList()) {
            if (c.getCommunity() != null) list.add(c.getCommunity());
        }
        return list;
    }

    /** @return How the assembly sees the polis now. */
    public static Situation situation(ServerPlayer polis) {
        final Situation sit = Situation.of(communities(polis),
            polis.getSplendour(), polis.getStasis(), polis.getRegime(),
            polis.getTechs());
        sit.envoys = neighbour(polis, Role.ENVOY) != null;
        sit.tributary = neighbour(polis, Role.TRIBUTARY) != null;
        sit.demander = neighbour(polis, Role.DEMANDER) != null;
        return sit;
    }

    /** What a neighbour comes to the polis as. */
    public enum Role {
        /** A friendly, partly hellenised neighbour with envoys. */
        ENVOY,
        /** A frightened, unhellenised neighbour that could be made to pay. */
        TRIBUTARY,
        /** A resentful neighbour that could make demands. */
        DEMANDER
    }

    /** @return The role a matter is about, or null. */
    static Role roleOf(Affair a) {
        switch (a) {
        case EMBASSY: return Role.ENVOY;
        case TRIBUTE: return Role.TRIBUTARY;
        case DEMAND: return Role.DEMANDER;
        default: return null;
        }
    }

    /** @return The settlement that would send envoys. */
    public static IndianSettlement envoy(ServerPlayer polis) {
        return neighbour(polis, Role.ENVOY);
    }

    /**
     * The settlement near the polis that fits a role best.
     *
     * @param polis The polis.
     * @param role The role.
     * @return A settlement, or null.
     */
    public static IndianSettlement neighbour(ServerPlayer polis, Role role) {
        final double soldiers = PolisStanding.soldiers(polis);
        IndianSettlement best = null;
        double bestScore = -1.0;
        for (Player nation : polis.getGame().getLiveNativePlayerList()) {
            if (!nation.hasContacted(polis)) continue;
            for (IndianSettlement s : nation.getIndianSettlementList()) {
                final Tension alarm = s.getAlarm(polis);
                if (alarm == null) continue;
                final int level = alarm.getLevel().ordinal();
                double pressure = 0.0;
                for (Colony c : polis.getColonyList()) {
                    if (c.getCommunity() == null) continue;
                    pressure += Standing.pressure(
                        c.getCommunity().getPopulation(),
                        s.getTile().getDistanceTo(c.getTile()));
                }
                if (pressure <= 0.0) continue;
                final boolean hostile = level >= Tension.Level.ANGRY.ordinal();
                double score;
                switch (role) {
                case ENVOY:
                    if (hostile || s.getHellenisationLevel() < 1) continue;
                    score = s.getHellenisation();
                    break;
                case TRIBUTARY:
                    if (hostile || s.getHellenisationLevel() > 0
                        || Goodwill.isClient(s.getGoodwill(polis))
                        || Standing.alarm(pressure, soldiers, 0) <= 0) continue;
                    score = pressure;
                    break;
                default:
                    if (level != Tension.Level.DISPLEASED.ordinal()
                        || soldiers >= DEMAND_SOLDIERS
                        || s.getGoodwill(polis) > 0) continue;
                    score = alarm.getValue();
                    break;
                }
                if (score > bestScore) {
                    best = s;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    /** Below this share under arms, neighbours dare to make demands. */
    static final double DEMAND_SOLDIERS = 0.02;

    /** One season of politics. */
    static void csNewSeason(ServerPlayer polis, Random random, ChangeSet cs) {
        Situation sit = situation(polis);
        if (!polis.isGoverned()) {
            // A young polis is governed by whoever is strongest in it
            if (communities(polis).isEmpty()) return;
            polis.setRegime(Regime.of(sit.dominant));
            for (Community c : communities(polis)) c.setRegime(polis.getRegime());
            sit = situation(polis);
        }
        polis.setQuiet(polis.getQuiet() + 1);
        polis.setStasis(polis.getStasis() + sit.stasisChange());
        sit = situation(polis);

        if (polis.getPendingEvent() != null) {
            polis.setEventAge(polis.getEventAge() + 1);
            if (polis.isAI()) {
                csAnswer(polis, bestOption(polis.getPendingEvent(), sit), cs);
            } else if (polis.getEventAge() >= PATIENCE) {
                final Affair a = polis.getPendingEvent();
                cs.addMessage(polis, new ModelMessage(MessageType.WARNING,
                    "model.polis.affairLapsed", polis)
                    .addStringTemplate("%affair%",
                        StringTemplate.template(a.getKey() + ".title")));
                csAnswer(polis, a.getFallback(), cs);
            }
            cs.add(See.only(polis), polis);
            return;
        }
        if (polis.getQuiet() < QUIET) {
            cs.add(See.only(polis), polis);
            return;
        }
        Affair raised = null;
        if (sit.stasis >= Situation.STASIS_BREAK) {
            raised = Affair.CLASH;
        } else if (random.nextDouble() < RAISED) {
            raised = pick(sit, random);
        }
        if (raised != null) {
            polis.setPendingEvent(raised);
            polis.setEventAge(0);
            if (polis.isAI()) {
                csAnswer(polis, bestOption(raised, sit), cs);
            } else {
                final Role role = roleOf(raised);
                final IndianSettlement from = (role == null) ? null
                    : neighbour(polis, role);
                if (from != null) {
                    cs.addMessage(polis, new ModelMessage(
                        MessageType.FOREIGN_DIPLOMACY,
                        "model.polis.arrived." + raised.name().toLowerCase(),
                        from)
                        .addName("%settlement%", from.getName())
                        .addStringTemplate("%nation%",
                            from.getOwner().getNationLabel()));
                }
            }
        }
        cs.add(See.only(polis), polis);
    }

    private static Affair pick(Situation sit, Random random) {
        double total = 0.0;
        for (Affair a : Affair.values()) {
            if (a.getWeight() > 0 && a.isRaised(sit)) total += a.getWeight();
        }
        if (total <= 0) return null;
        double roll = random.nextDouble() * total;
        for (Affair a : Affair.values()) {
            if (a.getWeight() <= 0 || !a.isRaised(sit)) continue;
            roll -= a.getWeight();
            if (roll <= 0) return a;
        }
        return null;
    }

    /** @return The choice a sensible assembly would make. */
    static int bestOption(Affair a, Situation sit) {
        int best = a.getFallback();
        double score = a.score(best, sit);
        for (int i = 0; i < a.getOptionCount(); i++) {
            if (a.score(i, sit) > score + 1e-9) {
                best = i;
                score = a.score(i, sit);
            }
        }
        return best;
    }

    /**
     * The leader (or the assembly) settles the matter waiting.
     *
     * @param polis The polis.
     * @param option The choice made.
     * @param cs A {@code ChangeSet} to update.
     * @return True if there was a matter and the choice was valid.
     */
    public static boolean csAnswer(ServerPlayer polis, int option,
                                   ChangeSet cs) {
        final Affair affair = polis.getPendingEvent();
        if (affair == null || option < 0 || option >= affair.getOptionCount()) {
            return false;
        }
        final Situation sit = situation(polis);
        polis.setPendingEvent(null);
        polis.setEventAge(0);
        polis.setQuiet(0);
        final Role role = roleOf(affair);
        final IndianSettlement who = (role == null) ? null
            : neighbour(polis, role);
        for (Affair.Fx fx : affair.getEffects(option)) {
            csApply(polis, fx, sit, who, cs);
        }
        for (Colony c : polis.getColonyList()) {
            c.invalidateCache();
            cs.add(See.only(polis), c);
        }
        cs.add(See.only(polis), polis);
        return true;
    }

    /**
     * Change the form of government, which angers those it leaves out and
     * calms those it favours.
     *
     * @param polis The polis.
     * @param regime The new form of government.
     * @param cs A {@code ChangeSet} to update.
     * @param free True if no price is paid (a revolution, a tyrant).
     * @return True if the government changed.
     */
    public static boolean csReform(ServerPlayer polis, Regime regime,
                                   boolean free, ChangeSet cs) {
        if (regime == polis.getRegime()) return false;
        if (!free && polis.getQuiet() < REFORM_QUIET
            && polis.getRegime() != null) return false;
        polis.setRegime(regime);
        polis.setQuiet(0);
        if (!free) polis.setSplendour(Math.max(0.0, polis.getSplendour() - 1.0));
        polis.setStasis(0.0);
        for (Colony c : polis.getColonyList()) {
            final Community community = c.getCommunity();
            if (community == null) continue;
            for (Stratum s : Stratum.values()) {
                if (!s.isCitizen()) continue;
                community.agitate(s, (regime.mood(s) < 0) ? -1.5
                                     : (regime.mood(s) > 0) ? 1.5 : 0.0);
            }
            community.setRegime(regime);
            c.invalidateCache();
            cs.add(See.only(polis), c);
        }
        cs.addMessage(polis, new ModelMessage(MessageType.DEFAULT,
            "model.polis.regimeChanged", polis)
            .addStringTemplate("%regime%",
                StringTemplate.template(regime.getNameKey())));
        cs.add(See.only(polis), polis);
        return true;
    }

    private static boolean backed(Regime regime, Stratum s) {
        if (regime.getBacker() == null) return false;
        switch (regime.getBacker()) {
        case OLIGARCHS: return s == Stratum.ARISTOCRATS;
        case HOPLITES: return s == Stratum.FARMERS;
        default: return s == Stratum.ARTISANS || s == Stratum.THETES;
        }
    }

    private static void csApply(ServerPlayer polis, Affair.Fx fx,
                                Situation sit, IndianSettlement who,
                                ChangeSet cs) {
        switch (fx.kind) {
        case MOOD:
            for (Community c : communities(polis)) c.agitate(fx.stratum, fx.amount);
            break;
        case MOOD_ALL:
            for (Community c : communities(polis)) {
                for (Stratum s : Stratum.values()) {
                    if (s.isCitizen()) c.agitate(s, fx.amount);
                }
            }
            break;
        case MOOD_OPPOSED:
            for (Community c : communities(polis)) {
                for (Stratum s : Stratum.values()) {
                    if (s.isCitizen() && !backed(polis.getRegime(), s)) {
                        c.agitate(s, fx.amount);
                    }
                }
            }
            break;
        case GRAIN:
            for (Community c : communities(polis)) {
                final double households = c.getPopulation() / Community.HOUSEHOLD;
                c.addStore(Good.GRAIN, Math.max(-c.getStore(Good.GRAIN),
                                                fx.amount * households));
            }
            break;
        case SPLENDOUR:
            polis.setSplendour(Math.max(0.0, polis.getSplendour() + fx.amount));
            break;
        case RESEARCH:
            polis.setResearch(Math.max(0.0, polis.getResearch() + fx.amount));
            polis.csStudy(cs);
            break;
        case OPEN:
            for (Community c : communities(polis)) {
                c.setOpenness(Math.max(0.0, Math.min(1.0,
                    c.getOpenness() + fx.amount)));
            }
            break;
        case STASIS:
            polis.setStasis(polis.getStasis() + fx.amount);
            break;
        case TECH:
            if (!polis.getTechs().contains(fx.tech)) {
                polis.addTech(fx.tech);
                if (polis.getResearching() == fx.tech) polis.setResearching(null);
                cs.addMessage(polis, new ModelMessage(MessageType.DEFAULT,
                    "model.player.techLearned", polis)
                    .addStringTemplate("%tech%",
                        StringTemplate.template(fx.tech.getNameKey())));
            }
            break;
        case NEIGHBOUR_ALARM: case NEIGHBOUR_CUSTOMS: case NEIGHBOUR_GOODWILL:
            csNeighbour(polis, fx, who, cs);
            break;
        case REGIME:
            csReform(polis, fx.regime, true, cs);
            break;
        case REGIME_DOMINANT:
            csReform(polis, Regime.of(sit.dominant), true, cs);
            break;
        default:
            break;
        }
    }

    private static void csNeighbour(ServerPlayer polis, Affair.Fx fx,
                                    IndianSettlement s, ChangeSet cs) {
        if (s == null) return;
        final String key;
        switch (fx.kind) {
        case NEIGHBOUR_ALARM:
            ((ServerIndianSettlement)s).csModifyAlarm(polis, (int)fx.amount,
                fx.amount > 0, cs);
            key = (fx.amount < 0) ? "model.polis.embassy.warmer"
                                  : "model.polis.embassy.cooler";
            break;
        case NEIGHBOUR_GOODWILL:
            s.addGoodwill(polis, fx.amount);
            cs.add(See.perhaps(), s);
            return;
        default:
            s.setHellenisation(s.getHellenisation() + fx.amount);
            cs.add(See.perhaps(), s);
            key = "model.polis.embassy.customs";
            break;
        }
        cs.addMessage(polis, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
            key, s).addName("%settlement%", s.getName())
            .addStringTemplate("%nation%", s.getOwner().getNationLabel()));
    }
}
