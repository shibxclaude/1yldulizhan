---
version: 1
slug: "src-main-resources-templates-store-index-html"
primary_target: "src/main/resources/templates/store/index.html"
related_targets: ["src/main/resources/templates/store/product.html","src/main/resources/templates/store/list.html","src/main/resources/templates/store/cart.html","src/main/resources/templates/store/checkout.html","src/main/resources/templates/store/order.html"]
---

# Storefront (English) — surface brief

Scope: every page under templates/store, plus templates/error.html and templates/payment/mock.html. Mode: Persuade for home, listing and product pages; Operate inside the same world for cart, checkout, order, account and auth.

Audience: shoppers in Europe and North America, mostly on phones and arriving from social ads. They should understand the store in one screen, open a product, choose an option, and pay without second-guessing.
Proof on hand: real product facts only (name, category, summary, price, compare-at price, stock, options, description), shipping terms from config, and secure checkout. No reviews or stats.

## Direction contract

THESIS: Every product is a catalogued specimen: mounted on an archival sheet, hinged with linen tape, and identified by a typed accession label that carries its real facts. This refuses the category default of a lifestyle hero, a centred headline and a row of identical tiles.

OWN-WORLD: The ground is cool archival mount board, never cream. Specimen sheets are white with a hairline edge. Cabinet steel, a deep slate green-grey, owns the header band, the footer and the drawer fronts as solid fields. Indigo stamp ink is the only action colour and is reserved for things you can press, plus stamps. Display and UI text use an institutional grotesque. Label data (numbers, prices, SKUs, dates) is typed in a typewriter mono. Sold out and status are stamped marks and strike-throughs, not colour alone.

STORY: The visitor opens a drawer, sees real goods labelled with their facts, believes they are well made because the label states what they are made of, opens one, picks an option on its label, adds it to the cart, and checks out in three numbered stations.

FIRST VIEWPORT: The home page opens as a pulled-out cabinet drawer. The drawer-front label card (the store name, one line of offer, free-shipping threshold) sits on the slate front. Below it, the drawer bed of mount board holds the featured specimens: one large sheet and two smaller ones, asymmetric, each with its accession label (number, name, price) and a working "Add to cart" on single-option items, "Choose option" otherwise. On mobile the large sheet fills the width under the drawer label, and the others start in a horizontal scroll row.

FORM: Natural-history herbarium cabinet and specimen sheets, position 6 of 7 on my ordered list (care label, swatch book, customs parcel, dry-goods shelf, glaze tiles, herbarium, mail-order catalog). seed:a9e337694228c1b1
Raises: from the glaze shelf, each image always sits beside its recipe card (the label never hides behind a hover). From the understory, the brightest ink is reserved for the single focused action per view. From the jackfield, state is drawn as a mark (strike, stamp, outline), never colour alone. From the darkroom, checkout is fixed stations in order, with the stock-reservation point marked. From the manga page, gutters set the pace: dense label passages are followed by a quiet sheet.

Signature interaction: on the home page, the drawer slides out once on load (specimens rise from the drawer bed, staggered). Under reduced motion, it is shown already open.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
