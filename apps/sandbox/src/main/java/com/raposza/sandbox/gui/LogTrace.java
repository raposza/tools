// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import java.util.List;
import java.util.regex.Pattern;

/**
 * WHAT A LOG PANE DOES WITH A STACK TRACE NOBODY NEEDS - his instruction of
 * 2026-11-17: "I do not like to have Exception stacktraces in logs that are
 * not exactly errors. If an exception is caught that is survivable/expected,
 * then don't print the stacktrace. Just print the error message and what the
 * system does after."
 *
 * <h2>What decides</h2>
 *
 * THE LEVEL OF THE ENTRY THE TRACE BELONGS TO, and nothing about the trace
 * itself. Canton and Splice print a retry at INFO with the whole throwable
 * under it - `BftScanConnection ... Detected an error.` followed by forty
 * lines and then `Retrying after a number of 8 failures`, which is the line
 * that says what the system does next. At WARN and ERROR the trace stays:
 * there the exception is the finding.
 *
 * <h2>Why it is a filter and not a setting</h2>
 *
 * These processes are started by this application and their logging is the
 * vendor's. Changing their configuration would change what is written to the
 * files on disk as well, and those are what a report attaches; this drops
 * lines on the way to a PANE only, so the file keeps everything.
 *
 * ONE OF THESE PER COMPONENT. The state is the level of the entry in
 * progress, so two streams through one instance would read each other's.
 *
 * Author Claude/bentzn
 */
final class LogTrace {

    /**
     * An entry line as both vendors write it: the timestamp, the thread in
     * brackets, then the level. Anything else is a continuation of the entry
     * before it - a trace, or the resolved configuration a start prints.
     */
    private static final Pattern PAT_ENTRY = Pattern.compile(
            "^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2},\\d{3} "
            + "\\[[^\\]]*\\] (ERROR|WARN|INFO|DEBUG|TRACE)\\b.*");

    /** A line that is a throwable's own: `io.grpc...Exception: refused`. */
    private static final Pattern PAT_THROWN = Pattern.compile(
            "^[a-z][\\w.$]*\\.[A-Z][\\w$]*(:.*)?$");

    /** The levels whose trace is the finding and stays. */
    private static final List<String> LST_LOUD = List.of("ERROR", "WARN");

    /** Whether the entry in progress is one whose trace is dropped. */
    private boolean flagQuiet;


    /**
     * @param strLine the line as the process wrote it
     * @return whether the pane is to show it
     */
    boolean flagShow(String strLine) {
        if (strLine == null)
            return false;
        String strLevel = strLevelOf(strLine);
        if (strLevel != null) {
            flagQuiet = !LST_LOUD.contains(strLevel);
            return true;
        }
        return !flagQuiet || !flagTrace(strLine);
    }


    /**
     * @param strLine a log line
     * @return its level when it opens an entry, or null when it continues one
     */
    static String strLevelOf(String strLine) {
        java.util.regex.Matcher matcher = PAT_ENTRY.matcher(strLine);
        return matcher.matches() ? matcher.group(1) : null;
    }


    /**
     * The four shapes a JVM prints under a throwable, and the throwable's own
     * line - which is NOT recognised by its class name ending in `Exception`:
     * `BaseAppConnection$UnexpectedHttpJsonResponse` ends in neither
     * `Exception` nor `Error` and is one. What marks it is the shape - a
     * dotted identifier with no spaces in it, then a colon.
     *
     * @param strLine a continuation line
     * @return whether it belongs to a stack trace
     */
    static boolean flagTrace(String strLine) {
        String strTrim = strLine.trim();
        if (strTrim.startsWith("at ") || strTrim.startsWith("Caused by: ")
                || strTrim.startsWith("Suppressed: "))
            return true;
        if (strTrim.startsWith("... ") && strTrim.endsWith(" more"))
            return true;
        return PAT_THROWN.matcher(strTrim).matches();
    }

}
