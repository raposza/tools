// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import com.raposza.labnet.LocalNetUi;
import com.raposza.labnet.SetupArtifacts;
import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupLedger;
import com.raposza.labnet.SetupPorts;
import com.raposza.labnet.SetupSecrets;
import com.raposza.labnet.WebLogin;
import com.raposza.runtime.process.AppSpec;
import com.raposza.runtime.process.AppSupervisor;
import com.raposza.sandbox.app.AppFronts;
import com.raposza.sandbox.app.AppWiring;
import com.raposza.sandbox.app.LabNetLogin;
import com.raposza.sandbox.app.MintRegistration;
import com.raposza.sandbox.app.SandboxService;
import com.raposza.sandbox.app.SetupDoc;
import com.raposza.sandbox.app.UnitDars;
import com.raposza.settings.RaposzaSettings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

/**
 * The life of the app servers beside a window's stack: which description
 * file the Apps tab edits, the start once the stack is up, and the stop
 * before the stack goes.
 *
 * WRITTEN AT START - his word of 2026-12-16: nothing runs until Start, so
 * the description is written when the stack is up and the apps are started
 * from what raposza-labnet read back. A description LabNet refuses starts no
 * app, and the stack stays up.
 *
 * ON THE RUNTIME SUPERVISOR - phase 4 of the app platform plan: the apps are
 * raposza-runtime's `AppSupervisor`, in the order their links ask for, each
 * started when the ones before it answer on their health URLs.
 *
 * WHERE THE FILE IS. `<Raposza home>/setups/<setup>/<setup>.labnet.json`
 * until Open names another, or the topology window did, which is then
 * remembered in `<Raposza home>/setups/<setup>.current`. A jar is a path
 * relative to the file or a Maven coordinate, so a file that is opened is
 * edited where it is.
 *
 * A FILE IS FOR THE PARTICIPANTS IT NAMES. One whose units this window does
 * not run is not used and not changed - {@link SetupDoc#strMisfitOf} - be it
 * the remembered one, the window's own or one Open is pointed at. The own
 * file of a window on other participants is `<setup>-2.labnet.json` and so
 * on, {@link #fileOwnOf}.
 *
 * WHAT THE APPS FIND WHEN THEY START - `description-format-v2.md` section 8,
 * as raposza-labnet's `SetupRunner` does it: each unit's DARs on its
 * participant - {@link UnitDars} - then its users, and per app server a
 * ledger user named as the app on the
 * party of `apps[].user` and a confidential client named as the app at the
 * window's own provider, its secret made for the start. Without a provider
 * of the window's own - an external one, or a stack that checks no token -
 * the DARs are uploaded without a token, no user and no client is made, and
 * nothing of `raposza.unit.oidc.*` is wired.
 *
 * THE WEB FRONTS LAST, AND GONE FIRST - {@link AppFronts}: a page is served
 * once the apps it calls answer, and not while they stop. An entry point
 * that cannot be served is said in the log and takes no app down.
 *
 * WHICH FILE IT WAS is said - his word of 2026-12-20, after a start from an
 * earlier file of the same name in another directory: {@link #strLineStart}
 * before the stack starts, a second line when Start wrote other bytes.
 *
 * AN EDIT MADE OUTSIDE THE WINDOW IS NOT WRITTEN OVER - tools-84. It is asked
 * about before Start, a pack and an edit on the tab, {@link #isFileSettled}.
 * One made while the stack comes up is taken as it is: {@link #start} reads
 * the file again.
 *
 * WHAT THE LIGHTS AppSrv AND Web SHOW is answered here, {@link #healthApps}
 * and {@link #healthFronts}: expected from Start on, starting until the start
 * has ended, and after that what each app answers on its health path.
 *
 * Author Claude/bentzn
 */
final class AppsControl {

    /** The description of a LabNet window. */
    static final String STR_SETUP_LABNET = "sandbox-labnet";

    /** The description of a plain Sandbox window. */
    static final String STR_SETUP_SANDBOX = "sandbox";

    /** The one unit of a plain Sandbox: its participant. */
    static final String STR_UNIT_SANDBOX = "participant";

    /** Under the Raposza home. */
    static final String STR_DIR = "setups";

    static final String STR_SUFFIX_POINTER = ".current";

