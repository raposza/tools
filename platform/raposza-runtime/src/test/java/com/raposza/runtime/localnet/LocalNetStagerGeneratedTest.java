// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.localnet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A PARTICIPANT THE BUNDLE DOES NOT SHIP - his instruction of 2026-11-17,
 * `todo.md` A-95. The bundle carries a conf directory for its own three and
 * nothing else, so the stager writes the fourth one's files and includes them.
 *
 * The fixture is the SHAPE of the 0.10.2 bundle rather than a copy of it: the
 * two app.conf files with their six absolute includes, the three role
 * directories, and the env files the stager reads.
 *
 * Author Claude/bentzn
 */
class LocalNetStagerGeneratedTest {

    private static final String STR_ROLE_NEW = "bank-a";

    private static final List<String> LST_ROLE =
            List.of("sv", "app-provider", "app-user", STR_ROLE_NEW);


    /**
     * @param dirBundle where the fake bundle goes
     * @throws IOException when the fixture cannot be written
     */
    private void writeBundle(Path dirBundle) throws IOException {
        Path dirConf = dirBundle.resolve("docker-compose/localnet/conf");
        for (String strNamespace : List.of("canton", "splice")) {
            StringBuilder bld = new StringBuilder();
            bld.append("_participant { admin-api.port = 5002 }\n");
            bld.append("_validator_backend { admin-api.port = 5003 }\n");
            for (String strRole : List.of("app-provider", "app-user", "sv")) {
                Path dirRole = dirConf.resolve(strNamespace).resolve(strRole);
                Files.createDirectories(dirRole);
                Files.writeString(dirRole.resolve("app.conf"),
                        "# " + strNamespace + " " + strRole + "\n", StandardCharsets.UTF_8);
                Files.writeString(dirRole.resolve("app-auth.conf"),
                        "# auth " + strRole + "\n", StandardCharsets.UTF_8);
                bld.append("include file(\"/app/").append(strRole).append("/on/app.conf\")\n");
                bld.append("include file(\"/app/").append(strRole)
                        .append("/on/app-auth.conf\")\n");
            }
            Files.writeString(dirConf.resolve(strNamespace).resolve("app.conf"),
                    bld.toString(), StandardCharsets.UTF_8);
        }
        Path dirEnv = dirBundle.resolve("docker-compose/localnet/env");
        Files.createDirectories(dirEnv);
        Files.writeString(dirEnv.resolve("common.env"), "PARTY_HINT=${PARTY_HINT}\n",
                StandardCharsets.UTF_8);
        Files.writeString(dirEnv.resolve("app-user-auth-on.env"),
                "AUTH_APP_USER_AUDIENCE=https://canton.network.global\n",
                StandardCharsets.UTF_8);
        Files.writeString(dirEnv.resolve("splice.env"),
                "APP_PROVIDER_VALIDATOR_ONBOARDING_SECRET=app-provider-secret\n"
                + "APP_USER_VALIDATOR_ONBOARDING_SECRET=app-user-secret\n",
                StandardCharsets.UTF_8);
    }


