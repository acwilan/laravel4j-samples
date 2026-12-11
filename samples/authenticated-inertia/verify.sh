#!/usr/bin/env bash
set -euo pipefail

npm ci
npm run build
./mvnw -B -ntp verify
if [[ "$(uname -s)" == Linux ]]; then
    npx playwright install --with-deps chromium
else
    npx playwright install chromium
fi
npm run test:browser
