# Ələhbər Market API

Java 17 / Spring Boot 3.3 / MariaDB. Customer, courier and store Flutter apps share `/api/v9` on HTTPS port 8090.

## Store management

`POST /merchant/register` accepts `name`, `phone`, `password` (8–128 characters), `address`; `POST /merchant/login` accepts `phone`, `password`. Both return `{token, store}`. Store endpoints require `Authorization: Bearer <token>`; sessions expire after 30 days and passwords use salted PBKDF2-HMAC-SHA256. Login and registration have an IP attempt limit.

Authenticated endpoints under `/merchant`: `GET/PUT /me`, `PUT /password` (`currentPassword,password`), `POST /logout`, `GET/POST /products`, `PUT/DELETE /products/{id}`, `POST /images` (multipart `file`, JPG/PNG <=5MB), `GET /orders`, `GET /orders/{id}`, `PUT /orders/{id}/preparation` (`status`). Deleting a product archives it; it can be restored with `archived:false` through PUT. Availability and store opening hours toggle catalog visibility. Categories are a shared read-only taxonomy.

New orders start as `CONFIRMED` / `NEW`; a store accepts them (`PREPARING`) then marks them `READY`. Couriers can then change `CONFIRMED` → `DELIVERING` → `DELIVERED`. A store can cancel an unclaimed order (`CANCELLED`). Preparation changes create customer notifications. Order updates use database locks. Prices and item descriptions are saved as order snapshots; the server verifies totals and one-store-per-order constraints. Existing orders are migrated to `READY`.

Customer and courier login responses add `sessionToken`; pass it as a Bearer token for profile, order and notification requests. `POST /session/logout` revokes the app session. Customers read their own orders/notifications; couriers read ready unclaimed orders and their own deliveries. Contact access is limited to participants of visible orders. Password fields are write-only in JSON responses. Existing installed versions must be updated and users must sign in again. Legacy unauthenticated catalog writes, account directories and order deletion are disabled. Store isolation applies to server reads and writes, including the former public order endpoint.

## Deploy

Courier account deletion is initiated from **Profilim → Profili sil**. Released clients send an authenticated `PUT /courier/{id}` with `isDisable:true`; this self-service request now permanently deletes the courier account, sessions, push devices, inbox and related push receipts. Historical customer orders retain their transaction data but no longer reference the deleted courier. An active delivery must be completed before deletion. Courier order transitions and deletion lock the courier record consistently. Administrative blocking continues to use `/admin/couriers/{id}` and does not delete accounts.

Secrets stay in `/root/secrets/elehbermarket.env`; keystores are ignored by Git. Required runtime variables: `SPRING_DATASOURCE_URL` (`jdbc:mariadb://...`), `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SERVER_SSL_KEY_STORE_PASSWORD`. Keep `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`. Uploads persist in `/root/elehbermarket-data/uploads` mounted at `/app/uploads`.

1. Commit and push locally; on VPS `/root/elehbermarket`, run `git pull --ff-only`.
2. Before the first deployment of this version, take a database backup and apply `migrations/001_multistore.sql` and `migrations/002_app_sessions.sql` as schema owner. This migration is additive and repeatable. It assigns the existing catalog/orders to store 1. The limited runtime DB user needs DML access to the new tables as well (existing database-wide DML grant already covers them).
3. Set a generated PBKDF2 password hash for the reserved `elehbermarket` store login, out of band; its migration default `!` cannot log in. Never commit the initial password.
4. Run `./scripts/deploy.sh`. It runs tests, builds a versioned image, starts the container with host networking, waits for health, and restores the prior container if startup fails. Schema changes are not rolled back. The existing hourly TLS updater also includes this service.

Run unit tests with `./mvnw test`. Use an isolated database for development; production schema is never created by the application.

## Flutter admin panel

