# Academic ERP -- Student Admission Portal

A web-based Student Admission Portal built with **React** and **Spring
Boot**. The application supports Google sign-in, role-based access,
student admission, student record management, and an administrative
dashboard backed by PostgreSQL.

> **Security:** Never commit OAuth client secrets, database passwords,
> or other credentials to Git. Supply them through environment
> variables.

------------------------------------------------------------------------

## Table of Contents

-   [Features](#features)
-   [Technology Stack](#technology-stack)
-   [Project Structure](#project-structure)
-   [Prerequisites](#prerequisites)
-   [Configuration](#configuration)
-   [Database Setup](#database-setup)
-   [Run the Application](#run-the-application)
-   [Application URLs](#application-urls)
-   [Admission Year and Roll Number](#admission-year-and-roll-number)
-   [Authentication and Roles](#authentication-and-roles)
-   [Troubleshooting](#troubleshooting)
-   [Development Notes](#development-notes)

------------------------------------------------------------------------

## Features

-   Google OAuth 2.0 / OpenID Connect sign-in.
-   Role-based access for administrators and normal users.
-   Student admission and student record management.
-   Domain-based student admission.
-   Automatic roll-number generation using a domain prefix, admission
    year, and sequence number.
-   Admission year stored with each student record.
-   Student photograph upload and storage.
-   Student details displayed in the admin and user dashboards.
-   Student archiving (soft deactivation) rather than immediate record
    deletion.
-   PostgreSQL persistence through Spring Data JPA.

The exact actions available to each role are controlled by the backend
security configuration.

## Technology Stack

  Layer         Technology
  ------------- ------------------------------------------
  Frontend      React, Vite
  Backend       Java, Spring Boot 3.3.5
  Security      Spring Security, Google OAuth 2.0 / OIDC
  Persistence   Spring Data JPA, Hibernate
  Database      PostgreSQL
  Build         Maven
  Runtime       Java 21

------------------------------------------------------------------------

## Project Structure

``` text
ESD/
├── backend/
│   ├── src/
│   │   └── main/
│   │       ├── java/
│   │       └── resources/
│   │           ├── application.yml
│   │           └── application.properties
│   └── pom.xml
│
└── frontend/
    ├── src/
    ├── package.json
    └── vite.config.js
```

Your local structure may contain additional files and packages.

------------------------------------------------------------------------

## Prerequisites

Install the following before running the project:

-   Java 21
-   Maven
-   Node.js and npm
-   PostgreSQL
-   A Google Cloud project with an OAuth 2.0 **Web application** client

Check your installations:

``` bash
java -version
mvn -version
node -v
npm -v
psql --version
```

------------------------------------------------------------------------

## Configuration

### 1. PostgreSQL environment variables

The backend expects these environment variables:

  Variable        Example value
  --------------- -------------------------------------------------
  `DB_URL`        `jdbc:postgresql://localhost:5432/academic_erp`
  `DB_USERNAME`   `postgres`
  `DB_PASSWORD`   Your local PostgreSQL password

### 2. Google OAuth environment variables

Set:

-   `GOOGLE_CLIENT_ID`
-   `GOOGLE_CLIENT_SECRET`

Do not put real credentials in this README, source code, screenshots, or
version control.

### 3. Spring configuration

The backend configuration should reference environment variables rather
than hardcoded secrets. For example, the datasource configuration in
`application.yml` can use:

``` yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/academic_erp}
    username: ${DB_USERNAME:postgres}
    password: ${DB_PASSWORD}
```

The Google registration should use:

``` yaml
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ${GOOGLE_CLIENT_ID}
            client-secret: ${GOOGLE_CLIENT_SECRET}
            scope:
              - openid
              - profile
              - email
```

If these properties already exist in your configuration, update the
existing entries instead of adding duplicate configuration blocks.

### 4. Google Cloud Console settings

In **Google Cloud Console → APIs & Services → Credentials**, configure
the OAuth client as a **Web application**.

Add the following:

**Authorized JavaScript origin**

``` text
http://localhost:5173
```

**Authorized redirect URI**

``` text
http://localhost:8080/login/oauth2/code/google
```

The redirect URI must match the backend callback URL exactly.

------------------------------------------------------------------------

## Database Setup

Create the database if it does not already exist:

``` sql
CREATE DATABASE academic_erp;
```

For example, connect as the PostgreSQL user and create it:

``` bash
sudo -u postgres psql
```

Then run:

``` sql
CREATE DATABASE academic_erp;
```

Exit the PostgreSQL prompt:

``` sql
\q
```

The application uses JPA entities and repositories to access the
database. Ensure the configured PostgreSQL user has permission to
connect to and modify the application database.

### Existing databases: admission year migration

If the `students` table already contains records and the
`admission_year` column has not yet been added, backfill it from
`admitted_at` before making it mandatory:

``` sql
ALTER TABLE students
ADD COLUMN IF NOT EXISTS admission_year INTEGER;

UPDATE students
SET admission_year = EXTRACT(YEAR FROM admitted_at)::INTEGER
WHERE admission_year IS NULL;

ALTER TABLE students
ALTER COLUMN admission_year SET NOT NULL;
```

**Back up the database before applying schema changes.** Do not drop
existing tables or use `create` / `create-drop` on a database containing
records.

------------------------------------------------------------------------

## Run the Application

Open two terminal windows: one for the backend and one for the frontend.

### 1. Start the backend

Open a terminal in the backend directory:

``` bash
cd "$HOME/AFTER MID-TERM/ESD/backend"
```

Set the database credentials:

``` bash
export DB_URL="jdbc:postgresql://localhost:5432/academic_erp"
export DB_USERNAME="postgres"

read -s -p "PostgreSQL password: " DB_PASSWORD
export DB_PASSWORD
echo
```

Set Google OAuth credentials:

``` bash
read -r -p "Google Client ID: " GOOGLE_CLIENT_ID
export GOOGLE_CLIENT_ID

read -s -p "Google Client Secret: " GOOGLE_CLIENT_SECRET
export GOOGLE_CLIENT_SECRET
echo
```

Start Spring Boot:

``` bash
SPRING_DATASOURCE_URL="$DB_URL" \
SPRING_DATASOURCE_USERNAME="$DB_USERNAME" \
SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD" \
mvn spring-boot:run
```

The backend normally starts on port `8080`. Wait for a startup message
similar to:

``` text
Started AdmissionApplication
```

Keep this terminal open while using the application.

> Environment variables belong to the terminal session in which they are
> set. If you open a new backend terminal, set them again. Do not type
> passwords directly into commands that may be saved in shell history.

### 2. Start the frontend

Open a second terminal:

``` bash
cd "$HOME/AFTER MID-TERM/ESD/frontend"
npm install
npm run dev
```

Vite normally serves the frontend at:

``` text
http://localhost:5173
```

------------------------------------------------------------------------

## Application URLs

  --------------------------------------------------------------------------------------
  Component                           URL
  ----------------------------------- --------------------------------------------------
  React frontend                      `http://localhost:5173`

  Spring Boot backend                 `http://localhost:8080`

  Backend health check                `http://localhost:8080/api/health`

  Google OAuth callback               `http://localhost:8080/login/oauth2/code/google`
  --------------------------------------------------------------------------------------

Check backend health from a terminal:

``` bash
curl -i http://localhost:8080/api/health
```

A successful health check should return HTTP `200` and the response
`OK`.

------------------------------------------------------------------------

## Admission Year and Roll Number

The admission process generates a roll number using:

1.  The configured domain roll prefix.
2.  The current admission year.
3.  A sequence number formatted with at least three digits.

Conceptually:

``` text
<DOMAIN_PREFIX><YEAR><SEQUENCE>
```

For example, if a domain prefix is `CS`, the year is `2026`, and the
sequence is `7`, the generated roll number is:

``` text
CS2026007
```

The admission year is stored separately in the student record. It should
remain unchanged when other student details are edited.

The sequence is obtained through the domain counter mechanism. The
backend should retain its locking/transaction behavior so concurrent
admissions do not accidentally allocate the same sequence.

------------------------------------------------------------------------


### Login flow: choose a workspace, then Google

When the application opens, the user first chooses **Student** or
**Administrator**. The application stores this choice in the server-side
HTTP session and then redirects to Google sign-in.

The selected workspace is only a requested destination; it does not grant
permissions. After Google authenticates the account, the backend assigns
the actual role from the verified email and the server-side
`ADMIN_EMAILS` allowlist. The login is accepted only when the selected
workspace matches the role assigned by the backend:

- **Student** → Google account must be a normal user (not in `ADMIN_EMAILS`).
- **Administrator** → Google account must be present in `ADMIN_EMAILS`.

If the selected workspace does not match the Google account's assigned
role, the session is invalidated and the user is returned to the login
screen with an explanatory message. Backend role checks remain enforced
for every protected API endpoint.

## Authentication and Roles

-   Users sign in through Google.
-   The backend uses Google OpenID Connect authentication.
-   The OIDC user service checks the user's verified email against the
    configured administrator allowlist.
-   The backend assigns an administrator or normal-user authority based
    on that check.
-   Protected backend operations are enforced by Spring Security,
    including method-level role checks.

The administrator email allowlist is configured through:

``` properties
app.admin-emails=your-admin-email@example.com
```

Replace the example with the intended administrator email in your local
configuration. Do not put personal account details in a public
repository unless intended.

A role label displayed by the frontend is not a substitute for backend
authorization. Keep authorization checks on the server.

------------------------------------------------------------------------

## Troubleshooting

### PostgreSQL: `password authentication failed`

Typical log:

``` text
FATAL: password authentication failed for user "postgres"
SQLState: 28P01
```

Check the credentials independently:

``` bash
PGPASSWORD="$DB_PASSWORD" psql \
  -h localhost \
  -U "$DB_USERNAME" \
  -d academic_erp \
  -c "SELECT current_database(), current_user;"
```

If this fails, verify the PostgreSQL password and user. If it succeeds
but Spring Boot fails, make sure the datasource environment variables
are set in the same terminal and passed to the Maven command as shown
above.

### Google OAuth: `401 invalid_client`

Possible causes:

-   The configured Client ID does not match the OAuth client in Google
    Cloud.
-   The OAuth client was deleted or is not the intended client.
-   The configured Client Secret is incorrect, expired, or no longer
    enabled.
-   The backend process is using stale or missing environment variables.

Check that the Client ID and Client Secret belong to the same OAuth Web
application client. Verify the authorized redirect URI exactly:

``` text
http://localhost:8080/login/oauth2/code/google
```

After changing credentials, restart the backend. Never share the secret
when asking for help.

### Google OAuth: redirect URI mismatch

In Google Cloud Console, add the exact callback URL used by Spring
Security:

``` text
http://localhost:8080/login/oauth2/code/google
```

Also confirm the frontend origin:

``` text
http://localhost:5173
```

### Backend does not start

-   Check the first exception in the backend logs; later errors may be
    consequences of the first failure.
-   Confirm PostgreSQL is running and the database exists.
-   Confirm Java and Maven are installed.
-   Run a clean build to force recompilation:

``` bash
mvn clean test
```

### Frontend cannot reach the backend

-   Confirm Spring Boot is running on port `8080`.
-   Confirm the frontend is running on port `5173`.
-   Check the browser developer console and backend logs for the failing
    request.
-   Verify the frontend API base URL and backend CORS/security
    configuration.

------------------------------------------------------------------------

## Development Notes

-   Keep database and OAuth credentials outside source control.
-   Back up the database before migrations or destructive changes.
-   Use environment-specific configuration for local development and
    deployment.
-   Keep role checks and validation in the backend; frontend checks are
    only for user experience.
-   Do not physically delete student records if the intended behavior is
    archival/deactivation.
-   Test admission-year persistence, roll-number sequencing, photo
    handling, and role-based access after changes.

------------------------------------------------------------------------

## License

Add the license and attribution details applicable to this project
before distributing it publicly.


## Student profile photograph
After a normal user signs in, the student workspace loads the photograph associated with the authenticated Google email from `GET /api/students/me/photo`. The backend verifies the active student record and streams only that student's image from the upload directory. The frontend fetches it with the session cookie and displays it in the profile; PostgreSQL continues to store only the photograph path.
