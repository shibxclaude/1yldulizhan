---
name: Global Shop
description: A specimen archive for well-made everyday goods; the storefront is the cabinet, the admin is its back room.
colors:
  primary: "#2a3a9e"
  primary-press: "#1f2c80"
  primary-tint: "#e3e6f4"
  on-primary: "#ffffff"
  steel: "#25312d"
  steel-2: "#31403a"
  steel-line: "#43534c"
  on-steel: "#e8ede9"
  on-steel-muted: "#a9b7b0"
  board: "#e7ebe6"
  board-deep: "#dde2dc"
  sheet: "#fcfcfa"
  tape: "#d9d3bf"
  text: "#161a18"
  text-muted: "#4b544f"
  rule: "#c6ccc6"
  rule-strong: "#8f9a93"
  warning: "#8f5200"
  warning-tint: "#fbefd9"
  danger: "#a3291f"
  danger-tint: "#f6e4e1"
  success: "#2d6a44"
  success-tint: "#e1efe5"
  admin-bg: "#f2f4f2"
  admin-surface: "#ffffff"
  admin-surface-2: "#f7f8f7"
  admin-text: "#1a1f1c"
  admin-text-muted: "#59625d"
  admin-border: "#dce1dd"
  admin-border-strong: "#b9c1bc"
  admin-primary-tint: "#e8eaf6"
  admin-danger: "#b42318"
  admin-danger-tint: "#fbe9e7"
  admin-success: "#1f7a45"
  admin-success-tint: "#e3f2e8"
  admin-warning: "#8f5200"
  admin-warning-tint: "#fbefd9"
  admin-neutral-tint: "#eceeed"
  admin-shipped: "#1d5a85"
  admin-shipped-tint: "#e4eef6"
typography:
  display:
    fontFamily: "Archivo, system-ui, -apple-system, Segoe UI, Roboto, sans-serif"
    fontSize: "clamp(1.9rem, 1.4rem + 2vw, 2.75rem)"
    fontWeight: 750
    lineHeight: 1.15
    letterSpacing: "-0.025em"
  headline:
    fontFamily: "Archivo, system-ui, -apple-system, Segoe UI, Roboto, sans-serif"
    fontSize: "clamp(1.35rem, 1.2rem + 0.8vw, 1.75rem)"
    fontWeight: 700
    lineHeight: 1.15
    letterSpacing: "-0.015em"
  title:
    fontFamily: "Archivo, system-ui, -apple-system, Segoe UI, Roboto, sans-serif"
    fontSize: "1.0625rem"
    fontWeight: 650
    lineHeight: 1.3
    letterSpacing: "-0.005em"
  subhead:
    fontFamily: "Archivo, system-ui, -apple-system, Segoe UI, Roboto, sans-serif"
    fontSize: "1.125rem"
    fontWeight: 700
    lineHeight: 1.3
  body:
    fontFamily: "Archivo, system-ui, -apple-system, Segoe UI, Roboto, sans-serif"
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.55
  label:
    fontFamily: "Courier Prime, Courier New, ui-monospace, monospace"
    fontSize: "0.8125rem"
    fontWeight: 400
    lineHeight: 1.45
    fontFeature: "tnum"
  fine:
    fontFamily: "Courier Prime, Courier New, ui-monospace, monospace"
    fontSize: "0.75rem"
    fontWeight: 400
    lineHeight: 1.4
  price:
    fontFamily: "Courier Prime, Courier New, ui-monospace, monospace"
    fontSize: "1rem"
    fontWeight: 700
    fontFeature: "tnum"
  stamp:
    fontFamily: "Courier Prime, Courier New, ui-monospace, monospace"
    fontSize: "0.8125rem"
    fontWeight: 700
    letterSpacing: "0.08em"
  admin-headline:
    fontFamily: "-apple-system, BlinkMacSystemFont, PingFang SC, Hiragino Sans GB, Microsoft YaHei, Noto Sans SC, system-ui, sans-serif"
    fontSize: "22px"
    fontWeight: 650
    lineHeight: 1.35
  admin-title:
    fontFamily: "-apple-system, BlinkMacSystemFont, PingFang SC, Hiragino Sans GB, Microsoft YaHei, Noto Sans SC, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 650
    lineHeight: 1.35
  admin-body:
    fontFamily: "-apple-system, BlinkMacSystemFont, PingFang SC, Hiragino Sans GB, Microsoft YaHei, Noto Sans SC, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.6
  admin-figure:
    fontFamily: "-apple-system, BlinkMacSystemFont, PingFang SC, Hiragino Sans GB, Microsoft YaHei, Noto Sans SC, system-ui, sans-serif"
    fontSize: "28px"
    fontWeight: 700
    lineHeight: 1.2
    fontFeature: "tnum"
  admin-caption:
    fontFamily: "-apple-system, BlinkMacSystemFont, PingFang SC, Hiragino Sans GB, Microsoft YaHei, Noto Sans SC, system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 400
    lineHeight: 1.45
  admin-mono:
    fontFamily: "SF Mono, JetBrains Mono, Consolas, ui-monospace, monospace"
    fontSize: "13px"
    fontWeight: 400
