<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
# sandbox

A local Canton or Splice development stack, in a window or in the terminal:
the nodes, PostgreSQL, PQS, an identity provider, DARs, users, and the
application servers that run on them. All of it as ordinary operating-system
processes - no container runtime, ever.

This module is the DELIVERABLE APPLICATION: the window, and the terminal entry
point behind `--cli`. The single-participant stack it drives lives in
`raposza-sandbox`, and LabNet in `com.raposza:raposza-labnet`, from its own
repository, <https://github.com/raposza/labnet>.

`run-sandbox.sh` is at the REPOSITORY ROOT, not in this module: every command
below runs from there.

```
./run-sandbox.sh                    the window
./run-sandbox.sh --build            rebuild the launcher jar first, then the window
./run-sandbox.sh --cli              a single participant, in the terminal
./run-sandbox.sh --list             what Canton and scribe this machine has
./run-sandbox.sh --help             every argument
```

`--build` must be the FIRST argument; everything after it is passed through.

## What the window can start

It asks before it opens, because the two topologies do not share their panes.

| | |
| --- | --- |
| **Single participant** | one Canton 2.x or 3.x and its PostgreSQL |
| **LabNet** | a Splice network, run natively: `sv`, `app-provider` and `app-user`, with Splice's own web UIs |
| **Advanced** | LabNet with the participants you choose: **+** adds one with its own validator and databases, **-** removes one. The SV stays. Up to 23 |
| **Open description...** | LabNet with the participants, DARs, users, application servers and web fronts of a description file - see below |

## The tabs

| Tab | What it holds |
| --- | --- |
| **Sandbox** | what to start, **Start**, **Stop**, **Reset** and **Save snapshot**, the snapshots, the status list with every address - a click copies one - and the main log |
| **Debug** | the log of each process |
| **JSON API** | Canton 2.x only: the separate JSON API process. On 3.x the participant serves the JSON Ledger API itself |
| **DARs** | single participant: **Store**, the DARs the next start uploads, and **Participant**, what is on the ledger now. LabNet: one tab per participant. Upload, remove, vet and unvet |
| **Web** | every page and endpoint that is served, and the access log |
| **OIDC** | Raposza OIDC, the identity provider, and its users |
| **Apps** | your application servers - see below |
| **Settings** | directories, default ports, test data, the founding snapshot, **Check this machine**, and on LabNet **Pack for a server...** |

The gear to the right of the tabs opens the UI settings. **UI scale** is
`Automatic` or 100 to 300 %, is taken at once, and is shared with the Workbench.

## Application servers and the description file

The **Apps** tab lists your application servers, on both topologies. Each is a
runnable jar with a path that answers 200 when it is up. They start after the
stack, in the order their links ask for, and each is started, stopped and
restarted on its own while the others keep running. What one prints is on the
tab, and on the console as `App <name>:`.

On the Sandbox tab the light **AppSrv** is green when every one of them answers,
and **Web** when every web front is served. `LabNet up in`, or `Sandbox started
in`, is written then and not before. When one does not come up the log says
which, and that line is not written.

What the tab edits is a JSON file, `<setup>.labnet.json`. **Start** writes it.
The window keeps its own under `~/.raposza/setups` (`%APPDATA%\raposza\setups` on
Windows, as everywhere below); **Open...** uses another, and on LabNet
**Export description...** at the bottom of the Settings tab writes a copy.
Nothing runs until **Start**.

The Sandbox tab shows the file's full path above **Start**. The main log names it
with the sha256 of its bytes before the stack starts, once more when **Start**
wrote it differently, and when a setup is packed for a server.

You can edit the file in an editor while the window is open. **Start**, **Pack for
a server...** and the Apps tab then ask before they go on: **Read it again** takes
your change, **Overwrite it** writes what the Apps tab shows.

The same file describes a whole LabNet setup. This one has one organization
besides the SV, with one application server and its web pages:

```json
{
  "format": 2,
  "name": "bonds",
  "splice": "0.11.0",
  "web": { "domain": "bonds.localhost" },
  "identity": { "provider": "raposza-oidc" },
  "units": [
    {
      "name": "seller",
      "position": 1,
      "scope": "deliverable",
      "dars": ["dars/bonds-1.0.0.dar"],
      "users": ["seller-ops"],
      "apps": [
        {
          "name": "seller-app",
          "jar": "apps/seller-app.jar",
          "health": "/actuator/health",
          "user": "seller-ops"
        }
      ],
      "web": {
        "host": "seller",
        "root": "web/seller",
        "fallback": "index.html",
        "forward": { "/api": "seller-app" }
      }
    }
  ]
}
```

