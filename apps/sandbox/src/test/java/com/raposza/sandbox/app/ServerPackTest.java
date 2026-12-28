// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.labnet.SetupDescription;
import com.raposza.settings.RaposzaSettings;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.GZIPInputStream;

/**
 * Against LabNet's own packing, with a Splice, a Canton, a Java and a
 * classpath that are small files.
 *
 * Author Claude/bentzn
 * Generated 2026-12-23T15:05:19Z
 */
class ServerPackTest {

    private static final String STR_ID_MODEL = "a".repeat(64);

    private static final String STR_ID_EXTRA = "b".repeat(64);

    private static final String STR_KEY_CLASSPATH = "java.class.path";

    private static final String STR_KEY_JAVA = "java.home";

    private static final int N_BLOCK = 512;

    private final Map<String, String> mapWas = new LinkedHashMap<>();

    @TempDir
    private Path dirTmp;


    @BeforeEach
    void machine() throws IOException, NoSuchAlgorithmException {
        // LOADED WHILE java.home IS THE REAL ONE: its settings are read there.
        MessageDigest.getInstance("SHA-256");
        write("settings.properties", RaposzaSettings.STR_KEY_DIR_HOME + "="
                + dirTmp.resolve("home") + "\n" + RaposzaSettings.STR_KEY_DIR_SPLICE + "="
                + dirTmp.resolve("splice") + "\n");
        write("splice/0.11.0/splice-node/bin/splice-node", "#!/bin/sh\n");
        assertTrue(dirTmp.resolve("splice/0.11.0/splice-node/bin/splice-node").toFile()
                .setExecutable(true));
        write("java/release", "JAVA");
        write("sandbox-app.jar", "APP");
        write("canton-3.8.1.jar", "CANTON");
        write("raposza-oidc-app.jar", "OIDC");
        write("work/apps/seller-app.jar", "JAR");
        write("work/web/seller/index.html", "INDEX");
        dar("work/dars/model.dar", "model-1.0.0-" + STR_ID_MODEL);
        set(RaposzaSettings.STR_PROP_FILE, dirTmp.resolve("settings.properties"));
        set(STR_KEY_CLASSPATH, dirTmp.resolve("sandbox-app.jar"));
        set(STR_KEY_JAVA, dirTmp.resolve("java"));
    }


    @AfterEach
    void restore() {
        for (Map.Entry<String, String> entry : mapWas.entrySet()) {
            if (entry.getValue() == null)
                System.clearProperty(entry.getKey());
            else
                System.setProperty(entry.getKey(), entry.getValue());
        }
    }


    private void set(String strKey, Path path) {
        mapWas.put(strKey, System.getProperty(strKey));
        System.setProperty(strKey, path.toString());
    }


    private Path write(String strPath, String strText) throws IOException {
        Path file = dirTmp.resolve(strPath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, strText);
    }


