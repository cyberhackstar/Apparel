# Fab Inn Readymade — starter catalogue

We are starting with a small, clean catalogue created specifically for Fab Inn Readymade. We are **not importing the old Apparel database**.

## Suggested category structure (confirm with the owner)

These are a proposed starting taxonomy for a ready-made women's clothing store, not claims about the current stock. Create only the categories that match the products Harshita actually plans to sell.

| Parent category | Possible subcategories |
|---|---|
| Kurtis & Tunics | Straight Kurtis, Anarkali Kurtis, A-Line Kurtis |
| Ethnic Sets | Kurta Sets, Sharara Sets, Co-ord Sets |
| Sarees | Daily Wear Sarees, Occasion Wear Sarees |
| Dresses | Casual Dresses, Festive Dresses |
| Dupattas & Stoles | Dupattas, Stoles |
| Bottom Wear | Pants, Palazzos, Leggings |

Do not create empty or irrelevant categories just to fill the navigation. A smaller set with actual products is better for launch.

## First launch catalogue

Start with a small, accurate assortment (for example, 4–8 products) across the approved categories. Do not publish made-up stock, prices, sizes, fabric composition, discount claims or product photographs.

For each real item, collect:
- Product name and clear description.
- Category and (where relevant) subcategory.
- Actual selling price and MRP approved by the owner.
- GST percentage confirmed by the business/accountant.
- Fabric/material and available sizes/colours.
- Unique SKU and actual stock quantity for every size/colour combination.
- Original product photographs with permission to use them.
- Whether it should be tagged New Arrival or Bestseller (only when accurate).

## Adding products

Use the attached `product-upload-template.csv` for future admin bulk uploads. The backend importer expects one row per variant; rows for the same product name and category are grouped into one product with multiple variants.

Important:
- Enter the real numeric category ID from the Fab Inn admin catalogue in `categoryId`. Do not use the category name in that column.
- Every variant row needs its own unique SKU.
- Prices and stock must be real and approved.
- Keep one row per size/colour/SKU combination.
- Avoid commas/newlines in cells unless the CSV is correctly quoted.
- Upload a few products first and inspect the row-level result before uploading the whole catalogue.
- The current CSV importer does not attach product images. Upload product images through the admin product image uploader after creating each product.

## Storefront imagery and brand

Use the approved Fab Inn Readymade logo and light cream/soft pink/pale-blue brand direction. Category images and product images must be real brand-approved assets; do not use generic stock photos that could misrepresent garments.

## Release rule

The starter products should remain unpublished until product data, image rights, shipping/returns terms, payment credentials and checkout have been verified in staging. The old Apparel repository/database remains separate and is not part of this catalogue.