rounded:
  sm: "2px"
  md: "4px"
  admin-sm: "4px"
  admin-md: "8px"
  pill: "999px"
spacing:
  "1": "4px"
  "2": "8px"
  "3": "12px"
  "4": "16px"
  "5": "24px"
  "6": "32px"
  "7": "48px"
  "8": "64px"
  "9": "96px"
  gutter: "clamp(16px, 4vw, 40px)"
  wrap: "1240px"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.sm}"
    padding: "12px 22px"
    height: "48px"
  button-primary-hover:
    backgroundColor: "{colors.primary-press}"
  button-secondary:
    backgroundColor: "transparent"
    textColor: "{colors.text}"
    rounded: "{rounded.sm}"
    padding: "12px 22px"
    height: "48px"
  button-secondary-hover:
    backgroundColor: "{colors.text}"
    textColor: "{colors.sheet}"
  input:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.text}"
    rounded: "{rounded.sm}"
    padding: "11px 12px"
    height: "48px"
  specimen-sheet:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.text}"
    rounded: "0px"
    padding: "12px 12px 0"
  policy-sheet:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.text}"
    rounded: "0px"
    padding: "48px"
  cookie-note:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.text}"
    rounded: "0px"
    padding: "16px"
  drawer-nav-item:
    backgroundColor: "transparent"
    textColor: "{colors.on-steel}"
    rounded: "{rounded.sm}"
    padding: "0 12px"
    height: "40px"
  drawer-nav-item-current:
    backgroundColor: "{colors.on-steel}"
    textColor: "{colors.steel}"
  admin-button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.admin-sm}"
    padding: "0 16px"
    height: "36px"
  admin-button-default:
    backgroundColor: "{colors.admin-surface}"
    textColor: "{colors.admin-text}"
    rounded: "{rounded.admin-sm}"
    padding: "0 16px"
    height: "36px"
  admin-button-danger:
    backgroundColor: "{colors.admin-surface}"
    textColor: "{colors.admin-danger}"
    rounded: "{rounded.admin-sm}"
    padding: "0 16px"
    height: "36px"
  admin-input:
    backgroundColor: "{colors.admin-surface}"
    textColor: "{colors.admin-text}"
    rounded: "{rounded.admin-sm}"
    padding: "6px 10px"
    height: "36px"
  admin-panel:
    backgroundColor: "{colors.admin-surface}"
    rounded: "{rounded.admin-md}"
    padding: "16px"
  admin-badge:
    backgroundColor: "{colors.admin-neutral-tint}"
    textColor: "{colors.admin-text-muted}"
    rounded: "{rounded.pill}"
    padding: "1px 8px"
  admin-nav-item-current:
    backgroundColor: "{colors.on-steel}"
    textColor: "{colors.steel}"
    rounded: "{rounded.admin-sm}"
    height: "40px"
---

# Design System: Global Shop

## Overview