    private void dar(String strPath, String strPackage) throws IOException {
        Path file = dirTmp.resolve(strPath);
        Files.createDirectories(file.getParent());
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(new Attributes.Name("Main-Dalf"),
                strPackage + ".dalf");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(file), manifest)) {
            out.finish();
        }
    }


    private Path fileSetup() throws IOException {
        return write("work/demo.labnet.json", "{\"format\":2,\"name\":\"demo\","
                + "\"splice\":\"0.11.0\",\"web\":{\"domain\":\"demo.localhost\"},"
                + "\"identity\":{\"provider\":\"raposza-oidc\"},"
                + "\"units\":[{\"name\":\"seller\",\"position\":1,\"scope\":\"test\","
                + "\"dars\":[\"dars/model.dar\"],\"users\":[\"operator\"],"
                + "\"apps\":[{\"name\":\"seller-app\",\"jar\":\"apps/seller-app.jar\","
                + "\"health\":\"/h\"}],"
                + "\"web\":{\"host\":\"seller\",\"root\":\"web/seller\","
                + "\"fallback\":\"index.html\"}}],\"standalone\":[]}");
    }


    /** @return the names in a tar.gz; one over 100 bytes is cut, and none here is */
    private static List<String> lstName(Path file) throws IOException {
        List<String> lstOut = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(
                Files.newInputStream(file)))) {
            byte[] arrHeader = new byte[N_BLOCK];
            in.readFully(arrHeader);
            while (arrHeader[0] != 0) {
                lstOut.add(strField(arrHeader, 0, 100));
                long nSize = Long.parseLong(strField(arrHeader, 124, 12).trim(), 8);
                in.skipNBytes((nSize + N_BLOCK - 1) / N_BLOCK * N_BLOCK);
                in.readFully(arrHeader);
            }
        }
        return lstOut;
    }


    private static String strField(byte[] arr, int idxFrom, int cntMax) {
        int cnt = 0;
        while (cnt < cntMax && arr[idxFrom + cnt] != 0) {
            cnt++;
        }
        return new String(arr, idxFrom, cnt, StandardCharsets.UTF_8);
    }


    private static boolean isIn(List<String> lstName, String strEnd) {
        return lstName.stream().anyMatch(strName -> strName.startsWith("labnet-demo/")
                && strName.endsWith(strEnd));
    }


    @Test
    void aSetupOfFilesIsPackedWithoutARepository() throws IOException {
        Path fileOut = dirTmp.resolve("out/labnet-demo.tar.gz");
        List<String> lstLine = new ArrayList<>();

        assertEquals(fileOut, ServerPack.pack(fileSetup(), fileOut,
                dirTmp.resolve("canton-3.8.1.jar"), "3.8.1",
                dirTmp.resolve("raposza-oidc-app.jar"), lstLine::add));

        List<String> lstName = lstName(fileOut);
        for (String strEnd : List.of("/model.dar", "/seller-app.jar", "/index.html",
                "/bin/start.sh", "/setups/demo.labnet.json", "/lib/sandbox-app.jar",
                "/splice/0.11.0/splice-node/bin/splice-node", "/oidc/raposza-oidc-app.jar",
                "/SECRETS.txt")) {
            assertTrue(isIn(lstName, strEnd), strEnd + " in " + lstName);
        }
        // AT THE TOP, by exactly this name: the owner, 2026-12-23.
        assertTrue(lstName.contains("labnet-demo/instructions.md"), lstName.toString());
        // THE NAME THE SERVER LOOKS FOR, whatever the jar is called here.
        assertTrue(isIn(lstName, "/canton-image/canton-open-source-3.8.1.jar"),
                lstName.toString());
        assertFalse(lstLine.isEmpty());
        assertFalse(Files.exists(fileOut.resolveSibling("labnet-demo.tar.gz.part")));
    }


    @Test
    void aDarThatIsNotInTheDescriptionIsNamed() throws IOException {
        Map<String, List<ServerPack.DarLive>> mapLive = new LinkedHashMap<>();
        mapLive.put("seller", List.of(
                new ServerPack.DarLive(STR_ID_MODEL, "model", "1.0.0"),
                new ServerPack.DarLive(STR_ID_EXTRA, "extra", "2.0.0"),
                new ServerPack.DarLive("c", "splice-amulet", "0.1.15"),
                new ServerPack.DarLive("d", "canton-builtin-admin-workflow-ping", "3.8.1")));
        // ANOTHER PARTICIPANT'S does not vouch for this one's.
        mapLive.put("sv", List.of(new ServerPack.DarLive(STR_ID_MODEL, "model", "1.0.0")));

        assertEquals(List.of("seller: extra 2.0.0", "sv: model 1.0.0"),
                ServerPack.lstDarOutside(SetupDescription.read(fileSetup()), mapLive));
    }


    @Test
    void aStepIsShortAndWindowsPacksNothing() {
        assertEquals("packed lib/a.jar",
                ServerPack.strStep("  packed   lib/a.jar  sha256 00ff  from /x/a.jar"));
        assertTrue(ServerPack.strStep("x".repeat(200)).length() < 90);
        assertTrue(ServerPack.isPackable("Linux"));
        assertFalse(ServerPack.isPackable("Windows 11"));
    }
}
