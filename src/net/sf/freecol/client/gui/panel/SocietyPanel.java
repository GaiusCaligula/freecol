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
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.pop.Army;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.PopGroup;
import net.sf.freecol.common.model.pop.Polis;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.model.pop.Tech;
import net.sf.freecol.common.networking.RaiseArmyMessage;
import net.sf.freecol.common.networking.SetColonyPolicyMessage;
import net.sf.freecol.common.networking.SetResearchMessage;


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
    /** Refreshes the whole colony screen after an army marches out. */
    private final Runnable whenRaised;
    private enum Page { CITY, ARMY, RESEARCH }

    /** Which page is shown. */
    private Page page = Page.CITY;


    SocietyPanel(FreeColClient freeColClient, Colony colony,
                 boolean editable, Runnable whenRaised) {
        super(new MigLayout("wrap 1, ins 12, gapy 8", "[grow, fill]"));
        this.freeColClient = freeColClient;
        this.colony = colony;
        this.editable = editable;
        this.whenRaised = whenRaised;
        setOpaque(false);
        update();
    }

    /** Rebuild from the current state of the colony. */
    void update() {
        removeAll();
        final Community community = colony.getCommunity();
        add(heading(StringTemplate.template("colonyPanel.population.title")
                .addName("%colony%", colony.getName())));
        // Saves from older versions carry rules with no army unit
        final boolean canRaise = community != null && editable
            && colony.getSpecification().getType("model.unit.levyArmy") != null;
        if (community != null) {
            community.setTechs(colony.getOwner().getTechs());
            add(pages(canRaise), "growx 0");
        }
        if (canRaise && this.page == Page.ARMY) {
            add(army(community));
        } else if (community != null && this.page == Page.RESEARCH) {
            add(research(community));
        } else {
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
        }
        revalidate();
        repaint();
    }

    /** Buttons to move between the city and its army. */
    private JPanel pages(boolean canRaise) {
        final JPanel panel = new JPanel(new MigLayout("ins 0, gapx 8"));
        panel.setOpaque(false);
        for (Page p : Page.values()) {
            if (p == Page.ARMY && !canRaise) continue;
            final JButton button = Utility.localizedButton(
                "colonyPanel." + p.name().toLowerCase());
            button.setEnabled(p != this.page);
            button.addActionListener(ae -> {
                    this.page = p;
                    SwingUtilities.invokeLater(this::update);
                });
            panel.add(button);
        }
        return panel;
    }

    /** What has been learned, what is being studied and what may be. */
    private JPanel research(Community community) {
        final net.sf.freecol.common.model.Player player = colony.getOwner();
        final JPanel page = new JPanel(new MigLayout("wrap 3, ins 0, gapx 10, gapy 1",
                "[170!][40!, right][grow]"));
        page.setOpaque(false);
        final Tech now = player.getResearching();
        page.add((now == null)
            ? label(StringTemplate.key("colonyPanel.research.none"))
            : label(StringTemplate.template("colonyPanel.research.current")
                .addStringTemplate("%tech%",
                    StringTemplate.key(now.getNameKey()))
                .addName("%points%", whole(player.getResearch()))
                .addName("%cost%", whole(now.getCost()))), "span 3");
        page.add(label(StringTemplate.template("colonyPanel.research.here")
                .addName("%points%", tenth(community.getResearch()))), "span 3");
        if (community.getResearch() <= 0) {
            page.add(label(StringTemplate.key("colonyPanel.research.noAcademy")),
                     "span 3");
        }
        for (Tech.Branch branch : Tech.Branch.values()) {
            page.add(heading(StringTemplate.key(
                        "colonyPanel.research.branch." + branch.name())),
                     "span 3, gaptop 8");
            for (Tech t : Tech.values()) {
                if (t.getBranch() != branch) continue;
                final boolean known = player.getTechs().contains(t);
                final boolean open = t.isAvailable(player.getTechs());
                final JLabel name = label(StringTemplate.key(t.getNameKey()));
                if (known) name.setFont(name.getFont().deriveFont(Font.BOLD));
                page.add(name);
                page.add(new JLabel(whole(t.getCost())));
                final JComponent state;
                if (known) {
                    state = label(StringTemplate.key("colonyPanel.research.known"));
                } else if (open) {
                    final JButton study = Utility.localizedButton(
                        (t == now) ? "colonyPanel.research.studying"
                        : "colonyPanel.research.study");
                    study.setEnabled(editable && t != now);
                    study.addActionListener(ae -> {
                            freeColClient.getInGameController().setResearch(
                                new SetResearchMessage(t));
                            SwingUtilities.invokeLater(this::update);
                            whenRaised.run();
                        });
                    state = study;
                } else {
                    final StringBuilder needs = new StringBuilder();
                    for (Tech n : t.getNeeds()) {
                        if (player.getTechs().contains(n)) continue;
                        if (needs.length() > 0) needs.append(", ");
                        needs.append(Messages.message(n.getNameKey()));
                    }
                    state = new JLabel(Messages.message(StringTemplate
                            .template("colonyPanel.research.needs")
                            .addName("%techs%", needs.toString())));
                    state.setForeground(Color.GRAY);
                }
                page.add(state);
                final JLabel effect = new JLabel(Messages.message(StringTemplate
                        .template("model.tech.effect." + t.getEffect().name())
                        .addName("%amount%", t.getEffect() == Tech.Effect.RIOT_LINE
                            ? tenth(t.getAmount())
                            : whole(100 * t.getAmount()))));
                effect.setFont(effect.getFont().deriveFont(Font.ITALIC));
                page.add(effect, "span 3, gapleft 12, gapbottom 4");
            }
        }
        return page;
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

    /** Choose from which classes to draw an army, and raise it. */
    private JPanel army(Community community) {
        final JPanel panel = new JPanel(new MigLayout("wrap 5, ins 0, gapx 10",
                "[][160!][right, 80!][right][right]", "[center]"));
        panel.setOpaque(false);
        panel.add(new JLabel("<html><body width='480'>"
                + Messages.message("colonyPanel.army.hint")), "span");
        if (community.getLevy() >= 1) {
            panel.add(label(StringTemplate
                    .template("colonyPanel.army.serving")
                    .addName("%number%", whole(community.getLevy()))), "span");
        }
        for (String column : new String[] { "group", "called", "number",
                "attack", "defence" }) {
            panel.add(bold(StringTemplate.key("colonyPanel.army." + column)));
        }
        final Map<Stratum, JSlider> sliders = new EnumMap<>(Stratum.class);
        final Map<Stratum, JLabel> numbers = new EnumMap<>(Stratum.class);
        for (Stratum s : Stratum.values()) {
            final int available = (int)community.getAvailableMen(s);
            if (available < 1) continue;
            final JSlider slider = new JSlider(0, available, 0);
            slider.setOpaque(false);
            final JLabel number = new JLabel();
            sliders.put(s, slider);
            numbers.put(s, number);
            panel.add(label(StringTemplate.key("model.stratum."
                        + s.name().toLowerCase(Locale.US))));
            panel.add(slider, "growx, h 24!");
            panel.add(number);
            panel.add(new JLabel(tenth(s.getAttack())));
            panel.add(new JLabel(tenth(s.getDefence())));
        }
        final JLabel total = new JLabel();
        final JLabel strain = new JLabel();
        strain.setForeground(TROUBLE);
        final JButton raise = Utility.localizedButton("colonyPanel.army.raise");
        panel.add(total, "span 3");
        panel.add(raise, "span 2, right");
        panel.add(strain, "span");

        final Runnable show = () -> {
            final Map<Stratum, Double> men = chosen(sliders);
            final StringBuilder warnings = new StringBuilder();
            sliders.forEach((s, slider) -> {
                    final double serving = community.getLevy(s)
                        + slider.getValue();
                    final boolean over = serving > community.getTolerated(s)
                        * community.getGroup(s).getSize() + 0.5;
                    final JLabel number = numbers.get(s);
                    number.setText(slider.getValue() + " / "
                        + slider.getMaximum());
                    number.setForeground(over ? TROUBLE : Color.BLACK);
                    if (over && slider.getValue() > 0) {
                        warnings.append("<br>").append(Messages
                            .message("colonyPanel.army.strain."
                                + s.name().toLowerCase(Locale.US)));
                    }
                });
            final double size = men.values().stream()
                .mapToDouble(Double::doubleValue).sum();
            total.setText(Messages.message(StringTemplate
                    .template("colonyPanel.army.total")
                    .addName("%number%", whole(size))
                    .addName("%attack%", tenth(Army.offenceOf(men)))
                    .addName("%defence%", tenth(Army.defenceOf(men)))));
            raise.setEnabled(size >= Army.MINIMUM);
            strain.setText((warnings.length() > 0)
                ? "<html><body width='480'>" + warnings.substring(4)
                : (size < Army.MINIMUM) ? Messages.message(StringTemplate
                    .template("colonyPanel.army.minimum")
                    .addName("%number%", whole(Army.MINIMUM)))
                : " ");
        };
        sliders.values().forEach(sl -> sl.addChangeListener(ce -> show.run()));
        raise.addActionListener(ae -> {
                if (freeColClient.getInGameController().raiseArmy(
                        new RaiseArmyMessage(colony, chosen(sliders)))) {
                    // Show the army on the shore, and the men gone
                    SwingUtilities.invokeLater(whenRaised);
                }
            });
        show.run();
        return panel;
    }

    private static Map<Stratum, Double> chosen(Map<Stratum, JSlider> sliders) {
        final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        sliders.forEach((s, slider) -> {
                if (slider.getValue() > 0) {
                    men.put(s, (double)slider.getValue());
                }
            });
        return men;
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
