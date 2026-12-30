# European bank integration plan

## Scope and rollout

Initial rollout is Europe-first:
1. Fio banka (Slovakia/Czech Republic): evaluate the bank's own API Banking interface first.
2. Revolut: connect through an Open Banking provider that is contractually and regulatorily able to access Revolut accounts.
3. Other European institutions: use the same provider abstraction and a live institution directory; show a bank as connectable only when the provider confirms the institution and required account/transaction permissions.

Iraqi banks and Qi Card are explicitly out of scope for this phase.

## Important product distinction

The current Android application is an offline-first local finance tracker. It does not yet have a backend, provider credentials, OAuth redirect handling, or regulated Open Banking access. A bank connection must not be presented as working until those pieces exist and have been tested against real provider sandbox/production flows.

Fio's API Banking access is a separate direct integration path. Revolut's production Open Banking access is not a public API key that can safely be embedded in an Android APK; production access generally requires an appropriately authorised/registered TPP and certificates, or a contracted provider acting in the permitted role.

## Security and consent requirements

- Never request or store a bank login, password, PIN, card PIN, or one-time password in Mizan.
- Never embed provider client secrets, private keys, or certificates in the Android application.
- Use a backend for OAuth callbacks, token exchange, refresh, provider webhooks, and secret management.
- Keep access read-only in the first release: accounts, balances, and booked/pending transactions only where supported.
- Request explicit, institution-hosted user consent. Record consent expiry and require re-authorisation when it expires.
- Store only masked account references in the local database. Do not persist full IBANs unless a documented product requirement and security review justify it.
- Allow users to disconnect an account and delete its local connection and staged-import data.
- Do not initiate payments in the first release.

## Local data model now added

Room schema version 2 introduces:
- `bank_connections`: provider/institution identifiers, display metadata, masked account reference, currency, connection state, consent expiry, and last-sync timestamp. It intentionally has no token or credential columns.
- `bank_imported_transactions`: provider transaction identifiers and normalized transaction data staged for user review.

A unique index on (connection, provider transaction ID) prevents the same provider row being staged twice. Committing a staged row to the main transaction ledger is atomic and only succeeds while the staged row is still pending.

## Provider adapter contract to implement next

The backend/provider layer must normalize each provider into:
- institution discovery and capability metadata;
- hosted consent / authorization URL;
- connection status and consent expiry;
- account list with masked identifiers;
- paginated transaction sync with stable provider transaction IDs;
- explicit disconnect/revoke support.

Provider-specific differences must remain behind adapters. The Android app must not call Fio or an aggregator with private credentials directly.

## Release gates

Do not mark Fio, Revolut, or another institution as supported until:
1. Provider contract, regulatory role, and country coverage are confirmed.
2. Sandbox consent and redirect flow succeeds.
3. Real account and transaction data can be fetched with read-only scope.
4. Pagination, pending/posted changes, reversals, time zones, currencies, and duplicate handling are tested.
5. Consent expiry, revocation, provider outage, and token refresh are tested.
6. User-visible disconnect and local data deletion work.
7. No secrets appear in APK resources, logs, crash reports, or local database.

## Current implementation status

The Room persistence and import-staging foundation is implemented. No live bank connection is available yet. The next implementation step is a secure backend and a concrete provider adapter, beginning with Fio sandbox/API access and an Open Banking provider evaluation for Revolut and wider European coverage.
