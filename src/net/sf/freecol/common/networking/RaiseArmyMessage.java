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

import java.util.EnumMap;
import java.util.Map;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.pop.Stratum;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when a player calls up an army from a colony.
 */
public class RaiseArmyMessage extends AttributeMessage {

    public static final String TAG = "raiseArmy";
    private static final String COLONY_TAG = "colony";
    private static final String MEN_TAG = "men";


    public RaiseArmyMessage(Colony colony, Map<Stratum, Double> men) {
        super(TAG, COLONY_TAG, colony.getId(), MEN_TAG, encode(men));
    }

    public RaiseArmyMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, COLONY_TAG, MEN_TAG);
    }


    private static String encode(Map<Stratum, Double> men) {
        final StringBuilder sb = new StringBuilder();
        men.forEach((s, n) ->
            sb.append(s.name()).append(':').append(n).append(';'));
        return sb.toString();
    }

    private static Map<Stratum, Double> decode(String text) {
        final Map<Stratum, Double> men = new EnumMap<>(Stratum.class);
        for (String part : text.split(";")) {
            if (part.isEmpty()) continue;
            final String[] kv = part.split(":");
            final double n = Double.parseDouble(kv[1]);
            if (!Double.isFinite(n) || n < 0) {
                throw new IllegalArgumentException("Bad number: " + part);
            }
            men.put(Stratum.valueOf(kv[0]), n);
        }
        return men;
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
        try {
            final Colony colony = serverPlayer.getOurFreeColGameObject(
                getStringAttribute(COLONY_TAG), Colony.class);
            return freeColServer.getInGameController().raiseArmy(serverPlayer,
                colony, decode(getStringAttribute(MEN_TAG)));
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }
    }
}
