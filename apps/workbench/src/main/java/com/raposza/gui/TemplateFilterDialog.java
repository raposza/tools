// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

/**
 * The list of patterns of a {@link TemplateFilter}: add and delete. Nothing
 * is changed until OK.
 *
 * Author Claude/bentzn
 * Generated 2026-12-18T09:55:00Z
 */
final class TemplateFilterDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private static final String STR_TITLE = "Hide templates and contracts";

    private static final String STR_HELP = "Hidden in every tab. * stands for anything:"
            + " Splice* hides Splice.Amulet:Amulet.";

    private final DefaultListModel<String> model = new DefaultListModel<>();

    private final JList<String> lstShown = new JList<>(model);

    private final JTextField fldPattern = new JTextField(24);

    private final JButton btnDelete = new JButton("Delete");

    private transient List<String> lstChosen;


    private TemplateFilterDialog(Window wndOwner, List<String> lstText) {
        super(wndOwner, STR_TITLE, ModalityType.APPLICATION_MODAL);
        for (String strText : lstText) {
            model.addElement(strText);
        }

        JPanel pnlBody = new JPanel(new BorderLayout(GuiScale.scale(8), GuiScale.scale(8)));
        pnlBody.setBorder(GuiScale.border(12, 12, 4, 12));
        pnlBody.add(new JLabel(STR_HELP), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(lstShown);
        scroll.setPreferredSize(GuiScale.dim(420, 200));
        pnlBody.add(scroll, BorderLayout.CENTER);
        pnlBody.add(buildEdit(), BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(pnlBody, BorderLayout.CENTER);
        add(buildButtons(), BorderLayout.SOUTH);
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(wndOwner);
    }


    /**
     * Asks.
     *
     * @param wndOwner the window this belongs to
     * @param filter what is hidden now
     * @return the patterns to hide from now on, or null when it was cancelled
     */
    static List<String> ask(Window wndOwner, TemplateFilter filter) {
        TemplateFilterDialog dialog = new TemplateFilterDialog(wndOwner, filter.lstText());
        dialog.fldPattern.requestFocusInWindow();
        dialog.setVisible(true);
        return dialog.lstChosen;
    }


    private JPanel buildEdit() {
        JButton btnAdd = new JButton("Add");
        btnAdd.addActionListener(evt -> addTyped());
        // ENTER IN THE FIELD ADDS. The dialog has no default button, so it
        // does not close over a pattern that was meant for the list.
        fldPattern.addActionListener(evt -> addTyped());
        btnDelete.addActionListener(evt -> deleteSelected());
        btnDelete.setEnabled(false);
        lstShown.addListSelectionListener(evt ->
                btnDelete.setEnabled(!lstShown.isSelectionEmpty()));

        JPanel pnlButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, GuiScale.scale(8), 0));
        pnlButtons.add(btnAdd);
        pnlButtons.add(btnDelete);
        JPanel pnl = new JPanel(new BorderLayout());
        pnl.add(fldPattern, BorderLayout.CENTER);
        pnl.add(pnlButtons, BorderLayout.EAST);
        return pnl;
    }


    private JPanel buildButtons() {
        JPanel pnl = new JPanel(new FlowLayout(FlowLayout.RIGHT, GuiScale.scale(8),
                GuiScale.scale(8)));
        JButton btnCancel = new JButton("Cancel");
        btnCancel.addActionListener(evt -> dispose());
        JButton btnOk = new JButton("OK");
        btnOk.addActionListener(evt -> {
            // TYPED AND NOT ADDED is meant all the same.
            addTyped();
            lstChosen = new ArrayList<>(Collections.list(model.elements()));
            dispose();
        });
        pnl.add(btnOk);
        pnl.add(btnCancel);
        return pnl;
    }


    private void addTyped() {
        for (String strPattern : TemplateFilter.lstOf(fldPattern.getText())) {
            if (!model.contains(strPattern))
                model.addElement(strPattern);
        }
        fldPattern.setText("");
    }


    private void deleteSelected() {
        for (String strPattern : lstShown.getSelectedValuesList()) {
            model.removeElement(strPattern);
        }
    }
}
