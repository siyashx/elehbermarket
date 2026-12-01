# Ələhbər Market API

Java 17 / Spring Boot 3.3 / MariaDB. Customer, courier and store Flutter apps share `/api/v9` on HTTPS port 8090.

## Store management

`POST /merchant/register` accepts `name`, `phone`, `password` (8–128 characters), `address`; `POST /merchant/login` accepts `phone`, `password`. Both return `{token, store}`. Store endpoints require `Authorization: Bearer <token>`; sessions expire after 30 days and passwords use salted PBKDF2-HMAC-SHA256. Login and registration have an IP attempt limit.

Authenticated endpoints under `/merchant`: `GET/PUT /me`, `PUT /password` (`currentPassword,password`), `POST /logout`, `GET/POST /products`, `PUT/DELETE /products/{id}`, `POST /images` (multipart `file`, JPG/PNG <=5MB), `GET /orders`, `GET /orders/{id}`, `PUT /orders/{id}/preparation` (`status`). Deleting a product archives it; it can be restored with `archived:false` through PUT. Availability and store opening hours toggle catalog visibility. Categories are a shared read-only taxonomy.

New orders start as `CONFIRMED` / `NEW`; a store accepts them (`PREPARING`) then marks them `READY`. Couriers can then change `CONFIRMED` → `DELIVERING` → `DELIVERED`. A store can cancel an unclaimed order (`CANCELLED`). Preparation changes create customer notifications. Order updates use database locks. Prices and item descriptions are saved as order snapshots; the server verifies totals and one-store-per-order constraints. Existing orders are migrated to `READY`.

Customer and courier login responses add `sessionToken`; pass it as a Bearer token for profile, order and notification requests. `POST /session/logout` revokes the app session. Customers read their own orders/notifications; couriers read ready unclaimed orders and their own deliveries. Contact access is limited to participants of visible orders. Password fields are write-only in JSON responses. Existing installed versions must be updated and users must sign in again. Legacy unauthenticated catalog writes, account directories and order deletion are disabled. Store isolation applies to server reads and writes, including the former public order endpoint.

## Deploy

Secrets stay in `/root/secrets/elehbermarket.env`; keystores are ignored by Git. Required runtime variables: `SPRING_DATASOURCE_URL` (`jdbc:mariadb://...`), `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SERVER_SSL_KEY_STORE_PASSWORD`. Keep `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`. Uploads persist in `/root/elehbermarket-data/uploads` mounted at `/app/uploads`.

1. Commit and push locally; on VPS `/root/elehbermarket`, run `git pull --ff-only`.
2. Before the first deployment of this version, take a database backup and apply `migrations/001_multistore.sql` and `migrations/002_app_sessions.sql` as schema owner. This migration is additive and repeatable. It assigns the existing catalog/orders to store 1. The limited runtime DB user needs DML access to the new tables as well (existing database-wide DML grant already covers them).
3. Set a generated PBKDF2 password hash for the reserved `elehbermarket` store login, out of band; its migration default `!` cannot log in. Never commit the initial password.
4. Run `./scripts/deploy.sh`. It runs tests, builds a versioned image, starts the container with host networking, waits for health, and restores the prior container if startup fails. Schema changes are not rolled back. The existing hourly TLS updater also includes this service.

Run unit tests with `./mvnw test`. Use an isolated database for development; production schema is never created by the application.

## Flutter admin panel

The administrator app uses Android/iOS ID `com.bakuappcraft.elehbermarketadmin`. Administrative APIs are under `/api/v9/admin` and require a separate ADMIN session; customer, courier and merchant tokens cannot access them. There is no public admin signup. The reserved admin account is provisioned through `migrations/003_admin.sql`; set its generated PBKDF2 hash out of band. The default `!` cannot log in.

`POST /admin/login` accepts `username,password`; it returns `token,admin`. Tokens expire after 12 hours. `GET /admin/me`, `POST /admin/logout`, `PUT /admin/password` (current/new password; 12+ characters) manage the administrator session. Changing the admin password revokes all its sessions.

Admin resources: dashboard counts; stores (create/read/edit/open/close/block/password reset); categories (create/edit/delete when unused, with product category renames propagated transactionally); products (create/edit/archive/restore, assigned to a store); customers and couriers (read/edit/block/password reset); orders (read/detail/cancel unclaimed orders/delete completed or cancelled orders); image uploads. Existing passwords/hashes are never returned. Product ownership cannot be moved by editing, and historical order snapshots are retained when catalog data changes.

Apply `003_admin.sql` as schema owner after pulling and before `scripts/deploy.sh`. This adds `admin_users` and `merchant_stores.disabled`. Store blocking revokes merchant sessions and hides its catalog while allowing the administrator to manage its records. Shared image handling and product validation are used by both merchant and admin endpoints. Existing customer/courier and merchant API paths retain their scoped permissions.
