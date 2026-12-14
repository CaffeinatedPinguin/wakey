# Container development

Run from the repository root with Docker Compose installed:

```sh
just install
just check
just tooling
just run node format:check
just run node lint
just run node typecheck
just run node test
just run node build
just run java verify
```

For Vite use `just dev`. The application Dockerfile is `ops/app/Dockerfile` and expects the server JAR in `dist/`.

`just check` runs the documentation link check, then the frontend and the server stacks in parallel: `frontend-check.sh full` in the node container and one Maven `verify` with `CI=true` in the Java container. Both run on a fresh copy of the tree inside their containers (`/work`, and `/work/frontend` for the node stack) holding exactly the files git knows, so a check never writes the checkout and every run starts clean; their logs are buffered, so they never interleave. Only ignored results come back: `server/target/*.jar`, `server/target/surefire-reports` (also after a failing run) and, after a full frontend run, `frontend/dist`. Every run goes through `ops/dev/run.sh`: the cache volumes are repaired only when the target user cannot write them, so a warm run needs one container. The Maven repository lives in the `maven-cache` volume (`MAVEN_ARGS=-Dmaven.repo.local=/cache/repository`), so dependencies survive between runs.

## Changed-only checks

`just fast <base> [selector...]` runs only the checks affected by the changes since `<base>`:

```sh
just fast origin/main
just fast origin/main frontend/src/features/spaces/components/CreateSpaceDialog.test.tsx
just fast origin/main frontend/src/features/settings
just fast origin/main SpaceServiceIntegrationTest
```

A selector is a test file or a test directory under `frontend/` (path from the repository root) or a Java test class name. A directory selector expands to the test files below it. The command prints a plan first (`frontend:`, `prettier:`, `eslint:`, `vitest:`, `server:`, `java-test:`); `DRY_RUN=1 just fast origin/main` stops after the plan. Untracked files count as changes and nothing is added to the index. The changed-files mode of `just fast` runs no production build; its `full` plan and `just check` do.

## Formatting

`just format <base>` rewrites only the changed files:

```sh
just format origin/main
just format HEAD~1
```

Prettier runs with `--write` on the changed frontend files, `spotless:apply` is narrowed with `-DspotlessFiles` to the changed Java files, and the command ends with `git diff --stat`. The whole repository is never formatted.

## OpenAPI contract

`just check` and `just fast` do not regenerate the OpenAPI document or the frontend client; they only verify the committed files. To regenerate them explicitly:

```sh
just run java -pl server test -Dtest=OpenApiContractTest -Dwakey.openapi.update=true
just run node generate:api
```

The first command writes `api/openapi/public.json`, the second rebuilds `frontend/src/shared/api/generated` from it.

The Java service mounts the Docker socket for Testcontainers. This grants access to the Docker daemon. Docker Desktop must be running; on Linux the container must be able to access the daemon socket. Dependencies and node_modules are stored in Docker volumes.

Run `just --list` for the available recipes. The recipes use the host UID and GID on Linux and isolate volumes per checkout. On Windows the justfile uses Git Bash at `C:/Program Files/Git/bin/bash.exe`; use `just --shell <path-to-bash>` if it is installed elsewhere.