**Creative North Star: "The Specimen Archive"**

Every product is a catalogued specimen: mounted on a white archival sheet, hinged to it with two strips of linen tape, and identified by a typed accession label that states its real facts (number, name, category, price). The storefront is the cabinet: solid cabinet-steel fields for the header band, the drawer front and the footer; cool mount board as the ground; specimen sheets laid on it. The home page opens as a pulled-out drawer whose front carries a typed label card and whose bed holds the featured specimens in an asymmetric arrangement (one large sheet, smaller sheets beside it). Checkout is a run of numbered stations. The admin is the back room of the same archive: the same steel owns its sidebar and the same indigo stamp ink marks every action, but the work surface is a quiet cool-grey and white panel register with no specimen ornaments.

The two surfaces share one world and differ deliberately in register. The storefront (English, mobile first) uses Archivo for display and UI and Courier Prime as the typewriter for label data; corners are nearly square (2px) and depth is the soft drop of paper on board. The admin (Chinese, desktop first) uses the system Chinese UI stack, monospace only for IDs, SKUs and tracking numbers, slightly rounder 4px/8px corners, and dense tables. Neither surface uses image generation or raster ornament: the linen hinges, label holder, drawer pull and stamps are all CSS.

State is drawn as a mark rather than colour alone: sold out is a rotated stamp plus a greyed plate; unavailable options are struck through on a dashed border; order status in the storefront is a bordered typed stamp, cancelled and refunded go dashed; admin status is a tinted pill with a dot and text.

**Key Characteristics:**
- Cool archival mount board ground (never cream), white specimen sheets with a hairline edge.
- Cabinet steel, a deep slate green-grey, as solid fields: storefront header, drawer front, footer; admin sidebar.
- Indigo stamp ink is the only action colour, also used for stamps and the current step.
- Archivo for words, Courier Prime for facts (numbers, prices, SKUs, dates, accession labels).
- Linen-tape hinges, typed label cards and stamped marks, all drawn in CSS.
- Admin: same steel and ink, system Chinese stack, tabular figures, no specimen ornaments.

## Colors

A cool, low-chroma green-grey archive with one saturated ink: indigo for anything you can press.

### Primary
- **Indigo Stamp Ink** (primary): primary buttons, links on hover, the checked option dot, the current checkout station, focus rings, text selection, the admin's primary buttons, priority panels and attention KPIs. Pressed state deepens to **Pressed Ink** (primary-press). **Ink Wash** (primary-tint) is the 3px focus halo on inputs and the info-alert ground; the admin uses a slightly lighter wash (admin-primary-tint).

### Neutral
- **Cabinet Steel** (steel): the solid field of the storefront header, drawer front and footer, and the admin sidebar. **Steel Facing** (steel-2) is the shipping strip, hover fill and search panel; **Steel Seam** (steel-line) is the hairline between steel parts and the drawer pull.
- **Steel Label Text** (on-steel) and **Steel Muted** (on-steel-muted): text on steel. On-steel is also the fill of the current nav drawer, inverting it to a pale label on the steel.
- **Archival Mount Board** (board): the storefront page ground. **Drawer Bed** (board-deep): the inset bed under featured specimens and the empty plate behind images.
- **Specimen Sheet** (sheet): every card, form panel, summary slip, ledger and auth sheet; also input grounds.
- **Linen Tape** (tape): only the hinge strips at the top of each plate.
- **Archive Ink** (text) and **Faded Ink** (text-muted): body and secondary text. **Hairline** (rule) for sheet edges and dividers; **Pencil Rule** (rule-strong) for input strokes, dashed separators and disabled outlines.
- **Admin work surface**: admin-bg ground, admin-surface white panels, admin-surface-2 for table heads and hover rows, admin-border / admin-border-strong for panel edges and input strokes, admin-text / admin-text-muted for copy.

