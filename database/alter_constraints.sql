-- Step 2: apply integrity constraints after base tables are created.
ALTER TABLE app_users
    ADD CONSTRAINT uq_app_users_email UNIQUE (email),
    ADD CONSTRAINT ck_app_users_role CHECK (role IN ('ADMIN', 'NORMAL_USER'));

ALTER TABLE domains
    ADD CONSTRAINT uq_domains_code UNIQUE (code),
    ADD CONSTRAINT uq_domains_name UNIQUE (name);

ALTER TABLE roll_number_counters
    ADD CONSTRAINT uq_counter_domain UNIQUE (domain_id),
    ADD CONSTRAINT ck_counter_next_value CHECK (next_value > 0),
    ADD CONSTRAINT fk_counter_domain FOREIGN KEY (domain_id) REFERENCES domains(id);

ALTER TABLE students
    ADD CONSTRAINT uq_students_roll_number UNIQUE (roll_number),
    ADD CONSTRAINT uq_students_email UNIQUE (email),
    ADD CONSTRAINT fk_students_domain FOREIGN KEY (domain_id) REFERENCES domains(id);
