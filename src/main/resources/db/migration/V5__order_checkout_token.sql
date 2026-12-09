-- One-time token of the checkout page that placed the order. Unique, so a resubmitted page (double click,
-- back button, two tabs, two app nodes) can never create a second order: the duplicate insert fails and
-- the shopper is sent to the existing order instead.
alter table orders add column checkout_token varchar(64);
create unique index ux_orders_checkout_token on orders (checkout_token) where checkout_token is not null;
