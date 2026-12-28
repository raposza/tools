// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import com.raposza.labnet.LocalNetUi;
import com.raposza.labnet.WebLogin;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LabNet's login as the window lists it: what is typed into the form in front
 * of every page LabNet serves.
 *
 * READ FROM THE FILE, {@link WebLogin#fileHome}: `WebLogin` hands out the user
 * and where the password stands, not the password.
 *
 * A USER PER WEB FRONT - the owner's word of 2026-12-23: "I want different
 * users for the apps when it runs in Sandbox." LabNet reads
 * `login.<host>.user` from the same file; {@link #addUsers} writes the ones a
 * description's fronts lack, each named as its web host. A line that is there
 * is never changed.
 *
 * WHOSE A PAGE IS, {@link #strUserOf}, is LabNet's own rule held a second
 * time: `WebLogin.accountOf` is not public.
 *
 * Author Claude/bentzn
 * Generated 2026-12-20T05:45:50Z, a user per web front 2026-12-23T14:33:55Z
 */
public final class LabNetLogin {

    public static final String STR_KEY_USER = "web.login.user";

    public static final String STR_KEY_PASSWORD = "web.login.password";

    /** No login: no file, or none with a password. */
    public static final LabNetLogin NONE = new LabNetLogin(null, null, Map.of(), Map.of());

    private static final Pattern PAT_KEY_PAGE = Pattern.compile(
            "login\\.([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)\\.user");

    /** The names every participant's pages share: the participant goes first. */
    private static final Set<String> SET_LABEL_SHARED = Set.of(LocalNetUi.STR_LABEL_WALLET,
            LocalNetUi.STR_LABEL_ANS, LocalNetUi.STR_LABEL_CANTON, LocalNetUi.STR_LABEL_JSON);

    private final String strUserMain;

    private final String strPasswordMain;

    /** The first part of a page's name to that page's own user. */
    private final Map<String, String> mapUser;

    /** The same to its password, where the file states one for it. */
    private final Map<String, String> mapPassword;


    private LabNetLogin(String strUserNew, String strPasswordNew, Map<String, String> mapUserNew,
            Map<String, String> mapPasswordNew) {
        this.strUserMain = strUserNew;
        this.strPasswordMain = strPasswordNew;
        this.mapUser = Map.copyOf(mapUserNew);
        this.mapPassword = Map.copyOf(mapPasswordNew);
    }


    /**
     * @param file the login's properties file
     * @return what it states, or {@link #NONE} when it cannot be read or has
     *         no password
     */
    public static LabNetLogin read(Path file) {
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(reader);
        }
        catch (IOException | IllegalArgumentException ex) {
            return NONE;
        }
        String strPassword = strOf(props, WebLogin.STR_KEY_PASSWORD);
        if (strPassword == null)
            return NONE;
        String strUser = strOf(props, WebLogin.STR_KEY_USER);
        Map<String, String> mapUserNew = new HashMap<>();
        Map<String, String> mapPasswordNew = new HashMap<>();
        for (String strKey : props.stringPropertyNames()) {
            Matcher matcher = PAT_KEY_PAGE.matcher(strKey);
            if (!matcher.matches() || strOf(props, strKey) == null)
                continue;
            String strPage = matcher.group(1);
            mapUserNew.put(strPage, strOf(props, strKey));
            String strPasswordPage = strOf(props, strKeyPassword(strPage));
            if (strPasswordPage != null)
                mapPasswordNew.put(strPage, strPasswordPage);
        }
        return new LabNetLogin(strUser == null ? WebLogin.STR_USER_DEFAULT : strUser,
                strPassword, mapUserNew, mapPasswordNew);
    }


    /**
     * Writes a user for each web host that has none, named as the host, with
     * the password every page has. To be called before LabNet reads the file.
     *
     * A HOST WHOSE NAME IS ALREADY A USER WITH ANOTHER PASSWORD is left out:
     * LabNet refuses a file in which one user has two.
     *
     * @param file the login's properties file; written first, with a password,
     *        when it has none
     * @param lstHost the web hosts, each one lower-case DNS label
     * @param out told where a new password was written
     * @return the hosts that got a user
     * @throws IOException when the file cannot be read or written
     * @throws IllegalArgumentException when LabNet refuses the file as it is
     */
    public static List<String> addUsers(Path file, List<String> lstHost, Consumer<String> out)
            throws IOException {
        if (lstHost.isEmpty())
            return List.of();
        WebLogin.ofFile(file, out);
        LabNetLogin login = read(file);
        List<String> lstAdded = new ArrayList<>();
        StringBuilder bld = new StringBuilder();
        for (String strHost : lstHost) {
            if (login.mapUser.containsKey(strHost) || lstAdded.contains(strHost)
                    || !login.isPasswordOf(strHost, login.strPasswordMain))
                continue;
            lstAdded.add(strHost);
            bld.append(strKeyUser(strHost)).append('=').append(strHost).append('\n');
        }
        if (lstAdded.isEmpty())
            return List.of();
        Files.writeString(file, "\n# A user of its own for each web page, written by the Sandbox."
                + " The password\n# is " + WebLogin.STR_KEY_PASSWORD
                + ". Change a user here and start again.\n" + bld, StandardCharsets.UTF_8,
                StandardOpenOption.APPEND);
        return List.copyOf(lstAdded);
    }


    /**
     * @return the user and the password of every page without its own, under
     *         {@link #STR_KEY_USER} and {@link #STR_KEY_PASSWORD}; empty for
     *         {@link #NONE}
     */
    public Map<String, String> mapRow() {
        if (strPasswordMain == null)
            return Map.of();
        Map<String, String> mapOut = new LinkedHashMap<>();
        mapOut.put(STR_KEY_USER, strUserMain);
        mapOut.put(STR_KEY_PASSWORD, strPasswordMain);
        return mapOut;
    }


    /**
     * @param strUrl a page's address
     * @param strRole the participant the page belongs to, or null for none
     * @return the user it asks for, or null for {@link #NONE}
     */
    public String strUserOf(String strUrl, String strRole) {
        String strPage = strPageOf(strUrl, strRole);
        return strPage == null ? strUserMain : mapUser.get(strPage);
    }


    /**
     * @param strUrl a page's address
     * @param strRole the participant the page belongs to, or null for none
     * @return the password stated for that page alone, or null when it takes
     *         the one every page has
     */
    public String strPasswordOwn(String strUrl, String strRole) {
        String strPage = strPageOf(strUrl, strRole);
        return strPage == null ? null : mapPassword.get(strPage);
    }


    /** @return the name whose user the page has, or null for the login's own user */
    private String strPageOf(String strUrl, String strRole) {
        String strHost = String.valueOf(URI.create(strUrl).getHost());
        int idxDot = strHost.indexOf('.');
        String strLabel = idxDot < 0 ? strHost : strHost.substring(0, idxDot);
        boolean flagRole = strRole != null && mapUser.containsKey(strRole);
        if (flagRole && SET_LABEL_SHARED.contains(strLabel))
            return strRole;
        if (mapUser.containsKey(strLabel))
            return strLabel;
        return flagRole ? strRole : null;
    }


    /** @return whether no user of that name has another password */
    private boolean isPasswordOf(String strUser, String strPassword) {
        for (Map.Entry<String, String> entry : mapUser.entrySet()) {
            if (entry.getValue().equals(strUser) && !strPassword.equals(
                    mapPassword.getOrDefault(entry.getKey(), strPasswordMain)))
                return false;
        }
        return true;
    }


    private static String strKeyUser(String strPage) {
        return "login." + strPage + ".user";
    }


    private static String strKeyPassword(String strPage) {
        return "login." + strPage + ".password";
    }


    private static String strOf(Properties props, String strKey) {
        String strValue = props.getProperty(strKey);
        return strValue == null || strValue.isBlank() ? null : strValue.trim();
    }
}
