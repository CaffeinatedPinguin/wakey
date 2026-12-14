set shell := ["bash", "-eu", "-o", "pipefail", "-c"]
set windows-shell := ["C:/Program Files/Git/bin/bash.exe", "-eu", "-o", "pipefail", "-c"]
set positional-arguments

default:
    @just --list

# Run Maven or pnpm inside the development container.
run service *args:
    @bash ops/dev/run.sh "$@"

# Install frontend dependencies from the lockfile.
install:
    @just run node install --frozen-lockfile

# Check documentation links.
docs:
    @bash scripts/ci.sh

# Run the tests of the development tooling.
tooling:
    @bash ops/dev/test.sh

# Run documentation, frontend and backend checks in parallel on fresh copies.
# Frontend: ops/dev/frontend-check.sh full; server: ./mvnw verify with CI=true.
check:
    @just docs
    @bash ops/dev/check.sh

# Run only the checks affected by the changes since BASE, optionally limited to test selectors.
fast base *tests:
    @bash ops/dev/fast.sh "$@"

# Format the changed frontend and Java files since BASE.
format base:
    @bash ops/dev/format.sh "$@"

# Start the frontend development server.
dev:
    @just run node dev --host 0.0.0.0
