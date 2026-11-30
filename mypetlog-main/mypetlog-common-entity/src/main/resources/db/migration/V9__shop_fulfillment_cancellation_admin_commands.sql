-- V9: admin shop operations (docs/ADMIN_SHOP_OPERATIONS_DESIGN_2026-11-30.md section 3).
-- Additive only: nullable shipment columns on shop_orders and two new tables.

alter table shop_orders
    add column courier varchar(40),
    add column tracking_number varchar(60),
    add column shipped_at datetime(6),
    add column delivered_at datetime(6);

-- One full cancellation per order. The unique order_id is the double-refund guard.
-- The provider call happens outside any DB transaction; this row is committed first so a lost
-- response or crashed server always leaves something to reconcile against the provider lookup.
create table shop_payment_cancellations (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    order_id bigint not null,
    requester_type varchar(20) not null,
    requested_by bigint not null,
    reason varchar(200) not null,
    amount bigint not null,
    payment_key varchar(200) not null,
    status varchar(20) not null,
    claim_token varchar(36) not null,
    lease_until datetime(6) not null,
    idempotency_key varchar(64) not null,
    attempts integer not null,
    pg_status varchar(40),
    pg_summary varchar(400),
    primary key (id),
    constraint uq_payment_cancellation_order unique (order_id),
    constraint fk_payment_cancellation_order foreign key (order_id) references shop_orders (id),
    constraint fk_payment_cancellation_user foreign key (requested_by) references users (id),
    index idx_payment_cancellation_status (status, lease_until)
) engine=InnoDB;

-- Admin app -> API command queue. The admin app only inserts rows; the API processor claims them
-- with FOR UPDATE SKIP LOCKED and performs any provider call.
create table admin_commands (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    type varchar(40) not null,
    target_id bigint not null,
    payload varchar(2000),
    requested_by bigint not null,
    request_key varchar(64) not null,
    status varchar(20) not null,
    claim_token varchar(36),
    lease_until datetime(6),
    attempts integer not null,
    result_code varchar(60),
    result_message varchar(400),
    finished_at datetime(6),
    primary key (id),
    constraint uq_admin_command_request unique (type, target_id, request_key),
    constraint fk_admin_command_user foreign key (requested_by) references users (id),
    index idx_admin_command_status (status, created_at)
) engine=InnoDB;