The administrator app uses Android/iOS ID `com.bakuappcraft.elehbermarketadmin` and opens the panel directly. It has no administrator login, password, logout or expiring session. Administrative APIs under `/api/v9/admin` require the static `X-Admin-App-Key` application header. Set `MARKET_ADMIN_APP_KEY_HASH` to its SHA-256 hex digest in the private runtime env file and build the Flutter app with the matching private `ADMIN_APP_KEY` Dart define. Never commit the raw key. Possession of this private APK grants administrator access. Customer, courier and merchant tokens do not grant administrator access. Previous administrator login/session endpoints have been removed.

Admin resources: dashboard counts; stores (create/read/edit/open/close/block/password reset); categories (create/edit/delete when unused, with product category renames propagated transactionally); products (create/edit/archive/restore, assigned to a store); customers and couriers (read/edit/block/password reset); orders (read/detail/cancel unclaimed orders/delete completed or cancelled orders); image uploads. Existing passwords/hashes are never returned. Product ownership cannot be moved by editing, and historical order snapshots are retained when catalog data changes.

Existing installations retain the historical `admin_users` table from `003_admin.sql`, but it is no longer used. `merchant_stores.disabled` from that migration is still required. No new schema migration is needed for direct entry. Store blocking revokes merchant sessions and hides its catalog while allowing the administrator to manage its records. Shared image handling and product validation are used by both merchant and admin endpoints. Existing customer/courier and merchant API paths retain their scoped permissions.

## FCM and notification inboxes

Four Flutter apps share the private push API. Customer/courier/merchant support Android+iOS; admin supports Android push only and keeps direct entry.

`POST /push/devices?role=CUSTOMER|COURIER|MERCHANT|ADMIN` registers `{token,platform}`. DELETE on the same route removes the current owner's device. Identity is derived from Bearer sessions (customer/courier/store) or the existing `X-Admin-App-Key`; a caller cannot supply another owner ID. Tokens are bound to their login session and revoked/blocked/expired sessions are excluded before dispatch. Account switches rebind a token to one owner.

`GET /push/inbox?role=...` returns `{items,unread}`, with the last 100 owned alerts. `PUT /push/inbox/{id}/read` and `/push/inbox/read-all` mark only the current owner's alerts as read.

| Order event | Recipients |
| --- | --- |
| Created | Customer, owning store, admin |
| Preparing | Customer, admin |
| Ready | Customer, active couriers, admin |
| Picked up / Delivered | Customer, owning store, assigned courier, admin |
| Cancelled | Customer, owning store, admin |

Inbox/outbox records are saved in the order transaction. A scheduled worker only sees committed rows, sends with Firebase HTTP v1 through the Admin SDK, retries transient failures, removes unregistered devices, and records successful device deliveries to avoid re-sending to them when another device fails. Already claimed ready-order pushes are suppressed. Order operations never wait for Firebase. The worker skips historical alerts and devices registered after an event; the inbox remains available when push is denied.

Before deploying, back up the DB and apply `migrations/004_push_notifications.sql` as schema owner. It adds push device, alert and delivery-receipt tables and preserves legacy customer inbox entries as read without sending old pushes. Runtime credentials: `GOOGLE_APPLICATION_CREDENTIALS=/run/secrets/firebase-adminsdk.json`, `FIREBASE_PROJECT_ID=bakuappcraft-notifications`. Deployment mounts `/root/secrets/firebase-adminsdk.json` read-only. The service account stays outside Git and apps; only Firebase client configuration is in the native projects.

Flutter shared package: `../packages/market_notifications` relative to each app. It handles permission, token rotation, foreground Android notifications, iOS presentation, background/terminated taps, order navigation, unread inbox and session changes. iOS requires 15.0+ for the Firebase SDK; push entitlement and remote-notification background mode are configured for three non-admin apps. Android compileSdk 37 is required by the notification plugin.

## App Store review fixes (2026-12-09)

Public product reads include closed stores with `storeOpen: false`; checkout continues to reject closed stores. The customer app starts in the public catalogue and asks for sign-in only for account actions.

Authenticated `DELETE /api/v9/merchant/me` permanently removes the current merchant account, products, sessions and notification devices/inbox. Pending orders are cancelled and transaction snapshots are retained without the merchant account link. A delivery already in transit must finish first. Store writes and checkout lock the store to serialize with deletion.
