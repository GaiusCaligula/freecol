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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Tech;
import net.sf.freecol.common.networking.SetResearchMessage;


/**
 * The tech tree: four branches side by side in bands, deeper learning
 * further right, a line from each tech to what it opens.  Every academy
 * the polis owns feeds the one pool of research points.
 */
public final class ReportTechPanel extends ReportPanel {

    private static final int NODE_W = 190, NODE_H = 44;
    private static final int GAP_X = 50, GAP_Y = 5;
    private static final int LABEL_W = 190, PAD = 10;

    private static final Color KNOWN = new Color(120, 160, 90);
    private static final Color NOW = new Color(225, 185, 70);
    private static final Color OPEN = new Color(235, 225, 195);
    private static final Color LOCKED = new Color(170, 165, 150);

    private final Map<Tech, JButton> nodes = new EnumMap<>(Tech.class);


    public ReportTechPanel(FreeColClient freeColClient) {
        super(freeColClient, "reportTechAction");
        build();
    }

    private double perSeason(Player player) {
        double total = 0;
        for (Colony c : player.getColonies().collect(java.util.stream.Collectors.toList())) {
            final Community community = c.getCommunity();
            if (community == null) continue;
            community.setTechs(player.getTechs());
            community.setAcademy(Community.academyLevel(c));
            total += community.getResearch();
        }
        return total;
    }

    private static String whole(double d) {
        return String.valueOf((int)Math.round(d));
    }

    private void build() {
        reportPanel.removeAll();
        reportPanel.setLayout(new MigLayout("wrap 1, ins 0, gapy 8",
                                            "[grow, fill]"));
        final Player player = getMyPlayer();
        final Tech now = player.getResearching();
        final double rate = perSeason(player);

        final JLabel status = new JLabel(Messages.message((now == null)
            ? StringTemplate.template("report.tech.none")
                .addName("%points%", whole(player.getResearch()))
            : StringTemplate.template("report.tech.current")
                .addStringTemplate("%tech%", StringTemplate.key(now.getNameKey()))
                .addName("%points%", whole(player.getResearch()))
                .addName("%cost%", whole(now.getCost()))));
        status.setFont(status.getFont().deriveFont(Font.BOLD));
        reportPanel.add(status);
        reportPanel.add(new JLabel(Messages.message(StringTemplate
                .template((rate > 0) ? "report.tech.rate" : "report.tech.noAcademy")
                .addName("%points%", String.format("%.1f", rate)))));
        for (Colony c : player.getColonies().collect(java.util.stream.Collectors.toList())) {
            final Community community = c.getCommunity();
            final int level = Community.academyLevel(c);
            if (community == null || level == 0) continue;
            reportPanel.add(new JLabel(Messages.message(StringTemplate
                    .template("report.tech.colony")
                    .addName("%colony%", c.getName())
                    .addName("%points%",
                             String.format("%.1f", community.getResearch())))),
                "gapleft 12");
        }
        reportPanel.add(tree(player, now), "gaptop 8");
        reportPanel.revalidate();
        reportPanel.repaint();
    }

