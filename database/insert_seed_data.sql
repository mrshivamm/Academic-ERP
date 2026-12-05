-- Step 3: seed example admission domains and counters.
-- Confirm the official domain names and roll-number prefixes with the instructor.
INSERT INTO domains(code, name, roll_prefix) VALUES
    ('IMT-CSE', 'iM.Tech CSE', 'IMT'),
    ('MTECH-ECE', 'M.Tech ECE', 'MSE'),
    ('MTECH-CSE', 'M.Tech CSE', 'MSC');

INSERT INTO roll_number_counters(domain_id, next_value)
SELECT id, 1 FROM domains;
