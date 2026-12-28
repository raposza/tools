// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * What a file was when this window read or wrote it last, so that an edit by
 * another hand is seen before the window writes over it.
 *
 * BY ITS BYTES, not by its time: a file saved unchanged is unchanged.
 *
 * A FILE THAT IS GONE IS NOT CHANGED: writing it again loses nobody's work.
 * One that was not there and is there now is.
 *
 * Author Claude/bentzn
 * Generated 2026-12-24T09:46:30Z
 */
final class FileStamp {

    /** Stands for the digest of a file that is there and cannot be read. */
    private static final String STR_UNREADABLE = "unreadable";

    private final Path file;

    private final String strSha;


    private FileStamp(Path fileNew, String strShaNew) {
        this.file = fileNew;
        this.strSha = strShaNew;
    }


    /**
     * @param file a file, which need not be there
     * @return what it is now
     */
    static FileStamp of(Path file) {
        return new FileStamp(file, strShaNow(file));
    }


    /**
     * @return whether the file is there with other bytes than when this was
     *         taken
     */
    boolean isChanged() {
        String strNow = strShaNow(file);
        return strNow != null && !strNow.equals(strSha);
    }


    /**
     * @param file a file
     * @return the sha256 of its bytes, in hex
     * @throws IOException when it cannot be read
     */
    static String strSha256(Path file) throws IOException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(file)));
        }
        catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("this Java has no SHA-256", ex);
        }
    }


    private static String strShaNow(Path file) {
        if (!Files.isRegularFile(file))
            return null;
        try {
            return strSha256(file);
        }
        catch (IOException ex) {
            return STR_UNREADABLE;
        }
    }
}
