package net.sf.freecol.server.model;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.WorkLocation;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Stratum;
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
        assertEquals(300.0, c.getPopulation(), 5.0);
        assertTrue(c.getGroup(Stratum.FARMERS).getSize() > 100);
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