### Semantic
- **Danger Red** (danger, admin-danger) with tints: errors, sold-out stamps, low-stock notes, compare-at savings, destructive actions.
- **Ledger Green** (success, admin-success) with tints: paid/completed status, OK alerts, active products.
- **Amber** (warning, admin-warning) with tints: pending payment and draft status in the admin; the storefront uses it only for the development-only mock payment banner. Borders on tinted alerts are mixed from the semantic colour, never a separate hex.
- **Dispatch Blue** (admin-shipped) with tint: the shipped status badge in the admin only; never an action colour.

### Named Rules
**The One Ink Rule.** Indigo is reserved for what can be pressed, the current step, and stamps. It is never a decorative fill, heading colour or background field.

**The Cool Board Rule.** The page ground is cool archival board (board) or the admin's cool grey (admin-bg), never cream or warm paper. Warmth appears only in the linen tape hinges.

**The Steel Is a Field Rule.** Cabinet steel appears as large solid bands (header, drawer front, footer, sidebar), never as a small accent or a button colour.

## Typography

**Display Font:** Archivo (self-hosted variable, with system-ui fallback)
**Body Font:** Archivo
**Label/Mono Font:** Courier Prime 400/700 (with Courier New, ui-monospace fallback)
**Admin Font:** system Chinese UI stack (PingFang SC, Hiragino Sans GB, Microsoft YaHei, Noto Sans SC); SF Mono / JetBrains Mono / Consolas for identifiers

**Character:** an institutional grotesque that names things, paired with a typewriter that records them. Archivo carries every word a person reads; Courier Prime carries every fact a cataloguer would type.

### Hierarchy
- **Display** (750, fluid 1.9 to 2.75rem, 1.15, tracked -0.025em): page and drawer-front headings, the product name on the product page.
- **Headline** (700, fluid 1.35 to 1.75rem, 1.15): section headings.
- **Title** (650, 1.0625rem, 1.3): specimen names on labels, cart line names; the lead specimen grows to 1.5rem.
- **Body** (400, 1rem, 1.55): running copy; product notes capped at 65ch, ledes at 46ch.
- **Label** (Courier Prime 400, 0.8125 to 0.875rem, tabular): accession numbers, categories, counts, fact keys, ledger heads, free-shipping terms.
- **Price** (Courier Prime 700, 1rem; 1.625rem on the product page, tabular): every money figure.
- **Stamp** (Courier Prime 700, 0.75 to 0.875rem, uppercase, tracked 0.08em): sold-out and order-status stamps only.
- **Admin** (system stack): page title 22px/650, panel title 15px/650, body 14px/1.6, KPI figure 28px/700 tabular, table heads 12px/600 muted, identifiers 13px mono.

### Named Rules
**The Typed Fact Rule.** Numbers, prices, SKUs, dates and accession data are set in the label mono with tabular figures; names and sentences never are.

**The Plain Back Room Rule.** The admin uses the system Chinese stack throughout. Courier Prime and Archivo do not cross into the admin; its only mono is for IDs, SKUs and tracking numbers.

## Layout

Storefront: a centred wrap of 1240px (820px for narrow pages) with a fluid gutter (16 to 40px). Spacing runs on a 4px-based scale (4, 8, 12, 16, 24, 32, 48, 64, 96). The sticky steel header is a shipping strip over a 64px row of logo, drawer nav, search and cart; below 900px the drawers move to their own horizontally scrolling row and search collapses to a disclosure. The home drawer bed is a 12-column grid at 720px and up: the lead specimen spans 7, the smaller sheets stack in 5 as image-beside-label rows, and the category index spans the full width under a dashed border. Below 720px the lead sheet fills the width and the rest start a horizontal snap-scroll row at 68% width. Listing grids step 2, 3, 4 columns at 720px and 1100px. The product page splits 1.15fr / 1fr at 900px with a sticky gallery. Cart and checkout pair a main column with a 360px sticky slip at 900px, under a three-station progress bar that marks the stock-reservation point.

Admin: a 224px steel sidebar beside a content column (max 1400px, 880px narrow) padded 24/32px. Below 1024px the sidebar becomes a sticky top bar with a scrolling nav row. Detail pages use a main column plus a 360px aside (320px under 1200px), stacking below 900px with the action aside moved first. KPIs run 2 columns, 4 at 900px. Tables scroll inside their own wrapper.

