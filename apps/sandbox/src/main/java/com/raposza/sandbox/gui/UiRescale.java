// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.settings.UiSettings;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.UIResource;
import javax.swing.table.TableColumn;

/**
 * Gives the open windows another scale without a restart - the owner's finding
 * of 2026-12-18: a scale that is chosen and changes nothing reads as broken,
 * and a Sandbox with a stack up is not something to restart for it.
 *
 * FlatLaf does its own half: set up again, it reads the factor again and gives
 * every component its fonts and its painted lengths. WHAT IT LEAVES ALONE IS
 * EVERY LENGTH THE WINDOW SCALED ITSELF when it was built - borders, gaps,
 * preferred sizes, row heights, fonts of its own. Those are walked here and
 * multiplied by the change. What is scaled while it is painted needs nothing.
 *
 * The Workbench has the same class of its own: the two share no UI module.
 * Event thread only.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T11:00:00Z
 */
final class UiRescale {

    /** A size at or over this means "no limit" and stays. */
    private static final int N_UNLIMITED = Short.MAX_VALUE;

    /** What belongs to a window and is not on it now, such as a hidden tab. */
    private static final Set<Component> SET_DETACHED =
            Collections.newSetFromMap(new WeakHashMap<>());


    private UiRescale() {
    }


    /**
     * @param comp a component that may be shown again later; held weakly
     */
    static void alsoScale(Component comp) {
        SET_DETACHED.add(comp);
    }


    /**
     * @param settings where the scale is read from
     */
    static void apply(UiSettings settings) {
        List<Component> lstRoot = new ArrayList<>();
        double dSystem = 1.0;
        for (Window wnd : Window.getWindows()) {
            if (!wnd.isDisplayable())
                continue;
            lstRoot.add(wnd);
            if (wnd.getGraphicsConfiguration() != null)
                dSystem = wnd.getGraphicsConfiguration().getDefaultTransform().getScaleX();
        }
        for (Component comp : SET_DETACHED) {
            if (SwingUtilities.getWindowAncestor(comp) == null)
                lstRoot.add(comp);
        }
        settings.applyNow(dSystem);
        float numBefore = UIScale.getUserScaleFactor();
        rescale(lstRoot);
        System.err.println("UI scale: " + percent(numBefore * dSystem) + " -> "
                + percent(UIScale.getUserScaleFactor() * dSystem) + ", "
                + (settings.nScale() == UiSettings.N_SCALE_AUTO ? "Automatic"
                        : settings.nScale() + " %") + " chosen, " + lstRoot.size() + " windows");
    }


    private static String percent(double dFactor) {
        return Math.round(dFactor * 100.0) + " %";
    }


    /**
     * Sets FlatLaf up again and takes the components along.
     *
     * @param lstRoot the windows, and whatever else is to follow
     */
    static void rescale(List<Component> lstRoot) {
        float numBefore = UIScale.getUserScaleFactor();
        Map<Component, Own> mapOwn = new IdentityHashMap<>();
        for (Component comp : lstRoot) {
            record(comp, mapOwn);
        }

        FlatLightLaf.setup();
        double dRatio = UIScale.getUserScaleFactor() / numBefore;
        for (Component comp : lstRoot) {
            SwingUtilities.updateComponentTreeUI(comp);
        }
        if (dRatio == 1.0)
            return;

        for (Map.Entry<Component, Own> entry : mapOwn.entrySet()) {
            scale(entry.getKey(), entry.getValue(), dRatio);
        }
        for (Component comp : lstRoot) {
            if (comp instanceof Window wnd)
                resize(wnd, dRatio);
        }
        // AFTER THE WINDOWS HAVE THEIR SIZE: a divider is held to the room
        // there is when it is moved.
        for (Map.Entry<Component, Own> entry : mapOwn.entrySet()) {
            if (entry.getKey() instanceof JSplitPane split)
                split.setDividerLocation(round(entry.getValue().nDivider(), dRatio));
        }
        for (Component comp : lstRoot) {
            comp.validate();
            comp.repaint();
        }
    }


    /**
     * What a component had of its own before the look and feel was set up
     * again. A value that is another one afterwards was the look and feel's.
     *
     * @param font its font, or null when it is the look and feel's
     * @param nRow the row height of a table, a tree or a list
     * @param nDivider where a split pane's divider stands
     */
    private record Own(Font font, int nRow, int nDivider) {}


    private static void record(Component comp, Map<Component, Own> mapOwn) {
        Font font = comp.isFontSet() && !(comp.getFont() instanceof UIResource)
                ? comp.getFont() : null;
        mapOwn.put(comp, new Own(font, nRowOf(comp),
                comp instanceof JSplitPane split ? split.getDividerLocation() : 0));
        if (comp instanceof Container cont) {
            for (Component compChild : cont.getComponents()) {
                record(compChild, mapOwn);
            }
        }
    }


