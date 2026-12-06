#!/usr/bin/env bash
# Build the four PDF.js modules and their matching JavaScript glue.
set -euo pipefail

project=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
[[ $# = 1 ]] || { echo "Usage: $0 <empty output directory>" >&2; exit 2; }
: "${EMSDK_608:?Set to the Emscripten 6.0.8 directory containing upstream/}"
: "${EMSDK_600:?Set to the Emscripten 6.0.0 directory containing upstream/}"
: "${WASM_BINDGEN:?Set to the wasm-bindgen executable, v0.2.126}"
: "${WASM_OPT:?Set to the wasm-opt executable, Binaryen 130}"

mkdir -p -- "$1"
out=$(cd -- "$1" && pwd)
[[ -z $(ls -A -- "$out") ]] || { echo 'Output directory must be empty' >&2; exit 2; }
tmp=$(mktemp -d)
trap 'find "$tmp" -depth -delete' EXIT
[[ $("$WASM_BINDGEN" --version) = 'wasm-bindgen 0.2.126' ]]
[[ $("$WASM_OPT" --version) = 'wasm-opt version 130'* ]]
[[ $(rustc +1.97.1 --version) = 'rustc 1.97.1 '* ]]

checkout() {
    local dir=$1 repo=$2 rev=$3
    git init --quiet "$tmp/$dir"
    git -C "$tmp/$dir" fetch --quiet --depth 1 "$repo" "$rev"
    git -C "$tmp/$dir" -c advice.detachedHead=false checkout --quiet --detach FETCH_HEAD
    [[ $(git -C "$tmp/$dir" rev-parse HEAD) = "$rev" ]]
}

checkout jbig2 https://github.com/mozilla/pdf.js.jbig2.git d11108f08f8a979b3ff9cbc209783ab05927c37b
checkout pdfium https://pdfium.googlesource.com/pdfium bb1f9f71e7b15afdd5937adf8cfe5807522b882f
checkout openjpeg https://github.com/mozilla/pdf.js.openjpeg.git d5f16ba380391d4e32b51834e2e0afa796e402d8
checkout libopenjpeg https://github.com/uclouvain/openjpeg.git 8314119b067c0fc77834731168daaebd379fdb12
checkout quickjs https://github.com/mozilla/pdf.js.quickjs.git e2c5bfc8194b16f5973eea5e4e025b67be3c1015
checkout libquickjs https://github.com/bellard/quickjs.git 3d5e064e9dd67c70f7962836505a7fa067bf0a4e
checkout qcms https://github.com/mozilla/pdf.js.qcms.git 2ae4ee72334782928210ba4050e3e77d9b2d35be

git -C "$tmp/libopenjpeg" apply "$tmp/openjpeg/0001-Add-support-for-buffer-based-stream-see-https-github.patch"
git -C "$tmp/libquickjs" apply "$tmp/quickjs/0001-Extra-stuff-for-use-with-PDF.js.patch"

build_em() (
    local sdk=$1 version=$2 codec=$3 version_output
    export EMSDK="$sdk" EM_CACHE="$tmp/cache-$codec"
    export PATH="$sdk/upstream/emscripten:$sdk/upstream/bin:$PATH"
    export EM_CONFIG="$tmp/emscripten-$codec"
    python3 - "$sdk/upstream" "$(command -v node)" > "$EM_CONFIG" <<'PY'
import sys
print(f"LLVM_ROOT = {sys.argv[1] + '/bin'!r}")
print(f"BINARYEN_ROOT = {sys.argv[1]!r}")
print(f"NODE_JS = {sys.argv[2]!r}")
PY
    version_output=$(emcc --version)
    if [[ $version_output != *" $version "* && $version_output != *" $version-git "* ]]; then
        printf 'Expected Emscripten %s, got: %s\n' "$version" "$version_output" >&2
        exit 1
    fi
    cd -- "$tmp/$codec"
    export OUTPUT="$out/$codec" INPUT="$tmp/$codec/src"
    mkdir -- "$OUTPUT"
    case "$codec" in
        jbig2) PDFIUM="$tmp/pdfium" sh compile.sh ;;
        openjpeg)
            export OPENJPEG="$tmp/libopenjpeg"
            # Keep the upstream wrappers' caches private to this build.
            export OPENJPEG_CACHE="$tmp/openjpeg-cache"
            sed -i 's|/tmp/em_cache_|\${OPENJPEG_CACHE}_|g' compile.sh compile_lib.sh
            BUILD_TYPE=wasm sh compile_lib.sh
            BUILD_TYPE=js sh compile_lib.sh
            sh compile.sh
            ;;
        quickjs) QUICKJS="$tmp/libquickjs" sh compile.sh ;;
    esac
)
build_em "$EMSDK_608" 6.0.8 jbig2
build_em "$EMSDK_608" 6.0.8 openjpeg
build_em "$EMSDK_600" 6.0.0 quickjs
(
    cd -- "$tmp/qcms"
    cp -- "$project/qcms.Cargo.lock" Cargo.lock
    cargo +1.97.1 build --lib --locked --target wasm32-unknown-unknown --release
    "$WASM_BINDGEN" --target web --no-typescript --omit-default-module-path \
        --out-name qcms --out-dir "$tmp/qcms-glue" target/wasm32-unknown-unknown/release/qcms_pdf_js.wasm
    mkdir -- "$out/qcms"
    { printf '%s\n' '/* THIS FILE IS GENERATED - DO NOT EDIT */'; cat "$tmp/qcms-glue/qcms.js"; } > "$out/qcms/qcms.js"
    cp -- js/qcms_utils.js "$out/qcms/"
    "$WASM_OPT" -O4 --all-features "$tmp/qcms-glue/qcms_bg.wasm" -o "$out/qcms/qcms_bg.wasm"
)

# Fail if an upstream build silently omits a module or writes invalid WebAssembly.
node --input-type=module - "$out" <<'JS'
import fs from 'node:fs';
import path from 'node:path';
const expectations = {
  jbig2: ['jbig2.wasm', 'jbig2.js', 'jbig2_nowasm_fallback.js'],
  openjpeg: ['openjpeg.wasm', 'openjpeg.js', 'openjpeg_nowasm_fallback.js'],
  qcms: ['qcms_bg.wasm', 'qcms.js', 'qcms_utils.js'],
  quickjs: ['quickjs-eval.wasm', 'quickjs-eval.js'],
};
for (const [codec, files] of Object.entries(expectations)) {
  for (const file of files) {
    const data = fs.readFileSync(path.join(process.argv[2], codec, file));
    if (data.length === 0) throw new Error(`Empty build output: ${file}`);
    if (file.endsWith('.wasm')) new WebAssembly.Module(data);
  }
  console.log(`Built ${codec} with matching JavaScript glue`);
}
JS
