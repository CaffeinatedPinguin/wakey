#!/usr/bin/env bash
set -euo pipefail
password=$(openssl rand -hex 24)
echo "::add-mask::$password"
echo "CI_DB_PASSWORD=$password" >> "$GITHUB_ENV"
