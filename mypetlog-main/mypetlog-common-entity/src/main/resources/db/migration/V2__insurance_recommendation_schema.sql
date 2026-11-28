-- V2: schema for the information-only pet insurance recommendation (design: docs/INSURANCE_RECOMMENDATION_DESIGN_2026-11-28.md section 8).
-- Additive only: new tables plus nullable columns on pet_insurance_matches. No existing column or table is changed.

create table coverage_items (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    code varchar(50) not null,
    description varchar(500),
    name varchar(100) not null,
    primary key (id),
    constraint uq_coverage_items_code unique (code)
) engine=InnoDB;

create table insurance_product_terms (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    coverage_rate_percent integer,
    deductible_amount decimal(19,4),
    deductible_currency varchar(3),
    extraction_model_version varchar(100),
    max_join_age_months integer,
    min_join_age_months integer,
    monthly_premium_from_amount decimal(19,4),
    monthly_premium_from_currency varchar(3),
    premium_basis varchar(300),
    renewal_limit_age_years integer,
    review_status enum ('ARCHIVED','DRAFT','PUBLISHED') not null,
    source_checked_at date not null,
    source_url varchar(500) not null,
    target_species enum ('BOTH','CAT','DOG') not null,
    waiting_period_days integer,
    product_id bigint not null,
    primary key (id),
    constraint uq_insurance_terms_product unique (product_id),
    constraint fk_insurance_terms_product foreign key (product_id) references insurance_products (id)
) engine=InnoDB;

create table insurance_product_coverages (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    limit_amount decimal(19,4),
    limit_currency varchar(3),
    note varchar(300),
    coverage_item_id bigint not null,
    product_id bigint not null,
    primary key (id),
    constraint uq_product_coverage unique (product_id, coverage_item_id),
    constraint fk_product_coverage_item foreign key (coverage_item_id) references coverage_items (id),
    constraint fk_product_coverage_product foreign key (product_id) references insurance_products (id)
) engine=InnoDB;

create table breed_risk_tags (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    importance enum ('HIGH','LOW','MEDIUM') not null,
    risk_tag varchar(50) not null,
    source_note varchar(300),
    source_url varchar(500),
    breed_id bigint not null,
    coverage_item_id bigint not null,
    primary key (id),
    constraint uq_breed_risk_tag unique (breed_id, risk_tag, coverage_item_id),
    constraint fk_breed_risk_breed foreign key (breed_id) references pet_breeds (id),
    constraint fk_breed_risk_coverage foreign key (coverage_item_id) references coverage_items (id)
) engine=InnoDB;

create table recommendation_rules (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    active bit not null,
    description varchar(300),
    rule_key varchar(80) not null,
    rule_value varchar(200) not null,
    rule_version varchar(20) not null,
    primary key (id),
    constraint uq_recommendation_rule unique (rule_version, rule_key)
) engine=InnoDB;

-- Recommendation result details; all nullable so rows written before the rule engine stay valid.
alter table pet_insurance_matches
    add column explanation varchar(1000),
    add column explanation_source enum ('FALLBACK','LLM'),
    add column input_snapshot varchar(4000),
    add column model_version varchar(100),
    add column rule_version varchar(20),
    add column score integer,
    add column status enum ('CLICKED','HIDDEN','SHOWN');

alter table pet_insurance_matches
    add constraint uq_pet_insurance_match unique (pet_id, product_id, rule_version, matched_date);
