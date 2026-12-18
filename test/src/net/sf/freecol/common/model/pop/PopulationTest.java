package net.sf.freecol.common.model.pop;

import java.util.EnumMap;
import java.util.Map;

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
        assertEquals(275.0, c.raiseLevy(10000), 1e-9);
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

    public void testStrataFightDifferently() {
        final Map<Stratum, Double> farmers = new EnumMap<>(Stratum.class);
        farmers.put(FARMERS, 50.0);
        final Map<Stratum, Double> poor = new EnumMap<>(Stratum.class);
        poor.put(THETES, 50.0);
        assertTrue(Army.defenceOf(farmers) > 2 * Army.defenceOf(poor));
        assertTrue(ARISTOCRATS.getAttack() > FARMERS.getAttack());
    }

    public void testLightTroopsDieFirst() {
        final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        men.put(FARMERS, 100.0);
        men.put(THETES, 100.0);
        final Army army = new Army("colony:1", men);
        final Map<Stratum, Double> dead = army.takeLosses(0.3);
        assertTrue(dead.get(THETES) > dead.get(FARMERS));
        assertEquals(140.0, army.getSize(), 1e-6);
    }

    public void testServiceIsCapped() {
        final Community c = colony(0);
        final double max = c.getGroup(SLAVES).getSize()
            * SLAVES.getMaximumService();
        assertEquals(max, c.raiseLevy(SLAVES, 100000), 1e-6);
        assertEquals(0.0, c.getAvailableMen(SLAVES), 1e-6);
    }

    public void testTakingTooManyHasItsPrice() {
        for (Stratum s : new Stratum[] { ARISTOCRATS, ARTISANS, FARMERS,
                                         METICS, THETES, SLAVES }) {
            final Community few = colony(0), many = colony(0);
            few.addPeople(METICS, 100);
            many.addPeople(METICS, 100);
            few.raiseLevy(s, few.getGroup(s).getSize()
                * s.getToleratedService());
            many.raiseLevy(s, many.getGroup(s).getSize()
                * s.getMaximumService());
            run(few, 4);
            run(many, 4);
            assertTrue(s.name(), many.getGroup(s).getMilitancy()
                + many.getGroup(s).getConsciousness()
                > few.getGroup(s).getMilitancy()
                + few.getGroup(s).getConsciousness());
        }
    }

    public void testOverdrawnFarmersLoseTheirLand() {
        final Community few = colony(0), many = colony(0);
        few.raiseLevy(FARMERS, few.getGroup(FARMERS).getSize() * 0.2);
        many.raiseLevy(FARMERS, many.getGroup(FARMERS).getSize() * 0.5);
        run(few, 4);
        run(many, 4);
        assertTrue(many.getGroup(FARMERS).getSize()
            < few.getGroup(FARMERS).getSize() - 10);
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

    public void testDraftIsCarefulUnlessThreatened() {
        final Community c = colony(0.5);
        c.addPeople(SLAVES, 1000);
        final java.util.Map<Stratum, Double> calm = c.draft(false);
        final java.util.Map<Stratum, Double> urgent = c.draft(true);
        assertFalse(calm.containsKey(SLAVES));
        assertTrue(urgent.containsKey(SLAVES));
        calm.forEach((s, n) -> {
                assertTrue(n <= s.getToleratedService()
                    * c.getGroup(s).getSize());
                assertTrue(urgent.get(s) > n);
            });
        calm.forEach(c::raiseLevy);
        assertTrue("No second call up", c.draft(false).isEmpty());
    }

    public void testSmallTradingCityLasts() {
        final Community c = new Community(400);
        c.setResources(2, 0, 3, 2);
        c.addColonist("unit:1", null);
        c.addStore(Good.GRAIN, 2);
        c.setOpenness(0.5);
        // Two hundred years of two seasons each
        for (int t = 1; t <= 400; t++) {
            c.step((t % 2 == 0) ? Community.Season.AUTUMN
                : Community.Season.SPRING);
        }
        assertTrue("Grown, not starved: " + c.getPopulation(),
                   c.getPopulation() > 300);
        assertTrue("Restless, not paralysed: " + c.getStrikeShare(),
                   c.getStrikeShare() < 0.3);
    }

    public void testRiotsKillRiotersAndDefenders() {
        final Community c = colony(0.5);
        run(c, 2);
        assertNull("Calm city", c.getRiot());
        c.agitate(THETES, 10);
        final double thetes = c.getGroup(THETES).getSize();
        final double citizens = c.getCitizens();
        run(c, 1);
        assertNotNull(c.getRiot());
        assertEquals(THETES, c.getRiot().leaders);
        assertTrue(c.getRiot().rioters > 0);
        assertTrue(c.getRiot().others > 0);
        assertTrue(c.getGroup(THETES).getSize() < thetes);
    }

    public void testGrumblingIsNotRioting() {
        final Community c = colony(0.5);
        c.agitate(THETES, 4.5);
        run(c, 1);
        assertNull(c.getRiot());
        assertTrue(c.getStrikeShare() > 0);
    }

    private static Community.Riot riotWith(double garrisonFarmers) {
        final Community c = colony(0.5);
        run(c, 2);
        final java.util.Map<Stratum, Double> men
            = new java.util.EnumMap<>(Stratum.class);
        if (garrisonFarmers > 0) men.put(FARMERS, garrisonFarmers);
        c.setGarrison(men);
        c.agitate(THETES, 10);
        run(c, 1);
        return c.getRiot();
    }

    public void testGarrisonPutsDownRiots() {
        final Community.Riot bare = riotWith(0), held = riotWith(300);
        assertEquals(0.0, bare.suppressed, 1e-9);
        assertEquals(0.0, bare.garrisonDead, 1e-9);
        assertTrue(held.suppressed > 0.1);
        assertTrue(held.garrisonDead > 0);
        assertTrue("Rioters fall faster", held.rioters > bare.rioters);
    }

    public void testGarrisonOfRiotersHangsBack() {
        final Community c = colony(0.5);
        run(c, 2);
        final java.util.Map<Stratum, Double> men
            = new java.util.EnumMap<>(Stratum.class);
        men.put(THETES, 300.0);
        c.setGarrison(men);
        c.agitate(THETES, 10);
        run(c, 1);
        assertTrue("Thetes hardly shoot thetes",
                   c.getRiot().suppressed < 0.3 * riotWith(300).suppressed);
    }

    public void testTechNeedsItsPrerequisites() {
        final java.util.Set<Tech> known = java.util.EnumSet.noneOf(Tech.class);
        assertTrue(Tech.IRON_PLOUGH.isAvailable(known));
        assertFalse(Tech.TERRACING.isAvailable(known));
        known.add(Tech.IRON_PLOUGH);
        assertTrue(Tech.TERRACING.isAvailable(known));
        assertFalse("Already known", Tech.IRON_PLOUGH.isAvailable(known));
        assertFalse(Tech.EQUAL_LAW.isAvailable(known));
        assertEquals(known, Tech.parse(Tech.format(known)));
        for (Tech t : Tech.values()) {
            for (Tech n : t.getNeeds()) {
                assertTrue("Needs come first", n.ordinal() < t.ordinal());
            }
        }
    }

    public void testSchoolsMakeResearch() {
        final Community c = colony(0.5);
        run(c, 2);
        assertEquals(0.0, c.getResearch(), 1e-9);
        c.setAcademy(1);
        final double small = c.getResearch();
        c.setAcademy(3);
        assertTrue(small > 0 && c.getResearch() > 3 * small);
        c.agitate(THETES, 10);
        c.agitate(FARMERS, 10);
        run(c, 1);
        assertTrue("Unrest slows learning", c.getResearch() < 0.9 * 4 * small);
    }

    private static double grainAfter(java.util.Set<Tech> known) {
        final Community c = colony(0);
        c.setTechs(known);
        run(c, 4);
        return c.getStore(Good.GRAIN);
    }

    public void testStandingRules() {
        assertTrue(Standing.pressure(1500, 1) > Standing.pressure(1500, 8));
        assertEquals(0.0, Standing.pressure(1500, Standing.RANGE), 1e-9);
        assertTrue(Standing.pressure(5000, 3) > Standing.pressure(1000, 3));
        // Power frightens, soldiers more so, Greek customs calm
        assertTrue(Standing.alarm(2.0, 0.0, 0) > 0);
        assertTrue(Standing.alarm(2.0, 0.1, 0) > Standing.alarm(2.0, 0.0, 0));
        assertTrue(Standing.alarm(2.0, 0.0, 3) < Standing.alarm(2.0, 0.0, 0));
        assertTrue(Standing.alarm(0.2, 0.0, 0) < 0);
        // Splendour draws customs, but not from the hostile
        assertTrue(Standing.hellenise(20, 1.0, false)
                   > Standing.hellenise(5, 1.0, false));
        assertEquals(0.0, Standing.hellenise(20, 1.0, true), 1e-9);
        assertEquals(0, Standing.level(10));
        assertEquals(1, Standing.level(25));
        assertEquals(3, Standing.level(99));
        assertTrue(Standing.fight(3) > Standing.fight(1));
        assertEquals(1.0, Standing.fight(0), 1e-9);
        // Trade and strikes
        assertTrue(Standing.colonySplendour(3000, 0, 100, 0)
                   > Standing.colonySplendour(3000, 0, 0, 0));
        assertTrue(Standing.colonySplendour(3000, 0.5, 100, 0)
                   < Standing.colonySplendour(3000, 0, 100, 0));
        double s = 0;
        for (int i = 0; i < 100; i++) s = Standing.next(s, 10);
        assertEquals(10.0, s, 0.01);
    }

    public void testRegimesFavourTheirOwn() {
        assertTrue(Regime.OLIGARCHY.mood(Stratum.ARISTOCRATS) < 0);
        assertTrue(Regime.OLIGARCHY.mood(Stratum.THETES) > 0);
        assertTrue(Regime.TIMOCRACY.mood(Stratum.FARMERS) < 0);
        assertTrue(Regime.DEMOCRACY.mood(Stratum.THETES) < 0);
        assertTrue(Regime.DEMOCRACY.mood(Stratum.ARISTOCRATS) > 0);
        assertTrue(Regime.TYRANNY.riotLine() > 0);
        assertEquals(Regime.DEMOCRACY, Regime.of(Polis.Faction.DEMOS));
        assertEquals(Regime.TYRANNY, Regime.of(null));
        assertEquals(Regime.OLIGARCHY, Regime.parse("nonsense"));
        for (Regime r : Regime.values()) {
            assertTrue(r.trade() > 0 && r.newcomers() > 0 && r.research() > 0);
        }
    }

    public void testAffairsAreRaisedByTheSituation() {
        final Situation calm = new Situation();
        assertFalse(Affair.HUNGER.isRaised(calm));
        assertFalse(Affair.DEBT.isRaised(calm));
        assertFalse(Affair.TYRANT.isRaised(calm));
        assertTrue(Affair.ORACLE.isRaised(calm));
        final Situation bad = new Situation();
        bad.hunger = 0.3;
        bad.anger.put(Stratum.FARMERS, 4.0);
        bad.unrest = 4.0;
        assertTrue(Affair.HUNGER.isRaised(bad));
        assertTrue(Affair.DEBT.isRaised(bad));
        assertTrue(Affair.TYRANT.isRaised(bad));
        assertTrue(Affair.LAWGIVER.isRaised(bad));
        bad.regime = Regime.TYRANNY;
        assertFalse(Affair.TYRANT.isRaised(bad));
        for (Affair a : Affair.values()) {
            assertTrue(a.getOptionCount() >= 2);
            assertTrue(a.getFallback() < a.getOptionCount());
        }
    }

    public void testAssemblyChoosesSensibly() {
        // Angry farmers: cancelling debts beats letting the law take its course
        final Situation s = new Situation();
        s.anger.put(Stratum.FARMERS, 5.0);
        s.anger.put(Stratum.ARISTOCRATS, 1.0);
        assertTrue(Affair.DEBT.score(0, s) > Affair.DEBT.score(1, s));
        // A tyrant is wanted only when the polis is in a bad way
        final Situation fine = new Situation();
        assertTrue(Affair.TYRANT.score(1, fine) > Affair.TYRANT.score(0, fine));
        final Situation broken = new Situation();
        broken.stasis = 6.0;
        assertTrue(Affair.TYRANT.score(0, broken) > Affair.TYRANT.score(0, fine));
    }

    public void testDiscontentBuildsWhenTheRulersAreWeak() {
        final Situation s = new Situation();
        s.regime = Regime.OLIGARCHY;
        s.backing = 0.6;
        assertTrue(s.stasisChange() < 0);
        s.backing = 0.1;
        assertTrue(s.stasisChange() > 1.0);
        s.regime = Regime.TYRANNY;
        s.unrest = 1.0;
        assertTrue(s.stasisChange() < 0);
        s.unrest = 8.0;
        assertTrue(s.stasisChange() > 1.0);
    }

    public void testTechsChangeTheCity() {
        final java.util.Set<Tech> none = java.util.EnumSet.noneOf(Tech.class);
        assertTrue(grainAfter(java.util.EnumSet.of(Tech.IRON_PLOUGH))
                   > grainAfter(none));
        final Community plain = colony(0.5), taught = colony(0.5);
        taught.setTechs(java.util.EnumSet.of(Tech.CITIZEN_MILITIA));
        assertEquals(plain.getTolerated(FARMERS) + 0.05,
                     taught.getTolerated(FARMERS), 1e-9);
        plain.agitate(THETES, 5.8);
        taught.setTechs(java.util.EnumSet.of(Tech.WRITTEN_LAWS,
                                            Tech.COUNCIL_OF_ELDERS));
        taught.agitate(THETES, 5.8);
        run(plain, 1);
        run(taught, 1);
        assertNull("The council keeps the peace", taught.getRiot());
    }
}
