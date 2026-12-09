-- Cumulative amount refunded on this payment (partial refunds made in the Stripe dashboard included)
alter table payments add column refunded_amount numeric(12, 2) not null default 0;