    private static int nRowOf(Component comp) {
        if (comp instanceof JTable table)
            return table.getRowHeight();
        if (comp instanceof JTree tree)
            return tree.getRowHeight();
        if (comp instanceof JList<?> lst)
            return lst.getFixedCellHeight();
        return 0;
    }


    private static void scale(Component comp, Own own, double dRatio) {
        if (own.font() != null && own.font().equals(comp.getFont()))
            comp.setFont(own.font().deriveFont(
                    (float) Math.round(own.font().getSize2D() * dRatio)));

        if (comp.isMaximumSizeSet())
            comp.setMaximumSize(dim(comp.getMaximumSize(), dRatio));
        if (comp.isPreferredSizeSet())
            comp.setPreferredSize(dim(comp.getPreferredSize(), dRatio));
        if (comp.isMinimumSizeSet())
            comp.setMinimumSize(clamped(comp, dim(comp.getMinimumSize(), dRatio)));

        if (comp instanceof JComponent compSwing)
            compSwing.setBorder(border(compSwing.getBorder(), dRatio));
        if (own.nRow() > 0 && own.nRow() == nRowOf(comp))
            rows(comp, round(own.nRow(), dRatio));
        if (comp instanceof JTable table)
            columns(table, dRatio);
        if (comp instanceof Container cont)
            gaps(cont, cont.getLayout(), dRatio);
    }


    private static void rows(Component comp, int nRow) {
        if (comp instanceof JTable table)
            table.setRowHeight(nRow);
        else if (comp instanceof JTree tree)
            tree.setRowHeight(nRow);
        else if (comp instanceof JList<?> lst)
            lst.setFixedCellHeight(nRow);
    }


    private static void columns(JTable table, double dRatio) {
        for (TableColumn column : Collections.list(table.getColumnModel().getColumns())) {
            if (column.getMaxWidth() < N_UNLIMITED)
                column.setMaxWidth(round(column.getMaxWidth(), dRatio));
            column.setPreferredWidth(round(column.getPreferredWidth(), dRatio));
        }
    }


    private static void gaps(Container cont, LayoutManager layout, double dRatio) {
        if (layout instanceof FlowLayout flow) {
            flow.setHgap(round(flow.getHgap(), dRatio));
            flow.setVgap(round(flow.getVgap(), dRatio));
        }
        else if (layout instanceof BorderLayout border) {
            border.setHgap(round(border.getHgap(), dRatio));
            border.setVgap(round(border.getVgap(), dRatio));
        }
        else if (layout instanceof GridLayout grid) {
            grid.setHgap(round(grid.getHgap(), dRatio));
            grid.setVgap(round(grid.getVgap(), dRatio));
        }
        else if (layout instanceof GridBagLayout bag) {
            for (Component comp : cont.getComponents()) {
                GridBagConstraints con = bag.getConstraints(comp);
                con.insets = insets(con.insets, dRatio);
                con.ipadx = round(con.ipadx, dRatio);
                con.ipady = round(con.ipady, dRatio);
                bag.setConstraints(comp, con);
            }
        }
    }


    /** The look and feel's own borders are scaled when they are painted. */
    private static Border border(Border border, double dRatio) {
        if (border == null || border instanceof UIResource)
            return border;
        if (border.getClass() == EmptyBorder.class)
            return new EmptyBorder(insets(((EmptyBorder) border).getBorderInsets(), dRatio));
        if (border.getClass() == CompoundBorder.class) {
            CompoundBorder both = (CompoundBorder) border;
            return new CompoundBorder(border(both.getOutsideBorder(), dRatio),
                    border(both.getInsideBorder(), dRatio));
        }
        return border;
    }


    private static void resize(Window wnd, double dRatio) {
        if (wnd instanceof Frame frm && (frm.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0) {
            wnd.validate();
            return;
        }
        wnd.setSize(clamped(wnd, dim(wnd.getSize(), dRatio)));
        Rectangle rectScreen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getMaximumWindowBounds();
        if (rectScreen.contains(wnd.getLocation()))
            wnd.setLocation(
                    Math.min(wnd.getX(), rectScreen.x + rectScreen.width - wnd.getWidth()),
                    Math.min(wnd.getY(), rectScreen.y + rectScreen.height - wnd.getHeight()));
        wnd.validate();
    }


    private static Dimension clamped(Component comp, Dimension dim) {
        if (!(comp instanceof Window))
            return dim;
        Rectangle rect = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getMaximumWindowBounds();
        return new Dimension(Math.min(dim.width, rect.width), Math.min(dim.height, rect.height));
    }


    private static Dimension dim(Dimension dim, double dRatio) {
        return new Dimension(round(dim.width, dRatio), round(dim.height, dRatio));
    }


    private static Insets insets(Insets insets, double dRatio) {
        return new Insets(round(insets.top, dRatio), round(insets.left, dRatio),
                round(insets.bottom, dRatio), round(insets.right, dRatio));
    }


    private static int round(int nLength, double dRatio) {
        return nLength >= N_UNLIMITED ? nLength : (int) Math.round(nLength * dRatio);
    }
}
