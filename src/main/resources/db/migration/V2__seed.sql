-- Warehouses
insert into warehouse (id, created_at, updated_at, version, code, name, city) values
    (nextval('hibernate_sequence'), now(), now(), 0, 'HAN', 'Hanoi Central', 'Hanoi'),
    (nextval('hibernate_sequence'), now(), now(), 0, 'SGN', 'Saigon South', 'Ho Chi Minh City'),
    (nextval('hibernate_sequence'), now(), now(), 0, 'DAD', 'Da Nang Port', 'Da Nang');

-- 20 products: SKU-001 .. SKU-020
insert into product (id, created_at, updated_at, version, sku, name, price_amount, price_currency, attributes, active)
select nextval('hibernate_sequence'), now(), now(), 0,
       'SKU-' || lpad(n::text, 3, '0'),
       'Product ' || n,
       round((5 + n * 2.5)::numeric, 2),
       'USD',
       jsonb_build_object('colour', (array['red', 'green', 'blue', 'black'])[1 + n % 4],
                          'size', (array['S', 'M', 'L'])[1 + n % 3]),
       true
from generate_series(1, 20) as n;

-- Stock items: every product in HAN, odd products in SGN, every 5th product in DAD.
-- Products whose number is divisible by 4 are below their reorder level in HAN.
insert into stock_item (id, created_at, updated_at, version, product_id, warehouse_id, quantity, reorder_level)
select nextval('hibernate_sequence'), now(), now(), 0, p.id, w.id,
       case when cast(substr(p.sku, 5) as int) % 4 = 0 then 3 else 100 + cast(substr(p.sku, 5) as int) end,
       10
from product p
         cross join warehouse w
where w.code = 'HAN';

insert into stock_item (id, created_at, updated_at, version, product_id, warehouse_id, quantity, reorder_level)
select nextval('hibernate_sequence'), now(), now(), 0, p.id, w.id, 50, 20
from product p
         cross join warehouse w
where w.code = 'SGN'
  and cast(substr(p.sku, 5) as int) % 2 = 1;

insert into stock_item (id, created_at, updated_at, version, product_id, warehouse_id, quantity, reorder_level)
select nextval('hibernate_sequence'), now(), now(), 0, p.id, w.id, 5, 15
from product p
         cross join warehouse w
where w.code = 'DAD'
  and cast(substr(p.sku, 5) as int) % 5 = 0;

-- Suppliers
insert into supplier (id, created_at, updated_at, version, name, email, lead_time_days) values
    (nextval('hibernate_sequence'), now(), now(), 0, 'Mekong Supply Co.', 'sales@mekong-supply.example', 5),
    (nextval('hibernate_sequence'), now(), now(), 0, 'Red River Trading', 'orders@redriver.example', 10);
