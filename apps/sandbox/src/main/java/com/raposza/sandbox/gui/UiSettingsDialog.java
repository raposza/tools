// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.design.Tokens;
import com.raposza.settings.UiSettings;

import com.formdev.flatlaf.util.UIScale;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.io.IOException;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * The gear at the end of the tab strip, and the dialog behind it: how the
 * window looks, not what it runs - the owner's distinction of 2026-12-18.
 * The Settings tab is what the window runs.
 *
 * THE SCALE IS ONE VALUE FOR THE SANDBOX AND THE WORKBENCH. The window the
 * dialog is on takes it at once - {@link UiRescale} - and the other one at its
 * next start. The Workbench has the
 * same dialog in a class of its own: the two applications share no UI module.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T09:55:00Z
 */
final class UiSettingsDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private static final String STR_TITLE = "UI settings";

    private static final String STR_NOTE = "One value for the Sandbox and the Workbench."
            + " The Workbench takes it at its next start.";

    private static final int N_PX_GEAR = 18;

    private final transient UiSettings settings;

    private final JComboBox<Choice> cmbScale = new JComboBox<>();

    private final JLabel lblProblem = new JLabel(" ");


    /**
     * One line of the box.
     *
     * @param nScale the percentage, or {@link UiSettings#N_SCALE_AUTO}
     * @param strLabel what it says
     */
    private record Choice(int nScale, String strLabel) {

        @Override
        public String toString() {
            return strLabel;
        }
    }


    private UiSettingsDialog(Window wndOwner, UiSettings settingsNew) {
        super(wndOwner, STR_TITLE, ModalityType.APPLICATION_MODAL);
        this.settings = settingsNew;

        int nScaleNow = settingsNew.nScale();
        for (Integer nScale : UiSettings.lstScale()) {
            Choice choice = new Choice(nScale.intValue(),
                    strLabel(nScale.intValue(), nScaleNow, nPercentShown(wndOwner)));
            cmbScale.addItem(choice);
            if (choice.nScale() == nScaleNow)
                cmbScale.setSelectedItem(choice);
        }

        setLayout(new BorderLayout());
        add(buildBody(), BorderLayout.CENTER);
        add(buildButtons(), BorderLayout.SOUTH);
        pack();
        setResizable(false);
        setLocationRelativeTo(wndOwner);
    }


    /**
     * @param wndOwner the window the button is on
     * @return what goes at the end of the window's tab strip
     */
    static JPanel gear(Window wndOwner) {
        JButton btnGear = new JButton(new GearIcon());
        btnGear.setToolTipText(STR_TITLE);
        btnGear.getAccessibleContext().setAccessibleName(STR_TITLE);
        btnGear.putClientProperty("JButton.buttonType", "toolBarButton");
        btnGear.setFocusable(false);
        btnGear.addActionListener(evt ->
                new UiSettingsDialog(wndOwner, UiSettings.ofDefaults()).setVisible(true));

        JPanel pnl = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, GuiTheme.scale(2)));
        pnl.setOpaque(false);
        pnl.add(btnGear);
        return pnl;
    }


    /**
     * @param nScale the line's scale
     * @param nScaleNow the one that is set
     * @param nPercent how large the window is drawn now
     * @return the line; what Automatic comes to is known only to a window
     *         that started on it
     */
    static String strLabel(int nScale, int nScaleNow, int nPercent) {
        if (nScale != UiSettings.N_SCALE_AUTO)
            return nScale + " %";
        return nScaleNow == UiSettings.N_SCALE_AUTO ? "Automatic (" + nPercent + " %)" : "Automatic";
    }


    /** The JRE's factor and FlatLaf's, whichever of them is in play. */
    private static int nPercentShown(Window wnd) {
        GraphicsConfiguration config = wnd == null ? null : wnd.getGraphicsConfiguration();
        double dSystem = config == null ? 1.0 : config.getDefaultTransform().getScaleX();
        return (int) Math.round(dSystem * UIScale.getUserScaleFactor() * 100.0);
    }


    private JPanel buildBody() {
        JPanel pnl = new JPanel(new GridBagLayout());
        pnl.setBorder(GuiTheme.borderScaled(16, 16, 8, 16));
        GridBagConstraints con = new GridBagConstraints();
        con.insets = new Insets(GuiTheme.scale(4), GuiTheme.scale(4), GuiTheme.scale(4), GuiTheme.scale(4));
        con.anchor = GridBagConstraints.WEST;
        con.gridx = 0;
        con.gridy = 0;
        pnl.add(new JLabel("UI scale"), con);
        con.gridx = 1;
        con.weightx = 1;
        pnl.add(cmbScale, con);
        con.gridx = 0;
        con.gridy = 1;
        con.gridwidth = 2;
        pnl.add(new JLabel(STR_NOTE), con);
        con.gridy = 2;
        lblProblem.setForeground(GuiTheme.COL_BAD);
        pnl.add(lblProblem, con);
        return pnl;
    }


    private JPanel buildButtons() {
        JPanel pnl = new JPanel(new FlowLayout(FlowLayout.RIGHT, GuiTheme.scale(8), GuiTheme.scale(8)));
        JButton btnCancel = new JButton("Cancel");
        btnCancel.addActionListener(evt -> dispose());
        JButton btnOk = new JButton("OK");
        btnOk.addActionListener(evt -> accept());
        getRootPane().setDefaultButton(btnOk);
        pnl.add(btnOk);
        pnl.add(btnCancel);
        return pnl;
    }


    private void accept() {
        Choice choice = (Choice) cmbScale.getSelectedItem();
        try {
            if (choice != null && choice.nScale() != settings.nScale())
                settings.storeScale(choice.nScale());
            dispose();
            // ALSO WHEN THE VALUE WAS STORED ALREADY: the other window may have
            // stored it, and then this one is still drawn at another.
            UiRescale.apply(settings);
        }
        catch (IOException ex) {
            lblProblem.setText("Not saved: " + ex.getMessage());
            pack();
        }
    }


    /**
     * An outline in the muted grey: filled in black it was the heaviest thing
     * on the window - the owner, 2026-12-18. Drawn, because a font that holds
     * the sign is not on every machine.
     */
    private static final class GearIcon implements Icon {

        private static final int CNT_TOOTH = 8;

        /** How thick the line is, in unscaled pixels. */
        private static final double NUM_STROKE = 1.3;

        /** Where a tooth begins, as a share of the radius. */
        private static final double NUM_ROOT = 0.76;

        private static final double NUM_HOLE = 0.34;

        /** Half of a tooth, in radians, at its tip and at its root. */
        private static final double NUM_HALF_TIP = 0.14;

        private static final double NUM_HALF_ROOT = 0.22;


        @Override
        public int getIconWidth() {
            return GuiTheme.scale(N_PX_GEAR);
        }


        @Override
        public int getIconHeight() {
            return GuiTheme.scale(N_PX_GEAR);
        }


        @Override
        public void paintIcon(Component comp, Graphics gfx, int nX, int nY) {
            double dSize = getIconWidth();
            double dMid = dSize / 2;
            double dStroke = dSize / N_PX_GEAR * NUM_STROKE;
            // THE STROKE IS HALF OUTSIDE ITS LINE, and the icon ends there.
            double dOuter = dMid - dStroke / 2;
            Path2D path = new Path2D.Double();
            for (int idxTooth = 0; idxTooth < CNT_TOOTH; idxTooth++) {
                double dAngle = idxTooth * 2 * Math.PI / CNT_TOOTH;
                point(path, dMid, dOuter * NUM_ROOT, dAngle - NUM_HALF_ROOT);
                point(path, dMid, dOuter, dAngle - NUM_HALF_TIP);
                point(path, dMid, dOuter, dAngle + NUM_HALF_TIP);
                point(path, dMid, dOuter * NUM_ROOT, dAngle + NUM_HALF_ROOT);
            }
            path.closePath();

            Graphics2D gfxHere = (Graphics2D) gfx.create();
            try {
                gfxHere.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                gfxHere.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
                        RenderingHints.VALUE_STROKE_PURE);
                gfxHere.translate(nX, nY);
                gfxHere.setColor(Tokens.COL_FG_MUTED);
                gfxHere.setStroke(new BasicStroke((float) dStroke, BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                gfxHere.draw(path);
                gfxHere.draw(circle(dMid, dOuter * NUM_HOLE));
            }
            finally {
                gfxHere.dispose();
            }
        }


        private static void point(Path2D path, double dMid, double dRadius, double dAngle) {
            double dX = dMid + dRadius * Math.sin(dAngle);
            double dY = dMid - dRadius * Math.cos(dAngle);
            if (path.getCurrentPoint() == null)
                path.moveTo(dX, dY);
            else
                path.lineTo(dX, dY);
        }


        private static Ellipse2D circle(double dMid, double dRadius) {
            return new Ellipse2D.Double(dMid - dRadius, dMid - dRadius, 2 * dRadius, 2 * dRadius);
        }
    }
}
