// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import com.raposza.labnet.LocalNetUi;
import com.raposza.labnet.LocalNetWeb;
import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupIdentity;
import com.raposza.labnet.SetupPorts;
import com.raposza.labnet.WebLogin;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * The web fronts of a description behind its one entry point: the port
 * {@link SetupPorts#nPortEntry} and one host name per front,
 * `<web.host>.<web.domain>`.
 *
 * A UNIT'S FRONT serves its static root and forwards each prefix to the app
 * server it names, so a page and its calls have one origin. A STANDALONE
 * APP'S FRONT forwards every path: the app serves its own pages.
 *
 * RAPOSZA-LABNET SERVES THE SAME FRONTS in its `SetupRunner`, from the same
 * {@link LocalNetWeb} this class starts; its list of hosts is not public, so
 * the rule is held twice, as {@link AppWiring}'s names are. What LabNet puts
 * behind the entry point besides - its control interface and Splice's own
 * pages - is not here: the window has the Apps tab, and it serves Splice's
 * pages on their own ports.
 *
 * EVERY FRONT ASKS FOR LABNET'S LOGIN - his decision of 2026-12-17, "It's
 * always on. It covers everything." Each has a user of its own,
 * {@link LabNetLogin#addUsers}, and so a sign-in of its own; one without it
 * takes the login's user, whose one sign-in serves every such front of the
 * setup's domain. What an app server calls is not behind it: the links name
 * the apps' own ports.
 *
 * Author Claude/bentzn
 */
public final class AppFronts {

    /** Under the run directory: one line per request. */
    public static final String STR_FILE_LOG = "entry.log";

    /** The one file {@link LocalNetWeb} serves for an unknown path. */
    public static final String STR_FALLBACK = "index.html";

    private static final String STR_ROLE_ENTRY = "entry";

    private static final String STR_TITLE = "Web front - ";

    private final LocalNetWeb web;

    private final int nPort;

    private final List<LocalNetUi.Page> lstPage;

    private final WebLogin login;

    private final List<Part> lstPart;


    /**
     * What one front needs to serve.
     *
     * @param fileIndex its page, or null for a front that has none of its own
     * @param lstApp the apps it forwards to
     */
    private record Part(Path fileIndex, List<String> lstApp) {
    }


    private AppFronts(LocalNetWeb webNew, int nPortNew, List<LocalNetUi.Page> lstPageNew,
            List<Part> lstPartNew, WebLogin loginNew) {
        this.login = loginNew;
        this.lstPart = List.copyOf(lstPartNew);
        this.web = webNew;
        this.nPort = nPortNew;
        this.lstPage = List.copyOf(lstPageNew);
    }


    /**
     * @param setup a description
     * @return whether it has a web front, and so needs a login
     */
    public static boolean isAny(SetupDescription setup) {
        return setup.lstUnit().stream().anyMatch(unit -> unit.front() != null)
                || setup.lstStandalone().stream().anyMatch(app -> app.front() != null);
    }


    /**
     * WHERE A PERSON'S SIGN-IN THROUGH AN APP SERVER RETURNS: its unit's
     * front, then the first prefix that is forwarded to it, then
     * {@link SetupIdentity#STR_PATH_CALLBACK} - `description-format-v2.md`,
     * section 3. raposza-labnet has the same rule in its `SetupRunner`, not
     * public.
     *
     * @param unit the app's unit
     * @param strApp the app server
     * @param strDomain what the fronts' names end in
     * @param nPortEntry the port they are served on
     * @return the address, or null when nothing is forwarded to the app
     */
    public static String strUrlCallback(SetupDescription.Unit unit, String strApp,
            String strDomain, int nPortEntry) {
        if (unit.front() == null)
            return null;
        for (Map.Entry<String, String> entry : unit.front().mapForward().entrySet()) {
            if (!strApp.equals(entry.getValue()))
                continue;
            String strPrefix = entry.getKey();
            while (strPrefix.endsWith("/")) {
                strPrefix = strPrefix.substring(0, strPrefix.length() - 1);
            }
            return strOrigin(LocalNetUi.strHostIn(unit.front().strHost(), strDomain), nPortEntry)
                    + strPrefix + SetupIdentity.STR_PATH_CALLBACK;
        }
        return null;
    }


    /**
     * THE PROVIDER COMPARES A REDIRECT ADDRESS AS A WHOLE STRING, so the
     * front's origin is there with and without the slash, as on a server.
     *
     * @param unit the app's unit
     * @param strApp the app server
     * @param strDomain what the fronts' names end in
     * @param nPortEntry the port they are served on
     * @return where a sign-in of the app's client may return to; empty for a
     *         unit without a front
     */
    public static List<String> lstRedirect(SetupDescription.Unit unit, String strApp,
            String strDomain, int nPortEntry) {
        List<String> lstOut = new ArrayList<>();
        if (unit.front() == null)
            return lstOut;
        String strOrigin = strOrigin(LocalNetUi.strHostIn(unit.front().strHost(), strDomain),
                nPortEntry);
        lstOut.add(strOrigin);
        lstOut.add(strOrigin + "/");
        String strUrlCallback = strUrlCallback(unit, strApp, strDomain, nPortEntry);
        if (strUrlCallback != null)
            lstOut.add(strUrlCallback);
        return lstOut;
    }


    private static String strOrigin(String strHost, int nPortEntry) {
        return "http://" + strHost + ":" + nPortEntry;
    }


    /**
     * Builds them and starts nothing.
     *
     * @param setup the description, its coordinates fetched
     * @param ports where its apps and its entry point listen
     * @param dirRun the run directory, where the requests are logged
     * @param login LabNet's login, asked for every request; may be null when
     *        the description has no front, {@link #isAny}
     * @return the fronts, or null when the description has none
     * @throws IllegalArgumentException for a fallback other than
     *         {@link #STR_FALLBACK}
     */
    public static AppFronts of(SetupDescription setup, SetupPorts ports, Path dirRun,
            WebLogin login) {
        List<LocalNetUi.Vhost> lstVhost = new ArrayList<>();
        List<LocalNetUi.Page> lstPageNew = new ArrayList<>();
        List<Part> lstPartNew = new ArrayList<>();
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            SetupDescription.Front front = unit.front();
            if (front == null)
                continue;
            if (front.strFallback() != null && !STR_FALLBACK.equals(front.strFallback()))
                throw new IllegalArgumentException(unit.strName() + ": web.fallback is "
                        + STR_FALLBACK + " or left out; another file is not served: "
                        + front.strFallback());
            List<LocalNetUi.Route> lstRoute = new ArrayList<>();
            for (Map.Entry<String, String> entry : front.mapForward().entrySet()) {
                lstRoute.add(new LocalNetUi.Route(entry.getKey(),
                        AppWiring.strUrl(ports.nPortApp(entry.getValue()))));
            }
            // AN ABSOLUTE ROOT: the server resolves a host's pages against its
            // own directory, and an absolute path resolves to itself.
            String strHost = LocalNetUi.strHostIn(front.strHost(), setup.strDomainWeb());
            lstVhost.add(new LocalNetUi.Vhost(strHost, front.dirRoot().toString(), null,
                    lstRoute, false));
            lstPageNew.add(page(strHost, ports, front.strHost(), unit.strName()));
            lstPartNew.add(new Part(front.dirRoot().resolve(STR_FALLBACK),
                    List.copyOf(front.mapForward().values())));
        }
        for (SetupDescription.Standalone standalone : setup.lstStandalone()) {
            SetupDescription.Front front = standalone.front();
            if (front == null)
                continue;
            String strHost = LocalNetUi.strHostIn(front.strHost(), setup.strDomainWeb());
            lstVhost.add(new LocalNetUi.Vhost(strHost, null, null,
                    List.of(new LocalNetUi.Route("/",
                            AppWiring.strUrl(ports.nPortApp(standalone.strName())))),
                    false));
            lstPageNew.add(page(strHost, ports, standalone.strName(), null));
            lstPartNew.add(new Part(null, List.of(standalone.strName())));
        }
        if (lstVhost.isEmpty())
            return null;
        Objects.requireNonNull(login, "LabNet's login").useDomain(setup.strDomainWeb());
        LocalNetUi.Site site = new LocalNetUi.Site(STR_ROLE_ENTRY, ports.nPortEntry(), null,
                lstVhost);
        return new AppFronts(new LocalNetWeb(AppWiring.STR_HOST, dirRun, List.of(site),
                dirRun.resolve(STR_FILE_LOG), login), ports.nPortEntry(), lstPageNew,
                lstPartNew, login);
    }


    /**
     * @return what every front asks for: its user, and the file its password
     *         is in
     */
    public WebLogin login() {
        return login;
    }


    /**
     * Serves them.
     *
     * @throws IllegalStateException when the port cannot be bound, naming it
     */
    public void start() {
        try {
            web.start();
        }
        catch (UncheckedIOException ex) {
            throw new IllegalStateException("port " + nPort + ": " + ex.getCause().getMessage(),
                    ex);
        }
    }


    /** Any thread; what is being answered is cut off. */
    public void stop() {
        web.stop();
    }


    /**
     * Whether every front serves now: the entry point is bound, a unit's page
     * is on disk, and each app a front forwards to is up. A backend that does
     * not answer is a broken page - `LocalNetWeb.lstCheck` draws the same line.
     *
     * NO REQUEST IS SENT: this is asked twice a second, and each request would
     * be a line in the Web tab's Log.
     *
     * @param isAppUp whether the app of a name answers on its health path
     * @return whether all of them serve
     */
    public boolean isServing(Predicate<String> isAppUp) {
        if (nPortBound() == 0)
            return false;
        for (Part part : lstPart) {
            if (part.fileIndex() != null && !Files.isRegularFile(part.fileIndex()))
                return false;
            for (String strApp : part.lstApp()) {
                if (!isAppUp.test(strApp))
                    return false;
            }
        }
        return true;
    }


    /**
     * @return the pages, units first, each in file order; a standalone app's
     *         has no role
     */
    public List<LocalNetUi.Page> lstPage() {
        return lstPage;
    }


    /**
     * @return the static roots that are not on disk: such a front forwards
     *         its prefixes and answers 404 to everything else
     */
    public List<String> lstRootMissing() {
        return web.lstBundleMissing();
    }


    /**
     * @return where the requests are logged
     */
    public Path fileLog() {
        return web.fileLog();
    }


    /**
     * @return the port that is bound, or 0 while nothing is served
     */
    int nPortBound() {
        List<Integer> lstPort = web.lstPortBound();
        return lstPort.isEmpty() ? 0 : lstPort.get(0).intValue();
    }


    /**
     * @param page one of {@link #lstPage}
     * @return what it is the front of, without the words its title begins with
     */
    public static String strNameOf(LocalNetUi.Page page) {
        String strTitle = page.strTitle();
        return strTitle.startsWith(STR_TITLE) ? strTitle.substring(STR_TITLE.length()) : strTitle;
    }


    private static LocalNetUi.Page page(String strHost, SetupPorts ports, String strWhat,
            String strUnit) {
        return new LocalNetUi.Page(strOrigin(strHost, ports.nPortEntry()),
                STR_TITLE + strWhat, null, strUnit);
    }
}
