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
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.pop.Regime;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.server.model.PolisPolitics;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when the leader decides the matter before the assembly.
 */
public class AnswerAffairMessage extends AttributeMessage {

    public static final String TAG = "answerAffair";
    private static final String ATTR = "choice";


    public AnswerAffairMessage(int choice) {
        super(TAG, ATTR, String.valueOf(choice));
    }

    public AnswerAffairMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, ATTR);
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
        final int choice;
        try {
            choice = Integer.parseInt(getStringAttribute(ATTR));
        } catch (NumberFormatException nfe) {
            return serverPlayer.clientError("Not a choice");
        }
        final ChangeSet cs = new ChangeSet();
        if (!PolisPolitics.csAnswer(serverPlayer, choice, cs)) {
            return serverPlayer.clientError("Nothing to decide");
        }
        return cs;
    }
}
