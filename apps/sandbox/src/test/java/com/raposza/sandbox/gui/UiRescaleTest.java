// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;

import org.junit.jupiter.api.Test;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * With the real FlatLaf: that it reads its factor again when it is set up
 * again is what {@link UiRescale} stands on.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T11:00:00Z
 */
class UiRescaleTest {

    private static final String STR_PROP = "flatlaf.uiScale";


    @Test
    void whatTheWindowScaledItselfFollows() throws Exception {
        SwingUtilities.invokeAndWait(UiRescaleTest::check);
    }


    private static void check() {
        String strBefore = System.getProperty(STR_PROP);
        LookAndFeel lafBefore = UIManager.getLookAndFeel();
        try {
            System.setProperty(STR_PROP, "1.0");
            FlatLightLaf.setup();
            JLabel lbl = new JLabel("x");
            JLabel lblOwn = new JLabel("y");
            lblOwn.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            lblOwn.setPreferredSize(new Dimension(40, 20));
            JTable table = new JTable(2, 3);
            table.setRowHeight(34);
            JPanel pnl = new JPanel(new BorderLayout(12, 12));
            pnl.setBorder(GuiTheme.borderScaled(8, 8, 8, 8));
            pnl.add(lbl, BorderLayout.NORTH);
            pnl.add(table, BorderLayout.CENTER);
            pnl.add(lblOwn, BorderLayout.SOUTH);
            int nFont = lbl.getFont().getSize();

            System.setProperty(STR_PROP, "2.0");
            UiRescale.rescale(List.of(pnl));

            assertEquals(2.0f, UIScale.getUserScaleFactor());
            assertEquals(2 * nFont, lbl.getFont().getSize(), 1);
            assertEquals(26, lblOwn.getFont().getSize());
            assertEquals(new Dimension(80, 40), lblOwn.getPreferredSize());
            assertEquals(68, table.getRowHeight());
            assertEquals(16, pnl.getInsets().left);
            assertEquals(24, ((BorderLayout) pnl.getLayout()).getHgap());
        }
        finally {
            if (strBefore == null)
                System.clearProperty(STR_PROP);
            else
                System.setProperty(STR_PROP, strBefore);
            try {
                UIManager.setLookAndFeel(lafBefore);
            }
            catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }
    }
}
