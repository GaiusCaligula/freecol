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

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.pop.Affair;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Polis;
import net.sf.freecol.common.model.pop.Regime;
import net.sf.freecol.common.model.pop.Situation;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.networking.AnswerAffairMessage;
import net.sf.freecol.common.networking.ReformMessage;


/**
 * The politics of the polis: how it is governed, who holds power, what
 * discontent has built up, the matter waiting for a decision and the
 * option of reforming the government.
 */
public final class ReportPolisPanel extends ReportPanel {

    public ReportPolisPanel(FreeColClient freeColClient) {
        super(freeColClient, "reportPolisAction");
        build();
    }

    private static JLabel wrap(String text) {
        return new JLabel("<html><body style='width: 780px'>" + text
            + "</body></html>");
    }

    private static JLabel heading(String text) {
        final JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 15f));
        return l;
    }

    private static String stratum(Stratum s) {
        return Messages.message("model.stratum." + s.name().toLowerCase());
    }

    private static String say(String key, String... pairs) {
        final StringTemplate t = StringTemplate.template(key);
        for (int i = 0; i < pairs.length; i += 2) t.addName(pairs[i], pairs[i + 1]);
        return Messages.message(t);
    }

    /** @return A line saying what an effect of a choice does. */
    static String describe(Affair.Fx fx) {
        final boolean up = fx.amount > 0;
        switch (fx.kind) {
        case MOOD:
            return say(up ? "report.polis.fx.mood.up" : "report.polis.fx.mood.down",
                       "%stratum%", stratum(fx.stratum));
        case MOOD_ALL:
            return Messages.message(up ? "report.polis.fx.all.up"
                                       : "report.polis.fx.all.down");
        case MOOD_OPPOSED:
            return Messages.message("report.polis.fx.opposed.up");
        case GRAIN:
            return Messages.message(up ? "report.polis.fx.grain.up"
                                       : "report.polis.fx.grain.down");
        case SPLENDOUR:
            return Messages.message(up ? "report.polis.fx.splendour.up"
                                       : "report.polis.fx.splendour.down");
        case RESEARCH:
            return say("report.polis.fx.research",
                       "%amount%", "+" + (int)fx.amount);
        case OPEN:
            return Messages.message(up ? "report.polis.fx.open.up"
                                       : "report.polis.fx.open.down");
        case STASIS:
            return Messages.message(up ? "report.polis.fx.stasis.up"
                                       : "report.polis.fx.stasis.down");
        case TECH:
            return say("report.polis.fx.tech",
                       "%tech%", Messages.message(fx.tech.getNameKey()));
        case NEIGHBOUR_ALARM:
            return Messages.message(up ? "report.polis.fx.envoyAlarm.up"
                                       : "report.polis.fx.envoyAlarm.down");
        case NEIGHBOUR_GOODWILL:
            return Messages.message(up ? "report.polis.fx.goodwill.up"
                                       : "report.polis.fx.goodwill.down");
        case NEIGHBOUR_CUSTOMS:
            return Messages.message("report.polis.fx.envoyCustoms");
        case REGIME:
            return say("report.polis.fx.regime",
                       "%regime%", Messages.message(fx.regime.getNameKey()));
        default:
            return Messages.message("report.polis.fx.dominant");
        }
    }

    private void build() {
        reportPanel.removeAll();
        reportPanel.setLayout(new MigLayout("wrap 1, ins 0, gapy 4",
                                            "[grow, fill]"));
        final Player me = getMyPlayer();
        final List<Community> communities = me.getColonies()
            .map(Colony::getCommunity).filter(c -> c != null)
            .collect(Collectors.toList());
        final Polis polis = new Polis();
        communities.forEach(polis::add);
        final Situation sit = Situation.of(communities, me.getSplendour(),
            me.getStasis(), me.getRegime(), me.getTechs());

        reportPanel.add(heading(say("report.polis.regime",
            "%regime%", Messages.message(me.getRegime().getNameKey()))));
        reportPanel.add(wrap(Messages.message("model.regime."
            + me.getRegime().name().toLowerCase() + ".description")));
        final java.util.Map<Polis.Faction, Double> power = polis.getPower();
        reportPanel.add(wrap(say("report.polis.faction",
            "%oligarchs%", String.valueOf(Math.round(100 * power.get(Polis.Faction.OLIGARCHS))),
            "%hoplites%", String.valueOf(Math.round(100 * power.get(Polis.Faction.HOPLITES))),
            "%demos%", String.valueOf(Math.round(100 * power.get(Polis.Faction.DEMOS))),
            "%unrest%", String.format("%.1f", sit.unrest))));
        reportPanel.add(wrap(say("report.polis.stasis",
            "%stasis%", String.format("%.1f", me.getStasis()))));
        reportPanel.add(wrap(Messages.message("report.polis.stasis.help")));

        final Affair pending = me.getPendingEvent();
        if (pending == null) {
            reportPanel.add(wrap(Messages.message("report.polis.nothing")),
                            "gaptop 8");
        } else {
            reportPanel.add(heading(Messages.message(pending.getKey() + ".title")),
                            "gaptop 12");
            reportPanel.add(wrap(Messages.message(pending.getKey() + ".text")));
            reportPanel.add(wrap(say("report.polis.pending",
                "%age%", String.valueOf(me.getEventAge()),
                "%patience%", String.valueOf(Situation.PATIENCE))));
            for (int i = 0; i < pending.getOptionCount(); i++) {
                final int choice = i;
                final JButton b = new JButton(Messages.message(
                    pending.getKey() + ".option" + i));
                b.addActionListener(ae -> {
                        getFreeColClient().getInGameController()
                            .answerAffair(new AnswerAffairMessage(choice));
                        SwingUtilities.invokeLater(this::build);
                    });
                reportPanel.add(b, "gaptop 4, split 2, w 300!");
                final List<String> lines = new ArrayList<>();
                for (Affair.Fx fx : pending.getEffects(i)) lines.add(describe(fx));
                reportPanel.add(wrap(String.join("; ", lines)), "gapleft 8");
            }
        }

        reportPanel.add(heading(Messages.message("report.polis.reform")),
                        "gaptop 14");
        reportPanel.add(wrap(say("report.polis.reform.help",
            "%quiet%", String.valueOf(Situation.REFORM_QUIET))));
        final int wait = Situation.REFORM_QUIET - me.getQuiet();
        if (wait > 0) {
            reportPanel.add(wrap(say("report.polis.reform.wait",
                "%seasons%", String.valueOf(wait))));
        }
        for (Regime r : Regime.values()) {
            if (r == me.getRegime()) continue;
            final JButton b = new JButton(Messages.message(r.getNameKey()));
            b.setEnabled(wait <= 0);
            b.addActionListener(ae -> {
                    getFreeColClient().getInGameController()
                        .reform(new ReformMessage(r));
                    SwingUtilities.invokeLater(this::build);
                });
            reportPanel.add(b, "split 2, w 300!");
            reportPanel.add(wrap(Messages.message("model.regime."
                + r.name().toLowerCase() + ".description")), "gapleft 8");
        }
        reportPanel.revalidate();
        reportPanel.repaint();
    }
}