* **A unit is a participant.** `position` is its place in the port block, 1 to
  22, and never changes once the network is founded. `scope` is `deliverable`,
  `test` or `standalone`.
* **A DAR, a jar or a web root is a path relative to the file, or a Maven
  coordinate**, `<group>:<artifact>:<version>`. A coordinate is fetched once,
  from the repository named by `url`, `user` and `password` in
  `~/.raposza/labnet/maven.properties`, or from Maven Central when that file
  names none.
* **Each unit's DARs go to its own participant**, in the order given, then its
  users are created, then its applications start. Users and clients are made at
  the window's own identity provider; with an external one, or with a ledger that
  checks no token, none are, and the `oidc` properties below are left out.
* **A web front** is served at `http://<host>.<domain>:31230`, here
  `http://seller.bonds.localhost:31230`. `forward` sends a path prefix to an
  application server of the same unit. The port is the first web port + 230.
* **Every web front asks for LabNet's login**, and so does every page of Splice
  on LabNet. Each front has a user of its own, named as its `host`, here
  `seller`, so you can be signed in to several at once as different users. The
  **Web** tab shows the user of every page, a click copies it. The password is
  the same for all: `web.login.password` in the status list on the Sandbox tab.
* **The login's file** is `~/.raposza/labnet/login.properties`. **Start** writes
  it with a password of its own, and adds `login.<host>.user` for each front that
  has none; what is there is never changed. To change a user, edit that line;
  `login.<host>.password` beside it gives the page its own password. Then start
  again. A page without a line asks for `login.user`, which is `labnet`. The
  pages of a participant, its wallet among them, ask for the user of the front
  that is named as the participant.
* **An application is not asked** when it calls another one's
  `raposza.link.<name>.url`.
* **`standalone`**, beside `units`, lists applications that belong to no
  participant. An application names those it calls in `links`.
* **`settings`** of an application are handed to it unchanged. **`secrets`**
  name a secret and never hold one; the values are in
  `~/.raposza/labnet/secrets/<setup>.properties`.
* **`pqs`** on a unit is read and kept, and the Sandbox starts no PQS for it.
  **PQS** on the Sandbox tab runs one, for `app-provider` where there is one and
  else for the first participant after the SV.

### What an application is started with

As Spring properties, so nothing about the stack is written into the
application:

| Property | What it is |
| --- | --- |
| `server.port`, `server.address` | where to listen; the address is `127.0.0.1` |
| `raposza.app.name` | its name in the file |
| `raposza.link.<name>.url` | one per entry in `links` |
| `raposza.unit.name` | the unit |
| `raposza.unit.ledger.host`, `raposza.unit.ledger.port` | the gRPC Ledger API |
| `raposza.unit.ledger.json-url` | the JSON Ledger API |
| `raposza.unit.ledger.user` | the application's own ledger user, created on the party of `user` |
| `raposza.unit.oidc.issuer`, `raposza.unit.oidc.audience`, `raposza.unit.oidc.client-id` | where it gets its token. The client's secret is the environment variable `RAPOSZA_UNIT_OIDC_CLIENT_SECRET`, made anew at each start |
| `raposza.unit.oidc.redirect-url` | where a person's sign-in through the application returns to: the web front, the first prefix `forward` sends to the application, then `/oidc/callback`. It is registered at the OpenID Provider. Absent when nothing is forwarded to the application |
| `raposza.unit.oidc.browser-url` | on a server only: the provider as a browser reaches it. Absent here, where that is the issuer |
| `raposza.unit.validator.url`, `raposza.unit.scan.url` | LabNet only |
| `raposza.unit.pqs.jdbc-url`, `raposza.unit.pqs.user`, `raposza.unit.pqs.password` | only where PQS runs |

## From the Sandbox to a server

A LabNet setup that works here is moved to a server as one file. The server
needs no Maven and no Internet; it is Linux on the same processor as this
machine.

1. **Pack.** Settings tab, at the bottom, **Pack for a server...**. It writes
   `labnet-<setup>.tar.gz`, about 1.6 GB: the description file with every DAR,
   jar and web root it names, LabNet, its Splice and Canton, the OpenID Provider
   and the Java they run on. Not in it are the ledger and the snapshots - the
   server founds a network of its own - the secrets, and the login's users and
   password.
2. **DARs you uploaded by hand** on the **DARs** tab are not in the description
   file. The Sandbox names them before it packs. To take one along, name it in
   `dars` of its unit, start the Sandbox on the file with
   **Open description...**, and pack again.
