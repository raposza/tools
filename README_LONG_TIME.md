<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
# Raposza - the long description

Developer tooling for teams building applications on Canton.

`README.md` is the short front page. `BUILD_AND_INSTALL.md` is the step by step
from a clone to a running window. `SECURITY.md` is the reporting channel and
the security model.

| | |
| --- | --- |
| **Raposza Sandbox** | A stable local Canton or Splice development stack with deterministic configuration, and the application servers and web fronts that run on it |
| **Raposza Workbench** | Inspect a ledger - schema, contracts, transactions - and write to it with CaQL |
| **Raposza Admin** | Topology and package vetting over the Canton admin API. Not an application of its own: `platform/raposza-admin` is the client and the Sandbox window's DARs tab is the surface |
| **CaQL** | A language, not a tool: the query and write surface of Raposza Workbench, in its window and headless |
| **LabNet** | Not a product of its own: the Sandbox's second topology, a Splice LocalNet run natively - the vendor's bundle as ordinary JVM processes, with the web UIs served natively. It runs the bundle's three participants, or those you choose or a description file names. The runner is `com.raposza:raposza-labnet`, from its own repository, <https://github.com/raposza/labnet> |

## Why this exists

The vendor's local development story assumes a container runtime is available
somewhere. In many environments it is not, and some machines have no route to
the internet at all. For those users there is no supported local path.

Every Raposza component runs as an ordinary operating-system process. No Docker,
no Podman, no OCI image extraction. Artefacts can be resolved from a directory
on the machine rather than fetched.

## What this is not

Not a re-implementation of anyone else's deployment. The Canton Network's
payment and incentive layer - amulet, wallets, scan, name service - is Splice,
and LabNet runs Splice as the vendor ships it. **A single participant has none
of it**, and nothing here imitates it.

Not a production deployment. Everything is for one workstation, with test
credentials - `SECURITY.md`.

Not a Daml editor, not a Canton console replacement, not a PQS replacement, not
a block explorer.

## Vendor artefacts are not included

Canton, `scribe.jar` and Splice are obtained by you, under your own licence, and
are never redistributed here. The tools locate what you supply, and the Sandbox
window downloads them from Digital Asset and GitHub when you press its install
buttons. This is deliberate, not an omission.

## Canton support

Support is claimed PER CAPABILITY, against the versions it was measured on. Code
that exists but has not been run against a participant is not support. A
project-wide statement about which Canton generation is supported would be wrong
in one direction or the other, so there is none.

| Capability | Canton 2.x | Canton 3.x |
| --- | --- | --- |
| Single participant | **Supported** - 2.8, 2.9 and 2.10 lines. A participant and an embedded domain, no sequencer/mediator split | **Supported** - 3.4, 3.5 and 3.6 lines, through Canton's own `sandbox` subcommand; 3.8.1 in the window, through its `daemon` |
| LabNet (native Splice) | **Not applicable** - LocalNet is a Splice deployment | **Supported** - Splice 0.8 and later, each on the Canton line its release names; measured on 0.9.4, 0.10.2 and 0.11.0, the last on Canton 3.8.1 |
| Application servers and web fronts | **Not measured** | **Supported** - on LabNet with Canton 3.8.1; application servers on a single participant too, 3.5.19 |
| Restart with retained state | **Not measured** | **Supported** on `--launcher daemon` with a `--data-dir`, verified on 3.5.11. The default launcher cannot restart such a stack |
| Admin API - list, upload, remove, vet, unvet a DAR | **Supported** - every code path exercised on every installed version | **Supported** - the same, with vetting state read from the synchronizer topology store on 3.5.12 |
| Authentication against Raposza OIDC, JWKS | **Supported** - proved end to end on 2.10.4 | **Supported** - proved end to end on 3.5.12 |
| PQS | **Experimental** - vendor scribe where one is staged, a stand-in on the 2.10 line, an in-process mock otherwise | **Supported** - real scribe, ingest verified |
| Workbench, reading | **Supported** - Ledger API v1 | **Supported** - Ledger API v2. `UPDATE_BY_EVENT_ID` and `INTERFACE_FILTER` are declared unsupported on 3.4.4 - 3.5.12 |
| CaQL, reading and writing | **Supported** - from 2.8.12 | **Supported** - to 3.5.18. The suite passed on all 27 installations of both generations it could be built for, 2026-10-05. 3.5.2 to 3.5.5 and 3.5.13 are without a result, for want of an SDK that ships them |

There is no form for exercising a choice in the Workbench: writing is CaQL's.

**Supported** measured working. **Experimental** works, but not on every path.
**Not measured** nobody has looked.

2.x is not a compatibility afterthought: it is a second translation
implementation behind the same interface, maintained alongside the first. The
two generations are at different stages in different places, and the table above
is the only statement of where.

## Status

Early-stage software. What has been tested, and on which version, is the table
above.

**`raposza-sandbox` is a library, not an application.** `apps/sandbox` is the
application that drives it - `run-sandbox.sh` opens its window, and
`run-sandbox.sh --cli` starts a stack in the terminal and stops it on Ctrl-C.
`apps/workbench` is the other application. Each has its own `README.md`.

**What "stable" covers, and what it does not.** The CONFIGURATION is
deterministic: the same arguments produce the same topology, the same port
block and the same DAR set on every run. The STATE is not carried over by
itself: every start begins from a known ledger, empty or a snapshot. In the
window, a snapshot keeps a ledger, for the version that took it. In the terminal,
`--launcher daemon` with a `--data-dir` does.

`com.raposza:raposza-runtime`, from its own repository,
<https://github.com/raposza/runtime>, holds process supervision, the embedded
PostgreSQL server and the free-port guard, and `com.raposza:raposza-labnet`,
<https://github.com/raposza/labnet>, holds LabNet, the description file and
PQS. Here, `raposza-settings` holds the settings files, `raposza-canton`
installations, configuration, overlays, node launching and DARs, and
`raposza-sandbox` the single-participant stack itself: what a sandbox is and
the order it starts in. `docs/architecture.md` has the whole map.

## Requirements

* JDK 21, an OpenJDK build - a commercial Oracle JDK and GraalVM cannot run
  Canton 3.x
* Maven 3.8.7 or later; the releases are built with 3.9.16

## Build and test

```
./build.sh
./test.sh
```

The suite is headless and needs no participant.

**What the tests here are for.** Public tests establish the correctness of the
released software: unit tests, regression tests for public behaviour,
lightweight component tests where they are needed, and tests that define
externally observable behaviour. An outside contributor should be able to change
something and find out from this repository alone whether it broke Raposza.

What is deliberately not here is accumulated compatibility evidence -
cross-version sweeps, Canton and PQS compatibility matrices, vendor-behaviour
probes and live-environment runs. Those establish what a vendor build does
rather than what this code does, and they need installed Canton binaries that
cannot be redistributed. The distinction is purpose, not whether a test
technically qualifies as a unit test.

## Current limitations

What is measured, per capability and per Canton generation, is the table under
"Canton support" above, and nothing outside it is claimed. What the tools
deliberately do not defend against - test credentials, loopback as the only
boundary, downloads checked by TLS alone - is `docs/security-review.md` section
11, and `SECURITY.md` carries the short form.

## Licence

Apache License 2.0. See `LICENSE` and `NOTICE`. Contributions are accepted
under the same licence.
