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

package net.sf.freecol.common.networking;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when a polis calls the warriors of a client tribe to
 * an army at one of its colonies.
 */
public class CallWarriorsMessage extends AttributeMessage {

    public static final String TAG = "callWarriors";
    private static final String COLONY_TAG = "colony";
    private static final String SETTLEMENT_TAG = "settlement";


    public CallWarriorsMessage(Colony colony, IndianSettlement settlement) {
        super(TAG, COLONY_TAG, colony.getId(),
              SETTLEMENT_TAG, settlement.getId());
    }

    public CallWarriorsMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, COLONY_TAG, SETTLEMENT_TAG);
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
            final IndianSettlement settlement = freeColServer.getGame()
                .getFreeColGameObject(getStringAttribute(SETTLEMENT_TAG),
                                      IndianSettlement.class);
            if (settlement == null) {
                return serverPlayer.clientError("No such settlement");
            }
            return freeColServer.getInGameController().callWarriors(
                serverPlayer, colony, settlement);
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }
    }
}
