// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * Standard output and standard error, duplicated into the window without being
 * taken away from the terminal.
 *
 * <h2>The terminal gets the scrubbed line too - his instruction, 2026-11-17</h2>
 *
 * The file is not the only thing a user sends: the report of 2026-11-17 was a
 * paste of the TERMINAL, and it carried his account name in every path.
 * {@link LogScrub} runs here as well, so what a user copies out of a console
 * window says `[username]` exactly as the file does.
 *
 * THE PRICE IS THAT THE TERMINAL IS NOW WHOLE LINES. A name cannot be found in
 * a byte, so a line is held until its terminator and written then - which is
 * what the window has always seen and what the debug log has always held.
 * Output written with no terminator at all appears when the stream is closed,
 * and the two streams interleave by line rather than by byte.
 *
 * The stack's own diagnosis does not come through the service's line consumer.
 * `SandboxStack` logs through slf4j and the launcher jar binds slf4j-simple,
 * which writes to standard error; Canton's log problems and the tail of its
 * output arrive on a failed start as the exception message, but everything
 * before that - the port waits, the database creation, the process lines - is
 * only on the stream. A window that showed just the consumer's lines would be
 * quieter than the terminal and would be the wrong tool for the one job it has.
 *
 * <h2>Installed FIRST, and that is not a preference</h2>
 *
 * slf4j-simple resolves `System.err` ONCE, when its first logger is created,
 * and keeps the reference. Installing this after anything has logged leaves
 * every later line going to the original stream and none of it in the window.
 * {@link #install()} is therefore the first statement of the GUI entry point,
 * before the look and feel and before any component exists - which is also why
 * lines are BUFFERED until a pane attaches.
 *
 * Author Claude/bentzn
 */
public final class LogTee {

    /** How many lines are held for a pane that has not attached yet. */
    private static final int CNT_BUFFER_MAX = 500;

    private static final Deque<String> lstPending = new ArrayDeque<>();

    private static Consumer<String> sink;

    private static boolean flagInstalled;

    /** The terminal's own standard output, as it was before {@link #install()}. */
    private static PrintStream outOrigin;


    private LogTee() {
    }


    /**
     * Wraps both streams. Idempotent: a second call does nothing, so this can
     * never nest one tee inside another and print every line twice.
     */
    public static synchronized void install() {
        if (flagInstalled)
            return;
        flagInstalled = true;
        outOrigin = System.out;
        System.setOut(tee(System.out));
        System.setErr(tee(System.err));
    }


    /**
     * @param sinkNew where lines go from now on, or null to buffer again
     */
    public static synchronized void attach(Consumer<String> sinkNew) {
        sink = sinkNew;
        if (sinkNew == null)
            return;
        while (!lstPending.isEmpty()) {
            sinkNew.accept(lstPending.removeFirst());
        }
    }


    /**
     * @param strLine one line, without its terminator
     */
    public static synchronized void accept(String strLine) {
        // EVERY LINE, whether or not a pane has attached - his instruction,
        // 2026-10-30: the event thread's exceptions arrive here and nowhere else.
        DebugLog.line(DebugLog.SRC_CONSOLE, strLine);
        if (sink != null) {
            sink.accept(strLine);
            return;
        }
        lstPending.addLast(strLine);
        while (lstPending.size() > CNT_BUFFER_MAX) {
            lstPending.removeFirst();
        }
    }


    /**
     * A line for the TERMINAL ALONE - his instruction, 2026-12-16. The Main
     * pane's milestones were in the window and nowhere on the console, so a
     * console log said nothing of a snapshot saved or of a stack that came up.
     * Not through {@link #accept}: the pane that produced the line has it.
     *
     * @param strLine one line, without its terminator
     */
    public static synchronized void terminal(String strLine) {
        PrintStream out = outOrigin == null ? System.out : outOrigin;
        out.println(LogScrub.strScrub(strLine));
    }


    /**
     * @param origin the stream to keep writing to
     * @return a stream that writes the scrubbed line to origin and to
     *         {@link #accept}
     */
    private static PrintStream tee(PrintStream origin) {
        OutputStream both = new OutputStream() {

            private final ByteArrayOutputStream bufLine = new ByteArrayOutputStream();


            @Override
            public void write(int nByte) {
                if (nByte == '\n') {
                    emit();
                    return;
                }
                if (nByte != '\r')
                    bufLine.write(nByte);
            }


            @Override
            public void flush() {
                origin.flush();
            }


            @Override
            public void close() {
                // WHAT WAS WRITTEN WITHOUT A TERMINATOR still belongs on the
                // terminal. Nothing in the window closes these streams; this
                // is for a caller that does.
                if (bufLine.size() > 0)
                    emit();
                origin.flush();
            }


            private void emit() {
                // DECODED AND SCRUBBED AS A WHOLE LINE, never byte by byte: a
                // multi-byte character split across two write() calls would
                // reach the pane as two question marks, and an account name
                // split across two of them would reach the terminal whole.
                //
                // `accept` scrubs again, in DebugLog.line, which is the safety
                // net for every producer that does not come through here. A
                // marker holds no identifier, so the second pass changes
                // nothing.
                String strLine = LogScrub.strScrub(bufLine.toString(StandardCharsets.UTF_8));
                bufLine.reset();
                origin.println(strLine);
                accept(strLine);
            }
        };
        return new PrintStream(both, true, StandardCharsets.UTF_8);
    }

}
