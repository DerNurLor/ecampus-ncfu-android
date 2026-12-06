#!/usr/bin/env bash
# Rebuild the app's PDF.js viewer from the pinned Mozilla source.
set -euo pipefail

project=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
source_tree=$(cd -- "${1:?Usage: pdfjs-rebuild.sh <pdf.js-checkout> <output-directory> [source-built codecs directory]}" && pwd)
out=${2:?Output directory is required}
mkdir -p -- "$out"
out=$(cd -- "$out" && pwd)
codecs=""
if [[ $# -ge 3 ]]; then codecs=$(cd -- "$3" && pwd); fi
if [[ -n $(ls -A -- "$out") ]]; then
    echo "Output directory must be empty" >&2
    exit 1
fi

rev=0a4153349dc473ba950fc17941c5ca7eda43c1de
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
# Local clone: archive of worktree files would lose the upstream build/version ID.
git clone -q --shared --no-checkout -- "$source_tree" "$tmp/source"
cd -- "$tmp/source"
git checkout -q --detach "$rev"
git apply "$project/packaging/fdroid/pdfjs-page-restore.patch"

if [[ -n "$codecs" ]]; then
    # Replace the exact upstream inputs used by the viewer and worker. Missing
    # inputs are fatal: do not fall back to any of the upstream binaries.
    cp -- "$codecs/jbig2/"{jbig2.wasm,jbig2.js,jbig2_nowasm_fallback.js} external/jbig2/
    cp -- "$codecs/openjpeg/"{openjpeg.wasm,openjpeg.js,openjpeg_nowasm_fallback.js} external/openjpeg/
    cp -- "$codecs/qcms/"{qcms_bg.wasm,qcms.js,qcms_utils.js} external/qcms/
    cp -- "$codecs/quickjs/"{quickjs-eval.wasm,quickjs-eval.js} external/quickjs/
fi

# Keep the UUID shared by the viewer and the core deterministic.
node --input-type=module - <<'JS'
import fs from 'node:fs';
const path = 'gulpfile.mjs';
const source = fs.readFileSync(path, 'utf8');
const before = 'INTERNAL_EVT: crypto.randomUUID(),';
if (source.split(before).length !== 2) throw new Error('Unexpected upstream PDF.js build script');
fs.writeFileSync(path, source.replace(before, 'INTERNAL_EVT: "da0de832-0602-4da0-9ece-da36fcb1e1e0",'));
JS

# Upstream's npm lockfile pins the dependencies. Skip installation-time scripts.
npm ci --ignore-scripts --no-audit --no-fund
./node_modules/.bin/gulp generic
cp -a -- build/generic/. "$out/"
find "$out" -type f -name '*.map' -delete
rm -- "$out"/web/{debugger.css,debugger.mjs,compressed.tracemonkey-pldi-09.pdf}