    private JComponent tree(Player player, Tech now) {
        nodes.clear();
        final Tech.Branch[] branches = Tech.Branch.values();
        final int[] rows = new int[branches.length];
        final int[] top = new int[branches.length];
        int tiers = 0;
        for (Tech.Branch b : branches) {
            final int[] perTier = new int[8];
            for (Tech t : Tech.values()) {
                if (t.getBranch() != b) continue;
                perTier[t.getTier()]++;
                tiers = Math.max(tiers, t.getTier() + 1);
                rows[b.ordinal()] = Math.max(rows[b.ordinal()],
                                             perTier[t.getTier()]);
            }
        }
        int y = PAD;
        for (Tech.Branch b : branches) {
            top[b.ordinal()] = y;
            y += rows[b.ordinal()] * (NODE_H + GAP_Y) + 2 * GAP_Y;
        }
        final int width = LABEL_W + tiers * (NODE_W + GAP_X) + PAD;
        final int height = y;

        final JPanel canvas = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                final Graphics2D g = (Graphics2D)g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                   RenderingHints.VALUE_ANTIALIAS_ON);
                g.setStroke(new BasicStroke(2f));
                for (Tech t : Tech.values()) {
                    final JButton to = nodes.get(t);
                    for (Tech n : t.getNeeds()) {
                        final JButton from = nodes.get(n);
                        final int x1 = from.getX() + from.getWidth();
                        final int y1 = from.getY() + from.getHeight() / 2;
                        final int x2 = to.getX();
                        final int y2 = to.getY() + to.getHeight() / 2;
                        g.setColor(player.getTechs().contains(n)
                            ? KNOWN.darker() : Color.DARK_GRAY);
                        final int mid = (x1 + x2) / 2;
                        g.drawLine(x1, y1, mid, y1);
                        g.drawLine(mid, y1, mid, y2);
                        g.drawLine(mid, y2, x2, y2);
                    }
                }
                g.dispose();
            }
        };
        canvas.setOpaque(false);
        canvas.setPreferredSize(new Dimension(width, height));

        final int[] used = new int[branches.length * 8];
        for (Tech.Branch b : branches) {
            final JLabel name = new JLabel(Messages.message(StringTemplate
                    .key("colonyPanel.research.branch." + b.name())));
            name.setFont(name.getFont().deriveFont(Font.BOLD, 15f));
            name.setBounds(PAD, top[b.ordinal()] + GAP_Y, LABEL_W - PAD, 24);
            canvas.add(name);
        }
        for (Tech t : Tech.values()) {
            final int bi = t.getBranch().ordinal();
            final int slot = used[bi * 8 + t.getTier()]++;
            final JButton node = node(player, now, t);
            node.setBounds(LABEL_W + t.getTier() * (NODE_W + GAP_X),
                           top[bi] + GAP_Y + slot * (NODE_H + GAP_Y),
                           NODE_W, NODE_H);
            nodes.put(t, node);
            canvas.add(node);
        }
        return canvas;
    }

    private JButton node(Player player, Tech now, Tech t) {
        final boolean known = player.getTechs().contains(t);
        final boolean open = t.isAvailable(player.getTechs());
        final String line = Messages.message(StringTemplate.key(t.getNameKey()));
        final String cost = (known)
            ? Messages.message("colonyPanel.research.known")
            : (t == now) ? Messages.message(StringTemplate
                .template("report.tech.studying")
                .addName("%points%", whole(player.getResearch()))
                .addName("%cost%", whole(t.getCost())))
            : Messages.message(StringTemplate.template("report.tech.cost")
                .addName("%cost%", whole(t.getCost())));
        final JButton b = new JButton("<html><center><b>" + line + "</b><br>"
            + cost + "</center></html>");
        b.setBackground(known ? KNOWN : (t == now) ? NOW
                        : open ? OPEN : LOCKED);
        b.setOpaque(true);
        b.setFocusable(false);
        final StringBuilder tip = new StringBuilder("<html>");
        tip.append(Messages.message(StringTemplate
            .template("model.tech.effect." + t.getEffect().name())
            .addName("%amount%", (t.getEffect() == Tech.Effect.RIOT_LINE)
                ? String.format("%.1f", t.getAmount())
                : whole(100 * t.getAmount()))));
        if (!t.getUnlocks().isEmpty()) {
            final StringBuilder names = new StringBuilder();
            for (String id : t.getUnlocks()) {
                if (names.length() > 0) names.append(", ");
                names.append(Messages.getName(id));
            }
            tip.append("<br>").append(Messages.message(StringTemplate
                .template("report.tech.unlocks")
                .addName("%buildings%", names.toString())));
        }
        if (!known && !open) {
            final StringBuilder needs = new StringBuilder();
            for (Tech n : t.getNeeds()) {
                if (player.getTechs().contains(n)) continue;
                if (needs.length() > 0) needs.append(", ");
                needs.append(Messages.message(n.getNameKey()));
            }
            tip.append("<br>").append(Messages.message(StringTemplate
                .template("colonyPanel.research.needs")
                .addName("%techs%", needs.toString())));
        }
        b.setToolTipText(tip.toString());
        b.setEnabled(open && t != now);
        if (open && t != now) {
            b.addActionListener(ae -> {
                    getFreeColClient().getInGameController().setResearch(
                        new SetResearchMessage(t));
                    SwingUtilities.invokeLater(this::build);
                });
        }
        return b;
    }
}
