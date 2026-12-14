# four-eyes

Four eyes (maker-checker) for any module: one person asks for an action, a different person who
holds the action's permission approves or rejects it, once, before its time limit. Being extracted
from org4j's `customer` service, partner and commission; nothing is released yet.

```groovy
implementation libs.fourEyes
```

## The interface

`FourEyes`, with plain values and no HTTP: each app maps its own API contract onto it.

| Operation | What it does |
|---|---|
| ask | a waiting request for an action on a subject, with a comment and the action's own details |
| approve | by someone else who holds the action's permission; the action runs in the same transaction |
| reject | the same rules, with a comment; nothing runs |
| find | a page of requests, newest first, by state and, if asked, only the caller's own |

A request not decided within its action's time limit reads as expired and frees its subject for a
new request; no job is needed. A refusal is a `GeneralException` of `FourEyesExceptionStatus`, with
its messages in English, Russian and Uzbek; the app may replace any message.

## Seams

| Seam | The app gives |
|---|---|
| `FourEyesAction` | one bean per action: its name, the permission a decider needs, its time limit (or none), and what an approval does |
| `Staff` | who is acting and what they hold; by default the signed-in user of org4j's `security` and their realm roles |

The app guards who may ask; the library guards who may decide. It replaces `FourEyes` or `Staff` by
declaring its own bean.

## Data

The requests live in the app's own schema: its changelog sets the schema, then includes this
library's.

```yaml
databaseChangeLog:
  - property: { name: four-eyes.schema, value: customer }
  - include: { file: db/changelog/platform-four-eyes.yaml }
```

The app's entity manager factory names `io.github.org4j.foureyes.entity.ApprovalRequest`, and two
settings name its beans for that schema: `org4j.four-eyes.transaction-manager` and
`org4j.four-eyes.entity-manager-factory`. The app writes the table `approval_request` only through
`FourEyes`.

## Events

`ApprovalRequested`, `RequestApproved` and `RequestRejected`, published inside the transaction that
made the change: a listener that must act only after the commit uses `@TransactionalEventListener`.

## Tests

`./gradlew check`; the integration tests run on a real Postgres.
