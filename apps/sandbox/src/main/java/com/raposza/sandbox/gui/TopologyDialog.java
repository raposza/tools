// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.labnet.LocalNetPorts;
import com.raposza.labnet.SetupDescription;
import com.raposza.sandbox.app.DiscoveryDoc;

import java.awt.Component;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;

/**
 * WHICH STACK THIS RUN IS, asked once, before any window exists.
 *
 * <h2>Why a modal and not a control on a tab</h2>
 *
 * Operator instruction, 2026-09-21. The two topologies do not share a pane
 * set - a LocalNet stack has three participants and three databases, so "the
 * participant" and "the database" have no referent in it - and a window that
 * had to rebuild itself when a combo box moved would carry both sets of panes
 * and hide one. Asking first means each window is built for what it holds.
 *
 * <h2>A FRAME, not a dialog - operator instruction, 2026-10-04</h2>
 *
 * His report: "This dialog is not an app window. Does not show up in the
 * panel below." `JOptionPane.createDialog(null, ...)` owns the dialog by
 * Swing's hidden shared owner frame, so the toolkit marks it transient for
 * that frame and the window manager keeps it off the panel. It is the first
 * and only window of the run when it opens, so it is shown as an application
 * window of its own: a `JFrame`, with the application's icon, and the event
 * thread held in a {@link SecondaryLoop} until it is answered - which is what
 * a modal dialog does underneath, so the caller still gets the answer as a
 * return value.
 *
 * <h2>ADVANCED - his instruction of 2026-11-17</h2>
 *
 * A third button that answers nothing. It expands the window to show the
 * LabNet participants as a list, with `+` to name another and `-` to drop
 * the selected one, and it REPLACES THE BUTTON ROW WITH OK AND CANCEL - his
 * instruction of 2026-11-17, "the buttons are not logical. Here it should be
 * Ok and Cancel." OK starts the topology the panel is about, which is
 * LabNet; Cancel folds the panel away, restores the list as it stood when
 * the panel opened, and puts the first question back. The SV cannot be dropped: his answer 3 of that day, "the
 * SV will have to be there for coins and such". The list this returns is the
 * topology's participant set in list order, which is what
 * {@link LocalNetPorts#ofRoles} numbers the ports from - a dropped
 * participant keeps its index so the ones above it do not move.
 *
 * <h2>OPEN DESCRIPTION - a setup's file instead of a list typed here</h2>
 *
 * A description file names its participants, their positions and the Splice
 * version, so it answers the whole question: LabNet, on the file's
 * participants, with the Apps tab on that file. It is an answer once the file
 * is read and its participants can run; a file that cannot is refused here,
 * with the question still open. The chooser opens on the file that was
 * opened last.
 *
 * <h2>The values are the discovery document's, not new ones</h2>
 *
 * {@link DiscoveryDoc#STR_TOPOLOGY_SANDBOX} and
 * {@link DiscoveryDoc#STR_TOPOLOGY_LOCALNET} are what D-788 publishes as
 * `topology`, and this dialog returns those same strings so the window, the
 * document and the operator are all saying one word.
 *
 * NOT `Modals.idxOption`: that one is WARNING styled and honours the
 * unattended suppression, which answers -1. A choice with no default cannot be
 * suppressed into one.
 *
 * Author Claude/bentzn
 */
final class TopologyDialog {

    /** The participant that is in every LabNet - his answer 3, 2026-11-17. */
    static final String STR_ROLE_SV = "sv";

    /** The stock three, in the order their ports are numbered. */
    static final List<String> LST_ROLE_DEFAULT =
            List.of(STR_ROLE_SV, "app-provider", "app-user");

    private static final String STR_TITLE = "Raposza Sandbox";

    private static final String STR_SINGLE = "Single participant";

    private static final String STR_LOCALNET = "LabNet";

    private static final String STR_ADVANCED = "Advanced";

    /** LabNet from a setup's description file. */
    static final String STR_OPEN = "Open description...";

    /** What the expanded window asks instead - his instruction of 2026-11-17. */
    private static final String STR_OK = "OK";

    private static final String STR_CANCEL = "Cancel";

    private static final String STR_ASK = "What should this Sandbox start?";

    private static final String STR_DETAIL =
            "Single participant - one Canton, one database, the released Sandbox.<br>"
            + "LabNet - the Splice network natively: sv, app-provider and app-user.<br>"
            + "Open description - LabNet with the participants and apps of a setup's file.";

    private static final String STR_ROLES = "LabNet participants";

    private static final String STR_ADD = "+";

