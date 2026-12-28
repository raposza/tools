// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

/**
 * A right click on an identifier copies it, at once and whole - the owner's
 * instruction of 2026-12-18. There was a menu with the one item `Copy`, and it
 * came up on links only.
 *
 * THE WHOLE IDENTIFIER, never what is on screen: `00da[...]9aea` is of no use
 * anywhere else. It is taken from the text the pane was painted from, by
 * position, so an identifier that is no link - the one a block is about, a
 * package id - is copied like any other.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T12:30:00Z
 */
final class IdCopy {

    private IdCopy() {
    }


    /**
     * One identifier in a document.
     *
     * @param strId the whole of it
     * @param idxFrom where it begins on screen
     * @param idxTo where it ends on screen, exclusive
     */
    record Hit(String strId, int idxFrom, int idxTo) {}


    /**
     * @param comp what shows the text
     * @param supRaw the text it was painted from, its identifiers whole
     * @param supShort whether it shows them shortened
     * @param sinkCopied told the identifier that was copied
     */
    static void install(JTextComponent comp, Supplier<String> supRaw, BooleanSupplier supShort,
            Consumer<String> sinkCopied) {
        comp.addMouseListener(new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent evt) {
                // THE SECOND HALF IS A MAC'S CONTROL CLICK.
                if (!SwingUtilities.isRightMouseButton(evt) && !evt.isPopupTrigger())
                    return;
                String strId = strIdUnder(comp, evt, supRaw.get(), supShort.getAsBoolean());
                if (strId == null)
                    return;
                Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(strId), null);
                sinkCopied.accept(strId);
            }
        });
    }


    private static String strIdUnder(JTextComponent comp, MouseEvent evt, String strRaw,
            boolean flagShort) {
        try {
            String strDoc = comp.getDocument().getText(0, comp.getDocument().getLength());
            Hit hit = hitAt(strRaw, flagShort, strDoc, comp.viewToModel2D(evt.getPoint()));
            if (hit == null)
                return null;
            // THE NEAREST POSITION IS NOT THE ONE UNDER THE POINTER: to the
            // right of a line it is the line's end.
            Rectangle2D rectFrom = comp.modelToView2D(hit.idxFrom());
            Rectangle2D rectTo = comp.modelToView2D(hit.idxTo());
            boolean flagOn = evt.getX() >= rectFrom.getMinX() && evt.getX() <= rectTo.getMaxX()
                    && evt.getY() >= rectFrom.getMinY() && evt.getY() <= rectFrom.getMaxY();
            return flagOn ? hit.strId() : null;
        }
        catch (BadLocationException ex) {
            return null;
        }
    }


    /**
     * @param strRaw the text the document was made from, its identifiers whole
     * @param flagShort whether the document shows them shortened
     * @param strDoc what the document holds
     * @param idxAt a position in it
     * @return the identifier there, or null for none
     */
    static Hit hitAt(String strRaw, boolean flagShort, String strDoc, int idxAt) {
        if (strRaw == null || idxAt < 0)
            return null;
        StringBuilder buf = new StringBuilder();
        Hit hitFound = null;
        // THE DOCUMENT BEGINS WITH A LINE OF ITS OWN when it is HTML, and drops
        // what is blank at the end.
        String strShown = strShown(strRaw, flagShort);
        int idxLead = strShown.length() - strShown.stripLeading().length();
        int idxBase = strDoc.indexOf(strShown.strip()) - idxLead;
        if (strShown.isBlank() || idxBase < -idxLead)
            return null;

        int idxRaw = 0;
        for (LinkText.Span span : LinkText.lstSpan(strRaw)) {
            buf.append(strRaw, idxRaw, span.idxFrom());
            int idxFrom = idxBase + buf.length();
            String strId = strRaw.substring(span.idxFrom(), span.idxTo());
            buf.append(flagShort ? ShortIds.text(strId) : strId);
            int idxTo = idxBase + buf.length();
            idxRaw = span.idxTo();
            if (idxAt >= idxFrom && idxAt <= idxTo)
                hitFound = new Hit(strId, idxFrom, idxTo);
        }
        return hitFound;
    }


    private static String strShown(String strRaw, boolean flagShort) {
        StringBuilder buf = new StringBuilder();
        int idxRaw = 0;
        for (LinkText.Span span : LinkText.lstSpan(strRaw)) {
            buf.append(strRaw, idxRaw, span.idxFrom());
            String strId = strRaw.substring(span.idxFrom(), span.idxTo());
            buf.append(flagShort ? ShortIds.text(strId) : strId);
            idxRaw = span.idxTo();
        }
        return buf.append(strRaw.substring(idxRaw)).toString();
    }
}
