# Ladies Apparel — E-Commerce Backend

Production-grade Spring Boot monolith powering a D2C ladies-apparel e-commerce platform.

**Stack:** Java 21 · Spring Boot 3.3 · PostgreSQL · Spring Security (JWT) · Razorpay · Cloudinary · JavaMailSender

---

## Modules

| Package | Responsibility |
|---|---|
| `auth` | Registration, email OTP verification, login (JWT), forgot/reset password |
| `otp` | OTP generation, expiry, throttling (shared by auth + future flows) |
| `email` | Transactional email (OTP, order confirmation) |
| `category` | Category tree (self-referencing, for sub-categories) |
| `product` | Products, variants (size/color/SKU/stock), images, filtered search |
| `media` | Cloudinary upload/delete wrapper |
| `cart` | Per-user cart with live stock/price validation |
| `wishlist` | Saved products |
| `address` | Address book with auto default-address handling |
| `coupon` | Flat/percentage discount engine with per-user and global usage limits |
| `order` | Order placement, snapshot line items, cancellation, admin status pipeline |
| `payment` | Razorpay order creation, signature verification, webhook, refunds |
| `review` | Ratings & reviews with moderation queue and verified-purchase badge |
| `dashboard` | Admin summary, top products, low-stock alerts, sales report, CSV export |
| `banner` | Homepage banner/CMS management (admin-manageable marketing content) |
| `serviceability` | Pincode delivery-zone checks (COD eligibility, delivery estimate) |
| `security` / `config` / `common` | JWT filter chain, rate limiting, audit logging, exception handling, shared response wrappers |

### Hardening added on top of the core feature set
- **Refresh tokens** — one-time rotating refresh tokens; each successful refresh revokes the presented token and issues a new one.
- **Account lockout** — 5 failed logins locks the account for 15 minutes; admins can also hard-block an account (`PATCH /api/admin/customers/{id}/block`).
- **Rate limiting** on login/register/OTP endpoints using shared Redis counters. Requests fail closed with HTTP 503 when Redis is unavailable. Only configured trusted reverse proxies may supply the client IP via `X-Forwarded-For`.
- **Audit logging** — every mutating `/api/admin/**` request is recorded (who, what, when) — `GET /api/admin/audit-logs`.
- **Swagger/OpenAPI** — interactive docs at `/swagger-ui.html`, with a JWT bearer-auth button built in.
- **Docker** — multi-stage `Dockerfile` for the production Spring profile (backend image only).
- **Order-status emails** — customers are now emailed on Shipped / Out for Delivery / Delivered / Cancelled, not just at order placement.


---

## Setup

### 1. Prerequisites
- Java 21, Maven
- PostgreSQL running locally (or update `datasource.url`)
- A Razorpay account (test mode keys are fine to start)
- A Cloudinary account
- An email account with an app password (e.g. Gmail)

### 2. Database
```sql
CREATE DATABASE ladies_apparel_db;
```

### 3. Configure production environment variables

Production configuration is in `src/main/resources/application-prod.yml`. The Docker image activates the `prod` profile by default and listens on port `8080`. Supply the required database, Redis, JWT, mail, Razorpay, Cloudinary, Google and super-admin variables through the deployment environment. Never commit a `.env` file or credentials.

Required environment variables:
- Database: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- Redis: `REDIS_HOST` (plus optional `REDIS_PORT`, `REDIS_USERNAME`, `REDIS_PASSWORD`)
- Security: `JWT_SECRET` (at least 256 bits), `CORS_ALLOWED_ORIGINS`
- Initial super-admin: `SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD` (optional `SUPER_ADMIN_NAME`, `SUPER_ADMIN_PHONE`)
- Email: `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` (optional `MAIL_HOST`, `MAIL_PORT`)
- Razorpay: `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` (webhook secret must match Razorpay Dashboard → Webhooks)
- Cloudinary: `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`
- Google sign-in: `CLIENT_ID`
- Optional rate-limit proxy allow-list: `RATE_LIMIT_TRUSTED_PROXIES` (comma-separated proxy peer IPs; only when the proxy overwrites `X-Forwarded-For`)

Optional business-rule overrides are `FREE_SHIPPING_ABOVE`, `FLAT_SHIPPING_CHARGE`, `COD_MAX_ORDER_VALUE`, `RETURN_WINDOW_DAYS`, `JWT_ACCESS_TOKEN_EXPIRATION`, `JWT_REFRESH_TOKEN_EXPIRATION`, `OTP_EXPIRY_MINUTES`, and `OTP_LENGTH`.

