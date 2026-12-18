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

import static net.sf.freecol.common.model.pop.Stratum.*;

import java.util.function.Predicate;


/**
 * Matters the assembly of a polis puts to its leader.  Each has choices,
 * and each choice moves the classes, the stores or the constitution.
 */
public enum Affair {

    HUNGER(3.0, s -> s.hunger >= 0.12, 1,
        o(fx(Fx.Kind.GRAIN, null, 0.4), fx(Fx.Kind.MOOD, THETES, -1.5),
          fx(Fx.Kind.MOOD, ARISTOCRATS, 1.5)),
        o(fx(Fx.Kind.MOOD, THETES, 2.0)),
        o(fx(Fx.Kind.OPEN, null, 0.15), fx(Fx.Kind.SPLENDOUR, null, 0.5),
          fx(Fx.Kind.MOOD, ARISTOCRATS, 0.5))),

    DEBT(2.0, s -> s.anger(FARMERS) >= 3.0, 1,
        o(fx(Fx.Kind.MOOD, FARMERS, -2.5), fx(Fx.Kind.MOOD, ARISTOCRATS, 2.0),
          fx(Fx.Kind.SPLENDOUR, null, 1.0)),
        o(fx(Fx.Kind.MOOD, FARMERS, 1.5)),
        o(fx(Fx.Kind.MOOD, FARMERS, -3.0), fx(Fx.Kind.MOOD, THETES, -1.5),
          fx(Fx.Kind.MOOD, ARISTOCRATS, 3.5), fx(Fx.Kind.STASIS, null, 1.0))),

    LAWGIVER(2.0, s -> !s.lawsKnown && s.unrest >= 2.5, 1,
        o(fx(Fx.Kind.TECH, Tech.WRITTEN_LAWS), fx(Fx.Kind.MOOD, ARISTOCRATS, 0.8)),
        o(fx(Fx.Kind.MOOD_ALL, null, 0.4))),

    CITIZENSHIP(2.0, s -> s.strangers >= 0.10 && s.anger(METICS) >= 3.0, 1,
        o(fx(Fx.Kind.MOOD, METICS, -2.5), fx(Fx.Kind.MOOD, ARISTOCRATS, 1.0),
          fx(Fx.Kind.MOOD, FARMERS, 0.8), fx(Fx.Kind.SPLENDOUR, null, 1.5)),
        o(fx(Fx.Kind.MOOD, METICS, 1.5)),
        o(fx(Fx.Kind.OPEN, null, -0.2), fx(Fx.Kind.MOOD, METICS, 2.5),
          fx(Fx.Kind.MOOD, THETES, -0.8))),

    TYRANT(1.5, s -> s.regime != Regime.TYRANNY
                     && (s.unrest >= 3.5 || s.stasis >= 5.0), 1,
        o(fx(Fx.Kind.REGIME, Regime.TYRANNY), fx(Fx.Kind.MOOD, ARISTOCRATS, 1.0),
          fx(Fx.Kind.MOOD, THETES, -1.0)),
        o(fx(Fx.Kind.MOOD_ALL, null, 0.3))),

    FESTIVAL(1.0, s -> s.splendour >= 4.0 && s.unrest < 3.0, 1,
        o(fx(Fx.Kind.GRAIN, null, -0.3), fx(Fx.Kind.SPLENDOUR, null, 2.0),
          fx(Fx.Kind.MOOD_ALL, null, -0.8)),
        o(fx(Fx.Kind.MOOD, THETES, 0.2))),

    PATRON(1.0, s -> s.techs >= 2 && s.splendour >= 5.0, 1,
        o(fx(Fx.Kind.RESEARCH, null, 30.0), fx(Fx.Kind.MOOD, ARISTOCRATS, 0.5)),
        o(fx(Fx.Kind.MOOD, ARTISANS, 0.2))),

    CLASH(0.0, s -> false, 2,
        o(fx(Fx.Kind.REGIME_DOMINANT, null, 0.0), fx(Fx.Kind.STASIS, null, -10.0)),
        o(fx(Fx.Kind.MOOD_OPPOSED, null, 2.0), fx(Fx.Kind.STASIS, null, -4.0)),
        o(fx(Fx.Kind.STASIS, null, -3.0), fx(Fx.Kind.SPLENDOUR, null, -1.0))),

    EMBASSY(1.5, s -> s.envoys, 0,
        o(fx(Fx.Kind.NEIGHBOUR_ALARM, null, -20.0), fx(Fx.Kind.GRAIN, null, -0.15),
          fx(Fx.Kind.SPLENDOUR, null, 0.5), fx(Fx.Kind.OPEN, null, 0.05),
          fx(Fx.Kind.NEIGHBOUR_GOODWILL, null, 20.0)),
        o(fx(Fx.Kind.NEIGHBOUR_CUSTOMS, null, 10.0), fx(Fx.Kind.SPLENDOUR, null, 1.0)),
        o(fx(Fx.Kind.NEIGHBOUR_ALARM, null, 10.0), fx(Fx.Kind.MOOD, FARMERS, -0.5))),

    TRIBUTE(1.0, s -> s.tributary, 1,
        o(fx(Fx.Kind.GRAIN, null, 0.3), fx(Fx.Kind.NEIGHBOUR_ALARM, null, 15.0),
          fx(Fx.Kind.NEIGHBOUR_GOODWILL, null, -25.0),
          fx(Fx.Kind.SPLENDOUR, null, 0.5), fx(Fx.Kind.MOOD, ARISTOCRATS, -0.4)),
        o(fx(Fx.Kind.NEIGHBOUR_GOODWILL, null, 10.0),
          fx(Fx.Kind.MOOD, FARMERS, 0.2))),

