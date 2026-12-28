// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.labnet.SetupDescription;
import com.raposza.runtime.process.AppSupervisor;
import com.raposza.runtime.process.JarApp;
import com.raposza.sandbox.app.SetupDoc;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

/**
 * THE APP SERVERS OF THIS WINDOW: the Apps tab, on both topologies.
 *
 * THE DESCRIPTION FILE IS THE MODEL - his word of 2026-12-16: nothing runs
 * until Start, so every edit here is an edit of the file, written when it is
 * made and kept only when raposza-labnet reads it - {@link SetupDoc#write}.
 * What LabNet would refuse, the dialog refuses with LabNet's own words and
 * stays open.
 *
 * EDITED WHILE STOPPED, RUN WHILE UP. Add, Edit, Remove and Open are for a
 * stopped stack. While the stack is up each app is started, stopped and
 * restarted ON ITS OWN - decision 21 of the app platform plan - and the
 * others keep running; what calls a stopped app sees it gone and back.
 *
 * NEVER OVER ANOTHER HAND'S EDIT: what the file was when this tab had it last
 * is kept - {@link FileStamp} - and a file that changed since is asked about
 * before anything is written.
 *
 * A JAR IS A PATH RELATIVE TO THE FILE, OR A MAVEN COORDINATE - the format.
 * Browse restates the chosen file from the description's directory, and
 * {@link #exportDescription} restates every path from where the exported file
 * goes. Its button is on the Settings tab: it writes the whole setup and not
 * the apps alone - his word of 2026-12-23.
 *
 * OPEN TAKES A DESCRIPTION FOR THE PARTICIPANTS THIS WINDOW RUNS. One for
 * others is refused with their names: which participants a window runs is
 * settled before it opens, and the topology question's own
 * `Open description...` is where a file brings its participants along.
 *
 * THE LOG IS THE SELECTED APP'S, the last {@link #N_LINES_KEPT} lines of it.
 *
 * Author Claude/bentzn
 */
