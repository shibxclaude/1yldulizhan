# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

- **Shoppers (storefront, English):** consumers mainly in Europe and North America, arriving mostly from social ads on phones. They browse, pick a variant, and check out as guests or with an account, then return via an order link to check status.
- **Store operators (admin `/admin`, Chinese):** a small team that ships orders, maintains products/SKUs/images and categories, issues refunds, and manages users. They work on desktop during the working day.

## Product Purpose

A self-hosted cross-border DTC store (one monolith: storefront + admin). Success is a shopper getting from an ad to a paid order with no friction or doubt, and an operator processing paid orders to shipped quickly and without mistakes.

## Positioning

An independent brand store for slow-living, built-to-last everyday goods: apparel, accessories, and home objects (sample catalog: organic cotton tee, merino sweater, waxed canvas tote, ceramic pour-over set). Not a marketplace.

## Operating Context

- Order lifecycle: pending payment → paid → shipped → completed; pending payment can be cancelled (timeout, customer, admin); paid/shipped/completed can be refunded.
- Stock is reserved at order placement; unpaid orders expire (default 35 min).
- Payment via Stripe Checkout (redirect); local dev uses a mock payment page.
- Guest order pages are reached via a tokenized link the shopper bookmarks.
- Flat shipping fee with an optional free-shipping threshold; single settlement currency.

## Capabilities and Constraints

- Thymeleaf server-side rendering (SEO matters); minimal JavaScript; CSS in `static/css/store.css` and `static/css/admin.css`.
- Storefront copy is English; admin copy is Chinese.
- Product images come from uploads or external URLs; square imagery is not guaranteed.
- No multi-currency, coupons, email, reviews, or wishlist yet.

## Brand Commitments

- Store name comes from `SHOP_NAME` (default "Global Shop"). No logo, color, or font commitments.

## Evidence on Hand

- Sample catalog in `db/migration/V2__demo_data.sql` with placeholder photos (picsum).
- No testimonials, press, ratings, or sales figures exist. Do not fabricate them.

## Product Principles

1. The product photography and the product name lead; the interface stays quiet around them.
2. Trust is earned with facts the store actually has: shipping terms, secure payment, order tracking.
3. Mobile first for the storefront; desktop first for the admin.
4. Operators should see what needs action (to ship, to pay, low stock) before anything else.

## Accessibility & Inclusion

WCAG 2.2 AA for both surfaces.
