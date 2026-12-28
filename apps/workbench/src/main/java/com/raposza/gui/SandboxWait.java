// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.gui;

import java.util.concurrent.ExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javax.swing.SwingWorker;
import javax.swing.Timer;

/**
 * Waits for a Sandbox that is not ready yet, and says so once when it is.
 *
 * The owner started the Workbench beside a Sandbox that was still building,
 * three times on 2026-12-18. The window used to say that it could not connect
 * and leave the rest to him; now it looks again until it can.
 *
 * READY AND NOT RUNNING. A Sandbox runs before the test data of its start is
 * on the ledger, and a window that connected then would show half of it.
 *
 * Made, started and ended on the event thread, and both sinks are called
 * there. Only the request itself is made on a worker.
 *
 * Author Claude/bentzn
 */
final class SandboxWait {

    /** How often the Sandbox is looked for. */
    static final int N_MS_LOOK = 1000;

    private final String strUrl;

    private final BooleanSupplier flagHeld;

    private final Consumer<String> sinkWhy;

    private final Consumer<Discovery> sinkReady;

    private final Timer timerLook;

    /** What was said last, so one state is said once. */
    private String strWhyShown;

    private boolean flagLooking;

    private boolean flagEnded;


    /**
     * @param strUrl the discovery endpoint
     * @param strWhy what the caller already shows as the reason for the wait
     * @param nMsLook milliseconds between two looks
     * @param flagHeld true while nothing may change under the user, such as an
     *        open Connect dialog
     * @param sinkWhy told why there is nothing to connect to, when that changes
     * @param sinkReady told once, when the Sandbox is ready; the wait has ended
     */
    SandboxWait(String strUrl, String strWhy, int nMsLook, BooleanSupplier flagHeld,
            Consumer<String> sinkWhy, Consumer<Discovery> sinkReady) {
        this.strUrl = strUrl;
        this.strWhyShown = strWhy;
        this.flagHeld = flagHeld;
        this.sinkWhy = sinkWhy;
        this.sinkReady = sinkReady;
        this.timerLook = new Timer(nMsLook, evt -> look());
    }


    void start() {
        timerLook.start();
    }


    /** Ends the wait. An answer still on its way is dropped. */
    void end() {
        this.flagEnded = true;
        timerLook.stop();
    }


    private void look() {
        if (flagLooking || flagHeld.getAsBoolean())
            return;
        this.flagLooking = true;
        new SwingWorker<Discovery, Void>() {

            @Override
            protected Discovery doInBackground() {
                return Discovery.fetch(strUrl);
            }


            @Override
            protected void done() {
                flagLooking = false;
                if (flagEnded || flagHeld.getAsBoolean())
                    return;
                try {
                    take(get());
                }
                catch (ExecutionException ex) {
                    say(strWhyOf(ex.getCause()));
                }
                catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }

        }.execute();
    }


    private void take(Discovery doc) {
        if (!doc.isReady()) {
            say(strWhyOf(doc));
            return;
        }
        end();
        sinkReady.accept(doc);
    }


    private void say(String strWhy) {
        if (strWhy.equals(strWhyShown))
            return;
        this.strWhyShown = strWhy;
        sinkWhy.accept(strWhy);
    }


    /**
     * @param doc a document of a Sandbox that is not ready
     * @return what it is doing, as one sentence
     */
    static String strWhyOf(Discovery doc) {
        if (!doc.isRunning())
            return "It reports state " + doc.strState() + ".";
        if (doc.lstIdxLedger().isEmpty())
            return "It is running and lists no ledger yet.";
        return "It is running and still creating its test data.";
    }


    /**
     * @param ex why the document could not be read
     * @return the same, as one sentence
     */
    static String strWhyOf(Throwable ex) {
        if (Discovery.isUnreachable(ex))
            return "Nothing answers there yet.";
        String strMessage = ex.getMessage();
        return strMessage == null || strMessage.isBlank() ? ex.getClass().getSimpleName()
                : strMessage;
    }

}
