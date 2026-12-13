package net.sf.freecol.server.model;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Stratum;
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
