<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
# Changelog

## 0.8.1 - 2026-12-28

* **The debug log no longer carries passwords. CHECK THE FILES YOU ALREADY
  HAVE.** Until this release a user and password in `HTTPS_PROXY` or
  `HTTP_PROXY`, and a password in a Java option such as
  `-Dhttp.proxyPassword`, stood in clear in the debug log and on the terminal.
  They are now written as `[credentials]` and `[secret]`, and so is the value
  of everything named password, secret, token or key. **Copy** on a log pane
  leaves out the proxy's login and the passwords of Java options. Files
  written by an earlier release keep what they hold: delete them from
  `~/.raposza/logs` (`%APPDATA%\raposza\logs` on Windows), or read one before
  you send it. If you have sent one from a machine with a proxy password,
  change that password.
* **The Sandbox runs your application servers.** The **Apps** tab, on both
  topologies, lists them; each is started, stopped and restarted on its own,
  and **Start** starts them with the stack. What each prints is in the log as
  `App <name>:`.
* **A person can sign in through an application server.** The Sandbox registers
  the address the sign-in returns to and hands it to the application as
  `raposza.unit.oidc.redirect-url`: the web front, the first prefix forwarded to
  the application, then `/oidc/callback`. No such address was registered.
* **A LabNet description file starts a whole setup.** **Open description...**
  in the topology question takes a `*.labnet.json` file and starts LabNet with
  the file's participants, its Splice version, its DARs - each uploaded to its
  own participant - its users, its application servers and their web fronts.
  Edits on the Apps tab are written to the file at Start, and **Export
  description...** on the Settings tab writes the setup as a new one. `apps/sandbox/README.md` has an example and every
  property an application is started with. A DAR, a jar or a web root named by
  Maven coordinate comes from Maven Central when
  `~/.raposza/labnet/maven.properties` names no repository.
* **The Sandbox says which description file it starts.** Its full path stands
  above **Start**, and the main log names it with its sha256 at a start and when
  a setup is packed for a server. A file you edited outside the window while it
  was open is not written over: the window asks whether to read it again.
* **LabNet's web pages ask for a login, and each web front has its own user.**
  That is every page of Splice on LabNet and every web front of a description.
  A front's user is named as its host, so you can be signed in to several at
  once as different users. The **Web** tab shows the user of every page; the
  password, one for all, is `web.login.password` in the Sandbox's status list. A
  click copies either. Users and password are in
  `~/.raposza/labnet/login.properties` (`%APPDATA%\raposza\labnet` on Windows);
  the first start writes the file, and the log says where.
* **LabNet takes far less memory.** Canton, Splice, PQS and the OpenID Provider
  each have a limit now, by the number of participants. A Canton that needs more
  ends with `OutOfMemoryError` in `canton.out`: give it more with `-Xmx` in
  `JAVA_TOOL_OPTIONS` before you start the Sandbox.
* **A setup moves to a server as one file.** **Pack for a server...**, at the
  bottom of the Settings tab on LabNet, packs the setup with its DARs, its
  application servers and web fronts, Splice, Canton, the OpenID Provider and
  the Java they run on. The server needs neither Maven nor the Internet, and
  `instructions.md` at the top of the file says how to get it going there. The
  Sandbox names the DARs you uploaded by hand, which are not in the description
  file.
  `apps/sandbox/README.md`, "From the Sandbox to a server". On Linux.
* **Two lights for what your description file starts: AppSrv and Web.**
  **AppSrv** is its application servers and **Web** its web fronts, on both
  topologies, and both are grey when it has none. No light is green before what
  it names serves. On LabNet the light **Web** was Splice's own pages; they
  count for **Splice** now. **PQS** on LabNet turns green when it reads the
  ledger, where it did when its process had started.
* **`LabNet up in` is the last line of a start.** It comes when everything
  serves - the network, PQS when it is on, every application server and every
  web front - and the time is counted to then. It came before the application
  servers had started. `Sandbox started in` on a single participant is the
  same. When something does not come up there is no such line, and the log says
  what it was.
