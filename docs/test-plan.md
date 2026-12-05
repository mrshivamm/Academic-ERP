# Test Plan – Student Admission 1.1

| ID | Scenario | Expected result |
|---|---|---|
| T01 | Open portal without login | Sign-in screen; protected APIs return 401 |
| T02 | Sign in using valid Google account | Session established; role resolved server-side |
| T03 | Email in ADMIN_EMAILS signs in | ADMIN dashboard displayed |
| T04 | Other verified Google email signs in | NORMAL_USER dashboard displayed |
| T05 | Normal user calls POST /api/students | 403 Forbidden |
| T06 | Admin requests domain list | Active domains returned |
| T07 | Admin submits valid student | 201 Created and generated roll number returned |
| T08 | Submit duplicate student email | 400/409 client error; no duplicate row |
| T09 | Submit missing name/email/domain | Validation error; no student created |
| T10 | Upload unsupported image type | 400 Bad Request |
| T11 | Upload image larger than 5 MB | 413 Payload Too Large |
| T12 | Submit two admissions in parallel | Unique roll numbers; counter lock serializes allocation |
| T13 | Normal user requests own admission | Only matching email record returned |
| T14 | Normal user requests all students | 403 Forbidden |
| T15 | Database inspection after image upload | photograph_path set; no image BLOB column |
