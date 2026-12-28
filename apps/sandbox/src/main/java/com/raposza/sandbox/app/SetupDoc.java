// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.raposza.labnet.LocalNetUi;
import com.raposza.labnet.SetupArtifacts;
import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupIdentity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The description file of a setup, format 2, as the Sandbox edits it.
 *
 * THE FILE IS THE MODEL - his word of 2026-12-16: nothing runs until Start,
 * so what the app-server tab edits is written to the description file at
 * Start. This class holds the file's own JSON and changes it in place, so a
 * key the Sandbox does not edit - a unit's `web`, a `scope` - survives an
 * open, an edit and a write.
 *
 * THE FORMAT IS NOT THIS CLASS'S. It is raposza-labnet's
 * {@link SetupDescription} that reads it, and {@link #write} keeps a file
 * only when that reader takes it: the Sandbox cannot write a description
 * LabNet would refuse.
 *
 * WHAT COMES FROM THE WINDOW is {@link #seedUnits}: the participants, their
 * positions, PQS, DARs and users. WHAT THE TAB ADDS is the apps -
 * {@link #putApp} and {@link #removeApp} - a unit's app servers and the
 * standalone apps.
 *
 * Author Claude/bentzn
 */
public final class SetupDoc {

    /** What a description file's name ends in. */
    public static final String STR_SUFFIX = ".labnet.json";

    /** `splice` of a description no window has started yet. */
    public static final String STR_SPLICE_UNKNOWN = "unknown";

    private static final String STR_SUFFIX_PART = ".part";

    private static final String STR_KEY_UNITS = "units";

    private static final String STR_KEY_STANDALONE = "standalone";

    private static final String STR_KEY_APPS = "apps";

    private static final String STR_KEY_NAME = "name";

    private static final ObjectMapper MAPPER =
            new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private final ObjectNode nodeRoot;


    /**
     * One app as the file states it: a unit's app server, or a standalone
     * app.
     *
     * @param strName the app's name, held once in the file
     * @param strJar a path relative to the file, or a Maven coordinate
     * @param strHealth the path that answers 200 when the app is up
     * @param strUser an app server's user, one of its unit's users; null for
     *        a standalone app, and to take the unit's first
     * @param lstLink the apps it calls
     * @param mapSetting properties handed to the app unchanged
     * @param mapSecret property name to a secret's reference
     */
    public record AppEntry(String strName, String strJar, String strHealth, String strUser,
            List<String> lstLink, Map<String, String> mapSetting,
            Map<String, String> mapSecret) {

        public AppEntry {
            lstLink = lstLink == null ? List.of() : List.copyOf(lstLink);
            mapSetting = Collections.unmodifiableMap(new LinkedHashMap<>(
                    mapSetting == null ? Map.of() : mapSetting));
            mapSecret = Collections.unmodifiableMap(new LinkedHashMap<>(
                    mapSecret == null ? Map.of() : mapSecret));
        }
    }


    /**
     * What the window knows of one participant that is not `sv`.
     *
     * @param strName the participant's name
     * @param nPosition its index among the participants; `sv` is 0
     * @param flagPqs whether PQS runs on it
     * @param lstDar its DARs, each a path relative to the file or a Maven
     *        coordinate, in upload order
     * @param lstUser its users
     */
    public record UnitSeed(String strName, int nPosition, boolean flagPqs, List<String> lstDar,
            List<String> lstUser) {

        public UnitSeed {
            lstDar = lstDar == null ? List.of() : List.copyOf(lstDar);
            lstUser = lstUser == null ? List.of() : List.copyOf(lstUser);
        }
    }


    private SetupDoc(ObjectNode nodeRootNew) {
        this.nodeRoot = nodeRootNew;
    }


    /**
     * @param strName the setup's name
     * @param strSplice THE Splice version
     * @return a description with no unit and no app, on the default web
     *         domain and Raposza OIDC
     */
    public static SetupDoc ofNew(String strName, String strSplice) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("format", SetupDescription.N_FORMAT);
        node.put(STR_KEY_NAME, strName);
        node.put("splice", strSplice);
        node.putObject("web").put("domain", LocalNetUi.STR_DOMAIN_DEFAULT);
        node.putObject("identity").put("provider", SetupIdentity.STR_PROVIDER);
        node.putArray(STR_KEY_UNITS);
        node.putArray(STR_KEY_STANDALONE);
        return new SetupDoc(node);
    }


    /**
     * @param file a description file
     * @return what it states, to edit
     * @throws IOException when the file cannot be read
     * @throws IllegalArgumentException when raposza-labnet refuses it; the
     *         message names the file and the place in it
     */
    public static SetupDoc read(Path file) throws IOException {
        SetupDescription.read(file);
        JsonNode node = MAPPER.readTree(Files.readAllBytes(file));
        return new SetupDoc((ObjectNode) node);
    }


    public String strName() {
        return nodeRoot.path(STR_KEY_NAME).asText();
    }


    public String strSplice() {
        return nodeRoot.path("splice").asText();
    }


    /**
     * @param strSplice THE Splice version the window starts
     */
    public void useSplice(String strSplice) {
        nodeRoot.put("splice", strSplice);
    }


    /**
     * The units as the window has them now. A unit whose name stays keeps
     * everything the window does not state - its apps, its `web`, its
     * `scope`; a unit the window no longer has goes, with its apps; a new
     * one comes with the scope `test`.
     *
     * @param lstSeed the participants that are not `sv`, in their order
     */
    public void seedUnits(List<UnitSeed> lstSeed) {
        ArrayNode arrWas = arrOf(nodeRoot, STR_KEY_UNITS);
        ArrayNode arrNew = MAPPER.createArrayNode();
        for (UnitSeed seed : lstSeed) {
            ObjectNode nodeUnit = null;
            for (JsonNode nodeWas : arrWas) {
                if (seed.strName().equals(nodeWas.path(STR_KEY_NAME).asText()))
                    nodeUnit = (ObjectNode) nodeWas;
            }
            if (nodeUnit == null) {
                nodeUnit = MAPPER.createObjectNode();
                nodeUnit.put(STR_KEY_NAME, seed.strName());
                nodeUnit.put("scope", SetupDescription.STR_SCOPE_TEST);
            }
            nodeUnit.put("position", seed.nPosition());
            nodeUnit.put("pqs", seed.flagPqs());
            putTexts(nodeUnit, "dars", seed.lstDar());
            putTexts(nodeUnit, "users", seed.lstUser());
            arrNew.add(nodeUnit);
        }
        nodeRoot.set(STR_KEY_UNITS, arrNew);
    }


    /**
     * @return a description of its own with the same content
     */
    public SetupDoc copy() {
        return new SetupDoc(nodeRoot.deepCopy());
    }


    /**
     * Adds the units the file does not have, and touches no other: a file
     * that was opened states its own units.
     *
     * @param lstSeed the participants that are not `sv`
     */
    public void addUnits(List<UnitSeed> lstSeed) {
        ArrayNode arrUnit = arrOf(nodeRoot, STR_KEY_UNITS);
        for (UnitSeed seed : lstSeed) {
            if (nodeUnitOf(seed.strName()) != null)
                continue;
            ObjectNode nodeUnit = arrUnit.addObject();
            nodeUnit.put(STR_KEY_NAME, seed.strName());
            nodeUnit.put("scope", SetupDescription.STR_SCOPE_TEST);
            nodeUnit.put("position", seed.nPosition());
            nodeUnit.put("pqs", seed.flagPqs());
            putTexts(nodeUnit, "dars", seed.lstDar());
            putTexts(nodeUnit, "users", seed.lstUser());
        }
    }


    /**
     * @param strUnit a unit's name
     * @return its users, in file order; none for a unit the file does not have
     */
    public List<String> lstUser(String strUnit) {
        List<String> lstOut = new ArrayList<>();
        ObjectNode nodeUnit = nodeUnitOf(strUnit);
        if (nodeUnit == null)
            return lstOut;
        for (JsonNode nodeUser : nodeUnit.path("users")) {
            lstOut.add(nodeUser.asText());
        }
        return lstOut;
    }


    /**
     * @param strUnit a unit's name
     * @param strUser a user the unit gets when it does not have it
     * @throws IllegalArgumentException for a unit the file does not have
     */
    public void addUser(String strUnit, String strUser) {
        ObjectNode nodeUnit = nodeUnitOf(strUnit);
        if (nodeUnit == null)
            throw new IllegalArgumentException("no unit named " + strUnit);
        if (!lstUser(strUnit).contains(strUser))
            arrOf(nodeUnit, "users").add(strUser);
    }


    /**
     * The same description for a file in another directory: every path the
     * file states - a jar, a DAR, a web root - is relative to the file, so
     * each is restated from the new place. A Maven coordinate stays.
     *
     * @param dirFrom the directory of the file this description is read from
     * @param dirTo the directory of the file it will be written to
     * @return a description of its own
     * @throws IllegalArgumentException when a path cannot be reached from
     *         the new directory
     */
    public SetupDoc rebased(Path dirFrom, Path dirTo) {
        SetupDoc docOut = copy();
        Path dirFromAbs = dirFrom.toAbsolutePath().normalize();
        Path dirToAbs = dirTo.toAbsolutePath().normalize();
        for (JsonNode nodeApp : arrOf(docOut.nodeRoot, STR_KEY_STANDALONE)) {
            rebase((ObjectNode) nodeApp, "jar", dirFromAbs, dirToAbs);
        }
        for (JsonNode nodeUnit : arrOf(docOut.nodeRoot, STR_KEY_UNITS)) {
            for (JsonNode nodeApp : arrOf((ObjectNode) nodeUnit, STR_KEY_APPS)) {
                rebase((ObjectNode) nodeApp, "jar", dirFromAbs, dirToAbs);
            }
            List<String> lstDar = new ArrayList<>();
            for (JsonNode nodeDar : nodeUnit.path("dars")) {
                lstDar.add(strRebased(nodeDar.asText(), dirFromAbs, dirToAbs));
            }
            putTexts((ObjectNode) nodeUnit, "dars", lstDar);
            JsonNode nodeFront = nodeUnit.get("web");
            if (nodeFront instanceof ObjectNode nodeFrontObject)
                rebase(nodeFrontObject, "root", dirFromAbs, dirToAbs);
        }
        return docOut;
    }


    /**
     * @return the units' names, in file order
     */
    public List<String> lstUnit() {
        List<String> lstOut = new ArrayList<>();
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            lstOut.add(nodeUnit.path(STR_KEY_NAME).asText());
        }
        return lstOut;
    }


    /**
     * @return how many app servers and standalone apps it has
     */
    public int cntApp() {
        int cntOut = arrOf(nodeRoot, STR_KEY_STANDALONE).size();
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            cntOut += nodeUnit.path(STR_KEY_APPS).size();
        }
        return cntOut;
    }


    /**
     * @return whether a unit or a standalone app has a web front
     */
    public boolean isFrontAny() {
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            if (nodeUnit.hasNonNull("web"))
                return true;
        }
        for (JsonNode nodeApp : arrOf(nodeRoot, STR_KEY_STANDALONE)) {
            if (nodeApp.hasNonNull("web"))
                return true;
        }
        return false;
    }


    /**
     * @return whether it states anything a start does beside the stack: an
     *         app, a web front or a DAR
     */
    public boolean isAnyStated() {
        if (cntApp() > 0 || isFrontAny())
            return true;
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            if (!nodeUnit.path("dars").isEmpty())
                return true;
        }
        return false;
    }


    /**
     * @return the host of each web front, units first, in file order
     */
    public List<String> lstHostWeb() {
        List<JsonNode> lstNode = new ArrayList<>();
        arrOf(nodeRoot, STR_KEY_UNITS).forEach(lstNode::add);
        arrOf(nodeRoot, STR_KEY_STANDALONE).forEach(lstNode::add);
        List<String> lstOut = new ArrayList<>();
        for (JsonNode node : lstNode) {
            JsonNode nodeHost = node.path("web").path("host");
            if (nodeHost.isTextual())
                lstOut.add(nodeHost.asText());
        }
        return lstOut;
    }


    /**
     * @return each unit's name to its position, in file order
     */
    public Map<String, Integer> mapPosition() {
        Map<String, Integer> mapOut = new LinkedHashMap<>();
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            mapOut.put(nodeUnit.path(STR_KEY_NAME).asText(),
                    Integer.valueOf(nodeUnit.path("position").asInt()));
        }
        return mapOut;
    }


    /**
     * WHETHER A WINDOW CAN RUN THIS DESCRIPTION. Its units are participants,
     * and a window's participants are settled before it opens: a unit the
     * window does not run has nowhere to go, and one it runs at another
     * position is another port block. Adding the window's participants beside
     * such units gave a file with a position held twice, which LabNet refuses
     * at Start.
     *
     * @param lstSeed the participants the window runs
     * @return what does not fit, as the end of a sentence, or null when every
     *         unit is one of the window's
     */
    public String strMisfitOf(List<UnitSeed> lstSeed) {
        Map<String, Integer> mapWindow = new LinkedHashMap<>();
        for (UnitSeed seed : lstSeed) {
            mapWindow.put(seed.strName(), Integer.valueOf(seed.nPosition()));
        }
        List<String> lstOther = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : mapPosition().entrySet()) {
            if (!entry.getValue().equals(mapWindow.get(entry.getKey())))
                lstOther.add(entry.getKey() + " at position " + entry.getValue());
        }
        if (lstOther.isEmpty())
            return null;
        return "it is for participants this window does not run: "
                + String.join(", ", lstOther);
    }


    /**
     * @param strUnit a unit's name, or null for the standalone apps
     * @return its apps, in file order; none for a unit the file does not have
     */
    public List<AppEntry> lstApp(String strUnit) {
        List<AppEntry> lstOut = new ArrayList<>();
        ArrayNode arrApp = arrAppsOf(strUnit);
        if (arrApp == null)
            return lstOut;
        for (JsonNode nodeApp : arrApp) {
            lstOut.add(entryOf(nodeApp));
        }
        return lstOut;
    }


    /**
     * Adds an app, or replaces the one of its name. An app's name is held
     * once in the file: an app of that name in the same list is replaced
     * where it stands, and one anywhere else is taken out first.
     *
     * @param strUnit the unit whose app server it is, or null for a
     *        standalone app
     * @param app the app
     * @throws IllegalArgumentException for a unit the file does not have
     */
    public void putApp(String strUnit, AppEntry app) {
        ArrayNode arrApp = arrAppsOf(strUnit);
        if (arrApp == null)
            throw new IllegalArgumentException("no unit named " + strUnit);
        for (int idxApp = 0; idxApp < arrApp.size(); idxApp++) {
            if (app.strName().equals(arrApp.get(idxApp).path(STR_KEY_NAME).asText())) {
                fill((ObjectNode) arrApp.get(idxApp), app, strUnit == null);
                return;
            }
        }
        removeApp(app.strName());
        ObjectNode nodeApp = arrApp.addObject();
        if (strUnit == null)
            nodeApp.put("scope", SetupDescription.STR_SCOPE_STANDALONE);
        fill(nodeApp, app, strUnit == null);
    }


    /**
     * @param strName an app's name
     * @return whether the file had it
     */
    public boolean removeApp(String strName) {
        List<ArrayNode> lstArr = new ArrayList<>();
        lstArr.add(arrOf(nodeRoot, STR_KEY_STANDALONE));
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            lstArr.add(arrOf((ObjectNode) nodeUnit, STR_KEY_APPS));
        }
        boolean flagFound = false;
        for (ArrayNode arrApp : lstArr) {
            Iterator<JsonNode> itApp = arrApp.iterator();
            while (itApp.hasNext()) {
                if (strName.equals(itApp.next().path(STR_KEY_NAME).asText())) {
                    itApp.remove();
                    flagFound = true;
                }
            }
        }
        return flagFound;
    }


    /**
     * @return the file's text
     */
    public String strJson() {
        try {
            return MAPPER.writeValueAsString(nodeRoot) + "\n";
        }
        catch (JsonProcessingException ex) {
            throw new IllegalStateException("the description cannot be written: "
                    + ex.getOriginalMessage(), ex);
        }
    }


    /**
     * Writes the file, and keeps it only when raposza-labnet reads it. The
     * text goes beside the file first, so its relative paths mean what they
     * will mean, and a refused description leaves the file as it was.
     *
     * @param file where to write, by convention `<setup>.labnet.json`
     * @return the description as raposza-labnet read it
     * @throws IOException when the file cannot be written
     * @throws IllegalArgumentException when raposza-labnet refuses it; the
     *         message names the file and the place in it
     */
    public SetupDescription write(Path file) throws IOException {
        Path fileAbs = file.toAbsolutePath().normalize();
        Path dirParent = fileAbs.getParent();
        if (dirParent != null)
            Files.createDirectories(dirParent);
        Path filePart = fileAbs.resolveSibling(fileAbs.getFileName() + STR_SUFFIX_PART);
        Files.writeString(filePart, strJson(), StandardCharsets.UTF_8);
        try {
            SetupDescription.read(filePart);
        }
        catch (IllegalArgumentException ex) {
            Files.deleteIfExists(filePart);
            throw new IllegalArgumentException(String.valueOf(ex.getMessage())
                    .replace(filePart.toString(), fileAbs.toString()), ex);
        }
        Files.move(filePart, fileAbs, StandardCopyOption.REPLACE_EXISTING);
        return SetupDescription.read(fileAbs);
    }


    private ArrayNode arrAppsOf(String strUnit) {
        if (strUnit == null)
            return arrOf(nodeRoot, STR_KEY_STANDALONE);
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            if (strUnit.equals(nodeUnit.path(STR_KEY_NAME).asText()))
                return arrOf((ObjectNode) nodeUnit, STR_KEY_APPS);
        }
        return null;
    }


    private ObjectNode nodeUnitOf(String strUnit) {
        for (JsonNode nodeUnit : arrOf(nodeRoot, STR_KEY_UNITS)) {
            if (nodeUnit.path(STR_KEY_NAME).asText().equals(strUnit))
                return (ObjectNode) nodeUnit;
        }
        return null;
    }


    private static void rebase(ObjectNode node, String strKey, Path dirFromAbs, Path dirToAbs) {
        JsonNode nodeValue = node.get(strKey);
        if (nodeValue != null && nodeValue.isTextual())
            node.put(strKey, strRebased(nodeValue.asText(), dirFromAbs, dirToAbs));
    }


    private static String strRebased(String strValue, Path dirFromAbs, Path dirToAbs) {
        if (SetupArtifacts.isCoordinate(strValue))
            return strValue;
        try {
            return dirToAbs.relativize(dirFromAbs.resolve(strValue).normalize()).toString()
                    .replace('\\', '/');
        }
        catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(strValue + " cannot be reached from " + dirToAbs,
                    ex);
        }
    }


    private static ArrayNode arrOf(ObjectNode node, String strKey) {
        JsonNode nodeValue = node.get(strKey);
        if (nodeValue instanceof ArrayNode arrValue)
            return arrValue;
        return node.putArray(strKey);
    }


    private static void putTexts(ObjectNode node, String strKey, List<String> lstText) {
        ArrayNode arr = node.putArray(strKey);
        for (String strText : lstText) {
            arr.add(strText);
        }
    }


    private static void fill(ObjectNode nodeApp, AppEntry app, boolean flagStandalone) {
        nodeApp.put(STR_KEY_NAME, app.strName());
        nodeApp.put("jar", app.strJar());
        nodeApp.put("health", app.strHealth());
        nodeApp.remove("user");
        if (!flagStandalone && app.strUser() != null)
            nodeApp.put("user", app.strUser());
        nodeApp.remove("links");
        if (!app.lstLink().isEmpty())
            putTexts(nodeApp, "links", app.lstLink());
        putMap(nodeApp, "settings", app.mapSetting());
        putMap(nodeApp, "secrets", app.mapSecret());
    }


    private static void putMap(ObjectNode nodeApp, String strKey, Map<String, String> map) {
        nodeApp.remove(strKey);
        if (map.isEmpty())
            return;
        ObjectNode nodeMap = nodeApp.putObject(strKey);
        for (Map.Entry<String, String> entry : map.entrySet()) {
            nodeMap.put(entry.getKey(), entry.getValue());
        }
    }


    private static AppEntry entryOf(JsonNode nodeApp) {
        List<String> lstLink = new ArrayList<>();
        for (JsonNode nodeLink : nodeApp.path("links")) {
            lstLink.add(nodeLink.asText());
        }
        JsonNode nodeUser = nodeApp.get("user");
        return new AppEntry(nodeApp.path(STR_KEY_NAME).asText(), nodeApp.path("jar").asText(),
                nodeApp.path("health").asText(), nodeUser == null ? null : nodeUser.asText(),
                lstLink, mapOf(nodeApp.path("settings")), mapOf(nodeApp.path("secrets")));
    }


    private static Map<String, String> mapOf(JsonNode nodeMap) {
        Map<String, String> mapOut = new LinkedHashMap<>();
        Iterator<Map.Entry<String, JsonNode>> itField = nodeMap.fields();
        while (itField.hasNext()) {
            Map.Entry<String, JsonNode> entry = itField.next();
            mapOut.put(entry.getKey(), entry.getValue().asText());
        }
        return mapOut;
    }
}
