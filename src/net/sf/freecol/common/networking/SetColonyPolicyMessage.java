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

package net.sf.freecol.common.networking;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.pop.Community;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when a player changes how a colony is governed.
 */
public class SetColonyPolicyMessage extends AttributeMessage {

    public static final String TAG = "setColonyPolicy";
    private static final String COLONY_TAG = "colony";
    private static final String RICH_TAG = "richTax";
    private static final String MIDDLE_TAG = "middleTax";
    private static final String POOR_TAG = "poorTax";
    private static final String TRADE_TAG = "trade";
    private static final String FOCUS_TAG = "focus";


    public SetColonyPolicyMessage(Colony colony, double rich, double middle,
                                  double poor, double trade, Stratum focus) {
        super(TAG, COLONY_TAG, colony.getId(),
              RICH_TAG, String.valueOf(rich),
              MIDDLE_TAG, String.valueOf(middle),
              POOR_TAG, String.valueOf(poor),
              TRADE_TAG, String.valueOf(trade),
              FOCUS_TAG, (focus == null) ? "" : focus.name());
    }

    public SetColonyPolicyMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, COLONY_TAG, RICH_TAG, MIDDLE_TAG, POOR_TAG,
              TRADE_TAG, FOCUS_TAG);
    }


    @Override
    public boolean currentPlayerMessage() {
        return true;
    }

    @Override
    public MessagePriority getPriority() {
        return Message.MessagePriority.NORMAL;
    }

    @Override
    public void aiHandler(FreeColServer freeColServer, AIPlayer aiPlayer) {
        // Ignored
    }

    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        final Colony colony;
        try {
            colony = serverPlayer.getOurFreeColGameObject(
                getStringAttribute(COLONY_TAG), Colony.class);
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }
        final Community community = colony.getCommunity();
        if (community == null) {
            return serverPlayer.clientError("No population groups yet");
        }
        try {
            final String focus = getStringAttribute(FOCUS_TAG);
            final Stratum stratum = (focus == null || focus.isEmpty()) ? null
                : Stratum.valueOf(focus);
            community.setTax(Community.Tier.RICH, number(RICH_TAG));
            community.setTax(Community.Tier.MIDDLE, number(MIDDLE_TAG));
            community.setTax(Community.Tier.POOR, number(POOR_TAG));
            community.setOpenness(number(TRADE_TAG));
            community.setFocus(stratum);
        } catch (IllegalArgumentException iae) {
            return serverPlayer.clientError(iae.getMessage());
        }
        return new ChangeSet().add(See.only(serverPlayer), colony);
    }

    private double number(String key) {
        final double value = Double.parseDouble(getStringAttribute(key));
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Bad " + key);
        }
        return value;
    }
}