    private static final String STR_REMOVE = "-";

    private static final String STR_ASK_NAME = "Name of the new participant:";

    /**
     * WHAT A NAME MAY BE. It becomes a conf key, a PostgreSQL database name
     * and a port label, so it is held to what all three take without quoting:
     * a letter first, then letters, digits and hyphens.
     */
    private static final Pattern PAT_ROLE = Pattern.compile("[a-z][a-z0-9-]*");

    /** `participant_<name>` has to stay inside PostgreSQL's 63-byte identifier. */
    private static final int N_NAME_MAX = 20;

    private static final int N_ROWS_LIST = 6;


    private TopologyDialog() {
    }


    /**
     * MUST BE CALLED ON THE EVENT THREAD, as before: the secondary loop keeps
     * dispatching events while it holds the caller.
     *
     * @param owner the component to centre on, or null for the screen
     * @return what to start, or null when the window was closed - which is a
     *         refusal to start anything
     */
    static Choice choose(Component owner) {
        JFrame frm = frmBuild(owner);
        PaneTopology pane = paneOf(frm);
        SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        // SETTING THE VALUE IS THE ANSWER, and the loop ends on it. Closing the
        // window ends it with the value still unset.
        pane.addPropertyChangeListener(JOptionPane.VALUE_PROPERTY, evt -> loop.exit());
        frm.addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosing(WindowEvent evt) {
                loop.exit();
            }
        });
        frm.setVisible(true);
        loop.enter();
        Path fileSetup = pane.fileSetup();
        List<String> lstRole = pane.lstRole();
        frm.dispose();
        String strTopology = strTopologyOf(pane.getValue());
        if (strTopology == null)
            return null;
        // THE ROLES MEAN NOTHING IN THE SINGLE TOPOLOGY - one participant has
        // no list to carry.
        return DiscoveryDoc.STR_TOPOLOGY_LOCALNET.equals(strTopology)
                ? new Choice(strTopology, lstRole, fileSetup)
                : new Choice(strTopology, List.of(), null);
    }


    /**
     * The window, built and packed, not shown. Separate so a test can read
     * what kind of window it is without anybody answering it.
     *
     * @param owner the component to centre on, or null for the screen
     * @return the frame; its content pane holds the option pane alone
     */
    static JFrame frmBuild(Component owner) {
        // COMPONENTS, NOT STRINGS. JOptionPane renders a String option as a
        // button of its own making, which cannot be coloured without reaching
        // into the component tree afterwards and guessing which buttons are
        // the options. A Component option is rendered as given - and wired to
        // NOTHING, so each one sets the pane's value itself.
        JButton btnSingle = btnOption(STR_SINGLE);
        JButton btnLocalNet = btnOption(STR_LOCALNET);
        // ADVANCED IS NOT AN ANSWER, so it does not carry the accent and it
        // never sets the pane's value. It only expands the window.
        JButton btnAdvanced = new JButton(STR_ADVANCED);
        btnAdvanced.setFocusPainted(false);
        // AN ANSWER ONLY ONCE A FILE IS TAKEN, so no accent either.
        JButton btnOpen = new JButton(STR_OPEN);
        btnOpen.setFocusPainted(false);
        Object[] arrOption = { btnSingle, btnLocalNet, btnAdvanced, btnOpen };
        // THE EXPANDED WINDOW ASKS SOMETHING ELSE. OK is an answer and
        // carries the accent; Cancel is not and does not.
        JButton btnOk = btnOption(STR_OK);
        JButton btnCancel = new JButton(STR_CANCEL);
        btnCancel.setFocusPainted(false);
        Object[] arrOptionAdvanced = { btnOk, btnCancel };

        DefaultListModel<String> model = new DefaultListModel<>();
        for (String strRole : LST_ROLE_DEFAULT) {
            model.addElement(strRole);
        }
        JList<String> lstView = new JList<>(model);
        lstView.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lstView.setVisibleRowCount(N_ROWS_LIST);
        JButton btnAdd = new JButton(STR_ADD);
        JButton btnRemove = new JButton(STR_REMOVE);
        JPanel pnlRoles = pnlRolesOf(lstView, btnAdd, btnRemove);
        // CLOSED UNTIL ASKED FOR. The window packs to the question alone and
        // grows once, when Advanced is clicked.
        pnlRoles.setVisible(false);

        // NOT showOptionDialog. Passing a null initialValue is NOT enough,
        // measured 2026-09-22: JOptionPane.selectInitialValue() still moves
        // focus to the first option, and the look and feel then draws it as
        // the answer - so the question arrives already answered and a Return
        // pressed out of habit sends it. The override below is the documented
        // hook for exactly that, and clearing the root pane's default button
        // takes away the ring that survives it.
        //
        // THE BUTTONS STAY FOCUSABLE. Making them unfocusable would also
        // unselect them and would take the keyboard away from the window
        // altogether, which is a worse answer than the one being fixed.
        PaneTopology pane = new PaneTopology(pnlMessageOf(pnlRoles), arrOption, model);
        btnSingle.addActionListener(evt -> pane.setValue(STR_SINGLE));
        btnLocalNet.addActionListener(evt -> pane.setValue(STR_LOCALNET));
        btnOk.addActionListener(evt -> pane.setValue(STR_OK));

        JFrame frm = new JFrame(STR_TITLE);
        btnOpen.addActionListener(evt -> openRequested(frm, pane));
        AppIcon.apply(frm);
        // THE CLOSE IS A REFUSAL, reported by choose, never an exit from here.
        frm.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frm.getContentPane().add(pane);
        frm.getRootPane().setDefaultButton(null);
        frm.setResizable(false);
        // WHAT CANCEL PUTS BACK: the list as it stood when the panel was
        // opened, so an edit that is cancelled is not kept.
        List<String> lstRoleBefore = new ArrayList<>();
        btnAdvanced.addActionListener(evt -> {
            lstRoleBefore.clear();
            lstRoleBefore.addAll(lstRoleOf(model));
            pnlRoles.setVisible(true);
            pane.setOptions(arrOptionAdvanced);
            reshape(frm, owner);
        });
        btnCancel.addActionListener(evt -> {
            model.clear();
            for (String strRole : lstRoleBefore) {
                model.addElement(strRole);
            }
            pnlRoles.setVisible(false);
            pane.setOptions(arrOption);
            reshape(frm, owner);
        });
        btnAdd.addActionListener(evt -> add(frm, model));
        btnRemove.addActionListener(evt -> remove(frm, model, lstView.getSelectedValue()));
        // WHAT createDialog DID AND A FRAME DOES NOT: the pane's own focus
        // rule, applied once the window has the focus.
        frm.addWindowFocusListener(new WindowAdapter() {

            private boolean flagDone;


            @Override
            public void windowGainedFocus(WindowEvent evt) {
                if (flagDone)
                    return;
                flagDone = true;
                pane.selectInitialValue();
            }
        });
        frm.pack();
        frm.setLocationRelativeTo(owner);
        return frm;
    }


    /**
     * REPACKED, RE-CENTRED, AND THE DEFAULT BUTTON CLEARED AGAIN.
     * `setOptions` builds a new button row, and a look and feel that rings a
     * default button would answer the question the focus rules in
     * {@link #frmBuild} exist to leave open.
     *
     * @param frm the window
     * @param owner what it is centred on, or null for the screen
     */
    private static void reshape(JFrame frm, Component owner) {
        frm.getRootPane().setDefaultButton(null);
        frm.pack();
        frm.setLocationRelativeTo(owner);
    }


    /**
     * @param frm a frame from {@link #frmBuild}
     * @return its option pane
     */
    static PaneTopology paneOf(JFrame frm) {
        return (PaneTopology) frm.getContentPane().getComponent(0);
    }


    /**
     * BY VALUE, not by index. `getValue()` answers with the option set by a
     * button, and with UNINITIALIZED_VALUE or null when nothing was chosen -
     * which is a refusal to start anything.
     *
     * @param objChosen the pane's value
     * @return the DiscoveryDoc constant, or null
     */
    static String strTopologyOf(Object objChosen) {
        if (STR_SINGLE.equals(objChosen))
            return DiscoveryDoc.STR_TOPOLOGY_SANDBOX;
        if (STR_LOCALNET.equals(objChosen) || STR_OK.equals(objChosen)
                || STR_OPEN.equals(objChosen))
            return DiscoveryDoc.STR_TOPOLOGY_LOCALNET;
        return null;
    }


    /**
     * WHY A NAME IS REFUSED, in the operator's words, or null when it is
     * taken. Separate from the dialog so the rule can be measured without a
     * display.
     *
     * @param strNameNew what was typed, as typed
     * @param lstRole the participants already in the list
     * @return the refusal to show, or null when the name is acceptable
     */
    static String strRefusalOf(String strNameNew, List<String> lstRole) {
        if (strNameNew == null || strNameNew.isBlank())
            return "A participant needs a name.";
        String strName = strNameNew.trim();
        if (strName.length() > N_NAME_MAX)
            return "A name is at most " + N_NAME_MAX + " characters: " + strName;
        if (!PAT_ROLE.matcher(strName).matches())
            return "A name is lower-case letters, digits and hyphens, and starts with a letter: "
                    + strName;
        if (lstRole.contains(strName))
            return "There is already a participant called " + strName + ".";
        if (lstRole.size() >= LocalNetPorts.N_ROLE_MAX)
            return "The port block holds " + LocalNetPorts.N_ROLE_MAX + " participants.";
        return null;
    }


    /**
     * WHY A DESCRIPTION CANNOT BE STARTED HERE, or null when it can. LabNet's
     * reader has judged the file already; what is left is this window's rule
     * for a participant's name, which also holds its length.
     *
     * @param setup what the file states
     * @return the refusal to show, or null when its participants can run
     */
    static String strSetupRefusalOf(SetupDescription setup) {
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            String strRefusal = strRefusalOf(unit.strName(), List.of(STR_ROLE_SV));
            if (strRefusal != null)
                return strRefusal;
        }
        return null;
    }


    /**
     * WHY A PARTICIPANT CANNOT GO, or null when it can. The SV stays: his
     * answer 3 of 2026-11-17.
     *
     * @param strRole the selected participant, or null when nothing is selected
     * @return the refusal to show, or null when the participant can be dropped
     */
    static String strRemovalRefusalOf(String strRole) {
        if (strRole == null)
            return "Select the participant to remove.";
        if (STR_ROLE_SV.equals(strRole))
            return "The SV stays - the network has no coins without it.";
        return null;
    }


    /**
     * Asks for a description file, and answers the question with it when it
     * can be started.
     *
     * @param frm what the chooser is centred on
     * @param pane the pane that is answered
     */
    private static void openRequested(JFrame frm, PaneTopology pane) {
        Path fileLast = AppsControl.filePointed(AppsControl.STR_SETUP_LABNET);
        JFileChooser chooser = AppsPane.chooserOfDescription(fileLast);
        if (fileLast != null)
            chooser.setSelectedFile(fileLast.toFile());
        if (chooser.showOpenDialog(frm) != JFileChooser.APPROVE_OPTION)
            return;
        Path file = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        try {
            SetupDescription setup = SetupDescription.read(file);
            String strRefusal = strSetupRefusalOf(setup);
            if (strRefusal != null) {
                Modals.warn(frm, file.getFileName() + ": " + strRefusal);
                return;
            }
            pane.useSetup(file, setup.lstRole());
            pane.setValue(STR_OPEN);
        }
        catch (IOException | RuntimeException ex) {
            Modals.warn(frm, String.valueOf(ex.getMessage()));
        }
    }


    /**
     * @param frm what the input dialog is centred on
     * @param model the list being added to
     */
    private static void add(JFrame frm, DefaultListModel<String> model) {
        String strTyped = Modals.strInput(frm, STR_ASK_NAME, STR_ADVANCED);
        if (strTyped == null)
            return;
        String strName = strTyped.trim().toLowerCase(Locale.ROOT);
        String strRefusal = strRefusalOf(strName, lstRoleOf(model));
        if (strRefusal != null) {
            Modals.warn(frm, strRefusal);
            return;
        }
        model.addElement(strName);
        frm.pack();
    }


    /**
     * @param frm what the refusal is centred on
     * @param model the list being removed from
     * @param strRole the selected participant, or null
     */
    private static void remove(JFrame frm, DefaultListModel<String> model, String strRole) {
        String strRefusal = strRemovalRefusalOf(strRole);
        if (strRefusal != null) {
            Modals.warn(frm, strRefusal);
            return;
        }
        model.removeElement(strRole);
    }


    /**
     * @param model the list's model
     * @return what it holds, in order
     */
    private static List<String> lstRoleOf(DefaultListModel<String> model) {
        List<String> lstRole = new ArrayList<>(model.size());
        for (int idx = 0; idx < model.size(); idx++) {
            lstRole.add(model.get(idx));
        }
        return lstRole;
    }


    /**
     * @param pnlRoles the participant panel, hidden until Advanced is clicked
     * @return the pane's message component
     */
    private static JPanel pnlMessageOf(JPanel pnlRoles) {
        JPanel pnl = new JPanel();
        pnl.setLayout(new BoxLayout(pnl, BoxLayout.Y_AXIS));
        pnl.setOpaque(false);
        pnl.add(new JLabel(STR_ASK));
        pnl.add(Box.createVerticalStrut(GuiTheme.N_GAP));
        pnl.add(new JLabel("<html>" + STR_DETAIL + "</html>"));
        pnl.add(pnlRoles);
        return pnl;
    }


    /**
     * @param lstView the participant list
     * @param btnAdd the + button
     * @param btnRemove the - button
     * @return the panel that holds all three
     */
    private static JPanel pnlRolesOf(JList<String> lstView, JButton btnAdd, JButton btnRemove) {
        JPanel pnlButton = new JPanel();
        pnlButton.setLayout(new BoxLayout(pnlButton, BoxLayout.X_AXIS));
        pnlButton.setOpaque(false);
        pnlButton.add(btnAdd);
        pnlButton.add(Box.createHorizontalStrut(GuiTheme.N_GAP));
        pnlButton.add(btnRemove);
        pnlButton.add(Box.createHorizontalGlue());

        JPanel pnl = new JPanel();
        pnl.setLayout(new BoxLayout(pnl, BoxLayout.Y_AXIS));
        pnl.setOpaque(false);
        pnl.add(Box.createVerticalStrut(GuiTheme.N_PAD_CARD));
        pnl.add(new JLabel(STR_ROLES));
        pnl.add(Box.createVerticalStrut(GuiTheme.N_GAP));
        pnl.add(new JScrollPane(lstView));
        pnl.add(Box.createVerticalStrut(GuiTheme.N_GAP));
        pnl.add(pnlButton);
        return pnl;
    }


    /**
     * BOTH ANSWERS CARRY THE ACCENT, and neither carries anything else.
     * `gui_design.md` section 3: the accent token is `2563EB`, and
     * {@link GuiTheme#colTextOn} picks black or white off the fill's Rec. 709
     * luma so the label is readable in either theme rather than white on a
     * pale blue.
     *
     * THE SAME COLOUR ON BOTH is the point. These are two equal choices and
     * the window deliberately preselects neither; colouring one of them
     * differently would answer the question the focus rules just stopped
     * answering.
     *
     * @param strText the label
     * @return the option button
     */
    private static JButton btnOption(String strText) {
        JButton btn = new JButton(strText);
        btn.setBackground(GuiTheme.COL_ACCENT);
        btn.setForeground(GuiTheme.colTextOn(GuiTheme.COL_ACCENT));
        // THE RING IS THE THING BEING REMOVED everywhere else in this file.
        btn.setFocusPainted(false);
        return btn;
    }


    /**
     * What the operator chose.
     *
     * @param strTopology one of the `DiscoveryDoc.STR_TOPOLOGY_*` words
     * @param lstRole the LabNet participants in port order, empty for the
     *        single topology; a blank reserves an index no participant has
     * @param fileSetup the description file that named them, or null
     */
    record Choice(String strTopology, List<String> lstRole, Path fileSetup) {
    }


    /** A pane that leaves the focus where it found it - see frmBuild. */
    static final class PaneTopology extends JOptionPane {

        private static final long serialVersionUID = 1L;

        private final transient DefaultListModel<String> model;

        private transient Path fileSetup;

        private transient List<String> lstRoleSetup;


        PaneTopology(Component cmpMessage, Object[] arrOption, DefaultListModel<String> modelNew) {
            super(cmpMessage, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION,
                    null, arrOption, null);
            this.model = modelNew;
            // SO THE PANE CAN HOLD THE FOCUS ITSELF - see below.
            setFocusable(true);
        }


        /**
         * @param fileNew a description file that can be started
         * @param lstRoleNew its participants in port order
         */
        void useSetup(Path fileNew, List<String> lstRoleNew) {
            this.fileSetup = fileNew;
            this.lstRoleSetup = List.copyOf(lstRoleNew);
        }


        /**
         * @return the description file that was taken, or null
         */
        Path fileSetup() {
            return fileSetup;
        }


        /**
         * @return the participants in port order: the description file's when
         *         one was taken, else as the list holds them
         */
        List<String> lstRole() {
            return lstRoleSetup != null ? lstRoleSetup : lstRoleOf(model);
        }


        @Override
        public void selectInitialValue() {
            // THE PANE, NOT THE FIRST OPTION. Doing nothing here is not
            // enough: the focus then lands on the first button anyway and
            // the look and feel rings it. MEASURED 2026-09-22 under Xvfb -
            // with this, both buttons report focusOwner false and
            // isDefaultButton false, and Tab still reaches both.
            requestFocusInWindow();
        }
    }

}