    private static final Duration TIMEOUT_READY = Duration.ofMinutes(3);

    private static final Duration TIMEOUT_STOP = Duration.ofSeconds(20);

    private final AppsPane pane;

    private final Consumer<String> sinkNotice;

    private List<SetupDoc.UnitSeed> lstSeed = List.of();

    private Path filePointer;

    private volatile Runnable runDarsUploaded;

    private volatile Runnable runFrontsChanged;

    private volatile Consumer<String> sinkAccess;

    /** What {@link #tailFronts} follows. */
    private volatile Path fileLogFronts;

    private final LogTail tailFronts = new LogTail(() -> fileLogFronts, this::access);

    /** Guarded by this. Set while they are served. */
    private AppFronts fronts;

    /** Guarded by this. */
    private AppSupervisor supervisor;

    /** Guarded by this. */
    private Thread threadHook;

    /** Guarded by this. Counts stops, so a start can tell one arrived. */
    private int cntStop;

    /** Event thread, as every field below. */
    private Phase phase = Phase.IDLE;

    /** Counts starts and what ended them, so an old start's end is ignored. */
    private int cntStart;

    private int cntApp;

    private boolean flagFronts;

    private boolean flagFailed;

    private Runnable runSettled;

    /** What {@link #strLineStart} said, or null when it had nothing to say. */
    private String strLineSaid;


    /** How far the apps and the fronts of a description are. */
    private enum Phase {
        /** No stack is started or running. */
        IDLE,
        /** The stack is coming up; they are next. */
        EXPECTED,
        /** They are being started. */
        STARTING,
        /** That start has ended, well or not. */
        STARTED
    }


    /**
     * What a stack that is up says of itself.
     *
     * @param strSplice THE Splice version it runs, or null for none
     * @param mapUnit a unit's name to what is known of it
     * @param dirRun the stack's run directory
     * @param nPortFirst the node block's first port
     * @param nPortUiFirst the web UI block's first port
     * @param identity the window's own provider, or null for none
     */
    record Facts(String strSplice, Map<String, AppWiring.UnitFacts> mapUnit, Path dirRun,
            int nPortFirst, int nPortUiFirst, Identity identity) {
    }


    /**
     * The window's own identity provider.
     *
     * @param strUrlProvider its base url, which is its issuer
     * @param strAudience what the participants demand of a token
     * @param tokenAdmin mints a participant admin's token, or answers null
     *        when the provider does not; called off the event thread
     */
    record Identity(String strUrlProvider, String strAudience, Supplier<String> tokenAdmin) {
    }


    /**
     * @param paneNew the Apps tab
     * @param sinkNoticeNew told what the main log should say; called from
     *        any thread
     */
    AppsControl(AppsPane paneNew, Consumer<String> sinkNoticeNew) {
        this.pane = paneNew;
        this.sinkNotice = sinkNoticeNew;
        paneNew.useNoticeSink(sinkNoticeNew);
        paneNew.useOpenCheck(doc -> doc.strMisfitOf(lstSeed));
        paneNew.useOpenedSink(this::opened);
        paneNew.useSettledCheck(this::isFileSettled);
    }


    /**
     * @param runNew run on the event thread once a start has put the
     *        description's DARs on the participants
     */
    void useDarsSink(Runnable runNew) {
        this.runDarsUploaded = runNew;
    }


    /**
     * @param runNew run on the event thread when the web fronts came up or
     *        went
     * @param sinkAccessNew told one line of the entry point's log per
     *        request, from a thread of its own
     */
    void useFrontsSink(Runnable runNew, Consumer<String> sinkAccessNew) {
        this.runFrontsChanged = runNew;
        this.sinkAccess = sinkAccessNew;
    }


    /**
     * @param runNew run on the event thread when a start of the app servers
     *        has ended, after everything it had to say
     */
    void useSettledSink(Runnable runNew) {
        this.runSettled = runNew;
    }


