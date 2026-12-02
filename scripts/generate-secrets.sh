#!/usr/bin/env bash
# Prints the two secrets Ratvic needs. Paste the values into Render (Environment) or .env.
set -euo pipefail

echo "# --- copy these into Render -> Environment (or .env) ---"
echo "JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')"
echo "APP_ENCRYPTION_KEY=$(openssl rand -base64 32 | tr -d '\n')"
echo
echo "# JWT_SECRET must be >= 32 bytes. Empty or shorter values stop the backend at startup."
echo "# APP_ENCRYPTION_KEY encrypts users' own provider keys; keep it stable after first use."
