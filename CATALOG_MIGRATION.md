# Fab Inn Readymade — production data migration

## Catalogue source and scope

The original Apparel-main.zip contains application source, a logo and a static sitemap. It does not contain product/category seed data, a CSV export, SQL dump or a product photo collection. The sitemap is evidence of old product URLs only; it is not a reliable source for prices, stock, variants, descriptions, categories or images.

The real catalogue must be copied from the old PostgreSQL database. Do not reconstruct products from URL slugs.

## What the transfer copies

The PowerShell utility at scripts/transfer-catalog.ps1 creates a schema backup and a data-only backup for exactly these tables:

- public.categories
- public.products
- public.product_variants
- public.product_images

It restores the database schema so the application has the required tables, indexes, constraints and sequences, but restores only those four catalogue tables' data. It deliberately excludes customer accounts, authentication tokens, addresses, carts, wishlists, orders, payments, returns, coupons, reviews, banners, notifications and audit logs.

Product image rows retain their original image_url and Cloudinary public_id. The initial transfer assumes the target uses the same Cloudinary account/media library. If Fab Inn will use a new Cloudinary account, images must be rehosted before launch; database rows do not copy binary image files to a new media account.

By default, aggregate product ratings are reset to zero because review/customer records are intentionally excluded. Use -PreserveRatingAggregates only if the business owner explicitly approves carrying the old aggregate ratings without the underlying review content.

## Before running

1. Confirm the source database is the old Apparel database and the target is a new, empty PostgreSQL database dedicated to Fab Inn Readymade.
2. Take a separate full backup of the source database and retain it unchanged.
3. Install PostgreSQL client tools (pg_dump, pg_restore, psql) and add their bin directory to Windows PATH.
4. Confirm source and target PostgreSQL major versions are compatible. Prefer the same major version for the first migration.
5. Obtain database host, port, database name and username for both databases. The script prompts for each password using hidden input. Passwords are not written to transfer files or command-line arguments.
6. Keep the target backend stopped during restore. Never point the live store to the target database before verification and staging tests.

## Export only

Run from PowerShell in the repository root:

~~~powershell
.\scripts\transfer-catalog.ps1 -SourceHost "OLD_DB_HOST" -SourcePort 5432 -SourceDatabase "OLD_DB_NAME" -SourceUser "OLD_DB_USER" -OutputDirectory "$HOME\FabInn-Catalog-Backup"
~~~

This creates:
- fab-inn-schema.dump — schema-only backup of the source database.
- fab-inn-catalog-data.dump — only the four catalogue tables' data.
- catalog-transfer-manifest.json — source/target row counts and included/excluded data.

## Restore into a new Fab Inn database

Only after the target database has been created and confirmed empty, run:

~~~powershell
.\scripts\transfer-catalog.ps1 -SourceHost "OLD_DB_HOST" -SourcePort 5432 -SourceDatabase "OLD_DB_NAME" -SourceUser "OLD_DB_USER" -RestoreToTarget -TargetHost "FABINN_DB_HOST" -TargetPort 5432 -TargetDatabase "FABINN_DB_NAME" -TargetUser "FABINN_DB_USER" -OutputDirectory "$HOME\FabInn-Catalog-Backup"
~~~

The utility refuses to restore if it finds existing user objects in the target public schema, and refuses source=target. It restores schema in pre-data and post-data phases around catalogue rows, then verifies table row counts and foreign-key references. If a restore fails part-way through, do not start the target app; create a fresh empty target database and rerun from the retained source backup. The utility never drops or overwrites a populated target database.

## Post-transfer checks

Before connecting the Fab Inn backend:

- Verify category/subcategory hierarchy, product names/slugs, descriptions, price/MRP/GST, sizes, colours, SKUs, stock quantities and active flags in the admin panel.
- Confirm product and category images load. If using a new Cloudinary account, rehost images and update the image records.
- Confirm the target has no legacy customer/order data.
- Add only Fab Inn-specific banner images, delivery pincodes, coupons, payment credentials, mail sender, Google client ID and super-admin account.
- Run staging tests for product browse/search/filter, product detail, variant stock, cart, checkout, COD pincode eligibility, Razorpay sandbox, cancellation, return/refund, invoice and admin catalogue operations.

## Current release blockers

This utility prepares the catalogue move, but does not make the application production-ready by itself. The following still require real deployment data or further engineering:

1. A new, verified target database and selective catalogue restore.
2. A reviewed database migration/baseline and version-compatible schema test against an empty target.
3. Refund idempotency/reconciliation so a gateway refund cannot be duplicated if the database commit fails after the external refund succeeds.
4. Separate Fab Inn production secrets: database, Redis, JWT, mail, Razorpay, Cloudinary, Google sign-in, CORS origins, trusted proxy IPs and super-admin bootstrap.
5. The final production domain and API domain; update SITE_URL, canonical URLs, sitemap and robots.txt only after the domain is confirmed.
6. Owner-approved Terms, Privacy and Shipping/Returns policies.
7. Business-approved product content, correct product/category photos and a customer-facing review of the migrated catalogue.

Do not merge this release branch or connect the production domain until these release gates are completed.
