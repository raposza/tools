<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
# workbench

Explore and act on a Canton participant node from one window.

Confirming that something happened on a participant, or trying out a choice,
normally costs a chain of tool switches: the Canton console for admin state,
PQS and SQL for history, grpcurl or curl for the Ledger API, a JWT minted
somewhere else first, and a script for anything that submits.

Raposza Workbench collapses that into one window, with a tab per participant and
two panes in each.

**Detail.** Users, parties, templates and contracts in one list. Pick a row and
the tool shows the object, its payload with field names, and the transactions
it took part in. The identifiers in it are links. A right click on one copies
it whole, also where it is shown short.

**CaQL.** Raposza's statement language: allocate parties, create contracts,
exercise choices and query with `WHERE`. Ctrl+Enter runs the statement the caret
is in. A ledger rejection is shown with its Canton error code, because that is
usually the answer you came for. **Skills** shows the complete reference.

## Connecting

```
./run-workbench.sh                                       asks what to connect to
./run-workbench.sh --discovery http://127.0.0.1:32001/   straight to a local Sandbox
```

* **a local Sandbox** needs its discovery port, 32001 by default. The Sandbox
  publishes the rest there: one tab opens per participant, with tokens taken
  from its identity provider. With `--discovery` the Sandbox need not be open
  yet: the window waits, and connects by itself when the stack runs and its
  test data is on the ledger.
* **a standalone ledger** takes a host, the ports, which Ledger API it speaks,
  a credential, **TLS** and **Allow writes**, which is off by default.

**Connect...**, at the right of a tab, asks again.

## In a tab

* **Work as** is the ledger user the tab acts as. What you see is what that user
  may see.
* **Short ids** shows an identifier as its head and tail.
* **Auto reload** reads the ledger at once, and again whenever it has changed -
  looked at every 2 seconds, for the tab in front. Without it, what is shown is
  what was read.
* **Back**, or the mouse's back button, returns from a link.
* **Filter...**, below the list, hides templates by pattern, such as `Splice*`, in
  every tab; the box to the left of it switches the filter off and on. The
  headings say how many are hidden, and CaQL still sees everything.
* **The status bar** says at the left which participant this is, in the
  connection's colour, and at the right what is going on. Hovering over the left
  shows the credential in use. A list that was cut at the read cap says so.

The gear to the right of the tabs opens the UI settings. **UI scale** is
`Automatic` or 100 to 300 %, is taken at once, and is shared with the Sandbox.

## What it reads, and what it does not

Canton 2.x over Ledger API v1 and Canton 3.x over Ledger API v2, authenticated
or not. `README_LONG_TIME.md` says what was measured on which version. Two
capabilities are declared unsupported on 3.4.4 - 3.5.12 - `UPDATE_BY_EVENT_ID`
and `INTERFACE_FILTER` - and are refused by name rather than answered with an
empty result, because an empty result is indistinguishable from a ledger with
nothing on it.

**Daml-LF is decoded from the participant.** On connect the tool fetches every
package the participant hosts, decodes it and caches it, so it holds the
template signatures, the choices on each template - including the ones a
template gains from the interfaces it implements - and the data types behind
them. Packages are cached under `~/.raposza/packages/`, keyed by a content hash,
so only the first connect pays for the fetch. **Templates seen** lists the
templates of the contracts that were read, not every template in the packages.

**Choice CONTROLLERS are not decoded.** Who may exercise a choice is a question
only the participant can answer.

**There is no form for exercising a choice.** Choices are exercised with CaQL.
Every submission is written to the audit log, `~/.raposza/audit.jsonl`, which
never holds a payload.

## The headless CaQL runner

The same jar runs a CaQL script without the window:

```
workbench --script FILE --transcript FILE [--profile NAME] [--validate]
        [--catalogue FILE]
```

`--transcript` has no default on purpose: it carries the payloads the script
wrote, so the tool does not choose where it lands.

## Authentication

A local Sandbox needs none of this: its discovery document says where the tokens
come from. A standalone ledger that requires a JWT is reached in one of three
ways, chosen per profile:

* **Nothing.** No authorization header is sent. This is the default and what a
  local sandbox wants.
* **A pasted token.** Press the **Credential** button in the Connect dialog, paste
  a JWT, **Apply**. It is kept in memory while the Workbench runs, and written
  nowhere unless you tick **save to this profile's settings file**.
* **A settings file.** `~/.raposza/profiles/<profile>.properties`, named after a
  lower-case slug of the profile's display name:

```
auth           = none | token | jwks
token          = the bearer token                 auth=token
jwks.file      = /path/to/private-jwks.json       auth=jwks
jwks.kid       = key id, else the first private key
subject        = the sub claim, normally the ledger user id
scope          = overrides the catalogue's scope
audience       = overrides the catalogue's audience
act.as         = comma separated, custom-claim tokens only
read.as        = comma separated, custom-claim tokens only
admin          = true | false, custom-claim tokens only
application.id = the applicationId claim, custom-claim tokens only
ledger.id      = the ledgerId claim, custom-claim tokens only
participant.id = the participantId claim, custom-claim tokens only
ttl.seconds    = lifetime of a MINTED token, default 1000 years
```

**`application.id` matters only when you submit, and then it is mandatory.**
Canton will not default a command's application id from a claim that does not
carry one, and says so as an argument error on the submission rather than as
anything about the token. Reads never touch it, so a profile that works all day
can fail on its first command.

Scope and audience are mutually exclusive; a profile carrying both is refused
rather than resolved by precedence, because a participant accepts one shape and
presenting the wrong one fails in a way that reads like a key problem.

The settings file holds a credential. Keep it out of any repository, and note
that saving a token from the window sets owner-only permissions where the
filesystem supports it.

**Removing a credential.** The same dialog clears either one. *Clear pasted
token* drops the session token only. *Delete stored token* removes it from the
settings file, after naming the file and asking: the mode reverts to `none`,
because a file declaring `auth=token` without a token is an error rather than a
fall back to anonymous; other settings are kept; and a file left holding nothing
but `auth=none` is deleted outright. This is not a secure erase, and a token
that has been on disk should be revoked at its issuer rather than merely
deleted.

**What one token can do.** `admin` reaches the party list, the user list and the
participant id. `readAs` and `actAs` reach contracts. They are separate rights
and one credential rarely holds both, so sections of the window are expected to
refuse individually and say why on the section rather than emptying the tree.
When a participant will not list its parties, the token's own `readAs` and
`actAs` are used instead - the window says so when it does.
