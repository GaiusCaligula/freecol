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

package net.sf.freecol.client.gui.panel;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;

import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.PopGroup;
import net.sf.freecol.common.model.pop.Polis;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.networking.SetColonyPolicyMessage;


/**
 * The heart of the colony screen in games with population groups: who
 * lives here, how they fare, what they send to the warehouse and how
 * they are governed.
 */
final class SocietyPanel extends JPanel {

    private static final double[] TAXES = { 0.05, Community.FAIR_TAX, 0.3 };
    private static final double[] TRADE = { 0.0, 0.5, 1.0 };
    private static final Stratum[] FOCUS = {
        null, Stratum.FARMERS, Stratum.ARTISANS, Stratum.ARISTOCRATS,
        Stratum.METICS
    };
    private static final Color TROUBLE = new Color(150, 20, 20);

    private final FreeColClient freeColClient;
    private final Colony colony;
    private final boolean editable;


    SocietyPanel(FreeColClient freeColClient, Colony colony,
                 boolean editable) {
        super(new MigLayout("wrap 1, ins 12, gapy 8", "[grow, fill]"));
        this.freeColClient = freeColClient;
        this.colony = colony;
        this.editable = editable;
        setOpaque(false);
        update();
    }

    /** Rebuild from the current state of the colony. */
    void update() {
        removeAll();
        final Community community = colony.getCommunity();
        add(heading(StringTemplate.template("colonyPanel.population.title")
                .addName("%colony%", colony.getName())));
        if (community == null) {
            add(label(StringTemplate.key("colonyPanel.population.none")));
        } else {
            add(groupTable(community));
            addSummary(community);
            add(heading(StringTemplate
                    .key("colonyPanel.population.government")));
            add(orders(community));
        }
        add(heading(StringTemplate.key("colonyPanel.population.works")));
        add(publicWorks());
        revalidate();
        repaint();
    }

    private JPanel groupTable(Community community) {
        final JPanel table = new JPanel(new MigLayout("wrap 7, ins 0, gapx 8",
                "[][right][50!][right][right][right][right]"));
        table.setOpaque(false);
        for (String column : new String[] { "group", "size", "share",
                "militancy", "awareness", "food", "comfort" }) {
            table.add(bold(StringTemplate
                    .key("colonyPanel.population." + column)));
        }
        final double total = community.getPopulation();
        for (Stratum s : Stratum.values()) {
            final PopGroup g = community.getGroup(s);
            if (g.getSize() < 0.5) continue;
            table.add(label(StringTemplate.key("model.stratum."
                        + s.name().toLowerCase(Locale.US))));
            table.add(new JLabel(whole(g.getSize())));
            table.add(new ShareBar(g.getSize() / total), "h 12!, growx");
            final JLabel militancy = new JLabel(tenth(g.getMilitancy()));
            if (g.getStrikeShare() > 0) militancy.setForeground(TROUBLE);
            table.add(militancy);
            table.add(new JLabel(tenth(g.getConsciousness())));
            table.add(percent(g.getFoodMet()));
            table.add(percent(g.getComfortMet()));
        }
        return table;
    }

    private void addSummary(Community community) {
        add(label(StringTemplate.template("colonyPanel.population.total")
                .addName("%size%", whole(community.getPopulation()))
                .addName("%strike%", whole(100 * community.getStrikeShare()))
                .addName("%trade%", tenth(community.getTradeVolume()))));
        final StringBuilder made = new StringBuilder();
        community.getOutput().forEach((id, amount) -> {
                final GoodsType type = colony.getSpecification().getGoodsType(id);
                if (type == null || Math.round(amount) <= 0) return;
                if (made.length() > 0) made.append(", ");
                made.append(Math.round(amount)).append(' ')
                    .append(Messages.getName(type));
            });
        add(label(StringTemplate.template("colonyPanel.population.warehouse")
                .addName("%goods%", made.toString())));
        final Polis polis = new Polis();
        for (Colony c : colony.getOwner().getColonyList()) {
            if (c.getCommunity() != null) polis.add(c.getCommunity());
        }
        add(label(StringTemplate.template("colonyPanel.population.polis")
                .addStringTemplate("%faction%", StringTemplate
                    .key("model.faction." + polis.getDominantFaction().name()
                        .toLowerCase(Locale.US)))
                .addName("%war%", whole(100 * polis.getWarSupport()))));
    }