### 4. Run

**Option A — Maven directly:**

Provide the variables above and activate the production profile:
```bash
SPRING_PROFILES_ACTIVE=prod mvn spring-boot:run
```

**Option B — Docker:**
```bash
docker build -t apparel-backend:local .
docker run --env-file .env -p 8080:8080 apparel-backend:local
```

The API listens on `http://localhost:8080`. Interactive API docs: `http://localhost:8080/swagger-ui.html`. Production uses `hibernate.ddl-auto: validate`; it does not create or update tables automatically.

---

## API surface (high level)

- `POST /api/auth/register`, `/verify-otp`, `/login`, `/refresh-token`, `/forgot-password`, `/reset-password`
- `GET /api/public/categories`, `/api/public/products`, `/api/public/products/{slug}`, `/api/public/banners`
- `GET /api/public/serviceability/{pincode}`
- `GET/POST/PUT/DELETE /api/cart`, `/api/wishlist`, `/api/addresses`
- `POST /api/orders`, `GET /api/orders`, `POST /api/orders/{orderNumber}/cancel`
- `POST /api/payments/razorpay/create-order/{orderNumber}`, `/verify`, `/webhook`
- `POST /api/reviews`, `GET /api/public/products/{productId}/reviews`
- `POST/PUT/DELETE /api/admin/products`, `/api/admin/categories`, `/api/admin/coupons`, `/api/admin/banners`, `/api/admin/serviceability`
- `GET /api/admin/customers`, `PATCH /api/admin/customers/{id}/block` / `/unblock`
- `GET /api/admin/dashboard/summary`, `/top-products`, `/low-stock`
- `GET /api/admin/reports/sales`, `/api/admin/reports/orders/export` (CSV)
- `GET /api/admin/audit-logs`

All `/api/admin/**` routes require an `ADMIN` or `SUPER_ADMIN` JWT role. Admin users must currently be promoted directly in the database (`UPDATE users SET role = 'ADMIN' WHERE email = '...'`) — a dedicated admin-promotion flow can be added later if needed.

---

## Design notes

- **Order line items are frozen snapshots** (name, size, price, image) at the moment of purchase — editing or deleting a product later never rewrites order history.
- **Pricing-sensitive values are always computed server-side** (cart subtotal, coupon discount, shipping) — the client never gets to supply a price.
- **Stock is deducted under database row locks at order placement and restored under locks on cancellation.**
- **COD is enforced server-side against an active pincode explicitly configured for COD; it fails closed until delivery zones are configured.**
- **Prepaid cancellations attempt the full gateway refund before cancelling and restoring stock.**
- **Return completion is not recorded when a Razorpay refund fails. The current payment schema supports full refunds only; COD refund values are recorded only after the admin confirms an offline refund settlement.**
- **COD orders auto-flip to `PAID`** when marked `DELIVERED`; Razorpay orders are confirmed via signature verification **and** a webhook fallback, so a closed browser tab can never leave an order stuck `PENDING` after money was actually captured.
- **Soft-delete throughout** (`active = false`) for products/categories/coupons — nothing that's ever been part of an order disappears from the database.


## Production readiness notes

- A versioned baseline database migration is not present in this repository. Existing deployments must retain their existing schema. A fresh database is not ready for production merely by setting `ddl-auto: validate`; create and review a baseline migration against the approved schema, then test it against both an empty PostgreSQL database and a copy of the current database before a first production install.
- Partial Razorpay refunds are intentionally rejected. The current persistence model stores one refund ID and no cumulative-refund ledger. Add that ledger and a versioned database migration before enabling partial refunds.
- Set `whatsappNumber` in `apparel-frontend/src/environments/environment.prod.ts` to the store owner's WhatsApp number (digits only with country code) before the production frontend build. The Custom Order and Wholesale Order CTAs remain hidden while it is blank.
- Set `RATE_LIMIT_TRUSTED_PROXIES` to the actual reverse-proxy peer IPs (comma separated) only when those proxies overwrite inbound `X-Forwarded-For`. Do not trust direct client forwarding headers.
- The backend image activates the `prod` profile and listens on container port `8080`; provide all required production environment variables at runtime.