* **The RAWAR server is gone.** The Sandbox no longer listens on
  `127.0.0.1:31100` and no longer serves the pages in `~/.raposza/rawars`
  (`%APPDATA%\raposza\rawars` on Windows). The files there are left as they
  are. Serve such a page as a web front of a description file -
  `apps/sandbox/README.md`. **RAWAR port** is off the Settings tab, and
  `port.rawar` in the settings file means nothing any more; the next save leaves
  it out.
* **The Workbench is started with `./run-workbench.sh`**, as the Sandbox is with
  `./run-sandbox.sh`. It was `./run.sh`, which is gone. The arguments are the
  same.
* **UI scale.** The gear to the right of the tabs, in the Sandbox and in the
  Workbench, opens the UI settings. **UI scale** is `Automatic` - the
  desktop's own - or 100 to 300 %. The window it is chosen on takes it at once,
  with a stack running too. It is one value for both, so the other one takes it
  at its next start. It is kept in `ui.properties` in the Raposza directory. On
  Linux both draw text in greys, without the coloured edges it had.
* **The Workbench reads the ledger again by itself.** Ticking **Auto reload**
  reads it at once; while it is ticked, the Workbench looks every 2 seconds
  whether the ledger of the tab in front has changed, and reads it when it has.
  The selection, the scroll position and the closed sections stay as they are.
* **The Workbench's Detail pane shows that its contract was archived.** When a
  contract on screen is archived, the next reload shows it as such, with the
  offset and the choice that did it. It went on standing there as active.
* **The tabs are underlined, and alike in the Sandbox and the Workbench.** The
  colours of both are Raposza Design's, and a comment in CaQL is blue and in
  italics.
* **A right click on an identifier in Detail copies it**, whole also where it is
  shown short, and also where it is no link. There is no menu any more. The
  right end of the status bar says `copied`, and whatever else is going on:
  connecting, reading, connected, or why a reload failed.
* **The mouse's back button goes back** in the Workbench, as **Back** does.
* **OK stands left of Cancel in every dialog.** In the Workbench **Connect...**
  stands at the right.
* **Templates can be hidden in the Workbench.** **Filter...** below the tree
  opens a list of patterns such as `Splice*`. What matches is left out of
  Templates seen and Contracts in every tab, the headings say how many were
  hidden, and the list is kept for the next start. The box beside the button
  switches the filter off and on and keeps the list. CaQL still sees everything.
* **The template column in the Workbench's tree is as wide as the longest name
  in it**, so the contract ids stand in one column.
* **The Workbench waits for the Sandbox.** With `--discovery` it can be started
  first: the window opens, says what it waits for, and connects by itself when
  the stack runs and its test data is on the ledger. It showed a message and
  ended. The discovery document has a new key for it, `ready`.
* **Several tabs that connect at once no longer lose packages.** They share one
  package cache and wrote the same temporary file, so a tab could skip a
  package and show its contracts undecoded.
* **Creating the Pharma test data no longer stops at times with
  `CONTRACT_NOT_FOUND`.** The story passes from one participant to the other,
  and a contract could be used before it had reached the second one. The
  Sandbox now waits for it.
* **A single participant starts on Canton 3.8.** It ended with `the sandbox
  died during start-up (exit code 3)`: Canton 3.8 no longer has the sequencer
  type the Sandbox named. The type is now the one Canton's own sandbox uses.
* **The SDK box lists a Canton once** that DPM holds in two places.
* **LabNet's audience is `https://daml.com/jwt/aud/participant/labnet`**; it
  ended in `localnet`. Tokens from the Sandbox's own provider follow by
  themselves. With an OpenID Provider of your own, change the audience there,
  or write the old one in the **Audience** field.
* **The Sandbox lists the web fronts' URLs** with the other addresses, as
  `web. ` and the name. A click copies one.
