# MAKERVERSE

MAKERVERSE explores how to plan physical crafts in a browser. Paper, Book, and Brick have different levels of implementation. The default project room is a visual prototype. Its sample designs and export previews do not produce construction files.

Book and Brick also have separate, authenticated local editors. Paper has verified backend calculations and export components in a disposable environment. No Paper export screen is available. Public deployment and release remain blocked. See [project status](docs/PROJECT_STATUS.md).

## Technology

The local stack uses React, TypeScript and Vite for the frontend, and Java 21, Spring Boot, Spring Security, PostgreSQL and Flyway for the backend. Docker Compose runs the local services. Vitest and Playwright cover frontend behavior, and Maven runs backend tests.

Book and Brick integration evidence applies to the documented local and disposable environments. Hosted operational evidence and release authorization remain outstanding. Repository publication does not change those gates.

## Start locally

Install Java 21, Maven 3.9 or later, Node.js 26, npm, and Docker Compose. From the repository root, prepare local configuration as described in [Environment configuration](docs/ENVIRONMENT.md). Use locally generated values and keep them outside source control.

Run the stack from the repository root.

```powershell
docker compose up --build
```

Open [the local project room](http://localhost:5173). The [health endpoint](http://localhost:8080/api/v1/health) checks the backend and database. Stop the stack with `docker compose down`. Adding `-v` deletes the local database volume.

The [landing page preview](http://localhost:5173/landing.html) describes the current local scope.

For a frontend-only preview, run `npm ci` and `npm run dev` from `frontend`. The project room works without the backend, with a service-unavailable notice.

## Explore

- [Quick start](docs/QUICK_START.md) covers the prototype without an account.
- [User guide](docs/USER_GUIDE.md) explains the local workflows and saving.
- [Features](docs/FEATURES.md) lists the available surfaces.
- [Known limitations](docs/KNOWN_LIMITATIONS.md) explains unsupported configurations.
- [Demo scenarios](docs/DEMO_SCENARIOS.md) provides guided examples.

## Operate and troubleshoot

- [Local deployment](docs/DEPLOYMENT.md)
- [Environment configuration](docs/ENVIRONMENT.md)
- [Troubleshooting](docs/TROUBLESHOOTING.md)
- [Launch readiness and legal review](docs/LAUNCH_READINESS.md)
- [Demonstration video storyboard](docs/VIDEO_STORYBOARD.md)

The digital checks do not establish physical fit, material suitability, structural strength, or professional engineering safety. Check dimensions and suitability independently before making anything.