public final class AppsPane extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The tab's title. */
    static final String STR_TAB = "Apps";

    /** The unit of an app that belongs to none. */
    static final String STR_STANDALONE = "(standalone)";

    static final String STR_HEALTH_DEFAULT = "/actuator/health";

    static final String STR_STATE_STOPPED = "stopped";

    static final String STR_STATE_STARTING = "starting";

    static final String STR_STATE_UP = "up";

    static final String STR_NONE = "-";

    private static final String STR_VERB_START = "start";

    private static final String STR_VERB_STOP = "stop";

    private static final String STR_VERB_RESTART = "restart";

    private static final String[] ARR_COLUMN = { "Name", "Unit", "Jar", "Port", "State" };

    private static final int IDX_COL_NAME = 0;

    private static final int IDX_COL_STATE = 4;

    private static final int N_LINES_KEPT = 2000;

    private static final int N_MS_POLL = 2000;

    private static final Duration TIMEOUT_READY = Duration.ofMinutes(3);

    private static final Duration TIMEOUT_STOP = Duration.ofSeconds(20);

    private final DefaultTableModel model = new DefaultTableModel(ARR_COLUMN, 0) {

        private static final long serialVersionUID = 1L;


        @Override
        public boolean isCellEditable(int idxRow, int idxCol) {
            return false;
        }
    };

    private final transient JTable table = new JTable(model);

    private final JButton btnAdd = new JButton("Add");

    private final JButton btnEdit = new JButton("Edit");

    private final JButton btnRemove = new JButton("Remove");

    private final JButton btnStart = new JButton("Start");

    private final JButton btnStop = new JButton("Stop");

    private final JButton btnRestart = new JButton("Restart");

    private final JButton btnOpen = new JButton("Open...");

    private final JLabel lblFile = new JLabel(" ");

    private final LogPane logApp = new LogPane();

    private final Timer timerPoll = new Timer(N_MS_POLL, evt -> poll());

    private final transient AtomicBoolean flagPollBusy = new AtomicBoolean();

    /** An app's name to the end of its output. Guarded by itself. */
    private final transient Map<String, Deque<String>> mapLines = new HashMap<>();

    private transient Map<String, String> mapState = new HashMap<>();

    private transient Map<String, Integer> mapPort = Map.of();

    private transient SetupDoc doc;

    private transient Path fileDoc;

    /** The file as this tab read or wrote it last. */
    private transient FileStamp stamp;

    private transient BooleanSupplier checkSettled;

    private transient AppSupervisor supervisor;

    private transient Consumer<String> sinkNotice;

    private transient Consumer<Path> sinkOpened;

    private transient Runnable runDocChanged;

    private transient Function<SetupDoc, String> checkOpen;

    private boolean flagLocked;

    private boolean flagBusy;

    /** Counts what {@link #allUp} said, so a poll asked before it is dropped. */
    private int cntSaid;

    /** The app whose output the log shows; read by the pump threads. */
    private volatile String strShown;


    /**
     * What the dialog was left with.
     *
     * @param strUnit the unit, or null for a standalone app
     * @param entry the app
     */
    record Edited(String strUnit, SetupDoc.AppEntry entry) {
    }


    public AppsPane() {
        super(new BorderLayout());
        setOpaque(false);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(GuiTheme.scale(22));
        GuiTheme.columnLines(table);
        table.getSelectionModel().addListSelectionListener(evt -> {
            if (!evt.getValueIsAdjusting())
                selectionChanged();
        });

        btnAdd.addActionListener(evt -> editRequested(true));
        btnEdit.addActionListener(evt -> editRequested(false));
        btnRemove.addActionListener(evt -> removeRequested());
        btnStart.addActionListener(evt -> runRequested(STR_VERB_START));
        btnStop.addActionListener(evt -> runRequested(STR_VERB_STOP));
        btnRestart.addActionListener(evt -> runRequested(STR_VERB_RESTART));
        btnOpen.addActionListener(evt -> openRequested());
        btnOpen.setToolTipText("Use another description file: its app servers are this tab's");

        JPanel pnlButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, GuiTheme.scale(8), 0));
        pnlButtons.setOpaque(false);
        pnlButtons.add(btnAdd);
        pnlButtons.add(btnEdit);
        pnlButtons.add(btnRemove);
        pnlButtons.add(Box.createHorizontalStrut(GuiTheme.scale(16)));
        pnlButtons.add(btnStart);
        pnlButtons.add(btnStop);
        pnlButtons.add(btnRestart);
        pnlButtons.add(Box.createHorizontalStrut(GuiTheme.scale(16)));
        pnlButtons.add(btnOpen);

        lblFile.setForeground(GuiTheme.colMuted());

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(GuiTheme.colCardBorder(), 1, true));
        logApp.useWrap(false);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scroll, logApp);
        split.setResizeWeight(0.35);
        split.setBorder(null);
        split.setOpaque(false);

        JPanel pnlInner = new JPanel(new BorderLayout(0, GuiTheme.scale(GuiTheme.N_GAP)));
        pnlInner.setOpaque(false);
        pnlInner.add(pnlButtons, BorderLayout.NORTH);
        pnlInner.add(split, BorderLayout.CENTER);
        pnlInner.add(lblFile, BorderLayout.SOUTH);
        add(GuiTheme.card("App servers", pnlInner), BorderLayout.CENTER);
        applyButtons();
    }


    /**
     * @param sinkNew told what a person not looking at this tab has to know;
     *        called from any thread
     */
    public void useNoticeSink(Consumer<String> sinkNew) {
        this.sinkNotice = sinkNew;
    }


    /**
     * @param sinkNew told the file Open took, after it is this tab's
     */
    public void useOpenedSink(Consumer<Path> sinkNew) {
        this.sinkOpened = sinkNew;
    }


    /**
     * @param runNew run on the event thread when this tab got another
     *        description, or its own was edited
     */
    void useDocSink(Runnable runNew) {
        this.runDocChanged = runNew;
    }


    /**
     * @param checkNew asked before this tab changes the file: whether it may
     *        be written - {@link AppsControl#isFileSettled}
     */
    void useSettledCheck(BooleanSupplier checkNew) {
        this.checkSettled = checkNew;
    }


    /**
     * @param checkNew asked before Open takes a file: why the window cannot
     *        run it, or null when it can
     */
    public void useOpenCheck(Function<SetupDoc, String> checkNew) {
        this.checkOpen = checkNew;
    }


    /**
     * @param docNew the description this tab edits
     * @param fileNew the file it is written to
     */
    public void useDoc(SetupDoc docNew, Path fileNew) {
        this.doc = docNew;
        this.fileDoc = fileNew;
        stampNow();
        lblFile.setText(fileNew == null ? " " : String.valueOf(fileNew));
        refresh();
        Runnable runHere = runDocChanged;
        if (runHere != null)
            runHere.run();
    }


    /**
     * @return the description this tab edits, or null before there is one
     */
    public SetupDoc doc() {
        return doc;
    }


    /**
     * @return the file the description is written to, or null
     */
    public Path fileDoc() {
        return fileDoc;
    }


    /**
     * @return whether another hand changed the file since this tab read or
     *         wrote it
     */
    boolean isFileChanged() {
        return stamp != null && stamp.isChanged();
    }


    /** The file as it is now may be written over. */
    void stampNow() {
        this.stamp = fileDoc == null ? null : FileStamp.of(fileDoc);
    }


    /**
     * Writes the description to its file. The caller has asked
     * {@link #isFileChanged}.
     *
     * @return the description as raposza-labnet read it
     * @throws IOException when the file cannot be written
     * @throws IllegalArgumentException when raposza-labnet refuses it
     */
    SetupDescription writeDoc() throws IOException {
        SetupDescription setup = doc.write(fileDoc);
        stampNow();
        return setup;
    }


    private boolean isSettled() {
        BooleanSupplier checkHere = checkSettled;
        return checkHere == null || checkHere.getAsBoolean();
    }


    /**
     * @param flagLockedNew whether the stack is anything but stopped: then
     *        the description is not edited
     */
    public void setLocked(boolean flagLockedNew) {
        this.flagLocked = flagLockedNew;
        applyButtons();
    }


    /**
     * The apps exist as processes from now on. Event thread.
     *
     * @param supervisorNew what runs them
     * @param mapPortNew an app's name to where it listens
     */
    public void running(AppSupervisor supervisorNew, Map<String, Integer> mapPortNew) {
        this.supervisor = supervisorNew;
        this.mapPort = Map.copyOf(mapPortNew);
        this.mapState = new HashMap<>();
        // THE OUTPUT IS NOT CLEARED HERE. This runs on the event thread after
        // the apps were given their listener, so a clear here took the first
        // lines of a start with it - and of an app that died at once, all of
        // them. `forgetOutput` is called before the listener is attached.
        refresh();
        selectionChanged();
        timerPoll.start();
    }


    /**
     * EVERY APP HAS JUST ANSWERED: a start that waits for each on its health
     * path has returned. The next poll is up to two seconds away, and until
     * then the states would be those from before. Event thread.
     */
    void allUp() {
        AppSupervisor supervisorHere = supervisor;
        if (supervisorHere == null)
            return;
        cntSaid++;
        Map<String, String> mapNew = new HashMap<>();
        for (JarApp app : supervisorHere.lstApp()) {
            mapNew.put(app.name(), STR_STATE_UP);
        }
        statesNew(mapNew);
    }


    /**
     * Event thread.
     *
     * @return each app's name to its state as last known; an app nobody has
     *         asked yet is not in it
     */
    Map<String, String> mapStateNow() {
        return Map.copyOf(mapState);
    }


    /** The apps are gone. Event thread. */
    public void stopped() {
        this.supervisor = null;
        this.mapPort = Map.of();
        this.mapState = new HashMap<>();
        this.flagBusy = false;
        timerPoll.stop();
        refresh();
    }


    /**
     * Safe from any thread.
     *
     * @param strName an app
     * @param strLine one line of its output
     */
    public void output(String strName, String strLine) {
        if (strName == null || strLine == null)
            return;
        synchronized (mapLines) {
            Deque<String> deque = mapLines.computeIfAbsent(strName, key -> new ArrayDeque<>());
            deque.addLast(strLine);
            if (deque.size() > N_LINES_KEPT)
                deque.removeFirst();
        }
        if (strName.equals(strShown))
            logApp.append(strLine);
    }


    /**
     * Drops what the apps of the last start said. Safe from any thread;
     * called before a new start's apps can say anything.
     */
    public void forgetOutput() {
        synchronized (mapLines) {
            mapLines.clear();
        }
    }


    /** Shows the description as it is now. Event thread. */
    public void refresh() {
        String strWas = strSelected();
        model.setRowCount(0);
        SetupDoc docHere = doc;
        if (docHere != null) {
            for (Object[] arrRow : lstRow(docHere, mapPort, mapState, supervisor != null)) {
                model.addRow(arrRow);
            }
        }
        for (int idxRow = 0; idxRow < model.getRowCount(); idxRow++) {
            if (model.getValueAt(idxRow, IDX_COL_NAME).equals(strWas))
                table.getSelectionModel().setSelectionInterval(idxRow, idxRow);
        }
        applyButtons();
    }


    /**
     * The rows, built without Swing so they can be asserted.
     *
     * @param doc the description
     * @param mapPort an app's name to its port; empty while nothing runs
     * @param mapState an app's name to its state, as far as known
     * @param flagRunning whether the apps exist as processes
     * @return one row per app, standalone apps first, then each unit's
     */
    static List<Object[]> lstRow(SetupDoc doc, Map<String, Integer> mapPort,
            Map<String, String> mapState, boolean flagRunning) {
        List<Object[]> lstOut = new ArrayList<>();
        List<String> lstUnit = new ArrayList<>();
        lstUnit.add(null);
        lstUnit.addAll(doc.lstUnit());
        for (String strUnit : lstUnit) {
            for (SetupDoc.AppEntry app : doc.lstApp(strUnit)) {
                Integer nPort = mapPort.get(app.strName());
                String strState = mapState.get(app.strName());
                lstOut.add(new Object[] { app.strName(), strUnit == null ? STR_NONE : strUnit,
                        app.strJar(), nPort == null ? STR_NONE : String.valueOf(nPort),
                        strState != null ? strState : flagRunning ? STR_STATE_STOPPED : STR_NONE });
            }
        }
        return lstOut;
    }


    /**
     * @param strText `key=value`, one a line; blank lines are skipped
     * @return key to value, in the order written
     * @throws IllegalArgumentException for a line without `=` or without a key
     */
    static Map<String, String> mapOfLines(String strText) {
        Map<String, String> mapOut = new LinkedHashMap<>();
        if (strText == null)
            return mapOut;
        for (String strLine : strText.split("\\R")) {
            if (strLine.isBlank())
                continue;
            int idxEq = strLine.indexOf('=');
            if (idxEq <= 0 || strLine.substring(0, idxEq).isBlank())
                throw new IllegalArgumentException("key=value is required, one a line: "
                        + strLine.trim());
            mapOut.put(strLine.substring(0, idxEq).trim(), strLine.substring(idxEq + 1).trim());
        }
        return mapOut;
    }


    /**
     * @param map key to value
     * @return `key=value`, one a line
     */
    static String strLinesOf(Map<String, String> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (sb.length() > 0)
                sb.append('\n');
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sb.toString();
    }


    /**
     * @param strText names separated by commas or blanks
     * @return the names, in the order written
     */
    static List<String> lstOfNames(String strText) {
        List<String> lstOut = new ArrayList<>();
        if (strText == null)
            return lstOut;
        for (String strName : strText.split("[,\\s]+")) {
            if (!strName.isBlank())
                lstOut.add(strName);
        }
        return lstOut;
    }


    private String strSelected() {
        int idxRow = table.getSelectedRow();
        if (idxRow < 0 || idxRow >= table.getRowCount())
            return null;
        return String.valueOf(model.getValueAt(table.convertRowIndexToModel(idxRow),
                IDX_COL_NAME));
    }


    private void selectionChanged() {
        String strName = strSelected();
        this.strShown = strName;
        logApp.clear();
        if (strName != null) {
            List<String> lstLine;
            synchronized (mapLines) {
                Deque<String> deque = mapLines.get(strName);
                lstLine = deque == null ? List.of() : new ArrayList<>(deque);
            }
            for (String strLine : lstLine) {
                logApp.append(strLine);
            }
        }
        applyButtons();
    }


    private void applyButtons() {
        String strName = strSelected();
        boolean flagEdit = doc != null && !flagLocked && supervisor == null;
        btnAdd.setEnabled(flagEdit);
        btnEdit.setEnabled(flagEdit && strName != null);
        btnRemove.setEnabled(flagEdit && strName != null);
        btnOpen.setEnabled(flagEdit);
        boolean flagRun = supervisor != null && strName != null && !flagBusy;
        String strState = strName == null ? null : mapState.get(strName);
        btnStart.setEnabled(flagRun && STR_STATE_STOPPED.equals(strState));
        btnStop.setEnabled(flagRun && strState != null && !STR_STATE_STOPPED.equals(strState));
        btnRestart.setEnabled(flagRun && strState != null
                && !STR_STATE_STOPPED.equals(strState));
    }


    /** Asks every app how it is, off the event thread. */
    private void poll() {
        AppSupervisor supervisorHere = supervisor;
        if (supervisorHere == null || !flagPollBusy.compareAndSet(false, true))
            return;
        int cntSaidHere = cntSaid;
        Thread thread = new Thread(() -> {
            Map<String, String> mapNew = new HashMap<>();
            try {
                for (JarApp app : supervisorHere.lstApp()) {
                    mapNew.put(app.name(), !app.isRunning() ? STR_STATE_STOPPED
                            : app.isHealthy() ? STR_STATE_UP : STR_STATE_STARTING);
                }
            }
            finally {
                flagPollBusy.set(false);
            }
            SwingUtilities.invokeLater(() -> {
                if (supervisor == supervisorHere && cntSaid == cntSaidHere)
                    statesNew(mapNew);
            });
        }, "raposza-apps-poll");
        thread.setDaemon(true);
        thread.start();
    }


    private void statesNew(Map<String, String> mapNew) {
        mapState = mapNew;
        for (int idxRow = 0; idxRow < model.getRowCount(); idxRow++) {
            String strState = mapNew.get(model.getValueAt(idxRow, IDX_COL_NAME));
            if (strState != null && !strState.equals(model.getValueAt(idxRow, IDX_COL_STATE)))
                model.setValueAt(strState, idxRow, IDX_COL_STATE);
        }
        applyButtons();
    }


    private void runRequested(String strVerb) {
        AppSupervisor supervisorHere = supervisor;
        String strName = strSelected();
        if (supervisorHere == null || strName == null || flagBusy)
            return;
        this.flagBusy = true;
        applyButtons();
        Thread thread = new Thread(() -> {
            try {
                JarApp app = supervisorHere.app(strName);
                if (STR_VERB_START.equals(strVerb))
                    app.startAndAwait(TIMEOUT_READY);
                else if (STR_VERB_STOP.equals(strVerb))
                    app.stop(TIMEOUT_STOP);
                else
                    supervisorHere.restart(strName, TIMEOUT_STOP, TIMEOUT_READY);
                notice("App server " + strName + ": " + strVerb + " done");
            }
            catch (RuntimeException ex) {
                String strMessage = String.valueOf(ex.getMessage());
                output(strName, strMessage);
                notice("App server " + strName + ": " + strVerb + " failed - "
                        + LaunchText.strFirstLine(strMessage));
            }
            finally {
                SwingUtilities.invokeLater(() -> {
                    this.flagBusy = false;
                    applyButtons();
                    poll();
                });
            }
        }, "raposza-app-" + strVerb);
        thread.setDaemon(true);
        thread.start();
    }


    private void editRequested(boolean flagNew) {
        if (!isSettled())
            return;
        SetupDoc docHere = doc;
        Path fileHere = fileDoc;
        String strNameWas = flagNew ? null : strSelected();
        if (docHere == null || fileHere == null || (!flagNew && strNameWas == null))
            return;

        String strUnitWas = null;
        SetupDoc.AppEntry entryWas = null;
        List<String> lstUnit = new ArrayList<>();
        lstUnit.add(null);
        lstUnit.addAll(docHere.lstUnit());
        for (String strUnit : lstUnit) {
            for (SetupDoc.AppEntry app : docHere.lstApp(strUnit)) {
                if (app.strName().equals(strNameWas)) {
                    strUnitWas = strUnit;
                    entryWas = app;
                }
            }
        }

        JTextField fldName = new JTextField(entryWas == null ? "" : entryWas.strName(), 30);
        JComboBox<String> cmbUnit = new JComboBox<>();
        for (String strUnit : docHere.lstUnit()) {
            cmbUnit.addItem(strUnit);
        }
        cmbUnit.addItem(STR_STANDALONE);
        if (entryWas != null)
            cmbUnit.setSelectedItem(strUnitWas == null ? STR_STANDALONE : strUnitWas);
        JTextField fldJar = new JTextField(entryWas == null ? "" : entryWas.strJar(), 30);
        JButton btnBrowse = new JButton("Browse...");
        btnBrowse.addActionListener(evt -> browseJar(fldJar, fileHere));
        JTextField fldHealth = new JTextField(entryWas == null ? STR_HEALTH_DEFAULT
                : entryWas.strHealth(), 30);
        JTextField fldUser = new JTextField(entryWas == null || entryWas.strUser() == null ? ""
                : entryWas.strUser(), 30);
        JTextField fldLinks = new JTextField(entryWas == null ? ""
                : String.join(", ", entryWas.lstLink()), 30);
        JTextArea areaSettings = new JTextArea(entryWas == null ? ""
                : strLinesOf(entryWas.mapSetting()), 4, 30);
        JTextArea areaSecrets = new JTextArea(entryWas == null ? ""
                : strLinesOf(entryWas.mapSecret()), 3, 30);

        JPanel pnlJar = new JPanel(new BorderLayout(GuiTheme.scale(6), 0));
        pnlJar.add(fldJar, BorderLayout.CENTER);
        pnlJar.add(btnBrowse, BorderLayout.EAST);

        JPanel pnlForm = new JPanel();
        pnlForm.setLayout(new BoxLayout(pnlForm, BoxLayout.Y_AXIS));
        addRow(pnlForm, "Name", fldName);
        addRow(pnlForm, "Unit", cmbUnit);
        addRow(pnlForm, "Jar - a path relative to the description file, or group:artifact:version",
                pnlJar);
        addRow(pnlForm, "Health path", fldHealth);
        addRow(pnlForm, "User of the unit the app server acts as - blank for the unit's first",
                fldUser);
        addRow(pnlForm, "Links - the apps it calls, separated by commas", fldLinks);
        addRow(pnlForm, "Settings - key=value, one a line", new JScrollPane(areaSettings));
        addRow(pnlForm, "Secrets - property=reference, one a line", new JScrollPane(areaSecrets));

        while (true) {
            int nAnswer = JOptionPane.showConfirmDialog(this, pnlForm,
                    flagNew ? "Add an app" : "Edit " + strNameWas, JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);
            if (nAnswer != JOptionPane.OK_OPTION)
                return;
            try {
                Object objUnit = cmbUnit.getSelectedItem();
                String strUnit = objUnit == null || STR_STANDALONE.equals(objUnit) ? null
                        : String.valueOf(objUnit);
                String strUser = strUnit == null || fldUser.getText().isBlank() ? null
                        : fldUser.getText().trim();
                SetupDoc.AppEntry entry = new SetupDoc.AppEntry(fldName.getText().trim(),
                        fldJar.getText().trim(), fldHealth.getText().trim(), strUser,
                        lstOfNames(fldLinks.getText()), mapOfLines(areaSettings.getText()),
                        mapOfLines(areaSecrets.getText()));
                SetupDoc docTry = docHere.copy();
                if (strNameWas != null && !strNameWas.equals(entry.strName()))
                    docTry.removeApp(strNameWas);
                // THE APP'S USER IS A USER OF ITS UNIT - the format; one the
                // unit does not have yet is stated with the app.
                if (strUnit != null && strUser != null)
                    docTry.addUser(strUnit, strUser);
                docTry.putApp(strUnit, entry);
                // AN EDIT MADE WHILE THIS WAS OPEN: what stands here was made
                // from the file before it, so it is not written.
                if (isFileChanged())
                    throw new IllegalStateException(fileHere + "\nwas changed outside this window"
                            + " while this was open.\nCancel, and make the change again.");
                docTry.write(fileHere);
                useDoc(docTry, fileHere);
                return;
            }
            catch (IOException | RuntimeException ex) {
                Modals.warn(this, String.valueOf(ex.getMessage()));
            }
        }
    }


    private static void addRow(JPanel pnlForm, String strLabel, JComponent comp) {
        JLabel lbl = new JLabel(strLabel);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        comp.setAlignmentX(Component.LEFT_ALIGNMENT);
        pnlForm.add(lbl);
        pnlForm.add(comp);
        pnlForm.add(Box.createVerticalStrut(GuiTheme.scale(8)));
    }


    private void browseJar(JTextField fldJar, Path fileHere) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Runnable jar", "jar"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
            return;
        Path fileJar = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        try {
            fldJar.setText(dirOf(fileHere).relativize(fileJar).toString().replace('\\', '/'));
        }
        catch (IllegalArgumentException ex) {
            Modals.warn(this, fileJar + " cannot be reached from " + dirOf(fileHere));
        }
    }


    private void removeRequested() {
        if (!isSettled())
            return;
        SetupDoc docHere = doc;
        Path fileHere = fileDoc;
        String strName = strSelected();
        if (docHere == null || fileHere == null || strName == null)
            return;
        if (!Modals.isConfirmed(this, "Remove the app " + strName + " from the description?",
                "Remove", JOptionPane.QUESTION_MESSAGE))
            return;
        try {
            SetupDoc docTry = docHere.copy();
            docTry.removeApp(strName);
            docTry.write(fileHere);
            useDoc(docTry, fileHere);
        }
        catch (IOException | RuntimeException ex) {
            Modals.warn(this, String.valueOf(ex.getMessage()));
        }
    }


    private void openRequested() {
        JFileChooser chooser = chooserOfDescription();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
            return;
        Path file = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        try {
            SetupDoc docNew = SetupDoc.read(file);
            Function<SetupDoc, String> checkHere = checkOpen;
            String strWhyNot = checkHere == null ? null : checkHere.apply(docNew);
            if (strWhyNot != null) {
                Modals.warn(this, file.getFileName() + " is not opened - " + strWhyNot
                        + ".\nStart the Sandbox again and choose "
                        + TopologyDialog.STR_OPEN + " to run it with its own.");
                return;
            }
            useDoc(docNew, file);
            Consumer<Path> sinkHere = sinkOpened;
            if (sinkHere != null)
                sinkHere.accept(file);
        }
        catch (IOException | RuntimeException ex) {
            Modals.warn(this, String.valueOf(ex.getMessage()));
        }
    }


    /** Asks where, and writes a copy of the description there. Event thread. */
    void exportDescription() {
        SetupDoc docHere = doc;
        Path fileHere = fileDoc;
        if (docHere == null || fileHere == null)
            return;
        JFileChooser chooser = chooserOfDescription();
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
            return;
        Path fileTo = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        if (!fileTo.getFileName().toString().endsWith(SetupDoc.STR_SUFFIX))
            fileTo = fileTo.resolveSibling(fileTo.getFileName() + SetupDoc.STR_SUFFIX);
        try {
            docHere.rebased(dirOf(fileHere), dirOf(fileTo)).write(fileTo);
            // ONTO ITSELF is this window's own write.
            if (fileTo.equals(fileHere.toAbsolutePath().normalize()))
                stampNow();
            notice("Description exported to " + fileTo);
        }
        catch (IOException | RuntimeException ex) {
            Modals.warn(this, String.valueOf(ex.getMessage()));
        }
    }


    private JFileChooser chooserOfDescription() {
        return chooserOfDescription(fileDoc);
    }


    /**
     * @param fileHere a description file whose directory the chooser opens
     *        in, or null for the default one
     * @return a chooser for description files
     */
    static JFileChooser chooserOfDescription(Path fileHere) {
        JFileChooser chooser = fileHere == null ? new JFileChooser()
                : new JFileChooser(dirOf(fileHere).toFile());
        // NOT FileNameExtensionFilter: it compares what follows the last dot,
        // so it would list every .json there is.
        chooser.setFileFilter(new FileFilter() {

            @Override
            public boolean accept(File file) {
                return file.isDirectory() || isDescription(file.getName());
            }


            @Override
            public String getDescription() {
                return "Description file (*" + SetupDoc.STR_SUFFIX + ")";
            }
        });
        return chooser;
    }


    /**
     * @param strName a file's name
     * @return whether it is a description file's
     */
    static boolean isDescription(String strName) {
        return strName.endsWith(SetupDoc.STR_SUFFIX);
    }


    private static Path dirOf(Path file) {
        Path fileAbs = file.toAbsolutePath().normalize();
        Path dirParent = fileAbs.getParent();
        return dirParent == null ? fileAbs : dirParent;
    }


    private void notice(String strLine) {
        Consumer<String> sinkHere = sinkNotice;
        if (sinkHere != null)
            sinkHere.accept(strLine);
    }
}
