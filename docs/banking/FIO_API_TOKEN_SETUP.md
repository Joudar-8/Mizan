# Fio API Banking — User Setup and Security

## Scope

Mizan supports a read-only Fio API Banking connection. It fetches account movements and stages them for the user to review before they are added to the finance ledger. It does not expose payment creation, payment approval, or money-transfer operations.

Revolut remains CSV-import only. Mizan must not ask for a Revolut token, password, PIN, or other login credential.

## Create a Fio token

1. Sign in to Fio Internetbanking directly through Fio's official website or app.
2. Open Settings and find the API / API Banking section.
3. Create a token with account monitoring / read-only permissions only. Do not select permissions for sending payments.
4. Copy the token and enter it only in Mizan's Fio bank screen on the device where Mizan is installed.
5. Fio may require a short activation delay after token creation; wait the period shown by Fio before the first sync.

Never send the token in ChatGPT, email, screenshots, issue reports, or support messages. Mizan support should never ask the user to disclose it.

## Local storage

- The token is encrypted using AES-GCM with a key generated and held by Android Keystore.
- Only ciphertext is written to app-private SharedPreferences.
- The plaintext token is not stored in Room, finance backups, logs, analytics, or Git.
- Android application backup is disabled for this app.
- Removing the token deletes its ciphertext and the associated Android Keystore key.
- If the key becomes unavailable or the encrypted value cannot be decrypted, Mizan discards the unusable stored value and asks the user to enter a newly created token.

## Sync behavior

- Requests use HTTPS GET against Fio's read-only period endpoint.
- Mizan currently requests the most recent 90 calendar days.
- The Fio API enforces a minimum interval between requests made with the same token; Mizan schedules requests at least 30 seconds apart while the app process remains active.
- Movements are staged in the bank-review list. They are not written to the main income/expense ledger until the user explicitly imports them.
- Fio movement IDs are used to prevent importing the same movement again through either API sync or Fio CSV.
- Account identifiers are masked before they are displayed or stored as connection metadata.

## Historical data

The initial sync is limited to the recent 90-day period. Access to older Fio history may need to be enabled by the account holder in Fio Internetbanking. Mizan does not attempt to bypass Fio's historical-data permissions.

## Token renewal

Fio tokens have a limited validity period (up to 180 days according to Fio's API guidance). If Fio rejects a previously working token, check its validity and permissions in Fio Internetbanking, create a replacement read-only token, and replace the saved token in Mizan.

## CSV fallback

Fio CSV statements remain supported as a fallback. Revolut statements are imported from CSV only. CSV rows are staged for review, and duplicate Fio movement IDs are checked across API and CSV sources.

## Verification status

Automated tests cover token-format validation, encrypted-at-rest storage and deletion on Android, Fio JSON parsing, signed amounts, movement IDs, masked account references, and CSV parsing. Automated tests cannot verify a user's real bank token. Live Fio connectivity must be confirmed on-device by the user after entering their own token.

A debug APK or passing CI run is not proof of a successful live bank connection.