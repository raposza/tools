// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raposza.labnet.SetupDescription;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * The description file as the Sandbox writes it, read back by raposza-labnet's
 * own reader - which is the only judge of the format.
 *
 * Author Claude/bentzn
 */
class SetupDocTest {

    private static final String STR_UNIT_A = "app-provider";

    private static final String STR_UNIT_B = "app-user";


    private static SetupDoc docWithTwoUnits() {
        SetupDoc doc = SetupDoc.ofNew("demo", "0.11.0");
        doc.seedUnits(List.of(
                new SetupDoc.UnitSeed(STR_UNIT_A, 1, true, List.of("dars/a.dar"),
                        List.of("alice")),
                new SetupDoc.UnitSeed(STR_UNIT_B, 2, false, List.of(), List.of("bob"))));
        return doc;
    }


    private static SetupDoc.AppEntry app(String strName, String strUser, List<String> lstLink) {
        return new SetupDoc.AppEntry(strName, "apps/" + strName + ".jar", "/actuator/health",
                strUser, lstLink, Map.of("some.key", "value"), Map.of());
    }


    @Test
    void whatTheSandboxWritesLabNetReads(@TempDir Path dirTmp) throws IOException {
        SetupDoc doc = docWithTwoUnits();
        doc.putApp(null, app("mock", null, List.of()));
        doc.putApp(STR_UNIT_A, app("provider-api", "alice", List.of("mock")));
        doc.putApp(STR_UNIT_A, app("provider-reports", "alice", List.of("provider-api")));
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);

        SetupDescription setup = doc.write(file);