**The Gutter Pacing Rule.** Dense label passages are followed by a quiet sheet or a generous section gap (48px); do not stack two dense blocks without air.

## Elevation & Depth

Depth is paper on board: specimen sheets, slips, ledgers and form panels carry a soft, low drop that reads as a sheet resting on mount board, and lift slightly on hover. Steel fields are flat. The drawer bed is recessed with an inset shadow from the drawer front above, and the drawer pull casts a small shadow. The admin is nearly flat: panels take a 1px ambient shadow, and only a hovered KPI link lifts.

### Shadow Vocabulary
- **Sheet** (`0 1px 1px rgb(22 26 24 / 0.06), 0 10px 24px -14px rgb(22 26 24 / 0.28)`): every storefront sheet at rest.
- **Lift** (`0 2px 4px rgb(22 26 24 / 0.08), 0 18px 36px -18px rgb(22 26 24 / 0.34)`): a specimen under hover, with a 2px rise.
- **Drawer bed inset** (`inset 0 10px 18px -12px rgb(22 26 24 / 0.45)`): the bed under the drawer front.
- **Admin ambient** (`0 1px 2px rgb(26 31 28 / 0.06)`): admin panels.
- **Admin raised** (`0 4px 12px -2px rgb(26 31 28 / 0.12), 0 1px 3px rgb(26 31 28 / 0.08)`): hovered KPI tiles.

### Named Rules
**The Paper Drop Rule.** Shadows are soft and diffuse, as paper on board. No hard offset shadows.

## Shapes

Storefront corners are nearly square: 2px on buttons, inputs, stamps and nav drawers; specimen sheets, slips and ledgers have no radius at all, only a hairline edge. Circles appear only in functional marks (the option tick, station numbers). Dashed strokes signal something provisional or unavailable: disabled buttons, unavailable options, cancelled and refunded stamps, the category index frame, empty states. The label holder on the drawer front is a sheet with an inner double rule (an inset 1px line 5px inside the edge). Linen hinges are two small rotated rectangles (-4deg and 3deg) overlapping the top edge of each plate.

The admin softens to 4px controls and 8px panels, pill badges, and keeps dashed borders for empty blocks and the new-SKU row.

## Components

### Buttons
Square-shouldered and inked; one pressable thing per view gets the full ink.
- **Shape:** near-square (2px); admin 4px.
- **Primary:** indigo fill, white text, 48px tall, 12px 22px padding, weight 650. Admin: 36px tall, weight 500.
- **Hover / Active:** fill deepens to pressed ink; active nudges down 1px. Focus is a 2px indigo outline at 2px offset.
- **Secondary:** transparent with a 1px archive-ink outline; hover inverts to ink fill with sheet text. Used for the secondary specimens on the drawer bed and for pagers.
- **Disabled:** transparent, muted text, dashed pencil-rule border.
- **Admin default:** white with a strong grey stroke. **Admin danger:** red text with a pale red stroke, red-tint fill on hover, always behind a confirmation that names the action.

### Specimen Sheet (signature)
The product card. A sheet-white panel with a hairline edge and the Sheet shadow; the plate (square, 16:10 for the lead) sits on drawer-bed grey with two linen hinges at its top edge. Under a hairline, the accession label: name (Title), one-line fact (2-line clamp), a typed meta row (No. 0001 / category), and the typed price. The whole sheet is the link; the action button sits above the link layer. Sold out: the plate greys and a rotated red stamp sits at its lower right.

### Stamps
Courier Prime 700, uppercase, tracked, 2px current-colour border, 2px radius, rotated -3 to -6deg on plates and order heads (flat in the small variant). Colour follows status: amber pending, green paid/completed, indigo shipped, muted and dashed for cancelled/refunded.

