-- Single shared sequence used by GenerationType.AUTO under Hibernate 5 (upgrade trap #5)
create sequence hibernate_sequence start with 1 increment by 1;

create table warehouse (
    id          bigint       not null primary key,
    created_at  timestamp,
    updated_at  timestamp,
    version     bigint,
    code        varchar(16)  not null unique,
    name        varchar(255) not null,
    city        varchar(255)
);

create table product (
    id              bigint         not null primary key,
    created_at      timestamp,
    updated_at      timestamp,
    version         bigint,
    sku             varchar(64)    not null unique,
    name            varchar(255)   not null,
    price_amount    numeric(19, 2) not null,
    price_currency  varchar(3)     not null,
    attributes      jsonb,
    active          boolean        not null default true
);

create table stock_item (
    id             bigint  not null primary key,
    created_at     timestamp,
    updated_at     timestamp,
    version        bigint,
    product_id     bigint  not null references product (id),
    warehouse_id   bigint  not null references warehouse (id),
    quantity       integer not null,
    reorder_level  integer not null,
    constraint uk_stock_item_product_warehouse unique (product_id, warehouse_id)
);

create table stock_movement (
    id            bigint      not null primary key,
    created_at    timestamp,
    updated_at    timestamp,
    version       bigint,
    product_id    bigint      not null references product (id),
    warehouse_id  bigint      not null references warehouse (id),
    type          varchar(16) not null,
    quantity      integer     not null,
    reason        varchar(255),
    reference     varchar(255)
);

create table supplier (
    id              bigint       not null primary key,
    created_at      timestamp,
    updated_at      timestamp,
    version         bigint,
    name            varchar(255) not null,
    email           varchar(255),
    lead_time_days  integer      not null
);

create table purchase_order (
    id            bigint      not null primary key,
    created_at    timestamp,
    updated_at    timestamp,
    version       bigint,
    supplier_id   bigint      not null references supplier (id),
    warehouse_id  bigint      not null references warehouse (id),
    status        varchar(16) not null
);

create table purchase_order_line (
    id                   bigint         not null primary key,
    created_at           timestamp,
    updated_at           timestamp,
    version              bigint,
    purchase_order_id    bigint         not null references purchase_order (id),
    product_id           bigint         not null references product (id),
    quantity             integer        not null,
    unit_price_amount    numeric(19, 2) not null,
    unit_price_currency  varchar(3)     not null
);

create table sales_order (
    id             bigint       not null primary key,
    created_at     timestamp,
    updated_at     timestamp,
    version        bigint,
    customer_name  varchar(255) not null,
    warehouse_id   bigint       not null references warehouse (id),
    status         varchar(16)  not null
);

create table sales_order_line (
    id                   bigint         not null primary key,
    created_at           timestamp,
    updated_at           timestamp,
    version              bigint,
    sales_order_id       bigint         not null references sales_order (id),
    product_id           bigint         not null references product (id),
    quantity             integer        not null,
    unit_price_amount    numeric(19, 2) not null,
    unit_price_currency  varchar(3)     not null
);

create index idx_stock_movement_product on stock_movement (product_id);
create index idx_purchase_order_line_po on purchase_order_line (purchase_order_id);
create index idx_sales_order_line_so on sales_order_line (sales_order_id);