    /**
     * BEFORE THE WINDOW WRITES THE FILE. One that another hand changed since
     * the window had it is asked about: read it again, write over it, or do
     * nothing. Event thread.
     *
     * @return whether what the window holds may be written and used now
     */
    boolean isFileSettled() {
        if (!pane.isFileChanged())
            return true;
        Path file = pane.fileDoc();
        Object[] arrOption = {"Read it again", "Overwrite it", "Cancel"};
        int idxOption = Modals.idxOption(pane, file + "\nwas changed outside this window.\n\n"
                + "Overwrite it writes what the Apps tab shows, and the change is lost.",
                arrOption, arrOption[0]);
        if (idxOption == 0)
            return isReadAgain(file);
        if (idxOption != 1)
            return false;
        pane.stampNow();
        return true;
    }


    /**
     * @param file the description's file, changed by another hand
     * @return whether the window took it; why not has been said
     */
    private boolean isReadAgain(Path file) {
        List<String> lstWhy = new ArrayList<>();
        SetupDoc doc = docFitting(file, lstSeed, true, lstWhy::add);
        if (doc == null) {
            Modals.warn(pane, String.join("\n", lstWhy));
            return false;
        }
        doc.addUnits(lstSeed);
        pane.useDoc(doc, file);
        return true;
    }


    /**
     * The file to name to who starts this window. A window always has one, and
     * its own that states nothing but the participants is no news. Event
     * thread.
     *
     * @return the description's file, or null when there is nothing to name
     */
    Path fileNamed() {
        SetupDoc doc = pane.doc();
        Path file = pane.fileDoc();
        if (doc == null || file == null)
            return null;
        return isNamed(doc, file, dirSetups()) ? file : null;
    }


    /**
     * @param doc a description
     * @param file its file
     * @param dirSetups where the windows keep their own
     * @return whether a start names it: it is not a window's own, or it states
     *         an app, a web front or a DAR
     */
    static boolean isNamed(SetupDoc doc, Path file, Path dirSetups) {
        return doc.isAnyStated() || !file.toAbsolutePath().normalize()
                .startsWith(dirSetups.toAbsolutePath().normalize());
    }


    /**
     * BEFORE THE STACK STARTS, of the bytes that are there then: the file is
     * written once the stack is up, and {@link #start} says so when that
     * changed them. Event thread.
     *
     * @return the line that names the file of this start, or null when there is
     *         nothing to name
     */
    String strLineStart() {
        Path file = fileNamed();
        strLineSaid = file == null ? null : strLineOf(file);
        return strLineSaid;
    }


    /**
     * @param file a description file
     * @return its full path and the sha256 of its bytes, for the main log
     */
    static String strLineOf(Path file) {
        Path fileAbs = file.toAbsolutePath().normalize();
        if (!Files.isRegularFile(fileAbs))
            return "Description file " + fileAbs + ", not written yet";
        try {
            return "Description file " + fileAbs + ", sha256 " + FileStamp.strSha256(fileAbs);
        }
        catch (IOException ex) {
            return "Description file " + fileAbs + ", not read: " + ex.getMessage();
        }
    }


    /** A stack is being started, and the description's apps come after it. Event thread. */
    void expect() {
        SetupDoc doc = pane.doc();
        cntStart++;
        cntApp = doc == null ? 0 : doc.cntApp();
        flagFronts = doc != null && doc.isFrontAny();
        flagFailed = false;
        phase = Phase.EXPECTED;
        if (flagFronts)
            addUsers(doc.lstHostWeb());
    }


    /**
     * BEFORE THE STACK STARTS: LabNet reads the login's file while it comes
     * up, and a participant's pages take the user of a web front that is
     * named as the participant.
     *
     * @param lstHost the description's web hosts
     */
    private void addUsers(List<String> lstHost) {
        try {
            List<String> lstAdded = LabNetLogin.addUsers(WebLogin.fileHome(), lstHost,
                    this::notice);
            if (!lstAdded.isEmpty())
                notice("New login users for the web fronts: " + String.join(", ", lstAdded));
        }
        catch (IOException | RuntimeException ex) {
            // NO REASON NOT TO START: a front without a user of its own asks
            // for the login's.
            notice("The web fronts got no login users of their own - "
                    + LaunchText.strFirstLine(String.valueOf(ex.getMessage())));
        }
    }


    /** The stack is going or did not come up. Event thread. */
    void forget() {
        cntStart++;
        flagFailed = false;
        phase = Phase.IDLE;
    }


