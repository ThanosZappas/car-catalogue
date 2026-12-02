#!/usr/bin/env bash
# Upload the selected car photos (tools/raw/photos/*.webp) to the Cloudflare R2 bucket (M9).
#
# One-time setup, done by Kostas (the agent never handles Cloudflare credentials):
#   1. Cloudflare dashboard -> R2 -> Create bucket "car-catalogue-photos".
#   2. Bucket -> Settings -> Public access -> enable the r2.dev URL; copy it (https://pub-....r2.dev).
#   3. In a terminal: npx wrangler login   (opens the browser once).
#   4. Put the public URL, ending in "/", in gradle.properties: carCatalogue.photoBaseUrl=https://pub-....r2.dev/
#
# Usage: tools/pipeline/upload_photos.sh [bucket]
# Objects go to <bucket>/v1/<file>.webp, matching the paths in the catalogue database.
set -euo pipefail
cd "$(dirname "$0")/../.."
BUCKET=${1:-car-catalogue-photos}
PREFIX=v1
shopt -s nullglob
files=(tools/raw/photos/*.webp)
echo "Uploading ${#files[@]} photos to r2://$BUCKET/$PREFIX/"
n=0
for f in "${files[@]}"; do
  key="$PREFIX/$(basename "$f")"
  # Long cache lifetime: a photo never changes under the same path (re-encodes get a new prefix).
  npx --yes wrangler r2 object put "$BUCKET/$key" --file "$f" --content-type image/webp \
      --cache-control "public, max-age=31536000, immutable" --remote >/dev/null
  n=$((n + 1))
  (( n % 50 == 0 )) && echo "  $n uploaded"
done
echo "Done: $n photos."
