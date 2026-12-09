-- Demo catalog. Delete this migration (before first run) if you don't want sample data.
insert into categories (name, slug, description, sort_order) values
    ('Apparel', 'apparel', 'Everyday essentials made to last.', 1),
    ('Accessories', 'accessories', 'Small things that make a difference.', 2),
    ('Home', 'home', 'Objects for slow mornings.', 3);

insert into products (category_id, name, slug, summary, description, status, featured) values
    ((select id from categories where slug = 'apparel'), 'Organic Cotton Tee', 'organic-cotton-tee',
     'Soft, breathable, 100% organic cotton.',
     'A heavyweight tee cut from GOTS-certified organic cotton.' || chr(10) || 'Pre-shrunk. Machine wash cold.',
     'ACTIVE', true),
    ((select id from categories where slug = 'apparel'), 'Merino Crew Sweater', 'merino-crew-sweater',
     'Fine-gauge merino wool for all seasons.',
     'Naturally temperature-regulating and odour-resistant.' || chr(10) || 'Hand wash or wool cycle.',
     'ACTIVE', true),
    ((select id from categories where slug = 'accessories'), 'Canvas Tote Bag', 'canvas-tote-bag',
     'Heavy-duty canvas tote with inner pocket.',
     '16oz waxed canvas. Fits a 15" laptop.',
     'ACTIVE', true),
    ((select id from categories where slug = 'home'), 'Ceramic Pour-Over Set', 'ceramic-pour-over-set',
     'Hand-glazed dripper and carafe.',
     'Includes dripper, 600ml carafe and 40 paper filters.',
     'ACTIVE', true);

insert into product_variants (product_id, sku, title, price, compare_at_price, stock, sort_order) values
    ((select id from products where slug = 'organic-cotton-tee'), 'TEE-WHT-S', 'White / S', 29.00, 35.00, 50, 1),
    ((select id from products where slug = 'organic-cotton-tee'), 'TEE-WHT-M', 'White / M', 29.00, 35.00, 50, 2),
    ((select id from products where slug = 'organic-cotton-tee'), 'TEE-BLK-M', 'Black / M', 29.00, 35.00, 30, 3),
    ((select id from products where slug = 'organic-cotton-tee'), 'TEE-BLK-L', 'Black / L', 29.00, 35.00, 0, 4),
    ((select id from products where slug = 'merino-crew-sweater'), 'MER-GRY-M', 'Grey / M', 119.00, null, 20, 1),
    ((select id from products where slug = 'merino-crew-sweater'), 'MER-NVY-L', 'Navy / L', 119.00, null, 15, 2),
    ((select id from products where slug = 'canvas-tote-bag'), 'TOTE-NAT', 'Natural', 45.00, null, 100, 1),
    ((select id from products where slug = 'ceramic-pour-over-set'), 'POUR-WHT', 'Matte White', 68.00, 79.00, 25, 1);

insert into product_images (product_id, url, alt, sort_order) values
    ((select id from products where slug = 'organic-cotton-tee'), 'https://picsum.photos/seed/tee/800/800', 'Organic Cotton Tee', 0),
    ((select id from products where slug = 'merino-crew-sweater'), 'https://picsum.photos/seed/merino/800/800', 'Merino Crew Sweater', 0),
    ((select id from products where slug = 'canvas-tote-bag'), 'https://picsum.photos/seed/tote/800/800', 'Canvas Tote Bag', 0),
    ((select id from products where slug = 'ceramic-pour-over-set'), 'https://picsum.photos/seed/pourover/800/800', 'Ceramic Pour-Over Set', 0);
