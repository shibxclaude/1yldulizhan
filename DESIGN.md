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

<!-- impeccable:design-map -->
Name: Global Shop
Colors: primary: primary #2a3a9e; neutral: steel #25312d; semantic: danger #a3291f; primary: primary-press #1f2c80; primary: primary-tint #e3e6f4; primary: on-primary #ffffff (+30 more in the sidecar)
Fonts: Archivo (display, headline, title, subhead, body); Courier Prime (label, fine, price, stamp); -apple-system (admin-headline, admin-title, admin-body, admin-caption, admin-figure); SF Mono (admin-mono)
Spacing: 1 4px, 2 8px, 3 12px, 4 16px, 5 24px, 6 32px, 7 48px, 8 64px, 9 96px, gutter clamp(16px, 4vw, 40px), wrap 1240px
Radius: sm 2px, md 4px, admin-sm 4px, admin-md 8px, pill 999px
North Star: "The Specimen Archive"
Rules:
- The One Ink Rule. Indigo is reserved for what can be pressed, the current step, and stamps.
- The Cool Board Rule. The page ground is cool archival board (board) or the admin's cool grey (admin-bg), never cream or warm paper.
- The Steel Is a Field Rule. Cabinet steel appears as large solid bands (header, drawer front, footer, sidebar), never as a small accent or a button colour.
- The Typed Fact Rule. Numbers, prices, SKUs, dates and accession data are set in the label mono with tabular figures; names and sentences never are.
- The Plain Back Room Rule. The admin uses the system Chinese stack throughout.
- The Gutter Pacing Rule. Dense label passages are followed by a quiet sheet or a generous section gap (48px); do not stack two dense blocks without air.
- (+1 more)
Elevation:
- Sheet: 0 1px 1px rgb(22 26 24 / 0.06), 0 10px 24px -14px rgb(22 26 24 / 0.28)
- Lift: 0 2px 4px rgb(22 26 24 / 0.08), 0 18px 36px -18px rgb(22 26 24 / 0.34)
- Drawer bed inset: inset 0 10px 18px -12px rgb(22 26 24 / 0.45)
- Admin ambient: 0 1px 2px rgb(26 31 28 / 0.06)
- Admin raised: 0 4px 12px -2px rgb(26 31 28 / 0.12), 0 1px 3px rgb(26 31 28 / 0.08)
Don't:
- Don't use a cream or warm paper ground; the board is cool green-grey.
- Don't use indigo as a fill for headings, sections or decoration, and don't introduce a second action colour.
- Don't use hard offset shadows; depth is soft paper on board.
- Don't round storefront controls beyond 2px, or put radius on specimen sheets, slips or ledgers.
- Don't bring hinges, typed slips, stamps or Courier Prime into the admin.
- Don't use glyph characters as icons; icons are the stroked SVG set (1.6 to 1.7 stroke, round caps).
Full: .impeccable/design-full.md (read a section when you need its detail)