* **Tables with three columns or more have lines between the columns.**
* **`FIRST_INSTALL.md` installs Daml SDK 3.8.1 and Splice 0.11.0.**

## 0.8.0 - 2026-12-13

* **LocalNetND is now called LabNet.** The topology question, the window
  title, the log and the documents say LabNet. Nothing that ends up in a party
  ID changed, and the discovery document still names the topology `localnet`.
* **The embedded PostgreSQL is 17.12; it was 14.** A snapshot taken with
  0.7.0 or earlier holds a PostgreSQL 14 cluster, which 17 does not open:
  **Start** on it says so and restores nothing. Delete it - right-click it in
  the list - and take it again; for the founding snapshot, press **Reset
  founding** on the Settings tab. Nothing is migrated.
* **Process supervision, the embedded PostgreSQL and the LabNet runner come
  from Maven Central.** They are `com.raposza:raposza-runtime` 0.8.0 and
  `com.raposza:raposza-labnet` 0.4.0, released from their own repositories,
  <https://github.com/raposza/runtime> and <https://github.com/raposza/labnet>.
  `platform/raposza-runtime` is gone from this tree. The settings file's class
  is `com.raposza.settings.RaposzaSettings` in the new module
  `platform/raposza-settings`, and it reads the same file at the same path.
  `docs/security-review.md` section 9.

## 0.7.0 - 2026-12-05

* **The release is built with Maven 3.9.16.** `.github/workflows/release.yml`
  pinned Maven 3.8.7; it now pins 3.9.16 by its SHA-512, the Maven the
  project's dependency review is resolved with. Maven itself binds plugin
  versions and they differ between its releases, so the two have to be the
  same. `docs/security-review.md` section 10.
* **LocalNetND can run with the participants you choose.** The topology
  question has **Advanced**: the list starts with the SV, the app provider and
  the app user; **+** adds a participant with its own validator and databases,
  as if another organization had joined the network, and **-** removes one.
  The SV stays. Up to 23 participants. **OK** starts the Sandbox on that list
  and **Cancel** goes back to the question. A participant added this way has
  no wallet UI yet, and the Pharma test data is offered on the standard three
  only.
* **LocalNetND's ports moved.** The port block is numbered for 23
  participants: ten ports each from the first port, and the shared nodes -
  the sequencers, the mediators, scan and the SV app - 230 above it, where
  they were 30 above. The highest first port is now 30757 for the nodes and
  31779 for the web UIs. A founding snapshot is keyed to the port map, so one
  taken under the old numbering is not reused.
* **The log names the participants at every LocalNetND start**, as
  `Participants: `.
* **A log pane no longer shows the stack trace of something that is not an
  error.** Canton and Splice report a retry at INFO with the whole trace
  beneath it; the pane keeps the line and the one that says what happens
  next, and leaves the trace out. Under WARN and ERROR the trace stays, and
  the log files on disk keep everything.
* **Canton 3.x does not run on a commercial Oracle JDK or on GraalVM.** On
  either, a node starts and then fails every transaction with `JCE cannot
  authenticate the provider BC`. Run an OpenJDK build - Eclipse Temurin, or
  Oracle's own OpenJDK build from <https://jdk.java.net/>. The install
  documents say so, and the first-start check now names the JDK it found on
  `PATH` and says plainly when it is not one.
* **The debug log and the terminal no longer carry your account name.** The
  account name, the home directory, the computer name and the Windows domain
  are written as `[username]`, `[home]`, `[host]` and `[domain]`, and anything
  shaped like a bearer token as `[token]`. Nothing else is removed - the file
  still holds the test credentials and the environment variables - so read it
  before you attach it anywhere, `SECURITY.md`.
* **The Main tab opens with the machine and the JVM**, which is what a report
  needs first and what nobody thinks to send.
