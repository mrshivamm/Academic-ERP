-- Step 1: create base tables for Academic ERP use case 1.1.
CREATE TABLE app_users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE domains (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(12) NOT NULL,
    name VARCHAR(100) NOT NULL,
    roll_prefix VARCHAR(5) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE roll_number_counters (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL,
    next_value BIGINT NOT NULL
);

CREATE TABLE students (
    student_id BIGSERIAL PRIMARY KEY,
    roll_number VARCHAR(20) NOT NULL,
    first_name VARCHAR(80) NOT NULL,
    last_name VARCHAR(80) NOT NULL,
    email VARCHAR(254) NOT NULL,
    photograph_path VARCHAR(500),
    domain_id BIGINT NOT NULL,
    admitted_at TIMESTAMPTZ NOT NULL
);
