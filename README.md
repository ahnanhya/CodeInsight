# CodeInsight

**AI-Powered Java Code Review and Quality Monitoring System**

CodeInsight connects GitHub repositories to a web-based review workspace, analyzes source code for quality and security issues, and tracks repository health through dashboards, findings, recommendations, and analysis history.

## Contents

- [Overview](#overview)
- [Features](#features)
- [Technology stack](#technology-stack)
- [Architecture](#architecture)
- [Prerequisites](#prerequisites)
- [Configuration](#configuration)
- [Installation and running](#installation-and-running)
- [Using CodeInsight](#using-codeinsight)
- [Repository risk and security analysis](#repository-risk-and-security-analysis)
- [Push monitoring](#push-monitoring)
- [API overview](#api-overview)
- [Troubleshooting](#troubleshooting)
- [Security and analysis limitations](#security-and-analysis-limitations)

## Overview

CodeInsight is a full-stack application with a React frontend and a Spring Boot backend. Users create an account, connect repositories hosted on GitHub, run repository analysis, inspect findings, and monitor code quality and security signals over time.

The project is designed around repository-level analysis and manual pull-request review. It does **not** include a Git Operations workspace, branch-management interface, cross-repository comparison, automatic pull-request monitoring, local Git command monitoring, or PDF report generation.

## Features

### Account and repository management

- User registration and login.
- JWT-based authentication for protected API requests.
- Account profile and password management.
- Application settings and light/dark theme preference.
- Connect and remove GitHub repositories from the account.
- View connected repositories and repository information.

### Code review and quality analysis

- Run analysis against a connected repository and selected branch.
- Review stored analysis results and code findings.
- Findings include severity, issue type, file and line information, and recommendations where available.
- Filter and inspect findings in the frontend.
- Java source analysis using JavaParser and configured static-analysis tools.
- PMD and Checkstyle source analysis; Semgrep source scanning is also invoked by the Java analysis service.
- Pull-request listing and manual pull-request analysis.
- AI-generated explanations and recommendations using a locally running Ollama model.

### Dashboards and analytics

- Main dashboard with repository and review statistics.
- Issue-type and severity analytics.
- Repository quality trend history.
- Team quality dashboard.
- Developer activity dashboard based on recorded Git activity.
- Repository insights, including available GitHub traffic and repository metrics.

### Security intelligence

- Run a security-focused repository scan.
- View the latest security scan and previous scan history.
- Inspect security findings, severity totals, categories, and risk score.
- Java source-pattern checks include potential command execution, unsafe deserialization, weak hash usage, permissive TLS verification, and possible SQL query concatenation.
- Existing security-oriented source checks for Python, C, and C++ are retained in the multi-language analyzer.

### Repository risk assessment

- Calculate a risk score for an individual connected repository.
- Return a risk band, severity breakdown, contributing factors, and recommendations.
- Use the latest completed repository-level analysis as the risk assessment input.

### Push activity analysis

- Receive GitHub `push` webhook events at the backend.
- Validate webhook signatures when a webhook secret is configured.
- Process pushed commit activity and analyze changed Java files through the Git activity service.
- Poll GitHub commit activity in the background using the configured polling interval.
- Compare findings across recorded push activity where supported by the existing service implementation.

### AI assistant

- Chat with the locally hosted Ollama model from the application.
- Store conversations and messages.
- Reopen and delete saved conversations.

## Technology stack

| Layer | Technologies |
|---|---|
| Frontend | React 19, React Router, Axios, Vite, Lucide React |
| Backend | Java 21, Spring Boot 4.2, Spring Web MVC, Spring Security |
| Persistence | Spring Data JPA, Hibernate, MySQL |
| Authentication | JWT (JJWT), BCrypt password hashing |
| Java parsing | JavaParser |
| Static analysis | PMD, Checkstyle, Semgrep |
| AI | Ollama (configured model: `llama3.2:3b`) |
| Repository integration | GitHub REST API and GitHub webhooks |

## Architecture

```text
GitHub repositories
       |  GitHub REST API / push webhook
       v
Spring Boot backend (port 8080)
       |-- Authentication and account APIs
       |-- Repository and code-analysis services
       |-- Risk and security services
       |-- Commit activity monitoring
       |-- Ollama AI integration
       |
       +---- MySQL database
       |
       +---- Ollama local API (port 11434)

React + Vite frontend (port 5173 by default)
       |
       +---- Calls backend REST APIs with JWT
```

## Prerequisites

Install the following before starting the project:

1. **Java Development Kit 21**.
2. **Node.js and npm** compatible with the Vite version in `frontend/package.json`.
3. **MySQL Server**.
4. **Ollama**, with the configured model downloaded.
5. **Semgrep CLI**, available on the backend process `PATH` (or configured with `SEMGREP_COMMAND`).
6. Internet access for GitHub API requests and first-time Maven/npm dependency downloads.

The backend includes Maven Wrapper scripts, so a separate Maven installation is normally not required.

## Configuration

### 1. Create the database

Create a MySQL database before starting the backend:

```sql
CREATE DATABASE codelens_db;
```

The application uses Hibernate schema update (`spring.jpa.hibernate.ddl-auto=update`). Back up important data before changing application versions or database settings.

### 2. Configure environment variables

The backend reads sensitive values from environment variables. Do not commit real credentials or tokens to Git.

| Variable | Required | Purpose |
|---|---|---|
| `DB_PASSWORD` | Yes | Password for the MySQL user configured in `application.properties` (default username is `root`). |
| `JWT_SECRET` | Yes | Secret used to sign JWTs. Use a strong secret of at least 32 bytes for the configured HMAC signing algorithm. |
| `GITHUB_TOKEN` | Recommended | GitHub personal access token used for repository API access, including private repositories and background polling. Grant only the repository permissions the application needs. |
| `GITHUB_WEBHOOK_SECRET` | For signed webhook validation | Secret configured on the corresponding GitHub webhook. The same value must be used on both sides. |
| `SEMGREP_COMMAND` | Optional | Full path to the Semgrep executable when `semgrep` is not available on `PATH`. |

The backend defaults are defined in `backend/src/main/resources/application.properties`:

- MySQL URL: `jdbc:mysql://localhost:3306/codelens_db`
- MySQL username: `root`
- Backend port: `8080`
- Ollama API: `http://localhost:11434/api/generate` and `/api/chat`
- Ollama model: `llama3.2:3b`
- JWT lifetime: 24 hours
- Git commit polling interval: 60 seconds

If your MySQL host, port, username, database name, Ollama URL, or model differs, update `backend/src/main/resources/application.properties` accordingly.

#### Example: Windows PowerShell

Set the values in the same PowerShell window from which you start the backend:

```powershell
$env:DB_PASSWORD = "your_mysql_password"
$env:JWT_SECRET = "replace_with_a_long_random_secret_at_least_32_bytes"
$env:GITHUB_TOKEN = "your_github_personal_access_token"
$env:GITHUB_WEBHOOK_SECRET = "your_webhook_secret"
# Optional, only if Semgrep is not available on PATH:
# $env:SEMGREP_COMMAND = "C:\path\to\semgrep.exe"
```

Use your own values; do not paste real secrets into README files, screenshots, source code, or public repositories. Environment variables set this way are scoped to that terminal session.

### 3. Prepare Ollama

Start Ollama and download the model configured by the backend:

```bash
ollama pull llama3.2:3b
```

Keep the Ollama service running while using AI recommendations and the chat assistant. If you choose a different model, update `ollama.model` in `application.properties` and download that model first.

### 4. Prepare Semgrep

Install Semgrep using its official installation instructions and confirm that the `semgrep` command is available:

```bash
semgrep --version
```

The Java analysis service invokes Semgrep with an automatic rules configuration. If the executable has a different name or location, set `SEMGREP_COMMAND` to its full executable path. Source analysis that invokes Semgrep will fail if the executable cannot be started.

## Installation and running

Run the backend and frontend in separate terminals. Start MySQL and Ollama first.

### 1. Backend

From the project root, open a terminal:

**Windows:**

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**

```bash
cd backend
chmod +x mvnw
./mvnw spring-boot:run
```

The backend should be available at `http://localhost:8080`.

### 2. Frontend

Open a second terminal from the project root:

```bash
cd frontend
npm install
npm run dev
```

Open the local URL printed by Vite (normally `http://localhost:5173`). The frontend API client is currently configured to call `http://localhost:8080/api`.

### 3. Optional production frontend build

From the frontend directory:

```bash
npm run build
```

To preview the generated production build locally:

```bash
npm run preview
```

### 4. Backend package check

From the backend directory:

```powershell
.\mvnw.cmd -DskipTests package
```

On macOS/Linux use `./mvnw -DskipTests package`.

## Using CodeInsight

1. Start MySQL, Ollama, the backend, and the frontend.
2. Open the frontend and register a CodeInsight account, or sign in.
3. Open the repository area and connect a GitHub repository using its owner and repository name.
4. Select a connected repository and run repository analysis.
5. Open **Findings** to inspect detected issues, severity, file locations, and recommendations.
6. Open **Recommendations** for available AI-assisted suggestions.
7. Open **Analytics**, **Team Quality**, and **Developer Activity** to review quality trends and activity summaries.
8. Open **Security** to run a security scan and inspect its results and history.
9. Open the AI chat widget to ask questions about code quality, findings, or general programming topics.
10. Use the Pull Requests area to inspect available pull requests and start a manual review.

Feature availability depends on repository access, analysis completion, configured integrations, and the data already collected for the account.

## Repository risk and security analysis

### Repository risk score

The individual repository risk endpoint is:

```http
GET /api/risk/repositories/{id}
```

The current deterministic risk model uses findings from the latest completed repository-level analysis. Severity weights are:

| Severity | Points per finding |
|---|---:|
| Critical | 25 |
| High | 12 |
| Medium | 5 |
| Low | 2 |

The model also includes an inverse-quality contribution and a limited-analysis-coverage penalty, then caps the final score at 100. Risk bands are:

| Score | Risk band |
|---:|---|
| 0–24 | Low |
| 25–49 | Moderate |
| 50–74 | High |
| 75–100 | Critical |

The score is a project-specific prioritisation indicator, not a formal security certification or a guarantee that a repository is safe.

### Security scan endpoints

```http
POST /api/security/repositories/{id}/scan
GET  /api/security/repositories/{id}/latest
GET  /api/security/repositories/{id}/history
```

The scan reuses repository analysis and classifies security-related findings from the stored review. The current checks are static source-pattern checks. A pattern match is a potential issue and may need manual validation in context.

## Push monitoring

CodeInsight retains push activity processing; this is separate from the removed Git Operations feature.

### GitHub webhook

Configure a GitHub repository webhook to send JSON events to:

```text
https://<your-public-backend-host>/api/git-activity/webhook
```

For local development, GitHub must be able to reach the backend through a secure tunnel or another publicly reachable development endpoint. Configure the webhook to send the **Push** event and set the webhook secret to the same value as `GITHUB_WEBHOOK_SECRET`.

The backend checks the `X-Hub-Signature-256` signature and processes `push` events. Requests without a valid signature are rejected. Keep the webhook secret private.

### Commit polling

The backend also has a scheduled GitHub commit polling monitor. Its default interval is 60,000 milliseconds and its initial delay is 15,000 milliseconds. These values can be changed with:

```properties
codelens.git-monitor.interval-ms=60000
codelens.git-monitor.initial-delay-ms=15000
```

A valid `GITHUB_TOKEN` is recommended for reliable API access and rate limits. Push monitoring and repository analysis should be verified against the target GitHub repository after deployment.

## API overview

The backend exposes REST endpoints under `/api`. Most endpoints require a valid JWT in the `Authorization: Bearer <token>` header.

| Area | Endpoint examples | Purpose |
|---|---|---|
| Health | `GET /api/health` | Backend health check. |
| Authentication | `POST /api/auth/register`, `POST /api/auth/login` | Create an account and authenticate. |
| Repositories | `GET /api/repositories` | List connected repositories. |
| Repository analysis | `POST /api/repositories/{id}/analyze` | Start repository analysis; an optional `branch` query parameter can select a branch. |
| Findings | `GET /api/findings` | Retrieve findings. |
| Reviews | `GET /api/reviews` | Retrieve code reviews. |
| Pull requests | `GET /api/github/pulls` | Retrieve available pull requests for the configured repository context. |
| Pull-request review | `POST /api/github/analyze/{reviewId}/{pullRequestNumber}` | Start manual pull-request analysis. |
| Analytics | `GET /api/analytics/issue-types`, `GET /api/analytics/severity`, `GET /api/analytics/quality-trends` | Retrieve quality analytics. |
| Security | `/api/security/repositories/{id}/...` | Start scans and retrieve scan results/history. |
| Risk | `GET /api/risk/repositories/{id}` | Retrieve an individual repository risk assessment. |
| Git activity | `GET /api/git-activity` | Retrieve recorded push/developer activity. |
| Git webhook | `POST /api/git-activity/webhook` | Receive signed GitHub push events. |
| Chat | `/api/chat/...` | Manage AI chat conversations and messages. |
| Settings | `/api/settings/...` | Read and update account settings. |

Use the controller classes under `backend/src/main/java/com/codelens/backend/controller` as the source of truth for the full endpoint contract and request/response details.

## Troubleshooting

### Backend cannot connect to MySQL

- Confirm MySQL is running.
- Confirm `codelens_db` exists.
- Check the datasource URL and username in `application.properties`.
- Confirm `DB_PASSWORD` is set in the same terminal session used to start the backend.

### JWT or authentication errors

- Confirm `JWT_SECRET` is set and long enough for the configured signing algorithm.
- Sign in again if the frontend reports an expired or invalid session.
- Check that frontend requests reach `http://localhost:8080/api`.

### GitHub repository cannot be connected or analyzed

- Confirm the repository owner and name are correct.
- Check that `GITHUB_TOKEN` is valid and has access to the repository.
- Check GitHub API rate limits and repository permissions.
- For private repositories, ensure the token has the necessary private-repository access.

### AI features do not respond

- Confirm Ollama is running.
- Run `ollama list` and verify `llama3.2:3b` is installed, or update the configured model.
- Confirm the Ollama URL and port in `application.properties`.

### Source analysis fails

- Confirm Java 21 is installed and available to Maven Wrapper.
- Confirm the backend Maven Wrapper can download required dependencies.
- Confirm Semgrep is installed and available on `PATH`, or set `SEMGREP_COMMAND`.
- Review backend logs for PMD, Checkstyle, or Semgrep execution errors.

### GitHub push webhook does not update activity

- Confirm the webhook URL is publicly reachable from GitHub.
- Confirm the webhook is configured for Push events and sends JSON.
- Confirm `GITHUB_WEBHOOK_SECRET` exactly matches the GitHub webhook secret.
- Inspect webhook delivery responses in GitHub and backend logs.

## Security and analysis limitations

- Static source-pattern checks can produce false positives and false negatives. Review findings before treating them as confirmed vulnerabilities.
- The current security analysis is **not** a complete SAST platform. It does not perform dependency CVE database lookups, dynamic application testing, container or infrastructure-as-code scanning, secret-provider checks, or penetration testing.
- The repository risk score is a heuristic based on available analysis data; it is not a compliance rating or proof of security.
- GitHub tokens, database passwords, JWT secrets, and webhook secrets must be stored outside source control.
- Only connect repositories you are authorised to access and analyse.

## Current scope exclusions

The current project package intentionally excludes:

- Git Operations workspace and branch management.
- Cross-repository analysis/comparison.
- Automatic pull-request monitoring (manual pull-request analysis remains available).
- Local Git command monitoring.
- PDF report generation.
- Email or in-app notification delivery.

---

**Project:** CodeInsight  
**Repository:** https://github.com/ahnanhya/CodeInsight
