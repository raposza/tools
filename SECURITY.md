<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
# Security

## Reporting a vulnerability

Write to **info@raposza.com**. Say what you found, how to reproduce it, and
what you think it lets an attacker do. You will get an acknowledgement; if the
finding is valid you will be told what is being done about it and when the fix
lands.

Please do not open a public issue for a vulnerability before it is fixed.

There is no bug bounty.

## What is in scope

This repository: Raposza Sandbox (`apps/sandbox`), Raposza Workbench
(`apps/workbench`), the libraries under `platform/`, and the shell scripts at
the root.

**Not in scope:**

* **Canton, scribe, the Daml SDK, DPM and the Splice bundle.** They are Digital
  Asset's, you obtain them, and nothing from them is redistributed here. Report
  anything you find in them to their maintainers.
* **Raposza OIDC**, the identity provider the Sandbox starts. It has its own
  repository, `github.com/raposza/OIDC`, its own `SECURITY.md` and its own
  review. The Sandbox carries a copy of its jar and decides how it is started;
  that part IS in scope here and is described in `docs/security-review.md`.
* **raposza-runtime and LabNet**, `com.raposza:raposza-runtime` and
  `com.raposza:raposza-labnet`: process supervision, the embedded PostgreSQL
  and the LabNet runner the Sandbox is built on. They have their own
  repositories, `github.com/raposza/runtime` and `github.com/raposza/labnet`,
  each with its own `SECURITY.md` and its own review. How the Sandbox uses
  them IS in scope here.

## Supported versions

Only the current tip of the default branch. There are no maintenance branches
and no backports; a fix arrives as a new version.

## When this was last reviewed

**Reviewed 2026-12-28 for 0.8.1**, against the tree as it stands -
`docs/security-review.md` carries the result, with Raposza OIDC at 0.5.1.

Release class: D - see [Publishing security classes](https://github.com/raposza/raposza#publishing-security-classes)

The
first review was 2026-09-25, the second 2026-09-26 for 0.4.0, the third
2026-09-27 for 0.4.1, the fourth 2026-10-05 for 0.5.0, the fifth 2026-10-06
for 0.5.0, the sixth 2026-10-14 for 0.6.0, the seventh 2026-10-14 for 0.6.1,
the eighth 2026-10-26 for 0.6.2, the ninth 2026-10-31 for 0.6.3, the tenth
2026-11-17 for 0.6.4, which was not released, the eleventh 2026-12-05 for
0.7.0, the twelfth 2026-12-13 for 0.8.0.

## The short statement of the model

**Raposza is developer tooling for a workstation and it is not hardened.** The
Sandbox starts a Canton stack, a database and an identity provider as ordinary
processes of the user who runs it, with test credentials, so that a developer
can build against them. Nothing it starts is meant to be reachable from a
network anyone else is on. Eight consequences you should read before running
it:

* **Every credential the Sandbox creates is a published test credential.** Web
  UI users and the identity provider's admin use the password `123456`; the
  embedded PostgreSQL runs trust authentication as `postgres`/`postgres`;
  LabNet signs its tokens with HS256 over the literal secret `unsafe`, with
  no expiry. None of them is a secret and none of them should guard anything
  you care about.
* **The Sandbox window starts an identity provider that mints a token for any
  subject on request, without authentication.** It listens on `127.0.0.1` only.
  Anything that can open a connection to that port on your machine - another
  local account, a browser page you visit - can obtain a token the participant
  accepts.
* **The Ledger API is unauthenticated unless you ask for authentication.** The
  window's default is JWKS against that provider; `--cli` without `--auth` is
  unauthenticated. A Canton 2.x participant started by the Sandbox binds its
  Ledger API and its Admin API on EVERY interface, and nothing here configures
  authentication on its Admin API.
* **A description file runs what it names.** **Start** starts the jars in it as
  application servers, processes of your own account, after fetching those it
  names by Maven coordinate. The Sandbox checks no digest of them. Read a file
  somebody else wrote before you start it.
* **Artefacts the Sandbox downloads are checked by TLS and nothing else, and
  then executed.** The toolchain installer, the SDK installer and the Splice
  bundle are fetched on a button press, unpacked and run. No digest or
  signature is verified. A DPM archive or a Splice bundle installed from a
  file you choose is not checked at all.
* **Test data, tokens and database passwords are written to disk in clear**,
  under `~/.raposza` and `~/.splice`, mostly with your umask's permissions.
* **The debug log gathers all of it into one file you are asked to send.**
  Every Sandbox window writes `logs/sandbox-<time>-<pid>.log` under the
  Raposza directory: every log line - the test credentials above and
  LabNet's token that never expires among them - the settings file, and
  the proxy and Java environment variables.
* **What says who you are and what is a password is replaced in it**, in the
  file and on the terminal both. Your account name, your home directory, the
  computer name and the Windows domain are written as `[username]`, `[home]`,
  `[host]` and `[domain]`, anything shaped like a bearer token as `[token]`,
  the user and password of a URL - a proxy's among them - as
  `[credentials]`, and the value of what is named password, secret, token or
  key as `[secret]`. It is done by shape and name: a secret of yours that
  another program prints in a sentence of its own can still be in the file.
  Nothing else is removed. Read it before you attach it anywhere. Files
  written by 0.8.0 and earlier carry proxy passwords in clear.

`docs/security-review.md` is the full posture document: what executes, what is
downloaded and how its integrity is established, what listens and with what
authentication, what is written to disk, what key material is held, what
leaves the machine, and the limitations that follow.