        assertEquals("demo", setup.strName());
        assertEquals("0.11.0", setup.strSplice());
        assertEquals(List.of("sv", STR_UNIT_A, STR_UNIT_B), setup.lstRole());
        assertEquals(1, setup.lstStandalone().size());
        SetupDescription.Unit unit = setup.lstUnit().get(0);
        assertTrue(unit.flagPqs());
        assertEquals(2, unit.lstApp().size());
        assertEquals("provider-reports", unit.lstApp().get(1).strName());
        assertEquals(List.of("provider-api"), unit.lstApp().get(1).lstLink());
        assertEquals(dirTmp.resolve("apps/provider-api.jar"), unit.lstApp().get(0).fileJar());
        assertEquals("value", unit.lstApp().get(0).mapSetting().get("some.key"));
        try (java.util.stream.Stream<Path> stream = Files.list(dirTmp)) {
            assertEquals(1L, stream.count(), "only the description file is left");
        }
    }


    @Test
    void aDescriptionLabNetRefusesIsNotWritten(@TempDir Path dirTmp) {
        SetupDoc doc = docWithTwoUnits();
        doc.putApp(STR_UNIT_A, app("provider-api", "nobody", List.of()));
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);

        IllegalArgumentException ex =
                assertThrows(IllegalArgumentException.class, () -> doc.write(file));

        assertTrue(ex.getMessage().contains("nobody"), ex.getMessage());
        assertTrue(ex.getMessage().contains(file.toString()), ex.getMessage());
        assertFalse(Files.exists(file));
    }


    @Test
    void aRefusedWriteLeavesTheFileAsItWas(@TempDir Path dirTmp) throws IOException {
        SetupDoc doc = docWithTwoUnits();
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);
        doc.write(file);
        String strWas = Files.readString(file);
        doc.putApp(STR_UNIT_A, app("provider-api", "alice", List.of("missing")));

        assertThrows(IllegalArgumentException.class, () -> doc.write(file));

        assertEquals(strWas, Files.readString(file));
    }


    @Test
    void aUnitThatStaysKeepsItsApps() {
        SetupDoc doc = docWithTwoUnits();
        doc.putApp(STR_UNIT_A, app("provider-api", "alice", List.of()));
        doc.putApp(STR_UNIT_B, app("user-api", "bob", List.of()));

        doc.seedUnits(List.of(new SetupDoc.UnitSeed(STR_UNIT_A, 1, false,
                List.of("dars/b.dar"), List.of("alice", "carol"))));

        assertEquals(List.of(STR_UNIT_A), doc.lstUnit());
        assertEquals(1, doc.lstApp(STR_UNIT_A).size());
        assertEquals("provider-api", doc.lstApp(STR_UNIT_A).get(0).strName());
        assertTrue(doc.lstApp(STR_UNIT_B).isEmpty());
    }


    @Test
    void anAppIsReplacedWhereItStandsAndHeldOnce() {
        SetupDoc doc = docWithTwoUnits();
        doc.putApp(STR_UNIT_A, app("one", "alice", List.of()));
        doc.putApp(STR_UNIT_A, app("two", "alice", List.of()));

        doc.putApp(STR_UNIT_A, new SetupDoc.AppEntry("one", "apps/other.jar", "/up", "alice",
                List.of(), Map.of(), Map.of()));
        assertEquals("one", doc.lstApp(STR_UNIT_A).get(0).strName());
        assertEquals("apps/other.jar", doc.lstApp(STR_UNIT_A).get(0).strJar());
        assertTrue(doc.lstApp(STR_UNIT_A).get(0).mapSetting().isEmpty());

        doc.putApp(STR_UNIT_B, app("two", "bob", List.of()));
        assertEquals(1, doc.lstApp(STR_UNIT_A).size());
        assertEquals("two", doc.lstApp(STR_UNIT_B).get(0).strName());

        assertTrue(doc.removeApp("two"));
        assertFalse(doc.removeApp("two"));
        assertThrows(IllegalArgumentException.class,
                () -> doc.putApp("no-such-unit", app("three", null, List.of())));
    }


    @Test
    void aFileIsOpenedEditedAndWrittenWithWhatTheSandboxDoesNotEdit(@TempDir Path dirTmp)
            throws IOException {
        Path file = dirTmp.resolve("demo" + SetupDoc.STR_SUFFIX);
        Files.writeString(file, "{\"format\":2,\"name\":\"demo\",\"splice\":\"0.11.0\","
                + "\"web\":{\"domain\":\"demo.local\"},"
                + "\"identity\":{\"provider\":\"raposza-oidc\"},"
                + "\"units\":[{\"name\":\"intermediary\",\"position\":3,"
                + "\"scope\":\"deliverable\",\"users\":[\"operator\"],"
                + "\"apps\":[{\"name\":\"intermediary-api\",\"jar\":\"apps/api.jar\","
                + "\"health\":\"/actuator/health\",\"user\":\"operator\"}],"
                + "\"web\":{\"host\":\"intermediary\",\"root\":\"web/intermediary\","
                + "\"fallback\":\"index.html\","
                + "\"forward\":{\"/api\":\"intermediary-api\"}}}]}");

        SetupDoc doc = SetupDoc.read(file);
        doc.putApp("intermediary", app("intermediary-reports", "operator",
                List.of("intermediary-api")));
        SetupDescription setup = doc.write(file);

        SetupDescription.Unit unit = setup.lstUnit().get(0);
        assertEquals("demo.local", setup.strDomainWeb());
        assertEquals(SetupDescription.STR_SCOPE_DELIVERABLE, unit.strScope());
        assertEquals(2, unit.lstApp().size());
        assertEquals("intermediary", unit.front().strHost());
        assertEquals("intermediary-api", unit.front().mapForward().get("/api"));
    }


    @Test
    void onlyTheUnitsTheFileDoesNotHaveAreAdded() {
        SetupDoc doc = docWithTwoUnits();
        doc.putApp(STR_UNIT_A, app("provider-api", "alice", List.of()));

        doc.addUnits(List.of(
                new SetupDoc.UnitSeed(STR_UNIT_A, 9, false, List.of(), List.of()),
                new SetupDoc.UnitSeed("third", 3, false, List.of(), List.of())));

        assertEquals(List.of(STR_UNIT_A, STR_UNIT_B, "third"), doc.lstUnit());
        assertEquals(List.of("alice"), doc.lstUser(STR_UNIT_A), "the unit that was there");
        assertEquals(1, doc.lstApp(STR_UNIT_A).size());

        doc.addUser("third", "carol");
        doc.addUser("third", "carol");
        assertEquals(List.of("carol"), doc.lstUser("third"));
        assertThrows(IllegalArgumentException.class, () -> doc.addUser("none", "carol"));
    }


    private static SetupDoc.UnitSeed seed(String strName, int nPosition) {
        return new SetupDoc.UnitSeed(strName, nPosition, false, List.of(), List.of());
    }


    /** A position held twice is what the merge of two sets of participants gave. */
    @Test
    void aDescriptionFitsAWindowThatRunsItsParticipantsWhereItHasThem() {
        SetupDoc doc = docWithTwoUnits();

        assertEquals(Map.of(STR_UNIT_A, 1, STR_UNIT_B, 2), doc.mapPosition());
        assertNull(doc.strMisfitOf(List.of(seed(STR_UNIT_A, 1), seed(STR_UNIT_B, 2))));
        assertNull(doc.strMisfitOf(List.of(seed(STR_UNIT_A, 1), seed(STR_UNIT_B, 2),
                seed("third", 3))));

        String strMisfit = doc.strMisfitOf(List.of(seed(STR_UNIT_A, 1), seed("buyer", 2)));
        assertTrue(strMisfit.contains(STR_UNIT_B + " at position 2"), strMisfit);
        assertFalse(strMisfit.contains(STR_UNIT_A), strMisfit);
        assertNotNull(doc.strMisfitOf(List.of(seed(STR_UNIT_A, 2), seed(STR_UNIT_B, 1))));
        assertNull(SetupDoc.ofNew("demo", "0.11.0").strMisfitOf(List.of()));
    }


    @Test
    void aCopyIsItsOwn() {
        SetupDoc doc = docWithTwoUnits();
        SetupDoc docCopy = doc.copy();
        docCopy.putApp(STR_UNIT_A, app("provider-api", "alice", List.of()));

        assertTrue(doc.lstApp(STR_UNIT_A).isEmpty());
        assertEquals(1, docCopy.lstApp(STR_UNIT_A).size());
    }


    @Test
    void aPathIsRestatedFromTheNewDirectoryAndACoordinateStays(@TempDir Path dirTmp)
            throws IOException {
        SetupDoc doc = docWithTwoUnits();
        doc.putApp(STR_UNIT_A, app("provider-api", "alice", List.of()));
        doc.putApp(STR_UNIT_B, new SetupDoc.AppEntry("user-api",
                "com.raposza.demo:buyer-app:0.1.0", "/actuator/health", "bob", List.of(),
                Map.of(), Map.of()));
        Path dirFrom = dirTmp.resolve("a");
        Path dirTo = dirTmp.resolve("b/c");

        SetupDoc docMoved = doc.rebased(dirFrom, dirTo);

        assertEquals("../../a/apps/provider-api.jar", docMoved.lstApp(STR_UNIT_A).get(0).strJar());
        assertEquals("com.raposza.demo:buyer-app:0.1.0",
                docMoved.lstApp(STR_UNIT_B).get(0).strJar());
        assertEquals("apps/provider-api.jar", doc.lstApp(STR_UNIT_A).get(0).strJar());

        docMoved.removeApp("user-api");
        SetupDescription setup = docMoved.write(dirTo.resolve("demo" + SetupDoc.STR_SUFFIX));
        assertEquals(dirFrom.resolve("apps/provider-api.jar"),
                setup.lstUnit().get(0).lstApp().get(0).fileJar());
        assertEquals(dirFrom.resolve("dars/a.dar"), setup.lstUnit().get(0).lstDar().get(0));
    }
}