    DEMAND(1.5, s -> s.demander, 0,
        o(fx(Fx.Kind.GRAIN, null, -0.3), fx(Fx.Kind.NEIGHBOUR_ALARM, null, -20.0),
          fx(Fx.Kind.SPLENDOUR, null, -0.5), fx(Fx.Kind.MOOD, THETES, 0.5)),
        o(fx(Fx.Kind.NEIGHBOUR_ALARM, null, 15.0), fx(Fx.Kind.MOOD, FARMERS, -0.5),
          fx(Fx.Kind.SPLENDOUR, null, 0.3)),
        o(fx(Fx.Kind.GRAIN, null, -0.15), fx(Fx.Kind.NEIGHBOUR_GOODWILL, null, 25.0),
          fx(Fx.Kind.NEIGHBOUR_ALARM, null, -10.0))),

    ORACLE(0.5, s -> true, 1,
        o(fx(Fx.Kind.GRAIN, null, -0.2), fx(Fx.Kind.SPLENDOUR, null, 1.5),
          fx(Fx.Kind.MOOD_ALL, null, -0.5)),
        o(fx(Fx.Kind.MOOD, THETES, 0.3)));


    /** One effect of a choice. */
    public static final class Fx {
        public enum Kind {
            /** Anger of a class in every settlement. */
            MOOD,
            /** Anger of every citizen class. */
            MOOD_ALL,
            /** Anger of the classes that the regime does not answer to. */
            MOOD_OPPOSED,
            /** Grain per household added to (or taken from) the stores. */
            GRAIN,
            SPLENDOUR,
            /** Research points. */
            RESEARCH,
            /** How open the settlements are to trade. */
            OPEN,
            /** Pent-up discontent with the regime. */
            STASIS,
            /** A tech is learned. */
            TECH,
            /** A new form of government. */
            REGIME,
            /** The government the strongest faction wants. */
            REGIME_DOMINANT,
            /** Alarm of the envoys' settlement (negative is calmer). */
            NEIGHBOUR_ALARM,
            /** Customs of Greece taken up by the envoys' settlement. */
            NEIGHBOUR_CUSTOMS,
            /** Favour the neighbour owes the polis (negative: the polis owes it). */
            NEIGHBOUR_GOODWILL
        }

        public final Kind kind;
        public final Stratum stratum;
        public final double amount;
        public final Tech tech;
        public final Regime regime;

        Fx(Kind kind, Stratum stratum, double amount, Tech tech, Regime regime) {
            this.kind = kind;
            this.stratum = stratum;
            this.amount = amount;
            this.tech = tech;
            this.regime = regime;
        }
    }

    private static Fx fx(Fx.Kind kind, Stratum s, double amount) {
        return new Fx(kind, s, amount, null, null);
    }

    private static Fx fx(Fx.Kind kind, Tech tech) {
        return new Fx(kind, null, 0.0, tech, null);
    }

    private static Fx fx(Fx.Kind kind, Regime regime) {
        return new Fx(kind, null, 0.0, null, regime);
    }

    private static Fx[] o(Fx... effects) {
        return effects;
    }


    private final double weight;
    private final Predicate<Situation> when;
    private final int fallback;
    private final Fx[][] options;

    Affair(double weight, Predicate<Situation> when, int fallback,
          Fx[]... options) {
        this.weight = weight;
        this.when = when;
        this.fallback = fallback;
        this.options = options;
    }

    public double getWeight() { return this.weight; }

    public boolean isRaised(Situation s) { return this.when.test(s); }

    /** @return What is done if nobody answers. */
    public int getFallback() { return this.fallback; }

    public int getOptionCount() { return this.options.length; }

    public Fx[] getEffects(int option) { return this.options[option]; }

    public String getKey() { return "model.affair." + name().toLowerCase(); }

    /** @return How an assembly weighs the choice: higher is better. */
    public double score(int option, Situation sit) {
        double v = 0.0;
        for (Fx f : this.options[option]) {
            switch (f.kind) {
            case MOOD:
                v -= f.amount * sit.anger.getOrDefault(f.stratum, 0.0) / 3.0
                    * ((f.stratum == ARISTOCRATS) ? 1.2 : 1.0);
                break;
            case MOOD_ALL:
                v -= 3.0 * f.amount;
                break;
            case MOOD_OPPOSED:
                v -= 0.5 * f.amount;
                break;
            case GRAIN: case SPLENDOUR:
                v += f.amount * 2.0;
                break;
            case RESEARCH:
                v += f.amount / 15.0;
                break;
            case OPEN:
                v += f.amount * 4.0;
                break;
            case STASIS:
                v -= f.amount * 0.6;
                break;
            case TECH:
                v += 3.0;
                break;
            case REGIME:
                v += (f.regime == sit.regime) ? 0.0
                    : (sit.stasis >= 5.0) ? 1.0 : -2.0;
                break;
            case REGIME_DOMINANT:
                v += 3.0;
                break;
            case NEIGHBOUR_ALARM:
                v -= f.amount / 10.0;
                break;
            case NEIGHBOUR_GOODWILL:
                v += f.amount / 15.0;
                break;
            default:
                break;
            }
        }
        return v;
    }
}
