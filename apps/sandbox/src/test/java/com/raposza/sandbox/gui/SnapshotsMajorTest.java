// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.raposza.runtime.db.SandboxPostgres;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A snapshot another PostgreSQL major wrote is refused before anything is
 * touched, with what to do about it - his decision of 2026-12-13 (Q5).
 *
 * Author Claude/bentzn
 * Generated 2026-12-13T18:40:12Z
 */
class SnapshotsMajorTest {

    @Test
    void the_major_is_read_from_pg_version(@TempDir Path dirTmp) throws IOException {
        assertNull(Snapshots.strMajorOther(dirTmp, 17), "no PG_VERSION, no answer");

        Files.writeString(dirTmp.resolve(Snapshots.STR_FILE_PG_VERSION), "17\n");
        assertNull(Snapshots.strMajorOther(dirTmp, 17));

        Files.writeString(dirTmp.resolve(Snapshots.STR_FILE_PG_VERSION), "14\n");
        assertEquals("14", Snapshots.strMajorOther(dirTmp, 17));

        // The form before PostgreSQL 10 names the minor too.
        Files.writeString(dirTmp.resolve(Snapshots.STR_FILE_PG_VERSION), "9.6\n");
        assertEquals("9.6", Snapshots.strMajorOther(dirTmp, 17));
    }


    @Test
    void a_postgresql_14_snapshot_is_refused_and_nothing_is_touched(@TempDir Path dirTmp)
            throws IOException {
        Snapshots snapshots = new Snapshots(dirTmp.resolve("root"));
        Path dirSnapData = snapshots.dirOf("old").resolve(Snapshots.STR_DIR_DATA);
        Files.createDirectories(dirSnapData);
        Files.writeString(dirSnapData.resolve(Snapshots.STR_FILE_PG_VERSION), "14\n");

        Path dirData = dirTmp.resolve("run").resolve("data");
        Files.createDirectories(dirData);
        Path fileKept = dirData.resolve("kept");
        Files.writeString(fileKept, "x");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> snapshots.restore("old", dirData));
        assertTrue(ex.getMessage().contains("PostgreSQL 14"), ex.getMessage());
        assertTrue(ex.getMessage().contains("PostgreSQL " + SandboxPostgres.N_PG_MAJOR),
                ex.getMessage());
        assertTrue(ex.getMessage().contains("Delete the snapshot"), ex.getMessage());
        assertTrue(Files.isRegularFile(fileKept), "the run directory was touched");
        assertFalse(Files.exists(dirData.resolve(Snapshots.STR_FILE_PG_VERSION)));
    }


    @Test
    void a_snapshot_of_the_running_major_is_restored(@TempDir Path dirTmp) throws IOException {
        Snapshots snapshots = new Snapshots(dirTmp.resolve("root"));
        Path dirSnapData = snapshots.dirOf("new").resolve(Snapshots.STR_DIR_DATA);
        Files.createDirectories(dirSnapData);
        Files.writeString(dirSnapData.resolve(Snapshots.STR_FILE_PG_VERSION),
                SandboxPostgres.N_PG_MAJOR + "\n");

        Path dirData = dirTmp.resolve("run").resolve("data");
        snapshots.restore("new", dirData);
        assertEquals(Integer.toString(SandboxPostgres.N_PG_MAJOR),
                Files.readString(dirData.resolve(Snapshots.STR_FILE_PG_VERSION)).trim());
    }
}
