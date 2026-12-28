// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import javax.swing.JEditorPane;
import javax.swing.text.html.HTMLEditorKit;

/**
 * On the document Swing makes of the pane's HTML, whose positions are what a
 * click is turned into.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T12:30:00Z
 */
class IdCopyTest {

    private static final String ID_CT = "00da" + "11".repeat(65) + "9aea";

    private static final String ID_PACKAGE = "e4a7" + "22".repeat(28) + "d475";

    private static final String ID_TEMPLATE = ID_PACKAGE + ":Splice.Amulet:Amulet";

    private static final String ID_PARTY = "DSO::1220" + "33".repeat(29) + "4b2d6c";

    private static final String STR_RAW = "-----\nCONTRACT\n-----\n  contractId:  " + ID_CT
            + "\n  eventId:     3\n  templateId:  " + ID_TEMPLATE + "\n  payload:\n    dso:  "
            + ID_PARTY + "\n    note: a <b> & \"c\"\n    pkg:  " + ID_PACKAGE + "\n \n \n";


    private static String strDoc(boolean flagShort) throws Exception {
        JEditorPane pane = new JEditorPane();
        pane.setEditorKit(new HTMLEditorKit());
        // THE BLOCK IS ABOUT ITS CONTRACT, so that id is no link.
        pane.setText(LinkText.html(STR_RAW, flagShort, ID_CT));
        return pane.getDocument().getText(0, pane.getDocument().getLength());
    }


    private static void check(String strId, boolean flagShort) throws Exception {
        String strDoc = strDoc(flagShort);
        String strShown = flagShort ? ShortIds.text(strId) : strId;
        int idxAt = strDoc.lastIndexOf(strShown);
        IdCopy.Hit hit = IdCopy.hitAt(STR_RAW, flagShort, strDoc, idxAt + 2);
        assertEquals(new IdCopy.Hit(strId, idxAt, idxAt + strShown.length()), hit);
    }


    @Test
    void theWholeIdentifierIsFoundWhereItsShortFormStands() throws Exception {
        for (String strId : new String[] { ID_CT, ID_TEMPLATE, ID_PARTY, ID_PACKAGE }) {
            check(strId, true);
            check(strId, false);
        }
    }


    @Test
    void whatIsNoIdentifierIsNotOne() throws Exception {
        String strDoc = strDoc(true);
        assertNull(IdCopy.hitAt(STR_RAW, true, strDoc, strDoc.indexOf("CONTRACT") + 2));
        assertNull(IdCopy.hitAt(STR_RAW, true, strDoc, strDoc.indexOf("note")));
        assertNull(IdCopy.hitAt(STR_RAW, true, "something else", 3));
        assertNull(IdCopy.hitAt(" \n ", true, "", 0));
    }
}