    /**
     * Event thread.
     *
     * @return whether a start of the app servers is under way
     */
    boolean isStarting() {
        return phase == Phase.STARTING;
    }


    /**
     * Event thread.
     *
     * @return whether the last start of the app servers did not bring up what
     *         the description has; the main log says why
     */
    boolean isFailed() {
        return flagFailed;
    }


    /**
     * Event thread.
     *
     * @return what the light AppSrv shows
     */
    SandboxService.Health healthApps() {
        if (phase == Phase.IDLE || cntApp == 0)
            return SandboxService.Health.OFF;
        if (phase == Phase.EXPECTED)
            return SandboxService.Health.PENDING;
        int cntRunning = 0;
        int cntUp = 0;
        for (String strState : pane.mapStateNow().values()) {
            if (!AppsPane.STR_STATE_STOPPED.equals(strState))
                cntRunning++;
            if (AppsPane.STR_STATE_UP.equals(strState))
                cntUp++;
        }
        return LampBar.healthServers(phase == Phase.STARTING, cntApp, cntRunning, cntUp);
    }


    /**
     * Event thread.
     *
     * @return what the light Web shows
     */
    SandboxService.Health healthFronts() {
        if (phase == Phase.IDLE || !flagFronts)
            return SandboxService.Health.OFF;
        if (phase == Phase.EXPECTED)
            return SandboxService.Health.PENDING;
        Map<String, String> mapState = pane.mapStateNow();
        boolean flagServing;
        synchronized (this) {
            flagServing = fronts != null && fronts.isServing(
                    strApp -> AppsPane.STR_STATE_UP.equals(mapState.get(strApp)));
        }
        // AN APP THAT IS RESTARTED is on its way, and so is the page in front
        // of it.
        return LampBar.healthFronts(flagServing, phase == Phase.STARTING
                || healthApps() == SandboxService.Health.STARTING);
    }


    /**
     * @return the pages of the web fronts that are served now
     */
    synchronized List<LocalNetUi.Page> lstPageFronts() {
        return fronts == null ? List.of() : fronts.lstPage();
    }


    /**
     * Gives the tab its description. Event thread, once.
     *
     * @param strSetup the description's name
     * @param lstSeedNew the units this window runs
     * @param fileChosen the description this window was opened from, or null
     *        for none: then the remembered one, or the window's own
     */
    void open(String strSetup, List<SetupDoc.UnitSeed> lstSeedNew, Path fileChosen) {
        this.lstSeed = List.copyOf(lstSeedNew);
        this.filePointer = filePointerOf(strSetup);

        Path file = fileChosen != null ? fileChosen : filePointed(strSetup);
        SetupDoc doc = file == null ? null
                : docFitting(file, lstSeed, fileChosen != null, this::notice);
        if (doc != null && fileChosen != null)
            remember(file);
        if (doc == null) {
            file = fileOwnOf(dirSetups(), strSetup,
                    fileOwn -> docFitting(fileOwn, lstSeed, false, this::notice) != null);
            doc = Files.isRegularFile(file) ? docRead(file, this::notice) : null;
        }
        if (doc == null)
            doc = SetupDoc.ofNew(strSetup, SetupDoc.STR_SPLICE_UNKNOWN);
        doc.addUnits(lstSeed);
        pane.useDoc(doc, file);
    }


