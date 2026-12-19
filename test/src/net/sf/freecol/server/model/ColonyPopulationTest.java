package net.sf.freecol.server.model;

import net.sf.freecol.common.networking.RaiseArmyMessage;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.LandBarter;
import net.sf.freecol.common.model.CombatModel;
import java.util.Map;
import java.util.List;
import java.util.EnumMap;
import java.util.ArrayList;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.pop.Situation;
import net.sf.freecol.common.model.pop.Regime;
import net.sf.freecol.common.model.pop.Affair;
import net.sf.freecol.common.model.pop.Good;
import net.sf.freecol.common.model.pop.Goodwill;
import net.sf.freecol.common.model.SimpleCombatModel;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.ProductionType;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.WorkLocation;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.model.pop.Tech;
import net.sf.freecol.common.networking.SetResearchMessage;
import net.sf.freecol.common.networking.SetColonyPolicyMessage;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


public class ColonyPopulationTest extends FreeColTestCase {

    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        // The calendar is global, so put the standard one back.
        Turn.initialize(1492, 1600, 2);
        super.tearDown();
    }

    /** Found a colony of three, using only the given rules' own types. */
    private Colony found(String rules) {
        Specification spec = spec(rules);
        Turn.initialize(spec.getInteger("model.option.startingYear"),
                        spec.getInteger("model.option.seasonYear"), 2);
        ServerGame game = ServerTestHelper.startServerGame(getTestMap(
                spec.getTileType("model.tile.plains")), spec);
        Player player = game.getPlayerByNationId("apoikia".equals(rules)
            ? "model.nation.miletus" : "model.nation.dutch");
        Tile tile = game.getMap().getTile(5, 8);
        Colony colony = new ServerColony(game, player, "Test", tile);
        player.addSettlement(colony);
        colony.placeSettlement(true);
        for (int i = 0; i < 3; i++) {
            new ServerUnit(game, tile, player, spec.getDefaultUnitType(player))
                .setLocation(colony);
        }
        return colony;
    }

    public void testColoniesGainGroups() {
        Colony colony = found("apoikia");
        assertNull(colony.getCommunity());
        ServerTestHelper.newTurn();
        Community c = colony.getCommunity();
        assertNotNull(c);
        assertEquals(1500.0, c.getPopulation(), 25.0);
        assertTrue(c.getGroup(Stratum.FARMERS).getSize() > 500);
        double before = c.getPopulation();
        ServerTestHelper.newTurn();
        assertTrue(colony.getCommunity().getPopulation() > before);
    }

    public void testGroupsDoTheProducing() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        Specification spec = colony.getSpecification();
        GoodsType hammers = spec.getGoodsType("model.goods.hammers");
        GoodsType food = spec.getPrimaryFoodType();
        double made = colony.getCommunity().getOutput()
            .get(hammers.getId());
        assertEquals((int)Math.round(made),
                     colony.getNetProductionOf(hammers));
        // Colonists neither farm nor eat from the warehouse
        assertEquals(0, colony.getNetProductionOf(food));
        for (WorkLocation wl : colony.getAllWorkLocationsList()) {
            assertNotNull(wl.getProductionInfo());
        }
        int before = colony.getGoodsCount(hammers);
        ServerTestHelper.newTurn();
        assertTrue(colony.getGoodsCount(hammers) > before);
    }

    public void testGovernmentOrders() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        new SetColonyPolicyMessage(colony, 0.3, 0.15, 0.05, 1.0,
                                   Stratum.ARTISANS)
            .serverHandler(ServerTestHelper.getServer(), player);
        Community c = colony.getCommunity();
        assertEquals(0.3, c.getTax(Community.Tier.RICH), 1e-9);
        assertEquals(0.05, c.getTax(Community.Tier.POOR), 1e-9);
        assertEquals(1.0, c.getOpenness(), 1e-9);
        assertEquals(Stratum.ARTISANS, c.getFocus());
        Community saved = colony.copy(colony.getGame(), Colony.class)
            .getCommunity();
        assertEquals(0.3, saved.getTax(Community.Tier.RICH), 1e-9);
        assertEquals(Stratum.ARTISANS, saved.getFocus());
        assertEquals(c.getOutput(), saved.getOutput());
    }

    private Unit raise(Colony colony, double farmers) {
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        men.put(Stratum.FARMERS, farmers);
        new RaiseArmyMessage(colony, men)
            .serverHandler(ServerTestHelper.getServer(), player);
        for (Unit u : colony.getTile().getUnitList()) {
            if (u.getArmy() != null) return u;
        }
        return null;
    }

    public void testRiotsBurnAndKill() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        Community c = colony.getCommunity();
        c.agitate(Stratum.THETES, 10);
        c.agitate(Stratum.FARMERS, 10);
        int buildings = colony.getBurnableBuildings().size();
        double people = c.getPopulation();
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        ChangeSet cs = new ChangeSet();
        ColonyPopulation.csNewSeason(colony, new java.util.Random(7), cs);
        assertNotNull(c.getRiot());
        assertTrue(c.getRiot().rioters > 0 && c.getRiot().others > 0);
        assertTrue(c.getPopulation() < people);
        assertTrue("Buildings burned",
                   colony.getBurnableBuildings().size() < buildings
                   || buildings == 0);
    }

    public void testLevyAtHomeHoldsRiotersAndBleeds() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        Unit army = raise(colony, 300);
        assertNotNull(army);
        Community c = colony.getCommunity();
        c.agitate(Stratum.THETES, 10);
        ChangeSet cs = new ChangeSet();
        ColonyPopulation.csNewSeason(colony, new java.util.Random(3), cs);
        assertNotNull(c.getRiot());
        assertTrue(c.getRiot().suppressed > 0);
        assertTrue("Garrison lost men", army.getArmy().getSize() < 300);
    }

    public void testAcademiesResearchAndComputerPlayersLearn() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        assertEquals(0, ColonyPopulation.academyLevel(colony));
        player.setAI(true);
        player.setResearch(1000);
        ChangeSet cs = new ChangeSet();
        player.csStudy(cs);
        assertEquals("Chose and learned one", 1, player.getTechs().size());
        assertNotNull("Chose the next", player.getResearching());
        Player copy = player.copy(player.getGame(), Player.class);
        assertEquals(player.getTechs(), copy.getTechs());
        assertEquals(player.getResearching(), copy.getResearching());
        assertEquals(player.getResearch(), copy.getResearch(), 1e-9);
    }

    public void testABuiltSchoolMakesResearchSeasonBySeason() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        player.setAI(false);
        final Tech plough = Tech.IRON_PLOUGH;
        new SetResearchMessage(plough)
            .serverHandler(ServerTestHelper.getServer(), player);
        ServerTestHelper.newTurn();
        assertEquals("No school, no points", 0.0, player.getResearch(), 1e-9);

        Specification spec = colony.getSpecification();
        colony.addBuilding(new ServerBuilding(colony.getGame(), colony,
            spec.getBuildingType("model.building.schoolhouse")));
        assertEquals(1, ColonyPopulation.academyLevel(colony));
        // A fresh, unmanaged city riots within a few seasons and burns its
        // school, so look at the quiet first seasons and then top the pool up.
        double last = 0;
        for (int i = 0; i < 2; i++) {
            ServerTestHelper.newTurn();
            assertTrue("Points pile up", player.getResearch() > last);
            last = player.getResearch();
        }
        assertTrue("A level 1 school makes a few points a season",
                   last > 1.0 && last < 10.0);
        assertTrue(player.getTechs().isEmpty());
        player.setResearch(player.getResearch() + 30);
        if (ColonyPopulation.academyLevel(colony) == 0) {
            colony.addBuilding(new ServerBuilding(colony.getGame(), colony,
                spec.getBuildingType("model.building.schoolhouse")));
        }
        ServerTestHelper.newTurn();
        assertTrue("Iron plough learned", player.getTechs().contains(plough));
        assertNull("Nothing chosen next", player.getResearching());
        assertTrue("Cost was taken off", player.getResearch() < 20);
    }

    private ServerPlayer humanPolis(Colony colony) {
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        player.setAI(false);
        ServerTestHelper.newTurn();
        return player;
    }

    public void testAnsweringAMatterMovesTheClasses() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        final Community c = colony.getCommunity();
        final double farmers = c.getGroup(Stratum.FARMERS).getMilitancy();
        final double nobles = c.getGroup(Stratum.ARISTOCRATS).getMilitancy();
        player.setPendingEvent(Affair.DEBT);
        assertTrue(PolisPolitics.csAnswer(player, 0, new ChangeSet()));
        assertNull("The matter is settled", player.getPendingEvent());
        assertTrue(c.getGroup(Stratum.FARMERS).getMilitancy() < farmers);
        assertTrue(c.getGroup(Stratum.ARISTOCRATS).getMilitancy() > nobles);
        assertFalse("Nothing left to answer",
            PolisPolitics.csAnswer(player, 0, new ChangeSet()));
        player.setPendingEvent(Affair.DEBT);
        assertFalse("No such choice",
            PolisPolitics.csAnswer(player, 9, new ChangeSet()));
    }

    public void testALawgiverBringsWrittenLaws() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        assertFalse(player.getTechs().contains(Tech.WRITTEN_LAWS));
        player.setPendingEvent(Affair.LAWGIVER);
        PolisPolitics.csAnswer(player, 0, new ChangeSet());
        assertTrue(player.getTechs().contains(Tech.WRITTEN_LAWS));
    }

    public void testReformChangesWhoIsContent() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        final Community c = colony.getCommunity();
        assertTrue("A new polis is governed by its strongest faction",
                   player.isGoverned());
        player.setRegime(Regime.OLIGARCHY);
        player.setQuiet(0);
        assertFalse("Too soon",
            PolisPolitics.csReform(player, Regime.DEMOCRACY, false, new ChangeSet()));
        player.setQuiet(20);
        final double thetes = c.getGroup(Stratum.THETES).getMilitancy();
        final double nobles = c.getGroup(Stratum.ARISTOCRATS).getMilitancy();
        assertTrue(PolisPolitics.csReform(player, Regime.DEMOCRACY, false,
                                          new ChangeSet()));
        assertEquals(Regime.DEMOCRACY, player.getRegime());
        assertTrue(c.getGroup(Stratum.THETES).getMilitancy() < thetes);
        assertTrue(c.getGroup(Stratum.ARISTOCRATS).getMilitancy() > nobles);
        assertEquals(0, player.getQuiet());
        assertFalse("Already so",
            PolisPolitics.csReform(player, Regime.DEMOCRACY, true, new ChangeSet()));
    }

    public void testAMatterLapsesIfNobodyAnswers() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        player.setPendingEvent(Affair.ORACLE);
        for (int i = 0; i <= Situation.PATIENCE; i++) ServerTestHelper.newTurn();
        assertTrue("Settled by the assembly: " + player.getPendingEvent(),
            player.getPendingEvent() != Affair.ORACLE);
    }

    public void testComputerPolisesAnswerForThemselves() {
        Colony colony = found("apoikia");
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        player.setAI(true);
        ServerTestHelper.newTurn();
        player.setPendingEvent(Affair.DEBT);
        ServerTestHelper.newTurn();
        assertTrue("An AI settles it within a season",
                   player.getPendingEvent() != Affair.DEBT);
    }

    public void testMattersAreRaisedOverTime() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        boolean raised = false;
        for (int i = 0; i < 80 && !raised; i++) {
            ServerTestHelper.newTurn();
            raised = player.getPendingEvent() != null;
        }
        assertTrue("Something came before the assembly", raised);
    }

    public void testAStrongRulerWithNoBackingSplitsTheAssembly() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        player.setStasis(9.9);
        player.setQuiet(10);
        ServerTestHelper.newTurn();
        assertEquals(Affair.CLASH, player.getPendingEvent());
    }

    public void testApoikiaHasNoCrownAndNoFoundingFathers() {
        Colony colony = found("apoikia");
        Specification spec = colony.getSpecification();
        assertFalse(spec.hasCrown());
        assertTrue(spec.getFoundingFathers().isEmpty());
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        assertNull("No king", player.getMonarch());
        assertEquals(0, player.getTax());
        assertNull(player.getREFUnits());
        assertEquals(0.0, player.getRebelStrengthRatio(false), 1e-9);
        assertTrue(player.getOfferedFathers().isEmpty());
        for (int i = 0; i < 40; i++) ServerTestHelper.newTurn();
        assertEquals("Still no tax", 0, player.getTax());
        assertTrue(colony.getCommunity() != null);
        // Nobody can rebel without a crown
        assertTrue(ServerTestHelper.getInGameController()
            .declareIndependence(player, "Free", "Land")
            .toString().length() > 0);
        assertFalse(player.isRebel());
    }

    public void testOtherRulesKeepTheirKing() {
        Colony colony = found("freecol");
        Specification spec = colony.getSpecification();
        assertTrue(spec.hasCrown());
        assertFalse(spec.getFoundingFathers().isEmpty());
        assertNotNull(colony.getOwner().getMonarch());
    }

    private IndianSettlement meetNeighbours(Colony colony, int x) {
        final Game game = colony.getGame();
        final Player polis = colony.getOwner();
        final Player sicels = game.getPlayerByNationId("model.nation.sicel");
        polis.setStance(sicels, Stance.PEACE);
        sicels.setStance(polis, Stance.PEACE);
        IndianSettlement camp = new FreeColTestCase.IndianSettlementBuilder(game)
            .player(sicels).settlementTile(game.getMap().getTile(x, 8))
            .initialBravesInCamp(3).build();
        camp.setAlarm(polis, new Tension(Tension.TENSION_MIN));
        return camp;
    }

    public void testNeighboursTakeUpGreekCustomsAndGrowWary() {
        Colony colony = found("apoikia");
        IndianSettlement camp = meetNeighbours(colony, 8);
        final Player polis = colony.getOwner();
        assertEquals(0.0, camp.getHellenisation(), 1e-9);
        for (int i = 0; i < 40; i++) ServerTestHelper.newTurn();
        assertTrue("The polis grows splendid", polis.getSplendour() > 0.1);
        assertTrue("Customs spread: " + camp.getHellenisation(),
                   camp.getHellenisation() > 1.0);
        assertTrue(camp.getHellenisation() <= 100.0);
    }

    public void testBigPolisFrightensNeighboursAndArmiesMore() {
        Colony colony = found("apoikia");
        IndianSettlement camp = meetNeighbours(colony, 7);
        final Player polis = colony.getOwner();
        ServerTestHelper.newTurn();
        colony.getCommunity().addPeople(Stratum.FARMERS, 8000);
        final int before = camp.getAlarm(polis).getValue();
        ServerTestHelper.newTurn();
        final int after = camp.getAlarm(polis).getValue();
        assertTrue("A big city is a threat: " + before + " -> " + after,
                   after > before);
    }

    public void testNeighboursOutOfRangeAreLeftAlone() {
        Colony colony = found("apoikia");
        Game game = colony.getGame();
        // Far from the colony at (5,8)
        IndianSettlement camp = meetNeighbours(colony, 18);
        Tension before = camp.getAlarm(colony.getOwner());
        final int value = before.getValue();
        for (int i = 0; i < 20; i++) ServerTestHelper.newTurn();
        assertEquals(0.0, camp.getHellenisation(), 1e-9);
        assertEquals(value, camp.getAlarm(colony.getOwner()).getValue());
    }

    public void testAngryNeighboursDoNotAdoptOurWays() {
        Colony colony = found("apoikia");
        IndianSettlement camp = meetNeighbours(colony, 8);
        final Player polis = colony.getOwner();
        for (int i = 0; i < 20; i++) {
            camp.setAlarm(polis, new Tension(Tension.Level.HATEFUL.getLimit()));
            ServerTestHelper.newTurn();
        }
        assertEquals(0.0, camp.getHellenisation(), 1e-9);
    }

    public void testGreekCustomsMakeWarriorsFightBetter() {
        Colony colony = found("apoikia");
        IndianSettlement camp = meetNeighbours(colony, 8);
        final Game game = colony.getGame();
        Unit brave = camp.getOwnedUnitList().get(0);
        final SimpleCombatModel model = new SimpleCombatModel();
        final Unit target = colony.getUnitList().get(0);
        final double plain = model.getOffencePower(brave, target);
        camp.setHellenisation(80.0);
        assertEquals(3, camp.getHellenisationLevel());
        final double greek = model.getOffencePower(brave, target);
        assertTrue("Greek ways: " + plain + " -> " + greek, greek > plain * 1.3);
    }

    public void testHellenisedNeighboursSendEnvoys() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        IndianSettlement camp = meetNeighbours(colony, 8);
        assertNull("Plain neighbours send nobody", PolisPolitics.envoy(player));
        assertFalse(PolisPolitics.situation(player).envoys);
        camp.setHellenisation(30.0);
        assertSame(camp, PolisPolitics.envoy(player));
        assertTrue(Affair.EMBASSY.isRaised(PolisPolitics.situation(player)));

        player.setPendingEvent(Affair.EMBASSY);
        camp.setAlarm(player, new Tension(400));
        PolisPolitics.csAnswer(player, 0, new ChangeSet());
        assertTrue("Gifts calm them", camp.getAlarm(player).getValue() < 400);

        player.setPendingEvent(Affair.EMBASSY);
        final double greek = camp.getHellenisation();
        PolisPolitics.csAnswer(player, 1, new ChangeSet());
        assertTrue("Tutors spread customs", camp.getHellenisation() > greek + 5);

        player.setPendingEvent(Affair.EMBASSY);
        final int before = camp.getAlarm(player).getValue();
        PolisPolitics.csAnswer(player, 2, new ChangeSet());
        assertTrue("Rebuff angers", camp.getAlarm(player).getValue() > before);

        camp.setAlarm(player, new Tension(Tension.TENSION_MAX));
        assertNull("Enemies send no envoys", PolisPolitics.envoy(player));
    }

    public void testColonyStartsBareAndTechsUnlockBuildings() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        final Specification spec = colony.getSpecification();
        final String[] bare = { "blacksmithHouse", "tobacconistHouse",
            "weaverHouse", "distillerHouse", "furTraderHouse", "chapel",
            "depot" };
        for (String id : bare) {
            assertNull(id + " is not there at the start", colony.getBuilding(
                spec.getBuildingType("model.building." + id)));
        }
        for (String id : new String[] { "townHall", "carpenterHouse",
                                        "country" }) {
            assertNotNull(id + " is", colony.getBuilding(
                spec.getBuildingType("model.building." + id)));
        }
        final BuildingType smith
            = spec.getBuildingType("model.building.blacksmithHouse");
        assertFalse("Needs the iron plough", colony.canBuild(smith));
        player.addTech(Tech.IRON_PLOUGH);
        assertTrue(colony.canBuild(smith));
        assertTrue("Chapel needs no tech",
            colony.canBuild(spec.getBuildingType("model.building.chapel")));
        assertEquals(Tech.PHALANX_DRILL, Tech.unlockedBy(
            "model.building.stockade"));
        assertFalse("Still waits for the wheel", colony.canBuild(
            spec.getBuildingType("model.building.blacksmithShop")));
    }

    public void testBricksAreFiredFromClayAndGreatBuildingsNeedStone() {
        final Specification spec = FreeColTestCase.spec("apoikia");
        final BuildingType kiln
            = spec.getBuildingType("model.building.carpenterHouse");
        final ProductionType pt = kiln.getAvailableProductionTypes(false)
            .get(0);
        assertEquals("model.goods.furs", pt.getInputList().get(0)
            .getType().getId());
        assertEquals("model.goods.hammers", pt.getOutputList().get(0)
            .getType().getId());
        final BuildingType smithy
            = spec.getBuildingType("model.building.blacksmithHouse");
        assertEquals("Ore and timber", 2, smithy.getAvailableProductionTypes(
            false).get(0).getInputList().size());
        final BuildingType church
            = spec.getBuildingType("model.building.church");
        assertTrue(church.getRequiredGoodsList().stream().anyMatch(
            ag -> ag.getType().getId().equals("model.goods.silver")));
        assertTrue("Hills give stone", spec.getTileType("model.tile.hills")
            .getAvailableProductionTypes(false).stream().anyMatch(
                p -> p.getOutputList().stream().anyMatch(
                    ag -> ag.getType().getId().equals("model.goods.silver"))));
        assertTrue("Ships need sailcloth", spec.getUnitType(
            "model.unit.caravel").getRequiredGoodsList().stream().anyMatch(
            ag -> ag.getType().getId().equals("model.goods.cloth")));
    }

    public void testNoCoinBeforeCoinage() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        assertFalse(player.isMonetary());
        final int immigration = player.getImmigration();
        player.modifyGold(400);
        assertEquals("No coin to be had", 0, player.getGold());
        assertTrue("Trade draws people instead",
                   player.getImmigration() > immigration);
        player.addTech(Tech.COINAGE);
        assertTrue(player.isMonetary());
        player.modifyGold(400);
        assertEquals(400, player.getGold());
    }

    public void testFavourIsGivenAndRepaidInKind() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        IndianSettlement camp = meetNeighbours(colony, 8);
        assertFalse(camp.canAfford(player, 10));
        camp.addGoodwill(player, 60.0);
        assertTrue(camp.canAfford(player, 50));
        assertFalse(camp.canAfford(player, 61));
        assertEquals("Survives the net", 60.0, camp.getGoodwill(player), 1e-9);

        final Community c = colony.getCommunity();
        final double grain = c.getStore(Good.GRAIN);
        PolisImperium.csNewSeason(player, new java.util.Random(1),
                                  new ChangeSet());
        assertTrue("Repaid in grain", c.getStore(Good.GRAIN) > grain);
        assertTrue("Balance falls", camp.getGoodwill(player) < 55.0);
        assertTrue(camp.getGoodwill(player) > 0.0);

        camp.setGoodwill(player, -60.0);
        camp.setAlarm(player, new Tension(Tension.TENSION_MIN));
        PolisImperium.csNewSeason(player, new java.util.Random(1),
                                  new ChangeSet());
        assertTrue("An unpaid debt breeds resentment",
                   camp.getAlarm(player).getValue() > 0);
    }

    public void testClientsStayCalm() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        IndianSettlement camp = meetNeighbours(colony, 8);
        camp.setGoodwill(player, 200.0);
        assertTrue(Goodwill.isClient(camp.getGoodwill(player)));
        camp.setAlarm(player, new Tension(650));
        PolisImperium.csNewSeason(player, new java.util.Random(1),
                                  new ChangeSet());
        assertTrue("A client is soothed", camp.getAlarm(player).getValue() < 650);
    }

    public void testFearfulAndResentfulNeighboursComeToTheGate() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        IndianSettlement camp = meetNeighbours(colony, 8);
        assertNull(PolisPolitics.neighbour(player, PolisPolitics.Role.DEMANDER));
        camp.setAlarm(player, new Tension(550));
        assertNull("Content neighbours do not demand",
            PolisPolitics.neighbour(player, PolisPolitics.Role.DEMANDER));
        camp.setAlarm(player, new Tension(650));
        assertSame(camp, PolisPolitics.neighbour(player,
                                              PolisPolitics.Role.DEMANDER));
        assertTrue(Affair.DEMAND.isRaised(PolisPolitics.situation(player)));

        player.setPendingEvent(Affair.DEMAND);
        PolisPolitics.csAnswer(player, 2, new ChangeSet());
        assertTrue("Gifts buy friendship", camp.getGoodwill(player) >= 25.0);
        assertNull("A friend makes no demands", PolisPolitics.neighbour(player,
                                              PolisPolitics.Role.DEMANDER));
    }

    public void testClientTribesRaiseArmiesOfTheirOwn() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        ServerPlayer player = humanPolis(colony);
        IndianSettlement camp = meetNeighbours(colony, 8);
        Player enemy = null;
        for (Player p : colony.getGame().getLiveEuropeanPlayerList()) {
            if (p != player) enemy = p;
        }
        final int braves = camp.getOwnedUnitList().size();
        assertTrue(braves >= 2);
        camp.setGoodwill(player, 200.0);
        assertNotNull("No war to fight",
            PolisImperium.whyNotCall(player, colony, camp));
        setWar(player, enemy, Stance.WAR);
        camp.setGoodwill(player, 20.0);
        assertEquals("not a client",
                     PolisImperium.whyNotCall(player, colony, camp));
        camp.setGoodwill(player, 200.0);
        assertNull(PolisImperium.whyNotCall(player, colony, camp));

        ServerTestHelper.getServer().getInGameController()
            .callWarriors(player, colony, camp);
        final Unit army = armyOf(colony);
        assertNotNull("An army of their own", army);
        assertTrue(army.getArmy().isTribal());
        final int lent = braves / 2;
        assertEquals(braves - lent, camp.getOwnedUnitList().size());
        assertEquals(60.0 * lent, army.getArmy().getWarriors(), 1e-9);
        assertEquals("The favour is spent", 175.0,
                     camp.getGoodwill(player), 1e-9);
        assertTrue(army.getArmy().getOffence() > 0.0);
        assertEquals("Only one at a time", "already called",
                     PolisImperium.whyNotCall(player, colony, camp));

        // A battle costs them men, and they come home with what is left
        player.csArmyLosses(army, 0.5, new ChangeSet());
        assertEquals(30.0 * lent, army.getArmy().getWarriors(), 1e-9);
        ServerTestHelper.getServer().getInGameController()
            .disbandUnit(player, army);
        assertNull(armyOf(colony));
        final int home = camp.getOwnedUnitList().size();
        assertTrue("Survivors rejoin", home > braves - lent);
        assertTrue("The dead stay dead", home <= braves);
    }

    public void testLandIsBoughtWithGoods() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        IndianSettlement camp = meetNeighbours(colony, 3);
        Tile land = null;
        for (Tile t : camp.getTile().getSurroundingTiles(1)) {
            if (!t.hasSettlement() && t.getOwner() == camp.getOwner()) {
                land = t;
                break;
            }
        }
        assertNotNull(land);
        final int price = 40;
        assertNull("Nothing to give", LandBarter.plan(player, land, price));
        assertFalse(LandBarter.canPay(player, land, price));

        final Specification spec = colony.getSpecification();
        GoodsType wood = null;
        for (GoodsType gt : spec.getGoodsTypeList()) {
            if (gt.isStorable() && !gt.getMilitary() && !gt.isFoodType()
                && gt.getInputType() == null && !gt.isTradeGoods()) {
                wood = gt;
                break;
            }
        }
        assertNotNull(wood);
        colony.addGoods(wood, 100);
        final java.util.Map<GoodsType, Integer> plan
            = LandBarter.plan(player, land, price);
        assertNotNull(plan);
        int worth = 0;
        for (java.util.Map.Entry<GoodsType, Integer> e : plan.entrySet()) {
            assertTrue("Never more than half a store",
                       e.getValue() <= colony.getGoodsCount(e.getKey()) / 2);
            worth += e.getValue() * LandBarter.value(e.getKey(), camp);
        }
        assertTrue(worth >= price);

        // Favour pays first
        camp.setGoodwill(player, 30.0);
        final java.util.Map<GoodsType, Integer> less
            = LandBarter.plan(player, land, price);
        assertTrue(less.values().stream().mapToInt(Integer::intValue).sum()
                   < plan.values().stream().mapToInt(Integer::intValue).sum());

        final GoodsType given = less.keySet().iterator().next();
        final int stock = colony.getGoodsCount(given);
        player.csClaimLand(land, colony, price, new ChangeSet());
        assertSame("The land is ours", player, land.getOwner());
        assertTrue("The goods are gone", colony.getGoodsCount(given) < stock);
        assertTrue("The favour is used", camp.getGoodwill(player) < 1.0);
        assertEquals("No coin changed hands", 0, player.getGold());
    }

    public void testHellenisedBravesBecomeCitizenHoplites() {
        Colony colony = found("apoikia");
        IndianSettlement camp = meetNeighbours(colony, 8);
        final UnitType hoplite = colony.getSpecification()
            .getUnitType("model.unit.nativeHoplite");
        assertNotNull(hoplite);
        assertTrue("Not a default unit", !hoplite.isDefaultUnitType());
        ((ServerIndianSettlement)camp).addUnits(3);
        final int men = camp.getOwnedUnitList().size();
        assertEquals(6, men);
        PolisStanding.csCitizens(camp, new ChangeSet());
        assertEquals("Plain customs: braves stay braves", 0, citizens(camp, hoplite));

        camp.setHellenisation(55.0); // second level
        for (int i = 0; i < 10; i++) PolisStanding.csCitizens(camp, new ChangeSet());
        assertEquals("Half become citizens", men / 2, citizens(camp, hoplite));

        camp.setHellenisation(80.0); // third level
        PolisStanding.csCitizens(camp, new ChangeSet());
        final int one = citizens(camp, hoplite);
        assertTrue("A few each season", one > men / 2 && one < men);
        for (int i = 0; i < 10; i++) PolisStanding.csCitizens(camp, new ChangeSet());
        assertEquals("All become citizens", men, citizens(camp, hoplite));

        ((ServerIndianSettlement)camp).addUnits(2);
        assertEquals("The newborn are citizens", men + 2,
                     citizens(camp, hoplite));
    }

    private static int citizens(IndianSettlement camp, UnitType type) {
        int n = 0;
        for (Unit u : camp.getOwnedUnitList()) if (u.getType() == type) n++;
        return n;
    }

    public void testHellenisedArtIsInPlace() throws Exception {
        final java.util.Properties props = new java.util.Properties();
        try (java.io.FileInputStream in
                 = new java.io.FileInputStream("data/default/resources.properties")) {
            props.load(in);
        }
        int found = 0;
        for (String key : props.stringPropertyNames()) {
            if (key.contains(".greek") || key.contains("nativeHoplite")) {
                found++;
                assertTrue(key, new java.io.File("data/default/"
                    + props.getProperty(key)).isFile());
            }
        }
        assertEquals(12 + 4, found);
    }

    public void testComputerPolisesCourtTheirNeighbours() {
        Colony colony = found("apoikia");
        ServerPlayer player = humanPolis(colony);
        player.setAI(true);
        IndianSettlement camp = meetNeighbours(colony, 8);
        GoodsType good = null;
        for (GoodsType gt : colony.getSpecification().getGoodsTypeList()) {
            if (gt.isStorable() && !gt.getMilitary() && !gt.isFoodType()) {
                good = gt;
                break;
            }
        }
        colony.addGoods(good, 200);
        final int stock = colony.getGoodsCount(good);
        // Seasons until the polis feels like dealing
        final java.util.Random dice = new java.util.Random(7);
        for (int i = 0; i < 60 && camp.getGoodwill(player) <= 0.0; i++) {
            PolisImperium.csAiDiplomacy(player, dice, new ChangeSet());
        }
        assertTrue("Favour is owed", camp.getGoodwill(player) > 0.0);
        assertTrue("From the warehouse", colony.getGoodsCount(good) < stock);
        assertTrue("A reserve is kept", colony.getGoodsCount(good) >= 4);

        // Friends already close enough are left alone
        camp.setGoodwill(player, 150.0);
        final double owed = camp.getGoodwill(player);
        for (int i = 0; i < 40; i++) {
            PolisImperium.csAiDiplomacy(player, dice, new ChangeSet());
        }
        assertEquals(owed, camp.getGoodwill(player), 1e-9);
    }

    public void testChoosingWhatToStudy() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        player.setAI(false);
        new net.sf.freecol.common.networking.SetResearchMessage(
            net.sf.freecol.common.model.pop.Tech.TERRACING)
            .serverHandler(ServerTestHelper.getServer(), player);
        assertNull("Locked", player.getResearching());
        new net.sf.freecol.common.networking.SetResearchMessage(
            net.sf.freecol.common.model.pop.Tech.IRON_PLOUGH)
            .serverHandler(ServerTestHelper.getServer(), player);
        assertEquals(net.sf.freecol.common.model.pop.Tech.IRON_PLOUGH,
                     player.getResearching());
    }

    public void testRaisingAndDisbandingAnArmy() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        Community c = colony.getCommunity();
        double people = c.getPopulation();
        Unit army = raise(colony, 200);
        assertNotNull(army);
        assertEquals(200.0, army.getArmy().getSize(), 1e-6);
        assertEquals(200.0, c.getLevy(), 1e-6);
        assertEquals(people, c.getPopulation(), 1e-6);
        assertTrue(army.isOffensiveUnit() && army.isDefensiveUnit());
        assertFalse(army.isPerson());
        Unit copy = army.copy(army.getGame(), Unit.class);
        assertEquals(army.getArmy().getMen(), copy.getArmy().getMen());
        assertEquals(colony.getId(), copy.getArmy().getHomeId());

        ServerTestHelper.newTurn();
        assertEquals(200.0, colony.getCommunity().getLevy(), 1e-6);
        ServerTestHelper.getInGameController()
            .disbandUnit((ServerPlayer)colony.getOwner(), army);
        assertEquals(0.0, colony.getCommunity().getLevy(), 1e-6);
    }

    public void testTooFewMenMakeNoArmy() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        assertNull(raise(colony, 25));
        assertEquals(0.0, colony.getCommunity().getLevy(), 1e-6);
    }

    public void testBattleBleedsTheCity() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        Unit army = raise(colony, 400);
        assertNotNull(army);
        Game game = colony.getGame();
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        double people = colony.getCommunity().getPopulation();

        ServerPlayer enemy = null;
        for (Player p : game.getLiveEuropeanPlayerList()) {
            if (p != player) enemy = (ServerPlayer)p;
        }
        Tile tile = null;
        for (Tile t : colony.getTile().getSurroundingTiles(1)) {
            if (t.isLand() && t.getSettlement() == null) tile = t;
        }
        ServerUnit foe = new ServerUnit(game, tile, enemy,
            colony.getSpecification().getUnitType("model.unit.artillery"));
        assertTrue(game.getCombatModel().getDefencePower(foe, army)
            >= army.getArmy().getDefence());
        List<CombatModel.CombatEffectType> crs = new ArrayList<>();
        crs.add(CombatModel.CombatEffectType.WIN);
        crs.add(CombatModel.CombatEffectType.SLAUGHTER_UNIT);
        enemy.csCombat(foe, army, crs, null, new ChangeSet());

        assertFalse(army.isDisposed());
        assertEquals(260.0, army.getArmy().getSize(), 1e-6);
        assertEquals(people - 140, colony.getCommunity().getPopulation(), 1e-6);
        assertEquals(260.0, colony.getCommunity().getLevy(), 1e-6);
    }

    public void testPlayersDoNotArmColonists() {
        Colony colony = found("apoikia");
        Unit settler = colony.getUnitList().get(0);
        Role soldier = colony.getSpecification().getRole("model.role.soldier");
        ((ServerPlayer)colony.getOwner()).setAI(false);
        assertFalse(settler.roleIsAvailable(soldier));
    }

    private static Unit armyOf(Colony colony) {
        for (Unit u : colony.getOwner().getUnitSet()) {
            if (u.getArmy() != null && !u.isDisposed()) return u;
        }
        return null;
    }

    private static void setWar(Player a, Player b, Stance stance) {
        a.setStance(b, stance);
        b.setStance(a, stance);
    }

    public void testComputerPlayersLevyInSeason() {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        Game game = colony.getGame();
        ServerPlayer player = (ServerPlayer)colony.getOwner();
        player.setAI(true);
        EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper.getServer()
            .getAIMain().getAIPlayer(player);
        Player enemy = null;
        for (Player p : game.getLiveEuropeanPlayerList()) {
            if (p != player) enemy = p;
        }
        if (game.getTurn().getSeason() == 1) ServerTestHelper.newTurn();
        game.setCurrentPlayer(player);

        ai.manageLevies(new LogBuilder(0));
        assertNull("No army in peacetime", armyOf(colony));

        setWar(player, enemy, Stance.WAR);
        ai.manageLevies(new LogBuilder(0));
        Unit army = armyOf(colony);
        assertNotNull("Spring muster", army);
        Community c = colony.getCommunity();
        for (Stratum s : Stratum.values()) {
            assertTrue(c.getServiceShare(s) <= c.getTolerated(s));
        }
        ai.manageLevies(new LogBuilder(0));
        assertSame("One army to a colony", army, armyOf(colony));

        setWar(player, enemy, Stance.PEACE);
        ai.manageLevies(new LogBuilder(0));
        assertNull("Peace ends service", armyOf(colony));
        assertEquals(0.0, c.getLevy(), 1e-6);
    }

    public void testStandardRulesAreUnaffected() {
        Colony colony = found("freecol");
        ServerTestHelper.newTurn();
        assertNull(colony.getCommunity());
    }

    public void testGroupsSurviveSaving() throws Exception {
        Colony colony = found("apoikia");
        ServerTestHelper.newTurn();
        Community before = colony.getCommunity();
        String xml = colony.serialize();
        Colony copy = colony.copy(colony.getGame(), Colony.class);
        assertTrue(xml.contains("<community "));
        Community after = copy.getCommunity();
        assertEquals(before.getPopulation(), after.getPopulation(), 1e-9);
        assertEquals(before.getUnrest(), after.getUnrest(), 1e-9);
        assertEquals(before.getFarmLand(), after.getFarmLand(), 1e-9);
        assertEquals(xml, copy.serialize());
    }
}