* **The embedded PostgreSQL gets three minutes to start.** Where the
  filesystem under the data directory is slow - a redirected profile, a
  per-session `%TEMP%`, a scanner reading every file it writes - `initdb`
  alone took nearly the two minutes it used to have, and the Sandbox never
  started.
* **The Aviation and Pharma fixtures build on an encrypted home.** Where the
  fixture root cannot hold long file names, the build moves to a short-named
  root beside it.
* **LocalNetND runs Splice 0.10.2.** The host and port overrides follow the
  shape of the bundle's own configuration, and where a Splice release has no
  version page the Canton line is read from the bundle's own jar.

## 0.6.3 - 2026-10-31

* **A first-start check.** The first time the Sandbox runs on a machine - no
  settings file, or no Raposza directory - it shows what it found before
  anything else: DPM and the Daml Assistant with their directories and SDKs,
  the Splice versions and the Canton each would start on, installations
  elsewhere that it does not use, and the `java` on `PATH` it starts Canton
  with. It offers only what is missing: **Download DPM**, **Install DPM from
  file...**, **Install Splice...**, and **Use the one found** for an
  installation elsewhere. **Settings > Check this machine** runs it again. A
  blank DAML Assistant, DPM or Splice directory on the Settings tab shows the
  default it stands for.
* **DPM from file.** Where downloads are blocked, the DPM archive fetched by
  hand installs with **Install DPM from file...**, with no network. A failed
  DPM download offers the file instead of ending there, and the file chooser
  opens in the home directory.
* **LocalNetND runs Splice on the Canton its release names.** The Sandbox
  reads the Canton version from the Splice bundle and starts the newest
  installed patch of that line - Splice 0.9.4 runs on Canton 3.6.3 when 3.6.4
  is not installed. Before, it took the newest Canton of any line. When no
  Canton of the line is installed, the start offers one: **Download** installs
  the newest Daml SDK of that line through DPM, **Install from file...** takes
  the archive. Splice 0.8 is the lowest LocalNetND runs, and **Install
  Splice** lists 0.8 and later.
* **One debug log.** Every window writes `logs/sandbox-<time>-<pid>.log` under
  the Raposza directory: a header with the jar, Java, the operating system,
  the settings file and the environment variables a toolchain or a proxy is
  found through, then every line of every log pane and of the console, each
  tagged with where it came from. The newest ten are kept, and the console
  prints the path. It carries the Sandbox's test credentials - `SECURITY.md`.
