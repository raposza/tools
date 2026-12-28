// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * THE PASSWORDS A LOG MUST NOT CARRY - his instruction, 2026-12-18, after a
 * security audit found proxy passwords in clear in a log users are asked to
 * send: "We need to close that hole."
 *
 * <h2>How one got there</h2>
 *
 * The debug log's header states the proxy and the Java environment variables,
 * and every JVM the window starts repeats the second kind by itself, as
 * `Picked up JAVA_TOOL_OPTIONS: ...`. A corporate machine keeps its proxy's
 * user and password in either.
 *
 * <h2>By shape, and by value</h2>
 *
 * BY SHAPE: what stands before the `@` of a URL or of `user:password@host:port`,
 * and the value of anything whose name ends in password, secret, token and the
 * like. The name, the host and the port stay: they are what a reader
 * diagnoses from. A name that only contains such a word is left alone -
 * `max-token-life` and `password.file` say something a report needs.
 *
 * BY VALUE: {@link #lstOfMachine} reads the passwords out of this machine's own
 * proxy variables and JVM options, and those are replaced wherever they stand,
 * in whatever sentence another program puts them. Under {@link #CNT_MIN_VALUE}
 * characters a value is left to its shape: it would be found inside ordinary
 * words.
 *
 * Author Claude/bentzn
 */
final class LogSecrets {

    /** The user and password of a URL. */
    static final String STR_CREDENTIALS = "[credentials]";

    /** The value of something named password, secret, token and the like. */
    static final String STR_SECRET = "[secret]";

    /** Shorter than this, a password is replaced by its shape alone. */
    static final int CNT_MIN_VALUE = 6;

    /**
     * How the name of a secret ends. `PWD` and `OLDPWD` are directories, so
     * `pwd` counts only as the end of a longer name.
     */
    private static final String STR_NAME = "(?:password|passwd|passphrase|passcode|secret|token"
            + "|(?:api|secret|access|private)[-_]?key|(?<=[\\w.-])(?<!(?-i:OLD))pwd)";

    /**
     * Not a second time: a replaced line passes through here again. No value
     * below reaches past its line, because the header is scrubbed as one text.
     */
    private static final String STR_ONCE = "(?!\\[secret\\])";

    private static final Pattern PAT_URL =
            Pattern.compile("(://)[^\\s/?#\"'<>]{1,1024}@");

    /** `user:password@host:port`, the form without a scheme. */
    private static final Pattern PAT_USER = Pattern.compile("(?<![\\w/@.\\\\-])"
            + "[^\\s:/@\"'<>=,;]{1,128}:[^\\s/\"'<>]{1,256}@(?=[\\w.\\[\\]:-]{1,253}:\\d)");

    /** A JVM option quoted as a whole, so its value may hold blanks. */
    private static final Pattern PAT_OPTION_DOUBLE = Pattern.compile("(?i)(\"-D[^\\s\"'=]{0,200}"
            + STR_NAME + "=)" + STR_ONCE + "[^\"\\r\\n]*+");

    private static final Pattern PAT_OPTION_SINGLE = Pattern.compile("(?i)('-D[^\\s\"'=]{0,200}"
            + STR_NAME + "=)" + STR_ONCE + "[^'\\r\\n]*+");

    /** A JVM option up to the next blank, a quoted part of it whole. */
    private static final Pattern PAT_OPTION = Pattern.compile("(?i)(-D[^\\s\"'=]{0,200}"
            + STR_NAME + "=)" + STR_ONCE
            + "((?:\"[^\"\\r\\n]*+\"|'[^'\\r\\n]*+'|[^\\s\"']++|[\"'][^\\s\"']*+)++)");

    /** `name = value`, and `"name" : "value"`. */
    private static final Pattern PAT_NAMED = Pattern.compile("(?i)(" + STR_NAME
            + "(?:[\"']?[ \\t]{0,3}=|[\"'][ \\t]{0,3}:)[ \\t]{0,3})" + STR_ONCE
            + "(?:\"[^\"\\r\\n]*+\"|'[^'\\r\\n]*+'|[\"']?[^\\s\"'&]++)");

    private static final Pattern PAT_BASIC = Pattern.compile(
            "(?i)(authorization[\"']?[ \\t]{0,3}[:=][ \\t]{0,3}[\"']?basic[ \\t]{1,3})[A-Za-z0-9+/=_-]+");

    private static final Pattern PAT_ARGUMENT =
            Pattern.compile("(?is)(-{1,2}[^\\s=]{0,200}" + STR_NAME + "=).*");

    private static final Pattern PAT_FLAG =
            Pattern.compile("(?i)-{1,2}[^\\s=]{0,200}" + STR_NAME);

    private static final List<String> LST_OPTIONS =
            List.of("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS");


    private LogSecrets() {
    }


    /**
     * What is a password whatever it is for: the user and password in front of
     * a host, and the value of a JVM option named as one.
     *
     * @param str text, never null
     * @return the text without them
     */
    static String strWithoutLogins(String str) {
        String strOut = str;
        // GUARDED, as LogScrub's own patterns are: this runs per line.
        if (strOut.indexOf('@') >= 0) {
            strOut = PAT_URL.matcher(strOut).replaceAll("$1" + STR_CREDENTIALS + "@");
            strOut = PAT_USER.matcher(strOut).replaceAll(STR_CREDENTIALS + "@");
        }
        if (strOut.contains("-D")) {
            strOut = PAT_OPTION_DOUBLE.matcher(strOut).replaceAll("$1" + STR_SECRET);
            strOut = PAT_OPTION_SINGLE.matcher(strOut).replaceAll("$1" + STR_SECRET);
            strOut = PAT_OPTION.matcher(strOut).replaceAll("$1" + STR_SECRET);
        }
        return strOut;
    }


    /**
     * {@link #strWithoutLogins}, and the value of everything named as a secret.
     *
     * @param str text, never null
     * @return the text without them
     */
    static String strWithout(String str) {
        String strOut = strWithoutLogins(str);
        if (flagNamed(strOut))
            strOut = PAT_NAMED.matcher(strOut).replaceAll("$1" + STR_SECRET);
        if (LogScrub.idxOf(strOut, "basic", 0) >= 0)
            strOut = PAT_BASIC.matcher(strOut).replaceAll("$1" + STR_CREDENTIALS);
        return strOut;
    }


    private static boolean flagNamed(String str) {
        if (str.indexOf('=') < 0 && str.indexOf(':') < 0)
            return false;
        return LogScrub.idxOf(str, "pass", 0) >= 0 || LogScrub.idxOf(str, "secret", 0) >= 0
                || LogScrub.idxOf(str, "token", 0) >= 0 || LogScrub.idxOf(str, "pwd", 0) >= 0
                || LogScrub.idxOf(str, "key", 0) >= 0;
    }


    /**
     * A command line still in its parts. An argument's value may hold blanks,
     * and once the parts are joined nothing says where it ends.
     *
     * @param lstArg the arguments
     * @return the same, each secret's value replaced
     */
    static List<String> lstArgument(List<String> lstArg) {
        List<String> lstOut = new ArrayList<>();
        boolean flagValue = false;
        for (String strArg : lstArg) {
            if (flagValue && !strArg.startsWith("-"))
                lstOut.add(STR_SECRET);
            else
                lstOut.add(PAT_ARGUMENT.matcher(strArg).replaceFirst("$1" + STR_SECRET));
            flagValue = PAT_FLAG.matcher(strArg).matches();
        }
        return lstOut;
    }


    /**
     * A variable whose value is known to be a proxy. Everything up to the LAST
     * `@` is the login, also where the password holds a `/` or an `@` that
     * should have been escaped and was not.
     *
     * @param strValue the variable's value, or null
     * @return the same without the login
     */
    static String strProxy(String strValue) {
        int idxAt = strValue == null ? -1 : strValue.lastIndexOf('@');
        if (idxAt < 0)
            return strValue;
        return strValue.substring(0, idxLogin(strValue)) + STR_CREDENTIALS
                + strValue.substring(idxAt);
    }


    private static int idxLogin(String strValue) {
        int idxScheme = strValue.indexOf("://");
        return idxScheme < 0 ? 0 : idxScheme + 3;
    }


    /**
     * The passwords this machine's environment holds, as they stand there and
     * as they read once their percent escapes are undone.
     *
     * @param mapEnv the environment
     * @param lstArg this JVM's own options
     * @return each password long enough to be looked for by its value
     */
    static List<String> lstOfMachine(Map<String, String> mapEnv, List<String> lstArg) {
        Set<String> setOut = new LinkedHashSet<>();
        for (Map.Entry<String, String> entry : mapEnv.entrySet()) {
            if (isProxy(entry.getKey()))
                addProxy(setOut, entry.getValue());
            if (LST_OPTIONS.contains(entry.getKey())) {
                Matcher matcher = PAT_OPTION.matcher(entry.getValue());
                while (matcher.find()) {
                    add(setOut, matcher.group(2).replaceAll("[\"']", ""));
                }
            }
        }
        for (String strArg : lstArg) {
            Matcher matcher = PAT_ARGUMENT.matcher(strArg);
            if (matcher.matches())
                add(setOut, strArg.substring(matcher.end(1)));
        }
        return List.copyOf(setOut);
    }


    /**
     * @param strName an environment variable
     * @return whether its value is a proxy's address
     */
    static boolean isProxy(String strName) {
        return LogScrub.idxOf(strName, "_proxy", 0) >= 0 && !"no_proxy".equalsIgnoreCase(strName);
    }


    private static void addProxy(Set<String> setOut, String strValue) {
        int idxAt = strValue.lastIndexOf('@');
        int idxColon = strValue.indexOf(':', idxLogin(strValue));
        if (idxColon >= 0 && idxColon < idxAt)
            add(setOut, strValue.substring(idxColon + 1, idxAt));
    }


    private static void add(Set<String> setOut, String strValue) {
        if (strValue.length() < CNT_MIN_VALUE)
            return;
        setOut.add(strValue);
        try {
            // `+` is a plus here, not the blank a form would make of it.
            String strPlain = URLDecoder.decode(strValue.replace("+", "%2B"),
                    StandardCharsets.UTF_8);
            if (strPlain.length() >= CNT_MIN_VALUE)
                setOut.add(strPlain);
        }
        catch (IllegalArgumentException ex) {
            // A `%` that escapes nothing: the password as it stands is the password.
        }
    }
}
