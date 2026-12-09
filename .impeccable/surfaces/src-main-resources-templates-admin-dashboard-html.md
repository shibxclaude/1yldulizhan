---
version: 1
slug: "src-main-resources-templates-admin-dashboard-html"
primary_target: "src/main/resources/templates/admin/dashboard.html"
related_targets: ["src/main/resources/templates/admin/orders.html","src/main/resources/templates/admin/order-detail.html","src/main/resources/templates/admin/products.html","src/main/resources/templates/admin/product-edit.html"]
---

# Admin (Chinese) — surface brief

Scope: every page under templates/admin. Mode: Operate. Desktop first (≥1280, must hold at 1024), usable on a phone for quick checks.

Task: operators open the back office several times a day to ship paid orders, answer "where is my order", keep SKUs and stock right, refund, and manage users. Most frequent path: 概览 → 待发货 → 订单详情 → 填物流单号 → 确认发货.

Direction: built code-led inside the storefront's world, as its back room. The cabinet-steel sidebar carries the shop name and navigation, the work surface is a quiet cool-grey neutral with white panels, and indigo stamp ink is the only action colour (primary buttons, links, current nav). No typewriter or specimen-sheet ornaments: system Chinese UI stack, tabular figures for money, dates and stock, monospace only for IDs, SKUs and tracking numbers. Status is a tinted badge with a dot and text. Danger actions are red outlined buttons with a confirmation that names the action.

Layout: the order detail page puts the next action (ship / cancel / refund) at the top of the right column, before customer info. Lists keep the filter row, table and pager in fixed positions. Tables scroll inside their own container on narrow screens. Every input has a label (the SKU grid gets column headers plus aria-labels).

seed: none (pinned) — "后台统一走克制、高效的操作界面" (user, direction round)

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