    /**
     * Writes the description and starts its apps. Event thread; the start
     * itself runs on a thread of its own.
     *
     * @param facts what the stack that is up says of itself, or null when
     *        it does not say enough
     */
    void start(Facts facts) {
        SetupDoc doc = pane.doc();
        Path file = pane.fileDoc();
        int nStart = ++cntStart;
        phase = Phase.STARTED;
        flagFailed = false;
        if (doc == null || file == null)
            return;
        if (facts == null) {
            flagFailed = true;
            notice("App servers not started - the stack does not report its ports");
            return;
        }
        if (pane.isFileChanged()) {
            doc = docFitting(file, lstSeed, true, this::notice);
            if (doc == null) {
                flagFailed = true;
                notice("App servers not started - the description file was changed while the"
                        + " stack came up");
                return;
            }
            notice("The description file was changed while the stack came up; it is used as"
                    + " it is now");
            doc.addUnits(lstSeed);
            pane.useDoc(doc, file);
            if (doc.isFrontAny())
                addUsers(doc.lstHostWeb());
        }
        SetupDescription setup;
        try {
            if (facts.strSplice() != null) {
                if (SetupDoc.STR_SPLICE_UNKNOWN.equals(doc.strSplice()))
                    doc.useSplice(facts.strSplice());
                else if (!facts.strSplice().equals(doc.strSplice()))
                    notice("The description states Splice " + doc.strSplice()
                            + ", this window runs " + facts.strSplice());
            }
            setup = pane.writeDoc();
        }
        catch (IOException | RuntimeException ex) {
            flagFailed = true;
            notice("App servers not started - " + LaunchText.strFirstLine(
                    String.valueOf(ex.getMessage())));
            return;
        }
        String strLineNow = strLineOf(file);
        if (strLineSaid != null && !strLineSaid.equals(strLineNow))
            notice("Written by this start: " + strLineNow);
        pane.refresh();
        cntApp = setup.lstStandalone().size();
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            cntApp += unit.lstApp().size();
        }
        flagFronts = AppFronts.isAny(setup);
        if (cntApp == 0 && !flagFronts && !UnitDars.isAny(setup))
            return;