### Inputs / Fields
- **Style:** sheet ground, 1px pencil-rule stroke, 2px radius, 48px tall, 16px text (prevents iOS zoom). Labels sit above in 0.875rem/600.
- **Focus:** indigo border plus a 3px ink-wash halo.
- **Error:** danger border, a 0.8125rem danger message below. Admin fields are the same pattern at 36px and 4px radius.

### Option Selector
Full-width rows on the buy card: a tick circle, the option title, typed price/stock on the right. Checked: ink-dark 1.5px border and an indigo-filled tick. Unavailable: dashed border, muted, title struck through.

### Navigation
- **Storefront:** drawer fronts on steel, each a 40px outlined tab (steel-seam border); hover fills steel-2; the current drawer inverts to a pale label. The cart is an outlined tab with a typed count chip.
- **Admin:** sidebar links 40px, muted on steel; hover steel-2; current inverts to pale on steel with 600 weight. Below 1024px it becomes a scrolling top row.

### Stations
Checkout progress: three equal segments with a 3px top rule and a typed numeral in a circle. Done steps rule in ink; the current step rules in indigo with a filled numeral. A typed note marks where stock is reserved.

### Slip and Ledger
The order summary is a sheet slip of typed rows closed by a 1.5px ink total rule; dashed rules separate groups. Order history is a ledger table with typed heads and money, reflowing to two-column rows under 600px.

### Policy Sheet and Cookie Note
Long documents (returns, privacy) are typed onto one white sheet on the board: hairline edge, sheet shadow, no radius, 48px inside (32px/24px on phones), text held to 68ch. Key terms open the sheet as a facts list (mono labels, sans values, numbers typed). Sections are separated by 48px, never by cards. The cookie note is a slip of the same paper pinned to the viewport bottom: full width with a top rule on phones, a 30rem slip at the bottom right from 720px, lift shadow, one secondary "Dismiss" button. While it shows, the footer and scroll padding reserve room so it never hides the page's end or a focused field.

### Alerts
Typed slips: a 1px current-colour border on a tinted ground, led by a Courier Prime 700 tag (NOTE, OK, INFO). Admin alerts are the same tinted box without the typed tag.

### Admin Status Badge
Pill, 12px/600, tinted ground with matching text and a 6px current-colour dot before the label.

### Admin Panel and KPI
White panels, 8px radius, hairline border, ambient shadow, a 48px head row over a 16px body. A priority panel (the next action on an order) takes an indigo 1px ring. KPI tiles carry a 28px tabular figure; an attention KPI takes an indigo border and indigo foot text.

### Motion
Ease-out (cubic-bezier(0.16, 1, 0.3, 1)) at 150 to 220ms for state changes. The home drawer slides open once on load (bed unclips over 600ms, specimens rise 18px over 700ms, staggered 90/160/230/300ms). Under reduced motion everything is shown at rest.

## Do's and Don'ts

### Do:
- **Do** put every product on a specimen sheet with its typed accession label visible; the label never hides behind a hover.
- **Do** set prices, counts, SKUs, dates and accession numbers in Courier Prime with tabular figures (storefront) or tabular system figures and mono identifiers (admin).
- **Do** reserve indigo for the single focused action per view, the current step, and stamps.
- **Do** draw state as a mark: stamp, strike-through, dashed outline, or dot-plus-text, never colour alone.
- **Do** keep cabinet steel as solid bands: header, drawer front, footer, admin sidebar.
- **Do** keep the admin in the system Chinese stack with 36px controls, 4px/8px corners and no specimen ornament.
- **Do** keep linen hinges, label holders and stamps in CSS; they need no raster.

### Don't:
- **Don't** use a cream or warm paper ground; the board is cool green-grey.
- **Don't** use indigo as a fill for headings, sections or decoration, and don't introduce a second action colour.
- **Don't** use hard offset shadows; depth is soft paper on board.
- **Don't** round storefront controls beyond 2px, or put radius on specimen sheets, slips or ledgers.
- **Don't** bring hinges, typed slips, stamps or Courier Prime into the admin.
- **Don't** use glyph characters as icons; icons are the stroked SVG set (1.6 to 1.7 stroke, round caps).
