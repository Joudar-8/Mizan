# European bank integration plan

## Scope and rollout

Initial rollout is Europe-first:
1. Fio banka: direct, read-only Fio API Banking using the user's own account-monitoring token, plus CSV import as a fallback.
2. Revolut: CSV statement import only. Do not request or store a Revolut token or login credentials.
3. Other European institutions: evaluate a regulated Open Banking provider only after verifying coverage, legal role, pricing and security.

Iraqi banks and Qi Card are explicitly out of scope for this phase.

## Important product distinction

The current Android application is an offline-first local finance tracker. It does not yet have a backend, provider credentials, OAuth redirect handling, or regulated Open Banking access. A bank connection must not be presented as working until those pieces exist and have been tested against real provider sandbox/production flows.

Fio's API Banking access is a separate direct integration path. Revolut's production Open Banking access is not a public API key that can safely be embedded in an Android APK; production access generally requires an appropriately authorised/registered TPP and certificates, or a contracted provider acting in the permitted role.

## Security and consent requirements

- Never request or store a bank login, password, PIN, card PIN, or one-time password in Mizan.
- Never embed provider client secrets, private keys, or certificates in the Android application.
- Fio classic API: accept only a 64-character account-monitoring token (not a payment-capable token); encrypt it using Android Keystore AES-GCM and keep ciphertext outside Room. Never include it in backup/export, logs, analytics or crash reports. Provide replace and delete actions.
- Fio token is account-specific and expires within at most 180 days; the user may enable bank-side automatic extension. Show a last-sync status and a clear re-entry/re-authorisation path when the token expires or is revoked.
- Fio API calls use HTTPS GET only. Never implement POST/payment endpoints. Respect Fio's recommended minimum 30-second interval between requests using the same token.
- Fio history older than 90 days requires the user to unlock historical access in Fio Internetbanking; do not silently retry or imply the app can bypass this.
- Keep access read-only in the first release.
- Store only masked account references in Room. Do not persist full IBANs unless a documented product requirement and security review justify it.
- Allow users to disconnect an account and delete its local connection, encrypted token and staged-import data.
- Revolut remains CSV-only; no token, password, PIN or OAuth flow is requested by Mizan.

## Local data model now added

Room schema version 2 introduced the bank tables (the current app schema is version 3, which also includes category management):
- `bank_connections`: provider/institution identifiers, display metadata, masked account reference, currency, connection state, consent expiry, and last-sync timestamp. It intentionally has no token or credential columns.
- `bank_imported_transactions`: provider transaction identifiers and normalized transaction data staged for user review.

A unique index on (connection, provider transaction ID) prevents the same provider row being staged twice. Committing a staged row to the main transaction ledger is atomic and only succeeds while the staged row is still pending.

## Provider adapter contract and remaining work

The Fio classic API Banking adapter now has an initial local Android implementation. Remaining work includes:
- securely add, validate, replace and remove the user's read-only token;
- fetch a selected date range using `https://fioapi.fio.cz/v1/rest/periods/{token}/{from}/{to}/transactions.json`;
- parse Fio JSON `accountStatement.info` and `transactionList`; use Fio's unique movement ID as the stable provider transaction ID;
- stage rows for user review, preserving the existing atomic import and duplicate protection;
- persist the last successful sync range locally and use a small overlap on the next sync to avoid missing late-booked items; deduplicate by movement ID;
- do not use Fio's server-side `last` bookmark for the initial implementation because it is shared by clients using that token and may be advanced by other software;
- use a user-selected date range initially; automatic sync must not poll more frequently than the bank's documented 30-second minimum.

Keep Revolut CSV parsing separate from Fio token/API logic, while reusing the normalized staged-transaction model. Provider-specific differences must remain behind adapters.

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

Implemented in the Android feature branch:
- Fio token entry, replacement and removal in the app UI.
- AES-GCM encryption backed by Android Keystore; only ciphertext is stored in app-private preferences. The token is not stored in Room or included in JSON/CSV backups.
- Read-only HTTPS GET client for the documented Fio period endpoint. No payment endpoint or POST request is implemented.
- Persistent per-token request throttling using a SHA-256 fingerprint, without persisting the token in the throttle store.
- Fio JSON parser using the documented account statement structure, masking account identifiers and requiring Fio's stable movement ID.
- Fio API rows are staged for review before the user imports them into the ledger.
- Revolut remains CSV-only; non-final rows are excluded when a status column is present.

Not yet verified:
- The Fio API flow has not yet been tested against the user's real Fio account. The UI must continue to label the connection as under test until that validation succeeds.
- Fio CSV and Revolut CSV parsing still need confirmation against representative, redacted exports from the user. Parser unit tests do not prove compatibility with every bank export variant.
- Multi-account Fio token management is not yet implemented; the current UI supports one saved Fio token.
- The live Fio flow currently fetches a rolling 90-day range. A user-selectable range, last-successful-sync persistence and overlap strategy remain follow-up work.

Revolut does not use a token in this product plan. Do not ask the user to provide any Fio token in ChatGPT, GitHub issues, source files or test fixtures. The user enters it only in the app on their device.

Next: complete the full CI run on the integrated branch, validate the Fio connection on-device with the user's own account, and test CSV imports using redacted sample exports. Do not mark either bank integration as fully supported until the release gates above are met.