        phase = Phase.STARTING;
        int cntStopAtEntry;
        synchronized (this) {
            cntStopAtEntry = cntStop;
        }
        Thread thread = new Thread(() -> {
            boolean flagUp = startOffEdt(setup, facts, cntStopAtEntry);
            // BEHIND THE START'S OWN LINES: each notice is queued to the event
            // thread before this is.
            SwingUtilities.invokeLater(() -> settled(nStart, flagUp));
        }, "raposza-apps-start");
        thread.setDaemon(true);
        thread.start();
    }


    /**
     * A start has ended. Event thread.
     *
     * @param nStart which one; an earlier one than the last is ignored
     * @param flagUp whether every app answered and the fronts are served
     */
    private void settled(int nStart, boolean flagUp) {
        if (nStart != cntStart)
            return;
        phase = Phase.STARTED;
        flagFailed = !flagUp;
        if (flagUp)
            pane.allUp();
        if (runSettled != null)
            runSettled.run();
    }


    /**
     * Stops every app. Any thread; blocks until they are gone.
     */
    void stop() {
        AppSupervisor supervisorHere;
        Thread threadHookHere;
        AppFronts frontsHere;
        synchronized (this) {
            cntStop++;
            supervisorHere = supervisor;
            threadHookHere = threadHook;
            frontsHere = fronts;
            supervisor = null;
            threadHook = null;
            fronts = null;
        }
        if (frontsHere != null) {
            frontsHere.stop();
            tailFronts.stop();
            frontsChanged();
        }
        if (supervisorHere == null)
            return;
        supervisorHere.stopAll(TIMEOUT_STOP);
        if (threadHookHere != null) {
            try {
                Runtime.getRuntime().removeShutdownHook(threadHookHere);
            }
            catch (IllegalStateException ex) {
                // The JVM is going down, and the hook is what is running.
            }
        }
        SwingUtilities.invokeLater(pane::stopped);
    }


    /**
     * @return whether every app answered and the fronts are served; what did
     *         not come up has been said
     */
    private boolean startOffEdt(SetupDescription setup, Facts facts, int cntStopAtEntry) {
        try {
            // EVERY COORDINATE BEFORE ANYTHING ELSE - the format's section 7.
            for (String strLine : SetupArtifacts.lstFetch(setup)) {
                if (!isKept(strLine))
                    notice(strLine);
            }
            SetupPorts ports = SetupPorts.of(setup, facts.nPortFirst(), facts.nPortUiFirst());
            // BUILT BEFORE THE LEDGERS ARE TOUCHED, served after the apps: a
            // front that cannot be served as the file states it ends the start
            // here.
            AppFronts frontsNew = AppFronts.of(setup, ports, facts.dirRun(),
                    AppFronts.isAny(setup) ? loginOfHome() : null);
            String strToken = strTokenAdmin(facts.identity());
            uploadDars(setup, facts, strToken);
            List<AppSpec> lstSpec = AppWiring.lstSpec(setup, ports.mapPortApp(), facts.mapUnit(),
                    identityPrepared(setup, facts, ports.nPortEntry(), strToken), facts.dirRun(),
                    SetupSecrets.file(setup.strName()));
            for (AppSpec spec : lstSpec) {
                if (!Files.isRegularFile(spec.fileJar()))
                    throw new IllegalArgumentException(spec.strName() + ": no jar at "
                            + spec.fileJar());
            }
            // DARS AND PAGES AND NO APP is a description too.
            if (lstSpec.isEmpty())
                return isFrontsStarted(frontsNew, cntStopAtEntry);
            AppSupervisor supervisorNew = new AppSupervisor(lstSpec);
            pane.forgetOutput();
            // TO THE CONSOLE TOO, as the window's milestones are: what an app
            // said is then read where the rest of the run is.
            supervisorNew.addOutputListener((strName, strLine) -> {
                pane.output(strName, strLine);
                LogTee.terminal("App " + strName + ": " + strLine);
            });
            Thread threadHookNew = new Thread(() -> supervisorNew.stopAll(TIMEOUT_STOP),
                    "raposza-apps-shutdown");
            synchronized (this) {
                if (cntStop != cntStopAtEntry)
                    return false;
                supervisor = supervisorNew;
                threadHook = threadHookNew;
                // A KILL THAT NEVER REACHES THE WINDOW must not leave the
                // apps holding their ports - as the stack's own hook.
                Runtime.getRuntime().addShutdownHook(threadHookNew);
            }
            SwingUtilities.invokeLater(() -> pane.running(supervisorNew, ports.mapPortApp()));
            notice("Starting " + lstSpec.size() + " app server(s)");
            supervisorNew.startAll(TIMEOUT_READY);
            notice("App servers up");
            return isFrontsStarted(frontsNew, cntStopAtEntry);
        }
        catch (RuntimeException ex) {
            // ONE LINE IN THE MAIN LOG, the whole of it on the console: the
            // message carries the end of the app's output.
            String strMessage = String.valueOf(ex.getMessage());
            notice("App servers not started - " + LaunchText.strFirstLine(strMessage)
                    + " - see the Apps tab");
            for (String strLine : strMessage.split("\\R")) {
                LogTee.terminal("Apps: " + strLine);
            }
            return false;
        }
    }


    /**
     * @param frontsNew the description's web fronts, or null for none
     * @param cntStopAtEntry the stops counted when this start began: after
     *        another one nothing is served
     * @return whether the fronts are served, which no front at all is too
     */
    private boolean isFrontsStarted(AppFronts frontsNew, int cntStopAtEntry) {
        if (frontsNew == null)
            return true;
        for (String strRoot : frontsNew.lstRootMissing()) {
            notice("No web pages at " + strRoot);
        }
        try {
            synchronized (this) {
                if (cntStop != cntStopAtEntry)
                    return false;
                frontsNew.start();
                fronts = frontsNew;
                fileLogFronts = frontsNew.fileLog();
                tailFronts.start();
            }
        }
        catch (RuntimeException ex) {
            notice("The web fronts are not served - " + LaunchText.strFirstLine(
                    String.valueOf(ex.getMessage())));
            return false;
        }
        // NO ADDRESSES HERE: the status list has them, each to be copied.
        notice("Web fronts up");
        // WHERE THE LOGIN IS, never the password itself.
        notice("They ask for LabNet's login: each front's user is on the Web tab, the"
                + " password in " + frontsNew.login().fileSource());
        frontsChanged();
        return true;
    }


    /**
     * THE SAME FILE LabNet's own pages read in this window, where
     * `LocalNetRunner` is given no login: one file on this machine, on both
     * topologies. One without a password gets one.
     *
     * @return LabNet's login
     * @throws IllegalStateException when the file cannot be read or written
     */
    private WebLogin loginOfHome() {
        try {
            return WebLogin.ofHome(this::notice);
        }
        catch (IOException ex) {
            throw new IllegalStateException("LabNet's login could not be read or written: "
                    + ex.getMessage(), ex);
        }
    }


    /**
     * @param strLine a line of {@link SetupArtifacts#lstFetch}
     * @return whether it says that a file was there already, which is no news
     *         at a start; a fetched or unpacked one is
     */
    static boolean isKept(String strLine) {
        return strLine.strip().startsWith("kept ");
    }


    private void frontsChanged() {
        Runnable runHere = runFrontsChanged;
        if (runHere != null)
            SwingUtilities.invokeLater(runHere);
    }


    private void access(String strLine) {
        Consumer<String> sinkHere = sinkAccess;
        if (sinkHere != null)
            sinkHere.accept(strLine);
    }


    /**
     * @param identity the window's own provider, or null for none
     * @return a participant admin's token for this start, or null without a
     *         provider
     * @throws IllegalStateException when the provider mints none
     */
    private static String strTokenAdmin(Identity identity) {
        if (identity == null)
            return null;
        String strToken = identity.tokenAdmin().get();
        if (strToken == null)
            throw new IllegalStateException("the identity provider minted no admin token");
        return strToken;
    }


    /**
     * @param setup the description
     * @param facts what the stack says of itself
     * @param strToken a participant admin's token, or null
     * @throws IllegalStateException when a participant refuses a DAR, naming
     *         both
     */
    private void uploadDars(SetupDescription setup, Facts facts, String strToken) {
        if (!UnitDars.isAny(setup))
            return;
        try {
            UnitDars.upload(setup, facts.mapUnit(), strToken);
        }
        catch (IOException ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while uploading DARs", ex);
        }
        Runnable runHere = runDarsUploaded;
        if (runHere != null)
            SwingUtilities.invokeLater(runHere);
    }


    /**
     * The users and clients the apps find when they start - the class
     * comment. A second start changes nothing on the ledger: a user that
     * exists is left as it is.
     *
     * @param setup the description
     * @param facts what the stack says of itself
     * @param nPortEntry the port the description's fronts are served on
     * @param strToken a participant admin's token
     * @return what the app servers are wired with, or null without a
     *         provider of the window's own
     * @throws IllegalStateException when the provider or a participant
     *         refuses, naming what was asked
     */
    private AppWiring.IdentityFacts identityPrepared(SetupDescription setup, Facts facts,
            int nPortEntry, String strToken) {
        Identity identity = facts.identity();
        if (identity == null)
            return null;
        Map<String, String> mapSecret = new LinkedHashMap<>();
        Map<String, String> mapUrlCallback = new LinkedHashMap<>();
        try {
            for (SetupDescription.Unit unit : setup.lstUnit()) {
                if (unit.lstApp().isEmpty())
                    continue;
                AppWiring.UnitFacts factsUnit = facts.mapUnit().get(unit.strName());
                // A UNIT THIS WINDOW DOES NOT RUN is refused by the wiring,
                // with its name.
                if (factsUnit == null || factsUnit.strUrlJson() == null)
                    continue;
                SetupLedger ledger = new SetupLedger(factsUnit.strUrlJson(), strToken);
                for (String strUser : unit.lstUser()) {
                    if (ledger.strCreateUser(strUser) != null)
                        notice("Ledger user " + strUser + " created on " + unit.strName());
                }
                for (SetupDescription.App app : unit.lstApp()) {
                    String strApp = app.strName();
                    if (app.strUser() != null) {
                        String strParty = ledger.strPartyOf(app.strUser());
                        if (strParty == null)
                            throw new IOException("the user " + app.strUser() + " of "
                                    + unit.strName() + " has no party for " + strApp);
                        if (ledger.createUserOn(strApp, strParty))
                            notice("Ledger user " + strApp + " created on the party of "
                                    + app.strUser());
                    }
                    String strSecret = MintRegistration.strSecretNew();
                    notice(MintRegistration.strRegisterApp(identity.strUrlProvider(), strApp,
                            strSecret, AppFronts.lstRedirect(unit, strApp, setup.strDomainWeb(),
                                    nPortEntry)));
                    mapSecret.put(strApp, strSecret);
                    String strUrlCallback = AppFronts.strUrlCallback(unit, strApp,
                            setup.strDomainWeb(), nPortEntry);
                    if (strUrlCallback != null)
                        mapUrlCallback.put(strApp, strUrlCallback);
                }
            }
        }
        catch (IOException ex) {
            throw new IllegalStateException("users and clients: " + ex.getMessage(), ex);
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while preparing users and clients",
                    ex);
        }
        return new AppWiring.IdentityFacts(identity.strUrlProvider(), identity.strAudience(),
                mapSecret, mapUrlCallback);
    }


    /** Open took a file: it gets the units this window runs and is remembered. */
    private void opened(Path file) {
        SetupDoc doc = pane.doc();
        if (doc != null) {
            doc.addUnits(lstSeed);
            pane.refresh();
        }
        remember(file);
    }


    /**
     * @param file the description the next window of this kind starts on
     */
    private void remember(Path file) {
        Path filePointerHere = filePointer;
        if (filePointerHere == null)
            return;
        try {
            Files.createDirectories(filePointerHere.getParent());
            Files.writeString(filePointerHere, file.toString(), StandardCharsets.UTF_8);
        }
        catch (IOException ex) {
            notice("The description file was not remembered - " + ex.getMessage());
        }
    }


    private static Path dirSetups() {
        return RaposzaSettings.current().dirHome().resolve(STR_DIR);
    }


    private static Path filePointerOf(String strSetup) {
        return dirSetups().resolve(strSetup + STR_SUFFIX_POINTER);
    }


    /**
     * The window's own file: the first of `<setup>`, `<setup>-2`, `<setup>-3`
     * and so on that is not there yet or that the window can use. One it
     * cannot use is another set of participants', and it is left as it is.
     *
     * @param dirSetups where the setups are
     * @param strSetup the description's name
     * @param isUsable whether the window can use a file that is there
     * @return the file, which need not exist
     */
    static Path fileOwnOf(Path dirSetups, String strSetup, Predicate<Path> isUsable) {
        Path dirOwn = dirSetups.resolve(strSetup);
        Path file = dirOwn.resolve(strSetup + SetupDoc.STR_SUFFIX);
        int cntFile = 1;
        while (Files.exists(file) && !isUsable.test(file)) {
            cntFile++;
            file = dirOwn.resolve(strSetup + "-" + cntFile + SetupDoc.STR_SUFFIX);
        }
        return file;
    }


    /**
     * @param strSetup the description's name, {@link #STR_SETUP_LABNET} or
     *        {@link #STR_SETUP_SANDBOX}
     * @return the file that was opened last, or null when none is remembered
     *         or it is gone
     */
    static Path filePointed(String strSetup) {
        Path filePointerHere = filePointerOf(strSetup);
        if (!Files.isRegularFile(filePointerHere))
            return null;
        try {
            String strPath = Files.readString(filePointerHere, StandardCharsets.UTF_8).trim();
            if (strPath.isEmpty())
                return null;
            Path file = Path.of(strPath);
            return Files.isRegularFile(file) ? file : null;
        }
        catch (IOException | RuntimeException ex) {
            return null;
        }
    }


    /**
     * A FILE NOBODY ASKED FOR IS LEFT ALONE WITHOUT A WORD: the remembered one
     * and the window's own are tried at every start, and that they belong to
     * other participants is no news to who chose LabNet - his screenshot of
     * 2026-12-18.
     *
     * @param file a description file
     * @param lstSeed the units the window runs
     * @param flagAsked whether a person chose this file for this window: then
     *        it is said that it is for other participants
     * @param sink told that, and always that a file cannot be read
     * @return what it states, or null when it cannot be read or is for other
     *         participants
     */
    static SetupDoc docFitting(Path file, List<SetupDoc.UnitSeed> lstSeed, boolean flagAsked,
            Consumer<String> sink) {
        SetupDoc doc = docRead(file, sink);
        if (doc == null)
            return null;
        String strMisfit = doc.strMisfitOf(lstSeed);
        if (strMisfit == null)
            return doc;
        if (flagAsked)
            sink.accept("The description " + file + " is not used - " + strMisfit);
        return null;
    }


    /**
     * @param file a description file
     * @param sink told when it cannot be read
     * @return what it states, or null when it cannot be read
     */
    private static SetupDoc docRead(Path file, Consumer<String> sink) {
        try {
            return SetupDoc.read(file);
        }
        catch (IOException | RuntimeException ex) {
            sink.accept("The description was not read - " + LaunchText.strFirstLine(
                    String.valueOf(ex.getMessage())));
            return null;
        }
    }


    private void notice(String strLine) {
        if (sinkNotice != null)
            sinkNotice.accept(strLine);
    }
}
