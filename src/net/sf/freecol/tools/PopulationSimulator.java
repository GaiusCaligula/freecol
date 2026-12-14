package net.sf.freecol.tools;

import static net.sf.freecol.common.model.pop.Stratum.*;

import java.util.Locale;

import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.PopGroup;
import net.sf.freecol.common.model.pop.Polis;
import net.sf.freecol.common.model.pop.Stratum;

/**
 * Run a colony through thirty years under different orders, to tune the
 * population model:
 * {@code java -cp FreeCol.jar net.sf.freecol.tools.PopulationSimulator}
 */
public class PopulationSimulator {

    public static Community founding() {
        final Community c = new Community(1200);
        // Good for vines and olives, some pasture, no potter's clay
        c.setResources(0.4, 0.4, 0.2, 0.0);
        c.addPeople(ARISTOCRATS, 50);
        c.addPeople(FARMERS, 500);
        c.addPeople(THETES, 250);
        c.addPeople(ARTISANS, 120);
        c.addPeople(METICS, 60);
        c.addPeople(HELLENISED, 40);
        c.addPeople(SLAVES, 80);
        c.addStore(net.sf.freecol.common.model.pop.Good.GRAIN, 30);
        return c;
    }

    public static void main(String[] args) {
        run("Closed to trade", 0.0, 0, false);
        run("Moderate trade", 0.4, 0, false);
        run("Wide open trade", 1.0, 0, false);
        run("War every autumn", 0.4, 60, false);
        run("War every spring", 0.4, 60, true);
        for (double tax : new double[] { 0.05, 0.3 }) {
            final Community c = founding();
            c.setOpenness(0.4);
            for (Community.Tier t : Community.Tier.values()) c.setTax(t, tax);
            for (int i = 0; i < 40; i++) {
                c.step((i % 2 == 0) ? Community.Season.SPRING
                    : Community.Season.AUTUMN);
            }
            System.out.printf(Locale.US,
                "%n== Tax %.0f%%, after 20 years ==%n  unrest %.1f, warehouse %s%n",
                100 * tax, c.getUnrest(), c.getOutput());
        }
    }

    private static void run(String name, double openness, double men,
                            boolean spring) {
        final Community c = founding();
        c.setOpenness(openness);
        final Polis polis = new Polis();
        polis.add(c);
        System.out.println("\n== " + name + " ==");
        System.out.println("year  people citizens unrest strike war  power");
        for (int turn = 0; turn <= 60; turn++) {
            if (turn % 10 == 0) {
                System.out.printf(Locale.US,
                    "%3d   %6.0f  %6.0f   %4.1f   %3.0f%%  %3.0f%%  %s%n",
                    turn / 2, c.getPopulation(), c.getCitizens(),
                    c.getUnrest(), 100 * c.getStrikeShare(),
                    100 * polis.getWarSupport(), polis.getDominantFaction());
            }
            final Community.Season s = (turn % 2 == 0)
                ? Community.Season.SPRING : Community.Season.AUTUMN;
            final boolean campaign = men > 0
                && (s == Community.Season.SPRING) == spring;
            if (campaign) {
                c.takeCasualties(0.1 * c.raiseLevy(men));
            }
            c.step(s);
            c.disband();
        }
        for (Stratum st : Stratum.values()) {
            final PopGroup g = c.getGroup(st);
            System.out.printf(Locale.US,
                "  %-11s %5.0f  militancy %4.1f  food %3.0f%%  comfort %3.0f%%%n",
                st.name().toLowerCase(Locale.US), g.getSize(),
                g.getMilitancy(), 100 * g.getFoodMet(),
                100 * g.getComfortMet());
        }
    }
}
