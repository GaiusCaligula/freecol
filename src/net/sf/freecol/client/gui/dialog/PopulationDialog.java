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

package net.sf.freecol.client.gui.dialog;

import java.awt.event.ActionEvent;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.panel.FreeColPanel;
import net.sf.freecol.client.gui.panel.MigPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.PopGroup;
import net.sf.freecol.common.model.pop.Polis;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.networking.SetColonyPolicyMessage;


/**
 * The people of a colony: how they fare, and how they are governed.
 */
public final class PopulationDialog extends FreeColPanel {

    private static final double[] TAXES = { 0.05, Community.FAIR_TAX, 0.3 };
    private static final double[] TRADE = { 0.0, 0.5, 1.0 };
    private static final Stratum[] FOCUS = {
        null, Stratum.FARMERS, Stratum.ARTISANS, Stratum.ARISTOCRATS,
        Stratum.METICS
    };


    public PopulationDialog(FreeColClient freeColClient, Colony colony) {
        super(freeColClient, null, new MigLayout("fill, wrap 1", "", ""));

        final Community community = colony.getCommunity();
        final JPanel panel = new MigPanel(new MigLayout("wrap 7", "", ""));
        panel.add(label(StringTemplate
                .template("colonyPanel.population.title")
                .addName("%colony%", colony.getName())), "span, center");
        if (community == null) {
            panel.add(label(StringTemplate
                    .key("colonyPanel.population.none")), "span");
        } else {
            addReport(panel, colony, community);
        }

        final JComboBox<String> rich = new JComboBox<>(names("tax", "light", "normal", "heavy"));
        final JComboBox<String> middle = new JComboBox<>(names("tax", "light", "normal", "heavy"));
        final JComboBox<String> poor = new JComboBox<>(names("tax", "light", "normal", "heavy"));
        final JComboBox<String> trade = new JComboBox<>(names("trade", "closed", "regulated", "open"));
        final JComboBox<String> focus = new JComboBox<>(names("focus", "none", "farmers", "artisans", "aristocrats", "metics"));
        if (community != null) {
            rich.setSelectedIndex(nearest(TAXES, community.getTax(Community.Tier.RICH)));
            middle.setSelectedIndex(nearest(TAXES, community.getTax(Community.Tier.MIDDLE)));
            poor.setSelectedIndex(nearest(TAXES, community.getTax(Community.Tier.POOR)));
            trade.setSelectedIndex(nearest(TRADE, community.getOpenness()));
            for (int i = 0; i < FOCUS.length; i++) {
                if (FOCUS[i] == community.getFocus()) focus.setSelectedIndex(i);
            }
            addOrder(panel, "richTax", rich);
            addOrder(panel, "middleTax", middle);
            addOrder(panel, "poorTax", poor);
            addOrder(panel, "trade", trade);
            addOrder(panel, "focus", focus);
        }

        final JButton okButton = Utility.localizedButton("ok");
        okButton.addActionListener(event -> {
            if (community != null) {
                igc().setColonyPolicy(new SetColonyPolicyMessage(colony,
                        TAXES[rich.getSelectedIndex()],
                        TAXES[middle.getSelectedIndex()],
                        TAXES[poor.getSelectedIndex()],
                        TRADE[trade.getSelectedIndex()],
                        FOCUS[focus.getSelectedIndex()]));
            }
            getGUI().removeComponent(PopulationDialog.this);
        });
        panel.add(okButton, "newline, span, split 2, tag ok");
        final AbstractAction cancel = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent ae) {
                    getGUI().removeComponent(PopulationDialog.this);
                }
            };
        final JButton cancelButton = Utility.localizedButton("cancel");
        cancelButton.addActionListener(cancel);
        setEscapeAction(cancel);
        panel.add(cancelButton, "tag cancel");
        add(panel, "grow");
    }

    private void addReport(JPanel panel, Colony colony, Community community) {
        for (String column : new String[] { "group", "size", "militancy",
                "awareness", "food", "comfort" }) {
            panel.add(label(StringTemplate
                    .key("colonyPanel.population." + column)));
        }
        panel.add(new JLabel(), "wrap");
        for (Stratum s : Stratum.values()) {
            final PopGroup g = community.getGroup(s);
            if (g.getSize() < 0.5) continue;
            panel.add(label(StringTemplate.key("model.stratum."
                        + s.name().toLowerCase(Locale.US))));
            panel.add(new JLabel(whole(g.getSize())));
            panel.add(new JLabel(tenth(g.getMilitancy())));
            panel.add(new JLabel(tenth(g.getConsciousness())));
            panel.add(new JLabel(whole(100 * g.getFoodMet()) + "%"));
            panel.add(new JLabel(whole(100 * g.getComfortMet()) + "%"), "wrap");
        }
        panel.add(label(StringTemplate
                .template("colonyPanel.population.total")
                .addName("%size%", whole(community.getPopulation()))
                .addName("%strike%", whole(100 * community.getStrikeShare()))
                .addName("%trade%", tenth(community.getTradeVolume()))), "span");
        final StringBuilder made = new StringBuilder();
        community.getOutput().forEach((id, amount) -> {
                final GoodsType type = colony.getSpecification().getGoodsType(id);
                if (type == null || Math.round(amount) <= 0) return;
                if (made.length() > 0) made.append(", ");
                made.append(Math.round(amount)).append(' ')
                    .append(Messages.getName(type));
            });
        panel.add(label(StringTemplate
                .template("colonyPanel.population.warehouse")
                .addName("%goods%", made.toString())), "span");
        final Polis polis = new Polis();
        for (Colony c : colony.getOwner().getColonyList()) {
            if (c.getCommunity() != null) polis.add(c.getCommunity());
        }
        panel.add(label(StringTemplate
                .template("colonyPanel.population.polis")
                .addStringTemplate("%faction%", StringTemplate.key("model.faction."
                        + polis.getDominantFaction().name().toLowerCase(Locale.US)))
                .addName("%war%", whole(100 * polis.getWarSupport()))), "span");
    }

    private static void addOrder(JPanel panel, String key, JComboBox<String> box) {
        panel.add(label(StringTemplate.key("colonyPanel.population." + key)),
                  "newline, span 2");
        panel.add(box, "span 3");
    }

    private static String[] names(String kind, String... values) {
        final String[] result = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = Messages.message("colonyPanel.population."
                + kind + "." + values[i]);
        }
        return result;
    }

    private static int nearest(double[] choices, double value) {
        int best = 0;
        for (int i = 1; i < choices.length; i++) {
            if (Math.abs(choices[i] - value) < Math.abs(choices[best] - value)) {
                best = i;
            }
        }
        return best;
    }

    private static JLabel label(StringTemplate template) {
        return new JLabel(Messages.message(template));
    }

    private static String whole(double v) {
        return String.valueOf(Math.round(v));
    }

    private static String tenth(double v) {
        return String.format(Locale.US, "%.1f", v);
    }
}
