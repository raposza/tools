// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.app;

import com.raposza.labnet.SetupDescription;
import com.raposza.labnet.SetupIdentity;
import com.raposza.labnet.SetupSecrets;
import com.raposza.runtime.process.AppSpec;

import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What each app of a description is started with: one {@link AppSpec} per
 * standalone app and per app server, for raposza-runtime's `AppSupervisor`.
 *
 * THE NAMES ARE THE FORMAT'S, section 3 of `description-format-v2.md`, the
 * same at every stage: `server.port` and `server.address`, `raposza.app.name`,
 * `raposza.unit.*` for a unit's app server, one `raposza.link.<name>.url` per
 * link, then the file's own `settings`. Where a setting has the name of a
 * wired property, the wired one wins: where an app listens is the stage's to
 * choose.
 *
 * THE SAME ON BOTH TOPOLOGIES. This class knows no topology: the window says
 * what it knows of each unit - {@link UnitFacts} - and a fact it does not
 * have is a property the app does not get. A plain Sandbox has no validator
 * and no scan; a unit without PQS has none of the three `pqs` properties.
 *
 * RAPOSZA-LABNET WIRES THE SAME NAMES in its `SetupRunner`, which runs a
 * whole setup from the file and is not what the Sandbox starts. The names are
 * held twice until the Sandbox is a client of LabNet's control interface.
 *
 * Author Claude/bentzn
 */
public final class AppWiring {

    /** Every app binds loopback: it is reached by a link or through a front. */
    public static final String STR_HOST = "127.0.0.1";

    /** Under the run directory, one directory per app. */
    public static final String STR_DIR_APPS = "apps";


    /**
     * What the window knows of one unit. A null is a fact it does not have.
     *
     * @param strLedgerHost where the unit's gRPC Ledger API is
     * @param nPortLedger its port
     * @param strUrlJson the unit's JSON Ledger API
     * @param strUrlValidator the unit's validator, or null
     * @param strUrlScan the network's scan, or null
     * @param strJdbcPqs the unit's PQS database, or null without PQS
     * @param strUserPqs its user, or null without PQS
     * @param strPasswordPqs its password, or null without PQS
     */
    public record UnitFacts(String strLedgerHost, int nPortLedger, String strUrlJson,
            String strUrlValidator, String strUrlScan, String strJdbcPqs, String strUserPqs,
            String strPasswordPqs) {
    }


    /**
     * The identity provider the app servers sign in at.
     *
     * @param strIssuer its issuer
     * @param strAudience the audience the participants demand
     * @param mapSecretClient an app server's name to the secret of its
     *        client, which is named as the app
     * @param mapUrlCallback an app server's name to where a person's sign-in
     *        through it returns, {@link AppFronts#strUrlCallback}; an app
     *        nothing is forwarded to is not in it
     */
    public record IdentityFacts(String strIssuer, String strAudience,
            Map<String, String> mapSecretClient, Map<String, String> mapUrlCallback) {

        public IdentityFacts {
            mapSecretClient = Collections.unmodifiableMap(new LinkedHashMap<>(
                    mapSecretClient == null ? Map.of() : mapSecretClient));
            mapUrlCallback = Collections.unmodifiableMap(new LinkedHashMap<>(
                    mapUrlCallback == null ? Map.of() : mapUrlCallback));
        }
    }


    private AppWiring() {
    }


