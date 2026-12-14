package net.sf.freecol.common.model.pop;

import static net.sf.freecol.common.model.pop.Stratum.*;

import junit.framework.TestCase;


public class PopulationTest extends TestCase {

    private static Community colony(double openness) {
        final Community c = new Community(1200);
        c.setResources(0.4, 0.4, 0.2, 0.0);
        c.addPeople(ARISTOCRATS, 50);
        c.addPeople(FARMERS, 500);
        c.addPeople(THETES, 250);
        c.addPeople(ARTISANS, 120);
        c.addPeople(METICS, 60);
        c.addPeople(SLAVES, 80);
        c.addStore(Good.GRAIN, 30);
        c.setOpenness(openness);
        return c;
    }

    private static void run(Community c, int seasons) {
        for (int i = 0; i < seasons; i++) {
            c.step((i % 2 == 0) ? Community.Season.SPRING
                : Community.Season.AUTUMN);
        }
    }

    public void testTradeDrawsImmigrants() {
        final Community closed = colony(0), open = colony(1);
        run(closed, 40);
        run(open, 40);
        assertEquals(0.0, closed.getTradeVolume(), 1e-9);
        assertTrue(open.getGroup(METICS).getSize()
            > 2 * closed.getGroup(METICS).getSize());
    }

    public void testImmigrationAngersThePoor() {
        final Community closed = colony(0), open = colony(1);
        run(closed, 60);
        run(open, 60);
        assertTrue(open.getGroup(THETES).getMilitancy()
            > closed.getGroup(THETES).getMilitancy() + 2);
    }

    public void testHungerKillsAndEnrages() {
        final Community c = new Community(0);
        c.addPeople(THETES, 400);
        run(c, 6);
        assertTrue(c.getPopulation() < 400);
        assertTrue(c.getUnrest() > PopGroup.STRIKE_THRESHOLD);
        assertTrue(c.getStrikeShare() > 0);
    }

    public void testWarDeadAreCitizensLost() {
        final Community c = colony(0.5);
        final double citizens = c.getCitizens();
        assertEquals(100, c.raiseLevy(100), 1e-9);
        assertEquals(30, c.takeCasualties(30), 1e-9);
        assertEquals(citizens - 30, c.getCitizens(), 1e-6);
        assertEquals(70, c.getLevy(), 1e-9);
        assertTrue(c.getGroup(THETES).getMilitancy() > 1);
    }

    public void testLevyIsLimited() {
        final Community c = colony(0.5);
        assertEquals(137.5, c.raiseLevy(10000), 1e-9);
        assertEquals(0.0, c.raiseLevy(1), 1e-9);
    }

    public void testLevyCostsHarvest() {
        final Community peace = colony(0), war = colony(0);
        war.raiseLevy(130);
        peace.step(Community.Season.AUTUMN);
        war.step(Community.Season.AUTUMN);
        assertTrue(war.getStore(Good.GRAIN) < peace.getStore(Good.GRAIN));
    }

    public void testHeavyTaxFillsWarehouseAndAngers() {
        final Community light = colony(0), heavy = colony(0);
        for (Community.Tier t : Community.Tier.values()) {
            light.setTax(t, 0.05);
            heavy.setTax(t, 0.3);
        }
        run(light, 6);
        run(heavy, 6);
        final String wine = Good.WINE.getGoodsId();
        assertTrue(heavy.getOutput().get(wine)
            > 2 * light.getOutput().get(wine));
        assertTrue(heavy.getGroup(FARMERS).getMilitancy()
            > light.getGroup(FARMERS).getMilitancy());
    }

    public void testTaxFallsOnItsOwnClass() {
        final Community c = colony(0);
        c.setTax(Community.Tier.RICH, 0.5);
        c.setTax(Community.Tier.POOR, 0.0);
        run(c, 6);
        assertTrue(c.getGroup(ARISTOCRATS).getMilitancy()
            > c.getGroup(THETES).getMilitancy());
    }

    public void testArtisansChooseWhatIsShort() {
        final Community c = colony(0);
        c.setResources(0.5, 0.5, 0.0, 0.0);
        c.addStore(Good.WINE, 500);
        run(c, 1);
        assertTrue(c.getStore(Good.OIL) > 0);
        assertTrue(c.getStore(Good.GRAPES) > c.getStore(Good.OLIVES));
    }

    public void testFocusEncouragesPromotion() {
        final Community plain = colony(0), crafts = colony(0);
        crafts.setFocus(ARTISANS);
        run(plain, 20);
        run(crafts, 20);
        assertTrue(crafts.getGroup(ARTISANS).getSize()
            > plain.getGroup(ARTISANS).getSize() + 10);
    }

    public void testStrikesDoNotStarveTheCityForEver() {
        final Community c = colony(0.4);
        for (PopGroup g : new PopGroup[] { c.getGroup(FARMERS),
                c.getGroup(THETES), c.getGroup(SLAVES) }) {
            g.changeMilitancy(PopGroup.MAX_MOOD);
        }
        run(c, 20);
        assertTrue(c.getPopulation() > 800);
        assertTrue(c.getUnrest() < PopGroup.STRIKE_THRESHOLD);
    }

    public void testPolisPower() {
        final Polis polis = new Polis();
        final Community town = new Community(100);
        town.addPeople(THETES, 1000);
        town.addPeople(ARISTOCRATS, 10);
        polis.add(town);
        assertEquals(Polis.Faction.DEMOS, polis.getDominantFaction());
        final Community estates = new Community(100);
        estates.addPeople(ARISTOCRATS, 1000);
        polis.add(estates);
        assertEquals(Polis.Faction.OLIGARCHS, polis.getDominantFaction());
        assertEquals(1.0, polis.getPower().values().stream()
            .mapToDouble(Double::doubleValue).sum(), 1e-9);
    }
}
