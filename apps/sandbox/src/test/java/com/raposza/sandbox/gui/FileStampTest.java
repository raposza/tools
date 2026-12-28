// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Whether another hand changed a file since the window had it.
 *
 * Author Claude/bentzn
 * Generated 2026-12-24T09:46:30Z
 */
class FileStampTest {

    @Test
    void anotherHandsBytesAreAChange(@TempDir Path dirTmp) throws IOException {
        Path file = dirTmp.resolve("demo.labnet.json");
        Files.writeString(file, "{ 1 }");
        FileStamp stamp = FileStamp.of(file);
        assertFalse(stamp.isChanged());

        Files.writeString(file, "{ 1 }");
        assertFalse(stamp.isChanged(), "saved with the same bytes");

        Files.writeString(file, "{ 2 }");
        assertTrue(stamp.isChanged());
        assertFalse(FileStamp.of(file).isChanged(), "the window's own write takes a new stamp");
    }


    @Test
    void aFileThatIsGoneIsNoChangeAndOneThatCameIs(@TempDir Path dirTmp) throws IOException {
        Path file = dirTmp.resolve("demo.labnet.json");
        FileStamp stampNone = FileStamp.of(file);
        assertFalse(stampNone.isChanged());

        Files.writeString(file, "{}");
        assertTrue(stampNone.isChanged());

        FileStamp stampThere = FileStamp.of(file);
        Files.delete(file);
        assertFalse(stampThere.isChanged());
    }
}