    @Test
    void theBundlesOwnThreeAreCopiedAndTheFourthIsWritten(@TempDir Path dirTmp)
            throws IOException {
        Path dirBundle = dirTmp.resolve("splice-node");
        writeBundle(dirBundle);
        LocalNetStager stager = new LocalNetStager(dirBundle, dirTmp.resolve("run"),
                LocalNetAuth.ofUnsafe(), LST_ROLE);

        Path fileConf = stager.stage("canton");

        Path dirApp = fileConf.getParent();
        assertTrue(Files.isRegularFile(dirApp.resolve("app-user/on/app.conf")),
                "the bundle's own role is copied");
        String strNew = Files.readString(dirApp.resolve(STR_ROLE_NEW + "/on/app.conf"),
                StandardCharsets.UTF_8);
        assertTrue(strNew.contains("canton.participants." + STR_ROLE_NEW
                + " = ${_participant}"), strNew);
        assertTrue(strNew.contains("databaseName = participant_bank_a"), strNew);
        // NO PORT IS WRITTEN: every one of them is a -C override on this
        // node's own path - LocalNetPorts.mapOverride.
        assertFalse(strNew.contains("port"), strNew);
        assertTrue(Files.isRegularFile(dirApp.resolve(STR_ROLE_NEW + "/on/app-auth.conf")));

        String strConf = Files.readString(fileConf, StandardCharsets.UTF_8);
        assertTrue(strConf.contains("include file(\"" + LocalNetStager.strForwardSlashes(dirApp)
                + "/" + STR_ROLE_NEW + "/on/app.conf\")"), strConf);
        assertTrue(strConf.contains("include file(\"" + LocalNetStager.strForwardSlashes(dirApp)
                + "/" + STR_ROLE_NEW + "/on/app-auth.conf\")"), strConf);
        assertTrue(stager.lstAbsoluteLeft(fileConf).isEmpty(),
                "every include resolves against the staging root");
    }


    @Test
    void theFourthParticipantGetsAValidatorAppAndItsEnvironment(@TempDir Path dirTmp)
            throws IOException {
        Path dirBundle = dirTmp.resolve("splice-node");
        writeBundle(dirBundle);
        LocalNetStager stager = new LocalNetStager(dirBundle, dirTmp.resolve("run"),
                LocalNetAuth.ofUnsafe(), LST_ROLE);

        Path fileConf = stager.stage("splice");

        String strNew = Files.readString(
                fileConf.getParent().resolve(STR_ROLE_NEW + "/on/app.conf"),
                StandardCharsets.UTF_8);
        assertTrue(strNew.contains("canton.validator-apps." + STR_ROLE_NEW
                + "-validator_backend = ${_validator_backend}"), strNew);
        assertTrue(strNew.contains("databaseName = validator_bank_a"), strNew);
        assertTrue(strNew.contains("${BANK_A_PARTY_HINT}"), strNew);

        // THE SV ONBOARDS WHAT THE TOPOLOGY CARRIES - his report of
        // 2026-11-17, `Unknown secret`. The bundle's own list names two.
        String strConf = Files.readString(fileConf, StandardCharsets.UTF_8);
        assertTrue(strConf.contains("canton.sv-apps.sv.expected-validator-onboardings = ["),
                strConf);
        assertTrue(strConf.contains("${APP_PROVIDER_VALIDATOR_ONBOARDING_SECRET}"), strConf);
        assertTrue(strConf.contains("${APP_USER_VALIDATOR_ONBOARDING_SECRET}"), strConf);
        assertTrue(strConf.contains("${BANK_A_VALIDATOR_ONBOARDING_SECRET}"), strConf);
        // THE SV IS NOT IN IT - it onboards no secret of its own.
        assertFalse(strConf.contains("${SV_VALIDATOR_ONBOARDING_SECRET}"), strConf);

        Map<String, String> mapEnv = stager.mapEnv("splice");
        assertEquals("bank_a_raposza-localparty-1", mapEnv.get("BANK_A_PARTY_HINT"));
        assertEquals("https://canton.network.global", mapEnv.get("AUTH_BANK_A_AUDIENCE"));
        assertEquals("ledger-api-user", mapEnv.get("AUTH_BANK_A_VALIDATOR_USER_NAME"));
        assertEquals(STR_ROLE_NEW, mapEnv.get("AUTH_BANK_A_WALLET_ADMIN_USER_NAME"));
        assertEquals("bank-a-validator-onboarding-secret",
                mapEnv.get("BANK_A_VALIDATOR_ONBOARDING_SECRET"));
        // THE BUNDLE'S OWN NAMES ARE NOT TOUCHED.
        assertEquals("https://canton.network.global", mapEnv.get("AUTH_APP_USER_AUDIENCE"));
    }

}