    /** The government's orders, which take effect as they are chosen. */
    private JPanel orders(Community community) {
        final JPanel panel = new JPanel(new MigLayout("wrap 4, ins 0, gapx 12",
                "[][]24[][]"));
        panel.setOpaque(false);
        final JComboBox<String> rich = choice("tax", nearest(TAXES,
                community.getTax(Community.Tier.RICH)),
            "light", "normal", "heavy");
        final JComboBox<String> middle = choice("tax", nearest(TAXES,
                community.getTax(Community.Tier.MIDDLE)),
            "light", "normal", "heavy");
        final JComboBox<String> poor = choice("tax", nearest(TAXES,
                community.getTax(Community.Tier.POOR)),
            "light", "normal", "heavy");
        final JComboBox<String> trade = choice("trade",
            nearest(TRADE, community.getOpenness()),
            "closed", "regulated", "open");
        int focused = 0;
        for (int i = 0; i < FOCUS.length; i++) {
            if (FOCUS[i] == community.getFocus()) focused = i;
        }
        final JComboBox<String> focus = choice("focus", focused,
            "none", "farmers", "artisans", "aristocrats", "metics");

        addOrder(panel, "richTax", rich);
        addOrder(panel, "trade", trade);
        addOrder(panel, "middleTax", middle);
        addOrder(panel, "focus", focus);
        addOrder(panel, "poorTax", poor);

        for (JComboBox<String> box : java.util.Arrays.asList(rich, middle,
                poor, trade, focus)) {
            box.setEnabled(editable);
            box.addActionListener(ae -> {
                    freeColClient.getInGameController().setColonyPolicy(
                        new SetColonyPolicyMessage(colony,
                            TAXES[rich.getSelectedIndex()],
                            TAXES[middle.getSelectedIndex()],
                            TAXES[poor.getSelectedIndex()],
                            TRADE[trade.getSelectedIndex()],
                            FOCUS[focus.getSelectedIndex()]));
                });
        }
        return panel;
    }

    /** The buildings of the colony; clicking one opens the build queue. */
    private JPanel publicWorks() {
        final JPanel panel = new JPanel(new MigLayout("wrap 6, ins 0, gap 10"));
        panel.setOpaque(false);
        final MouseAdapter openQueue = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (editable) {
                        freeColClient.getGUI().showBuildQueuePanel(colony);
                    }
                }
            };
        for (Building b : colony.getBuildings()) {
            final Image image = freeColClient.getGUI().getFixedImageLibrary()
                .getScaledBuildingImage(b);
            if (image == null) continue;
            // Fit each picture into the same small box
            final double scale = Math.min(96.0 / image.getWidth(null),
                                          48.0 / image.getHeight(null));
            final int width = (int)(scale * image.getWidth(null));
            final int height = (int)(scale * image.getHeight(null));
            final JLabel picture = new JLabel(new ImageIcon(image
                    .getScaledInstance(width, height, Image.SCALE_SMOOTH)));
            picture.setToolTipText(Messages.getName(b.getType()));
            picture.addMouseListener(openQueue);
            panel.add(picture);
        }
        return panel;
    }

    private static void addOrder(JPanel panel, String key,
                                 JComboBox<String> box) {
        panel.add(label(StringTemplate.key("colonyPanel.population." + key)));
        panel.add(box);
    }

    private static JComboBox<String> choice(String kind, int selected,
                                            String... values) {
        final JComboBox<String> box = new JComboBox<>();
        for (String value : values) {
            box.addItem(Messages.message("colonyPanel.population."
                    + kind + "." + value));
        }
        box.setSelectedIndex(selected);
        return box;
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

    private static JLabel bold(StringTemplate template) {
        final JLabel label = label(template);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        return label;
    }

    private static JLabel heading(StringTemplate template) {
        final JLabel label = label(template);
        label.setFont(label.getFont().deriveFont(Font.BOLD,
                label.getFont().getSize2D() * 1.4f));
        return label;
    }

    private static JLabel percent(double v) {
        final JLabel label = new JLabel(whole(100 * v) + "%");
        if (v < 0.5) label.setForeground(TROUBLE);
        return label;
    }

    private static String whole(double v) {
        return String.valueOf(Math.round(v));
    }

    private static String tenth(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    /** A group's share of the people, drawn as a bar. */
    private static final class ShareBar extends JComponent {

        private final double share;

        ShareBar(double share) {
            this.share = share;
            setPreferredSize(new Dimension(50, 12));
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(new Color(0, 0, 0, 40));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(new Color(122, 74, 40));
            g.fillRect(0, 0, (int)Math.round(share * getWidth()), getHeight());
        }
    }
}
