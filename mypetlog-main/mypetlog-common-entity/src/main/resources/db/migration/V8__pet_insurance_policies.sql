-- V8: insurance a pet's owner says the pet already has (insurance guide stage 3, coverage gap).
-- Additive only. A policy points either to a registered product (product_id) or carries a free-form insurer/product
-- name typed by the owner; the free-form text is shown back to the owner only and is never sent to the external LLM.
-- Policies and their coverage rows are soft deleted (deleted_at) like the other insurance tables.

create table pet_insurance_policies (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    pet_id bigint not null,
    product_id bigint,
    insurer_name varchar(100),
    product_name varchar(100),
    start_date date not null,
    status enum ('ACTIVE','ENDED') not null,
    ended_on date,
    primary key (id),
    constraint fk_pet_policy_pet foreign key (pet_id) references pets (id),
    constraint fk_pet_policy_product foreign key (product_id) references insurance_products (id),
    index idx_pet_policy_pet_status (pet_id, status, deleted_at)
) engine=InnoDB;

create table pet_insurance_policy_coverages (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    policy_id bigint not null,
    coverage_item_id bigint not null,
    primary key (id),
    constraint uq_pet_policy_coverage unique (policy_id, coverage_item_id),
    constraint fk_pet_policy_cov_policy foreign key (policy_id) references pet_insurance_policies (id),
    constraint fk_pet_policy_cov_item foreign key (coverage_item_id) references coverage_items (id)
) engine=InnoDB;
