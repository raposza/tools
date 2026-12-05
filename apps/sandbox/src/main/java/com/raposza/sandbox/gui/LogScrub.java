// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * WHAT THE DEBUG LOG MUST NOT CARRY OFF THE USER'S MACHINE - his instruction,
 * 2026-11-17: "sanitize the debug log for usernames and other potentially
 * sensitive information."
 *
 * {@link DebugLog} is written to be SENT. A user who reports a failure
 * attaches it, and until this every line of it carried his account name,
 * because every path in it starts at the Windows profile directory: the log
 * file's own path, the data directory, the unpack directory under `%TEMP%`,
 * and `initdb` announcing which account owns the cluster.
 *
 * <h2>What is replaced</h2>
 *
 * The account name, the home directory, the computer name, the Windows domain,
 * and anything shaped like a bearer token. Each becomes a marker that says
 * what stood there - `C:\Users\[username]\AppData\Roaming\raposza` - so a
 * path keeps the shape a reader diagnoses from. NOTHING ELSE IS TOUCHED: a log
 * that hides which directory was read is a log nobody can work from.
 *
 * <h2>A name is replaced only where it is a word</h2>
 *
 * An account name sits in the middle of a line of text and a short one -
 * `bob` - occurs inside ordinary words. It is replaced where the characters
 * around it are not letters or digits, which covers every form the report of
 * 2026-11-17 carried: a path separator either way round, a quote, `@`, and the
 * carets `initdb` escapes its own command line with. Under {@link #CNT_MIN}
 * characters a name is left alone - there is no form of it that can be
 * replaced without mangling the log - and the home directory is then replaced
 * whole instead.
 *
 * <h2>A home directory is replaced whole, and only when it has to be</h2>
 *
 * Where it carries the account name, which is every Windows profile and every
 * ordinary Linux home, the name rule already reaches it and
 * `C:\Users\[username]\AppData\Roaming` tells a reader more than
 * `[home]\AppData\Roaming` does. Where it does not - a redirected
 * profile on another volume - the path itself is the identifier and goes. It
 * needs no word boundary, being long and distinctive, and all three separator
 * forms are matched because the log carries all three: Windows prints
 * `C:\Users`, Zonky prints `C:/Users`, and a properties file holds
 * `C:\\Users`.
 *
 * <h2>The machine's own identity, read from the environment only</h2>
 *
 * `COMPUTERNAME` or `HOSTNAME`, never `InetAddress.getLocalHost`, which
 * resolves a name and can block - this runs on the path every log line takes.
 *
 * Author Claude/bentzn
 */
public final class LogScrub {

    public static final String STR_USER = "[username]";

    public static final String STR_HOME = "[home]";

    public static final String STR_HOST = "[host]";

    public static final String STR_DOMAIN = "[domain]";

    public static final String STR_TOKEN = "[token]";

    /** One header line, so a reader knows a marker is ours and not corruption. */
    public static final String STR_NOTICE = "account name, home directory, computer name,"
            + " domain and bearer tokens are replaced by " + STR_USER + " " + STR_HOME + " "
            + STR_HOST + " " + STR_DOMAIN + " " + STR_TOKEN;

    /** Shorter than this, a name has no form that can be replaced safely. */
    static final int CNT_MIN = 3;

    /** A JWT: three base64url parts, the first of them an opening brace. */
    private static final Pattern PAT_JWT =
            Pattern.compile("eyJ[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]*");

    /** An opaque bearer credential. Short runs are left alone - they are prose. */
    private static final Pattern PAT_BEARER =
            Pattern.compile("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]{20,}");

    private static final List<Rule> LST_RULE = lstRuleOf(System.getProperty("user.name"),
            System.getProperty("user.home"),
            strFirst(System.getenv("COMPUTERNAME"), System.getenv("HOSTNAME")),
            System.getenv("USERDNSDOMAIN"), System.getenv("USERDOMAIN"));


    private LogScrub() {
    }


    /**
     * @param strLine one line, or null
     * @return the line with this machine's identifiers replaced by markers
     */
    public static String strScrub(String strLine) {
        return strScrub(strLine, LST_RULE);
    }


    /**
     * The same against a given rule list, so a test can scrub a machine it
     * invented rather than the one it runs on.
     *
     * @param strLine one line, or null
     * @param lstRule what to replace, in the order it is applied
     * @return the scrubbed line
     */
    static String strScrub(String strLine, List<Rule> lstRule) {
        if (strLine == null || strLine.isEmpty())
            return strLine;
        String strOut = strLine;
        for (Rule rule : lstRule) {
            strOut = strReplace(strOut, rule);
        }
        // GUARDED, because this runs per line and a LocalNetND window writes
        // Splice's whole log through it. A scan for a literal is cheaper than
        // a regular expression that will not match.
        if (strOut.contains("eyJ"))
            strOut = PAT_JWT.matcher(strOut).replaceAll(STR_TOKEN);
        if (idxOf(strOut, "bearer", 0) >= 0)
            strOut = PAT_BEARER.matcher(strOut).replaceAll("$1" + STR_TOKEN);
        return strOut;
    }


    /**
     * @param strUser the account name, or null
     * @param strHome the home directory, or null
     * @param strHost the computer name, or null
     * @param strDomainDns the DNS domain, or null
     * @param strDomain the short domain, or null
     * @return the rules, longest and most specific first
     */
    static List<Rule> lstRuleOf(String strUser, String strHome, String strHost,
            String strDomainDns, String strDomain) {
        List<Rule> lstOut = new ArrayList<>();
        boolean flagUser = strUser != null && strUser.strip().length() >= CNT_MIN;
        if (!flagUser || strHome == null || idxOf(strHome, strUser.strip(), 0) < 0) {
            addPath(lstOut, strHome);
        }
        addWord(lstOut, strDomainDns, STR_DOMAIN);
        addWord(lstOut, strDomain, STR_DOMAIN);
        addWord(lstOut, strHost, STR_HOST);
        if (flagUser)
            addWord(lstOut, strUser, STR_USER);
        return List.copyOf(lstOut);
    }


    /** The home directory in all three separator forms the log carries. */
    private static void addPath(List<Rule> lstRule, String strHome) {
        if (strHome == null || strHome.strip().length() < CNT_MIN)
            return;
        String strTrim = strHome.strip();
        add(lstRule, new Rule(strTrim.replace("\\", "\\\\"), STR_HOME, false));
        add(lstRule, new Rule(strTrim, STR_HOME, false));
        add(lstRule, new Rule(strTrim.replace('\\', '/'), STR_HOME, false));
    }


    private static void addWord(List<Rule> lstRule, String strFind, String strRepl) {
        if (strFind == null || strFind.strip().length() < CNT_MIN)
            return;
        add(lstRule, new Rule(strFind.strip(), strRepl, true));
    }


    /** Keeps the first rule for a given needle; a machine repeats its own names. */
    private static void add(List<Rule> lstRule, Rule rule) {
        for (Rule ruleHeld : lstRule) {
            if (ruleHeld.strFind().equalsIgnoreCase(rule.strFind()))
                return;
        }
        lstRule.add(rule);
    }


    private static String strFirst(String strOne, String strTwo) {
        if (strOne != null && !strOne.isBlank())
            return strOne;
        return strTwo;
    }


    private static String strReplace(String str, Rule rule) {
        String strFind = rule.strFind();
        int idx = idxOf(str, strFind, 0);
        if (idx < 0)
            return str;
        StringBuilder buf = new StringBuilder(str.length());
        int idxCopied = 0;
        while (idx >= 0) {
            int idxEnd = idx + strFind.length();
            if (rule.flagWord() && !flagBounded(str, idx, idxEnd)) {
                idx = idxOf(str, strFind, idx + 1);
                continue;
            }
            buf.append(str, idxCopied, idx).append(rule.strRepl());
            idxCopied = idxEnd;
            idx = idxOf(str, strFind, idxEnd);
        }
        buf.append(str, idxCopied, str.length());
        return buf.toString();
    }


    /**
     * @param str the line
     * @param idxFrom where the match starts
     * @param idxTo one past where it ends
     * @return whether neither neighbour is a letter or a digit
     */
    private static boolean flagBounded(String str, int idxFrom, int idxTo) {
        if (idxFrom > 0 && Character.isLetterOrDigit(str.charAt(idxFrom - 1)))
            return false;
        return idxTo >= str.length() || !Character.isLetterOrDigit(str.charAt(idxTo));
    }


    /**
     * Case-insensitive, because Windows prints a path in whichever case the
     * caller wrote it and `USERNAME` and `user.name` differ in case on the
     * same machine.
     *
     * @param str the line
     * @param strFind what to look for, never empty
     * @param idxFrom where to start
     * @return the index, or -1
     */
    static int idxOf(String str, String strFind, int idxFrom) {
        if (str == null || strFind == null || strFind.isEmpty())
            return -1;
        int idxLast = str.length() - strFind.length();
        for (int idx = Math.max(idxFrom, 0); idx <= idxLast; idx++) {
            if (str.regionMatches(true, idx, strFind, 0, strFind.length()))
                return idx;
        }
        return -1;
    }


    /**
     * @param strFind what to replace
     * @param strRepl the marker that takes its place
     * @param flagWord whether it is replaced only between non-letters
     */
    record Rule(String strFind, String strRepl, boolean flagWord) {
    }
}
