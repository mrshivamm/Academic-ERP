-- Reference logical schema. Hibernate creates/updates these tables in the coursework setup.
CREATE TABLE domains (
  id BIGSERIAL PRIMARY KEY,
  code VARCHAR(12) NOT NULL UNIQUE,
  name VARCHAR(100) NOT NULL UNIQUE,
  roll_prefix VARCHAR(5) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE app_users (
  id BIGSERIAL PRIMARY KEY,
  email VARCHAR(254) NOT NULL UNIQUE,
  full_name VARCHAR(255) NOT NULL,
  role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN','NORMAL_USER')),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE roll_number_counters (
  id BIGSERIAL PRIMARY KEY,
  domain_id BIGINT NOT NULL UNIQUE REFERENCES domains(id),
  next_value BIGINT NOT NULL
);
CREATE TABLE students (
  student_id BIGSERIAL PRIMARY KEY,
  roll_number VARCHAR(20) NOT NULL UNIQUE,
  first_name VARCHAR(80) NOT NULL,
  last_name VARCHAR(80) NOT NULL,
  email VARCHAR(254) NOT NULL UNIQUE,
  photograph_path VARCHAR(500),
  domain_id BIGINT NOT NULL REFERENCES domains(id),
  admitted_at TIMESTAMP WITH TIME ZONE NOT NULL
);
