# Automatic Website Monitoring

Automatic Website Monitoring is a local website change monitor with a React dashboard and a Spring Boot REST API. Add a public website, choose a check interval, and review dated changes with side-by-side screenshots. You can pause, resume, edit, delete, or manually check a website from the dashboard and its details page.

## Stack and structure

- Java 21, Spring Boot, Spring Web, Spring Data JPA, and Maven
- MySQL for websites, monitoring settings, content, and change events
- Playwright and headless Chromium for page text and PNG screenshots
- Spring Scheduler for automatic checks
- React and Vite for the dashboard

```text
backend/
  src/main/java/com/webmonitor/
    config/       Local request filtering
    controller/   REST endpoints and API errors
    dto/          JSON request and response models
    entity/       MonitoredWebsite and ChangeEvent
    repository/   MySQL persistence via Spring Data JPA
    scheduler/    Automatic checks for active websites
    service/      Website settings, capture, comparison, and screenshot storage
frontend/
  src/            React dashboard, website details, and API client
screenshots/      PNGs saved by the backend, created on the first capture
```

## 1. Set up MySQL

Install and start MySQL 8, then create the local database:

```sql
CREATE DATABASE IF NOT EXISTS website_monitoring CHARACTER SET utf8mb4;
```

Install Java 21. On a fresh checkout, copy the project-root `.env.example` to `.env` and enter your local MySQL root password. The JDBC URL includes the `website_monitoring` database name. Keep `.env` private and out of Git. Spring Boot loads the project-root `.env` through `application.properties` when you start it from the `backend` folder.

Hibernate creates missing tables and updates the schema. The application binds to `127.0.0.1:8080`.

## 2. Install Chromium and start the backend

From the project root in PowerShell:

```powershell
cd backend
.\mvnw.cmd exec:java "-Dexec.mainClass=com.microsoft.playwright.CLI" "-Dexec.args=install chromium --only-shell"
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, use `./mvnw` in place of `.\mvnw.cmd`.

If Linux reports missing Chromium system libraries, see [Playwright's browser and dependency installation guide](https://playwright.dev/java/docs/browsers).

## 3. Start the React dashboard

Open a second terminal at the project root. Use Node.js 22.12 or later.

```sh
cd frontend
npm ci
npm run dev
```

Open [the local dashboard](http://127.0.0.1:5173), then create an account or sign in. Vite forwards `/api` requests to the backend on port 8080. Use `npm run build` to create a production bundle, or `npm run preview` to serve that bundle locally with the same API proxy.

## Accounts and existing monitors

Accounts use email and password. The backend stores a password hash and uses a session cookie. A signed-in account can only read and manage its own monitors, history, and screenshots. Registration accepts an email address without sending a verification email.

Monitors created before accounts were added keep their history and screenshots. They stay hidden and unscheduled until the database administrator assigns them to an account. To restore one, create your account first, then run the SQL below with your account email and the specific monitor ID.

```sql
SELECT id, name FROM monitored_website WHERE owner_id IS NULL;
UPDATE monitored_website AS w
JOIN monitor_account AS a ON a.email = 'you@example.com'
SET w.owner_id = a.id
WHERE w.owner_id IS NULL AND w.id = 1;
```

## Checks, screenshots, and restart behavior

New monitors are active and use a five-minute interval by default. Set an interval from 1 to 1,440 minutes. Every ten seconds the scheduler looks for active websites whose next check is due. You can use **Check now** on either an active or a paused website.

1. Chromium loads the page in a fresh browser context. Automatic Website Monitoring gives scripts four seconds to render after the initial document is ready, then reads visible body text. It collapses whitespace before comparing the text to the saved version.
2. The first successful check writes a PNG and saves a baseline. Later checks write a new PNG and a change event only when the normalized text differs. The event holds both text versions and both screenshot filenames.
3. An unchanged result advances the last successful check time. If the latest PNG is missing, a successful check saves a replacement without adding a change event. A failed check records the error and keeps the prior baseline and history.

The backend reconstructs the monitoring schedule from MySQL when it starts. An active, overdue website is checked on the next scheduler pass. A paused website stays paused. The first successful check after downtime compares against the last saved content and records at most one observed difference. Intermediate changes while the backend was offline are unknown.

Set `MONITOR_RENDER_WAIT_MS` before starting the backend if the pages you monitor need more time to render. The delay applies to manual and scheduled checks and is limited to 0–10,000 milliseconds.

Screenshots are saved automatically to the project root's `screenshots/` folder when the app is started from `backend`. Set `MONITOR_SCREENSHOT_DIR` to an absolute path on persistent storage when hosting or launching from another directory. Keep the database and screenshot directory together when backing up or moving the app. Deleting a monitor removes its database records, including change events. The screenshot files remain on disk. Editing a monitor's URL starts a new baseline while its earlier change history remains available.

Automatic Website Monitoring accepts public HTTP and HTTPS destinations on ports 80 and 443. A loopback SOCKS proxy checks the resolved IP for each Chromium connection, including redirects and page assets. Automatic Website Monitoring uses normal browser access and reports access errors. The comparison focuses on text, so image-only or layout-only updates do not create change events.

## REST API

Monitoring endpoints require a signed-in session. For write requests, fetch `GET /api/auth/csrf` and send the returned token in its named header.

| Method | Endpoint | Purpose |
| --- | --- | --- |
| GET | `/api/auth/csrf` | Get a token for write requests |
| POST | `/api/auth/register` | Create an account with JSON email and password |
| POST | `/api/auth/login` | Sign in with form-encoded email and password |
| GET | `/api/auth/me` | Read the signed-in account's email |
| POST | `/api/auth/logout` | End the session |
| GET | `/api/websites` | List monitors and change counts |
| POST | `/api/websites` | Add a monitor |
| GET | `/api/websites/{id}` | Read a monitor |
| PUT | `/api/websites/{id}` | Update name, URL, or interval |
| DELETE | `/api/websites/{id}` | Remove the monitor and its change events |
| POST | `/api/websites/{id}/check` | Run a manual check |
| PATCH | `/api/websites/{id}/pause` | Pause automatic checks |
| PATCH | `/api/websites/{id}/resume` | Resume automatic checks |
| GET | `/api/websites/{id}/changes` | List changes, newest first |
| GET | `/api/changes/{id}` | Read both captured text versions and screenshot filenames |
| GET | `/api/screenshots/{filename}` | Read a PNG screenshot |

Send the website name and URL in POST and PUT bodies. Omitting `intervalMinutes` uses the default for a new monitor and keeps the existing interval on an update.

```json
{
  "name": "Example",
  "url": "https://example.com",
  "intervalMinutes": 5
}
```

A completed manual request returns an `outcome` of `baseline`, `unchanged`, `changed`, `failed`, `busy`, or `skipped`, along with a message and the latest website summary when available.