* **Start answers at once** (#5). Wiping the database, restoring a snapshot
  and restarting the identity provider run after the controls are disabled
  and the first line is written, off the window's event thread.
* **Install Splice with downloads blocked** says why the list could not be
  read instead of showing an empty dialog (#8). A failure that carries no
  message is named by its type instead of "null".
* **The Workbench's Aviation CaQL script on Canton 2.x** (#7). The starter
  script finds a 2.x party by its display name, and is offered as soon as the
  parties are read, before the packages decode. On 2.x the Sandbox reads the
  ledger's users from `GET /v1/users`. The **Test fixture** lamp shows that the
  fixture is starting while it runs.
* **Documentation** (#3). `apps/sandbox/README.md` gives the embedded
  PostgreSQL's default port as 32101, and `BUILD_AND_INSTALL.md` asks for
  Maven 3.8.7 or later, the version the release is built with.
  `FIRST_INSTALL.md` covers the first-start check and the installs from file,
  tested with Daml SDK 3.6.3 and Splice 0.9.4.
* **Guava 33.7.2-jre**, from 33.3.0-jre, in both jars: CVE-2026-102554,
  GHSA-xxph-c9ww-hj94. Nothing in Raposza deserializes Java objects.
* **Build.** The jsoup the build forces into maven-site-plugin is 1.23.2,
  and the release workflow's maven-help-plugin runs with jsoup 1.23.2,
  XStream 1.4.21 and plexus-utils 4.0.3 forced into it.

## 0.6.2 - 2026-10-26

* **PQS from DPM, on every platform.** With PQS on, the Sandbox runs the
  scribe DPM installed for the Canton line being started, found in DPM's own
  cache - `%APPDATA%\dpm` on Windows - whatever the jar is called. On a
  machine where nobody had staged scribe by hand, every PQS start ran the mock.
  Where DPM has none, the new **PQS scribe.jar** row on the Settings tab names
  a scribe jar by its full path; it is used only for the Canton line its own
  `--version` names, and on another line the Sandbox says PQS is mismatched.
  When PQS cannot start, the main log says why and that the PQS mock is
  running instead.
* **PQS authenticated, with nothing to fill in.** On Canton 3.x, when the form
  names no user, scribe reads as the ledger user `raposza-pqs`, which the start
  creates with the right to read every party when the participant does not
  have it yet. Where the window's identity provider checks clients, scribe is
  registered there as a client with a secret made for that start; before,
  scribe's token was refused and PQS stopped at start.
* **Save snapshot no longer freezes the window.** Save snapshot and the
  founding snapshot copy the database off the window's event thread; Start,
  Save, the snapshot list and Close wait until the copy ends.

## 0.6.1 - 2026-10-14

* **Snapshots wait for PostgreSQL to exit.** The founding snapshot and Save
  snapshot copy the database cluster only once the server that held it has
  exited, and wait up to 60 seconds for it; if it is still running then,
  nothing is copied and the window says so. Stopping returned before the
  server had always exited, so on Windows the founding snapshot could fail on
  `postmaster.pid`, and elsewhere a copy could catch a cluster mid-shutdown.
* **`FIRST_INSTALL.md`** no longer downloads DPM and Splice by hand: the
  Sandbox installs them from the window, and the fixtures are created from the
  Settings tab. The README's first line points to it.

## 0.6.0 - 2026-10-14

* **LocalNetND on Windows.** The Splice bundle carries one launcher, a Unix
  shell script, so on Windows the Sandbox starts Splice as the JVM that script
  runs, and a Splice release counts as installed there when
  `lib/splice-node.jar` is present. PostgreSQL for Windows refuses a setting
  Canton and Splice send, and LocalNetND answers it the way the single
  participant already did. Linux starts Splice as before.
* **LocalNetND behind a proxy.** Both of its process groups start with
  `-Dhttp.nonProxyHosts=localhost|127.*|[::1]` added to `JAVA_TOOL_OPTIONS`,
  unless that already names a list. On a machine whose JVMs carry a proxy, the
  validators' calls to scan on loopback went to the proxy and LocalNetND never
  came up.
* **DPM from the window.** On a single participant with no DPM the SDK box is
  empty, and Install asks **Install DPM?**. It installs DPM into your home
  directory, with no administrator rights, and selects the SDK DPM brought.
  The Aviation offer needs an SDK. Install is off while DPM installs.
* **Splice versions.** The Splice install dialog says it is loading until the
  list arrives. LocalNetND with no Splice installed offers no Pharma data.
* **DARs on the discovery document.** It lists the DARs - `selected` for the
  next start, `uploaded` once a participant has them - and the snapshot a
  running stack was restored from. `GET /dars` on the same port describes
  every template, choice, field and type in them.
* **LF 2.3 in the Workbench.** The Workbench and `GET /dars` read packages with
  the Daml-LF reader of the newest open-source Canton 3.5.1 or later on the
  machine, which reads what the participant accepts. With none installed, the
  Workbench uses its built-in reader and, when that refuses a package, says
  what to install. The status bar names the packages it could not read. A
  contract id keeps the template it refers to.
* **Pharma.** `participant_admin` no longer keeps the act-as rights the
  population used, so on LocalNetND it sees users and parties and no
  contracts, as on a single participant. Create Pharma test data is offered
  again when the Splice box moves to another network.
* **The starter scripts** fetch Pharma's receipt and lot by lot number when the
  selected user cannot read them, and run the reads of users and parties as
  `participant_admin`. They are meant to be run a statement at a time.
* **The window.** Closing it during a start or a stop no longer leaves Canton,
  Splice and PostgreSQL running. Save snapshot waits until the Aviation data is
  created. A stack stopped straight after it started no longer reports a failed
  user registration. Every Sandbox dialog carries the Sandbox's icon.
* **The README** is a front page, and `FIRST_INSTALL.md` takes a clean Linux or
  Windows machine to a running Sandbox and Workbench.

## 0.5.0 - 2026-10-05

* **Raposza OIDC 0.5.1.** The Sandbox carries and starts 0.5.1, whose settings
  are `raposza.oidc.*`. `-Draposza.jwtmint.jar` is refused at start; name the
  jar with `-Draposza.oidc.jar`.
* **CaQL.** `FETCH T WHERE <clause> SINGLE`; `EXERCISE ... VIA <interface>` for
  a choice an interface declares; `$party.asText`, a party's id as text;
  `WHERE <field> = null` tests an Optional for None. `Run` shows each
  statement's progress as it goes, and the CaQL tab's Skills page carries all
  of it.
* **A Web tab, at the top level, on both topologies.** Endpoints lists every
  page the window serves - LocalNetND's web UIs and each participant's JSON
  Ledger API - with its name, its node and its URL; a click copies the URL. Log
  shows each request to them. It replaces OIDC's Web UIs tab. LocalNetND's
  wallet and name service are named for their node -
  `app-provider.wallet.localhost` - and the old names still answer.
* **OIDC > Users and OIDC > Access log.** Users lists who can sign in at the
  window's own provider: username, node and password. On the single
  participant every ledger user is now registered there, with LocalNetND's
  password - before, nobody could sign in on that topology. The Access log
  shows each request to the provider: from where, what was asked, the Origin
  and whether CORS allowed it.
* **A Ledger log on the Sandbox tab**, beside Main: contracts created, choices
  exercised and contracts archived, per node, read from the participant's
  database.
* **The window.** Upload DAR is enabled only while a participant runs and its
  chooser opens in the folder last used; a participant's refusal of a DAR is
  worded; the settings that cannot change while a stack runs are locked; an
  OIDC lamp after PQS; Logs is now Debug; the topology question is an
  application window; the window opens faster and exits at once.
* **Dependencies raised for published advisories:** Jackson 2.21.7, Nimbus
  JOSE+JWT 10.10, Protocol Buffers 3.25.8, PostgreSQL JDBC 42.7.13, and, over
  what the Daml artefacts bring, Bouncy Castle 1.85, Guava 33.3.0-jre and Scala
  2.13.16. The build refuses a declared repository, an unversioned plugin and a
  dynamic or SNAPSHOT dependency version, and compiles with `--release 21`.
* **The release workflow** names its actions by commit and checks the Maven it
  runs against Apache's SHA-512.
* **The provider's access log** is kept under
  `~/.raposza/oidc-access/<port>/`, owner-only. An Aviation or Daml Script run
  that hangs is ended at its timeout.

## 0.4.1 - 2026-09-27

* **Installations on the Settings tab.** Three directories at the bottom of the
  Sandbox's Settings tab point it at a Daml Assistant, a DPM and Splice bundles
  that already exist - your own, or a corporate install directory. Blank means
  the default; a directory set there wins over `DPM_HOME` and `PATH`. The DPM
  row also accepts the directory the `dpm` launcher sits in.
* **Release jars.** Publishing a GitHub Release builds the tagged commit and
  attaches `sandbox-<version>-app.jar`, `workbench-<version>-app.jar` and
  `SHA256SUMS`.
* **The README** is rewritten.

## 0.4.0 - 2026-09-26

* The first public release: Raposza Sandbox, with Sandbox Simple and
  LocalNetND, and Raposza Workbench.
