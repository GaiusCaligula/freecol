/**
 *  Copyright (C) 2026  The Apoikia authors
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

import static net.sf.freecol.common.model.pop.Stratum.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.pop.Army;
import java.util.Map;
import java.util.EnumMap;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Good;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.option.BooleanOption;
import net.sf.freecol.common.networking.ChangeSet;


/**
 * Connects the population model to the colonies of a game.
 */
public final class ColonyPopulation {

    public static final String OPTION = "model.option.populationGroups";

    /** Farmers employed per unit of grain a surrounding tile can give. */
    private static final double LAND_PER_GRAIN = 400.0;

    static boolean isEnabled(Specification spec) {
        return spec.hasOption(OPTION, BooleanOption.class)
            && spec.getBoolean(OPTION);
    }

    /** Run one season for a colony, founding its groups if need be. */
    static void csNewSeason(Colony colony, Random random, ChangeSet cs) {
        Community community = colony.getCommunity();
        final boolean founding = community == null;
        if (founding) {
            community = survey(colony);
            colony.setCommunity(community);
        }

        final List<String> present = new ArrayList<>();
        for (Unit u : colony.getUnitList()) {
            present.add(u.getId());
            community.addColonist(u.getId(), household(u));
        }
        community.retainColonists(present);
        if (founding) {
            community.addStore(Good.GRAIN, community.getPopulation() / 50);
        }

        syncLevy(community, colony);
        community.setGarrison(garrisonOf(colony));
        community.setTechs(colony.getOwner().getTechs());
        community.setAcademy(academyLevel(colony));
        equip(community, colony);
        final int before = level(community.getStrikeShare());
        community.step((colony.getGame().getTurn().getSeason() == 1)
            ? Community.Season.AUTUMN : Community.Season.SPRING);
        colony.invalidateCache();
        csRiot(colony, community, random, cs);
        csResearch(colony, community, cs);
        final int after = level(community.getStrikeShare());
        if (after != before) {
            final String key = (after > before)
                ? ((after == 2) ? "model.colony.popParalysed"
                    : "model.colony.popStrike")
                : ((after == 0) ? "model.colony.popCalm"
                    : "model.colony.popStrike");
            cs.addMessage(colony.getOwner(),
                new ModelMessage(MessageType.WARNING, key, colony)
                    .addName("%colony%", colony.getName())
                    .addAmount("%percent%", (int)Math.round(100
                            * community.getStrikeShare())));
        }
    }

    /** @return The level of the best school in a colony, 0 for none. */
    static int academyLevel(Colony colony) {
        int level = 0;
        for (Building b : colony.getBuildings()) {
            final String id = b.getType().getId();
            level = Math.max(level,
                "model.building.university".equals(id) ? 3
                : "model.building.college".equals(id) ? 2
                : "model.building.schoolhouse".equals(id) ? 1 : 0);
        }
        return level;
    }

    /** Add what the academies made to the owner's learning. */
    private static void csResearch(Colony colony, Community community,
                                   ChangeSet cs) {
        final ServerPlayer owner = (ServerPlayer)colony.getOwner();
        final double points = community.getResearch();
        if (points <= 0) return;
        owner.setResearch(owner.getResearch() + points);
        owner.csStudy(cs);
    }

    /** Burn and loot as the mob does, and tell the owner. */
    private static void csRiot(Colony colony, Community community,
                               Random random, ChangeSet cs) {
        final Community.Riot riot = community.getRiot();
        if (riot == null) return;
        final ServerPlayer owner = (ServerPlayer)colony.getOwner();

        final double expected = 6.0 * riot.intensity * (1.0 - riot.suppressed);
        int burn = (int)expected
            + ((random.nextDouble() < expected - (int)expected) ? 1 : 0);
        final List<Building> targets = new ArrayList<>(
            colony.getBurnableBuildings());
        int burned = 0;
        for (; burn > 0 && !targets.isEmpty(); burn--) {
            final Building b = targets.remove(random.nextInt(targets.size()));
            cs.addMessage(owner, new ModelMessage(MessageType.WARNING,
                    "model.colony.riotBuilding", colony)
                .addName("%colony%", colony.getName())
                .addNamed("%building%", b.getType()));
            owner.csDamageBuilding(b, cs);
            burned++;
        }
        for (Goods g : colony.getLootableGoodsList()) {
            final int lost = (int)(g.getAmount() * 0.15 * riot.intensity
                * (1.0 - riot.suppressed));
            if (lost <= 0) continue;
            g.setAmount(lost);
            colony.removeGoods(g);
        }
        // The garrison's dead, from the armies standing here
        final double garrison = community.getGarrison() + riot.garrisonDead;
        if (riot.garrisonDead > 0 && garrison > 0) {
            for (Unit u : new ArrayList<>(colony.getTile().getUnitList())) {
                if (u.getArmy() != null && u.getOwner() == owner) {
                    owner.csArmyLosses(u, riot.garrisonDead / garrison, cs);
                }
            }
        }
        colony.invalidateCache();
        cs.addMessage(owner, new ModelMessage(MessageType.WARNING,
                "model.colony.popRiot", colony)
            .addAmount("%held%", (int)Math.round(100 * riot.suppressed))
            .addAmount("%soldiers%", (int)Math.round(riot.garrisonDead))
            .addName("%colony%", colony.getName())
            .addStringTemplate("%group%", StringTemplate.template(
                    "model.stratum." + riot.leaders.name().toLowerCase()))
            .addAmount("%percent%", (int)Math.round(100 * riot.intensity))
            .addAmount("%rioters%", (int)Math.round(riot.rioters))
            .addAmount("%others%", (int)Math.round(riot.others))
            .addAmount("%buildings%", burned));
    }