3. **On the server**, follow LabNet's guide from its step 2, *Copy it to the
   server*:
   <https://github.com/raposza/labnet/blob/main/docs/workstation_to_server.md>.
   It goes from copying the file to a service behind nginx with https, with the
   secrets, the settings and the ports, and says how a newer pack is put over an
   install. `labnet-<setup>/instructions.md`, in the file, has the steps for the
   setup that was packed, for a server that cannot reach the Internet.

## A single participant

* **The SDK box lists what is installed, SDK first.** Each row reads
  `SDK 3.5.5   Canton 3.5.12`: the SDK is the bundle whose manifest names that
  Canton, and `SDK -` is a Canton no SDK on this machine ships. Anything
  without a runtime jar is shown DISABLED rather than hidden. **Install**
  beside it gets more.
* **Every start begins from a known ledger**: the snapshot that is selected, or
  an empty one. **Save snapshot** keeps the ledger as it is now, and **Reset**
  starts the selected one again.
* **The form is disabled while a stack is up.** A field that can be edited
  under a running participant is a field that disagrees with what is listening.
* **Closing the window stops the stack first.**

### Everything below the SDK box belongs to the selected version

Changing the SDK box changes which settings apply, what their values are, and
which tabs there are.

* **Settings are remembered per version and edition**, in one properties file
  each under `~/.raposza/profiles/`: the first port, the PostgreSQL port, the
  run directory, the ready timeout, the authentication, and the DAR directory
  and selection. They are written before a selection change, at Start, and at
  close.
* **Whether PQS runs is not remembered.** It is a decision about this run and
  it starts OFF every time.
* **The run directory defaults per version**, to
  `~/.raposza/sandbox/<version>-<edition>`. A DAR is compiled against a Daml-LF
  version, so one directory shared by a 2.x and a 3.x would offer each of them
  the other's DARs.
* **Which DARs a start uploads is a per-version selection.** **DARs**, **Store**
  lists the `*.dar` files in a directory - `<run>/dars` unless the profile names
  another - with a tick each, and shows the package name, version and the first
  twelve characters of the package id. The ticks are read when Start is
  pressed. A profile with no selection recorded uploads everything.
* **Snapshots belong to the version that took them.** One root per version and
  edition under `~/.raposza/snapshots/`. There is no migration and no
  cross-version restore.
* **A setting a version has no use for is not shown**, and a control is hidden
  only when the feature is KNOWN to be absent.

The edition is part of the key, not decoration: 3.4.4 was released under both
licences and sits in two caches under one version string.

### PQS

PQS resolves per Canton line: the vendor's scribe where one is staged, else the
scribe DPM installed for the line, else the jar `file.pqs` names in the
settings when its own `--version` names the line. On `line/2.10` a stand-in can
be staged, and where nothing resolves an in-process mock runs. The log says
which one it is.

## In the terminal - `--cli`

```
./run-sandbox.sh --build --cli      build the launcher jar, then start
./run-sandbox.sh --cli              start from the jar already built
./run-sandbox.sh --cli --canton 2.10.4
                                    that Canton; a 2.x stack is a participant and a domain
./run-sandbox.sh --cli --launcher daemon --data-dir ~/.raposza/pgdata
                                    a stack that can be stopped and started again
```

It starts one participant, never LabNet: the newest installed Canton on line 3.5
by default, on Canton's own ports 6864 to 6869, with an embedded PostgreSQL on
32101 and a temporary cluster. The status file `sandbox.properties` in the work
directory carries every port, the JDBC url and the participant id while the
stack runs, and is removed when it stops. Ctrl-C stops the stack.

Without `--cli` the same arguments pre-fill the window's form. Options that
belong to the 3.x launchers are reported as ignored on a 2.x install, not
dropped in silence.

Three things it deliberately does not do:

* **The Ledger API is unauthenticated unless `--auth` is given.** `--auth JWKS`
  starts Raposza OIDC on `127.0.0.1` before Canton and points the participant at
  its key set. The window has its own auth settings, and JWKS is its default.
* **A `--data-dir` stack cannot be restarted ON THE DEFAULT LAUNCHER.** Canton's
  own generated bootstrap re-proposes a synchronizer trust certificate that
  already exists and the stack exits. `--launcher daemon` runs a bootstrap this
  project writes and guards, and a persistent stack on it starts again as the
  same participant with the same party and the same packages - live-verified on
  3.5.11. Which of the two you are on is printed at start.
* **No init scripts and no `parties.txt`.** `--party` and `--user` cover one
  party and one user.

A stack stopped and started again inside a minute waits for its own PostgreSQL
port rather than refusing: the server that just stopped holds it for about that
long.