    /**
     * @param setup the description
     * @param mapPortApp an app's name to where it listens
     * @param mapUnit a unit's name to what the window knows of it; needed for
     *        every unit that has an app server
     * @param identity the identity provider, or null for none: then nothing
     *        of `raposza.unit.oidc.*` is wired
     * @param dirRun the run directory
     * @param fileSecrets the setup's secrets file
     * @return the specs, standalone apps first, each group in file order
     * @throws IllegalArgumentException when an app has no port, a unit with
     *         an app server has no facts, or a secret's reference does not
     *         resolve
     */
    public static List<AppSpec> lstSpec(SetupDescription setup, Map<String, Integer> mapPortApp,
            Map<String, UnitFacts> mapUnit, IdentityFacts identity, Path dirRun,
            Path fileSecrets) {
        List<AppSpec> lstOut = new ArrayList<>();
        for (SetupDescription.Standalone standalone : setup.lstStandalone()) {
            lstOut.add(spec(standalone.strName(), standalone.app(), new LinkedHashMap<>(),
                    Map.of(), mapPortApp, dirRun, fileSecrets));
        }
        for (SetupDescription.Unit unit : setup.lstUnit()) {
            if (unit.lstApp().isEmpty())
                continue;
            UnitFacts facts = mapUnit.get(unit.strName());
            if (facts == null)
                throw new IllegalArgumentException("nothing is known of the unit "
                        + unit.strName() + ", which has app servers");
            Map<String, String> mapProp = new LinkedHashMap<>();
            mapProp.put("raposza.unit.name", unit.strName());
            mapProp.put("raposza.unit.ledger.host", facts.strLedgerHost());
            mapProp.put("raposza.unit.ledger.port", String.valueOf(facts.nPortLedger()));
            putKnown(mapProp, "raposza.unit.ledger.json-url", facts.strUrlJson());
            putKnown(mapProp, "raposza.unit.validator.url", facts.strUrlValidator());
            putKnown(mapProp, "raposza.unit.scan.url", facts.strUrlScan());
            // ABSENT WITHOUT PQS - format 2, section 3.
            if (facts.strJdbcPqs() != null) {
                mapProp.put("raposza.unit.pqs.jdbc-url", facts.strJdbcPqs());
                putKnown(mapProp, "raposza.unit.pqs.user", facts.strUserPqs());
                putKnown(mapProp, "raposza.unit.pqs.password", facts.strPasswordPqs());
            }
            for (SetupDescription.App app : unit.lstApp()) {
                String strApp = app.strName();
                Map<String, String> mapApp = new LinkedHashMap<>(mapProp);
                // THE APP'S OWN LEDGER USER, named as the app - section 8.
                if (app.strUser() != null)
                    mapApp.put("raposza.unit.ledger.user", strApp);
                Map<String, String> mapEnv = new LinkedHashMap<>();
                if (identity != null) {
                    mapApp.put("raposza.unit.oidc.issuer", identity.strIssuer());
                    mapApp.put("raposza.unit.oidc.audience", identity.strAudience());
                    mapApp.put("raposza.unit.oidc.client-id", strApp);
                    // NO `browser-url`: absent means the issuer, which a
                    // browser on this machine reaches.
                    putKnown(mapApp, "raposza.unit.oidc.redirect-url",
                            identity.mapUrlCallback().get(strApp));
                    String strSecret = identity.mapSecretClient().get(strApp);
                    if (strSecret != null)
                        mapEnv.put(SetupIdentity.STR_ENV_CLIENT_SECRET, strSecret);
                }
                lstOut.add(spec(strApp, app, mapApp, mapEnv, mapPortApp, dirRun, fileSecrets));
            }
        }
        return lstOut;
    }


    /**
     * @param nPort a port on loopback
     * @return its http URL
     */
    public static String strUrl(int nPort) {
        return "http://" + STR_HOST + ":" + nPort;
    }


    private static AppSpec spec(String strName, SetupDescription.App app,
            Map<String, String> mapUnit, Map<String, String> mapEnvWired,
            Map<String, Integer> mapPortApp, Path dirRun, Path fileSecrets) {
        Map<String, String> mapEnv = new LinkedHashMap<>(
                SetupSecrets.mapEnv(fileSecrets, strName, app.mapSecret()));
        mapEnv.putAll(mapEnvWired);
        int nPort = nPortOf(mapPortApp, strName);
        // THE FILE'S SETTINGS FIRST, so that a wired property of the same
        // name replaces it - the class comment.
        Map<String, String> mapProperty = new LinkedHashMap<>(app.mapSetting());
        mapProperty.put("server.port", String.valueOf(nPort));
        mapProperty.put("server.address", STR_HOST);
        mapProperty.put("raposza.app.name", strName);
        mapProperty.putAll(mapUnit);
        for (String strLink : app.lstLink()) {
            mapProperty.put("raposza.link." + strLink + ".url",
                    strUrl(nPortOf(mapPortApp, strLink)));
        }
        return new AppSpec(strName, app.fileJar(), dirRun.resolve(STR_DIR_APPS).resolve(strName),
                0, mapProperty, mapEnv, URI.create(strUrl(nPort) + app.strHealth()),
                app.lstLink());
    }


    private static int nPortOf(Map<String, Integer> mapPortApp, String strName) {
        Integer nPort = mapPortApp.get(strName);
        if (nPort == null)
            throw new IllegalArgumentException("no port for the app " + strName);
        return nPort.intValue();
    }


    private static void putKnown(Map<String, String> map, String strKey, String strValue) {
        if (strValue != null)
            map.put(strKey, strValue);
    }
}
