-- V7: extend insurance_reviews with pet/breed/age snapshot, claim status/coverage, visibility, and author-product uniqueness.
-- Additive only: adds columns, foreign keys, and constraints without modifying or removing existing columns.
-- V6 is reserved for another task; this migration intentionally uses V7.

alter table insurance_reviews
    add column pet_id bigint,
    add column breed_id bigint,
    add column age_band enum ('ADULT','PUPPY','SENIOR','UNKNOWN') not null default 'UNKNOWN',
    add column claim_status enum ('DENIED','NONE','PAID','PARTIAL') not null default 'NONE',
    add column claim_coverage_item_id bigint,
    add column visibility enum ('HIDDEN','VISIBLE') not null default 'VISIBLE';

alter table insurance_reviews
    add constraint uq_insurance_reviews_author_product unique (author_id, product_id),
    add constraint fk_insurance_reviews_pet foreign key (pet_id) references pets (id),
    add constraint fk_insurance_reviews_breed foreign key (breed_id) references pet_breeds (id),
    add constraint fk_insurance_reviews_claim_coverage foreign key (claim_coverage_item_id) references coverage_items (id);

create index idx_insurance_reviews_product_vis_breed
    on insurance_reviews (product_id, visibility, breed_id);