    /** The men under arms standing in a colony. */
    private static Map<Stratum, Double> garrisonOf(Colony colony) {
        final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        for (Unit u : colony.getTile().getUnitList()) {
            if (u.getArmy() != null && u.getOwner() == colony.getOwner()) {
                u.getArmy().getMen().forEach((s, n) -> men.merge(s, n,
                                                                 Double::sum));
            }
        }
        return men;
    }

    /** Set who is away from the colony from the armies it has raised. */
    public static void syncLevy(Community community, Colony colony) {
        final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        for (Unit u : colony.getOwner().getUnitSet()) {
            final Army army = u.getArmy();
            if (army != null && !u.isDisposed()
                && colony.getId().equals(army.getHomeId())) {
                army.getMen().forEach((s, n) -> men.merge(s, n, Double::sum));
            }
        }
        community.setLevy(men);
    }

    /** Tell the groups what workshops and mines they have to hand. */
    private static void equip(Community community, Colony colony) {
        final Good[] finished = { Good.WINE, Good.OIL,
                                  Good.TEXTILES, Good.POTTERY };
        for (Good good : finished) {
            int level = 1;
            for (Building b : colony.getBuildings()) {
                if (b.getOutputs().anyMatch(ag
                        -> good.getGoodsId().equals(ag.getType().getId()))) {
                    level = Math.max(level, b.getType().getLevel());
                }
            }
            community.setWorkshop(good, 0.5 * (level - 1));
        }
        final Specification spec = colony.getSpecification();
        boolean ore = potential(spec, colony.getTile(), "model.goods.ore") > 0;
        for (Tile t : colony.getTile().getSurroundingTiles(1)) {
            ore |= potential(spec, t, "model.goods.ore") > 0;
        }
        community.setOre(ore);
    }

    /** How serious a share of people refusing to work is. */
    private static int level(double strikeShare) {
        return (strikeShare >= 0.25) ? 2 : (strikeShare >= 0.05) ? 1 : 0;
    }

    /** The rank of a colonist's household, or null for a mixed one. */
    private static Stratum household(Unit unit) {
        switch (unit.getType().getSuffix()) {
        case "indianConvert":
            return HELLENISED;
        case "indenturedServant":
        case "pettyCriminal":
            return THETES;
        default:
            return null;
        }
    }

    /** Judge the land around a colony. */
    private static Community survey(Colony colony) {
        final Specification spec = colony.getSpecification();
        final Tile centre = colony.getTile();
        final List<Tile> tiles = new ArrayList<>();
        tiles.add(centre);
        for (Tile t : centre.getSurroundingTiles(1)) tiles.add(t);

        double grain = 0;
        for (Tile t : tiles) {
            grain += potential(spec, t, "model.goods.grain")
                + 0.5 * potential(spec, t, "model.goods.fish");
        }
        final Community c = new Community(Math.max(2000.0,
                grain * LAND_PER_GRAIN));
        double[] raw = new double[4];
        final Good[] goods = { Good.GRAPES, Good.OLIVES, Good.WOOL, Good.CLAY };
        for (int i = 0; i < goods.length; i++) {
            for (Tile t : tiles) {
                raw[i] += potential(spec, t, goods[i].getGoodsId());
            }
        }
        c.setResources(raw[0], raw[1], raw[2], raw[3]);
        return c;
    }

    private static int potential(Specification spec, Tile tile,
                                 String goodsId) {
        final GoodsType type = spec.getGoodsType(goodsId);
        return tile.getType().getPotentialProduction(type, null);
    }
}
