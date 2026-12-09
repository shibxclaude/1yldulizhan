-- Whether this order currently holds units deducted from product_variants.stock that have not
-- left the warehouse. Refunds and cancellations return stock only when this is true.
alter table orders add column stock_reserved boolean not null default false;
update orders set stock_reserved = true where status in ('PENDING_PAYMENT', 'PAID');
