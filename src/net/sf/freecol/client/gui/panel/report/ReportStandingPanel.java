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

package net.sf.freecol.client.gui.panel.report;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.JLabel;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Goodwill;
import net.sf.freecol.common.model.pop.Standing;


/**
 * Splendour, and how the local peoples see the polis: how much it
 * frightens them, and how far they have taken up Greek customs.
 */
public final class ReportStandingPanel extends ReportPanel {

    public ReportStandingPanel(FreeColClient freeColClient) {
        super(freeColClient, "reportStandingAction");
        build();
    }

    private static String one(double d) {
        return String.format("%.1f", d);
    }

    private JLabel line(String key, Object... pairs) {
        final StringTemplate t = StringTemplate.template(key);
        for (int i = 0; i < pairs.length; i += 2) {
            t.addName((String)pairs[i], String.valueOf(pairs[i + 1]));
        }
        return new JLabel(Messages.message(t));
    }

    /** A label that wraps, so that long lines stay on the page. */
    private static JLabel wrap(String text) {
        return new JLabel("<html><body style='width: 780px'>" + text
            + "</body></html>");
    }

    private JLabel heading(String key) {
        final JLabel l = new JLabel(Messages.message(key));
        l.setFont(l.getFont().deriveFont(Font.BOLD, 15f));
        return l;
    }

    private void build() {
        reportPanel.removeAll();
        reportPanel.setLayout(new MigLayout("wrap 1, ins 0, gapy 4",
                                            "[grow, fill]"));
        final Player me = getMyPlayer();
        final List<Colony> colonies
            = me.getColonies().collect(Collectors.toList());

        reportPanel.add(heading("report.standing.splendour"));
        reportPanel.add(line("report.standing.splendour.total",
                             "%splendour%", one(me.getSplendour())));
        reportPanel.add(wrap(Messages.message(
                "report.standing.splendour.help")));
        for (Colony c : colonies) {
            final Community community = c.getCommunity();
            if (community == null) continue;
            reportPanel.add(line("report.standing.colony",
                "%colony%", c.getName(),
                "%splendour%", one(Standing.colonySplendour(
                    community.getPopulation(), community.getStrikeShare(),
                    community.getTradeVolume(), 0))),
                "gapleft 12");
        }

        reportPanel.add(heading("report.standing.peoples"), "gaptop 12");
        reportPanel.add(wrap(Messages.message(
                "report.standing.peoples.help")));
        boolean any = false;
        for (Player nation : getGame().getLiveNativePlayerList()) {
            final List<IndianSettlement> known = new ArrayList<>();
            for (IndianSettlement s : nation.getIndianSettlementList()) {
                if (s.getAlarm(me) != null) known.add(s);
            }
            if (known.isEmpty()) continue;
            any = true;
            int worst = 0;
            double pressure = 0.0;
            double owed = 0.0, owing = 0.0;
            int clients = 0;
            final int[] levels = new int[4];
            for (IndianSettlement s : known) {
                worst = Math.max(worst, s.getAlarm(me).getValue());
                final double g = s.getGoodwill(me);
                if (g > 0) owed += g; else owing -= g;
                if (Goodwill.isClient(g)) clients++;
                levels[s.getHellenisationLevel()]++;
                double p = 0.0;
                for (Colony c : colonies) {
                    final Community community = c.getCommunity();
                    if (community == null) continue;
                    p += Standing.pressure(community.getPopulation(),
                        s.getTile().getDistanceTo(c.getTile()));
                }
                pressure = Math.max(pressure, p);
            }
            final Tension mood = new Tension(worst);
            reportPanel.add(wrap(Messages.message(StringTemplate
                .template("report.standing.nation")
                .addStringTemplate("%nation%", nation.getNationLabel())
                .addName("%count%", String.valueOf(known.size()))
                .addName("%mood%", Messages.message(mood.getNameKey()))
                .addName("%pressure%", one(pressure))
                .addName("%l1%", String.valueOf(levels[1]))
                .addName("%l2%", String.valueOf(levels[2]))
                .addName("%l3%", String.valueOf(levels[3])))),
                "gapleft 12");
            if (owed > 0.5 || owing > 0.5) {
                reportPanel.add(wrap(Messages.message(StringTemplate
                    .template("report.standing.favour")
                    .addName("%owed%", String.valueOf(Math.round(owed)))
                    .addName("%owing%", String.valueOf(Math.round(owing)))
                    .addName("%clients%", String.valueOf(clients)))),
                    "gapleft 36");
            }
        }
        if (!any) {
            reportPanel.add(new JLabel(Messages.message(
                    "report.standing.nobody")), "gapleft 12");
        }
        reportPanel.revalidate();
        reportPanel.repaint();
    }
}
