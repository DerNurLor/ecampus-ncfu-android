#!/usr/bin/env bash
# F-Droid build hook: run after the scanner and before Gradle.
set -euo pipefail

project=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
out="$project/app/src/main/assets/pdfjs"
if [[ -e "$out" ]]; then
    echo "Remove the bundled PDF.js directory before scanning the source tree." >&2
    exit 2
fi

: "${HOME:?}"
case "$(uname -s):$(uname -m)" in
    Linux:x86_64) ;;
    *) echo "This toolchain bootstrap requires Linux x86_64." >&2; exit 2 ;;
esac
cache=${ECAMPUS_PDF_TOOLCHAIN_CACHE:-${XDG_CACHE_HOME:-$HOME/.cache}/my-ecampus-pdf-toolchain}
mkdir -p -- "$cache"
cache=$(cd -- "$cache" && pwd)
tmp=$(mktemp -d)
trap 'find "$tmp" -depth -delete' EXIT
export LC_ALL=C.UTF-8 TZ=UTC

download() {
    local file=$1 sha=$2 url=$3
    if [[ ! -f "$cache/$file" ]]; then
        curl --fail --show-error --silent --location --retry 4 "$url" -o "$tmp/$file"
        printf '%s  %s\n' "$sha" "$tmp/$file" | sha256sum --check
        mv -- "$tmp/$file" "$cache/$file"
    else
        printf '%s  %s\n' "$sha" "$cache/$file" | sha256sum --check
    fi
}

sdk() {
    local version=$1 revision=$2 sha=$3 folder="$cache/emscripten-$1"
    local file="emscripten-$version.tar.xz"
    download "$file" "$sha" \
        "https://storage.googleapis.com/webassembly/emscripten-releases-builds/linux/$revision/wasm-binaries.tar.xz"
    if [[ ! -f "$folder/.ready" ]]; then
        mkdir -p -- "$folder/upstream"
        tar -xJf "$cache/$file" --strip-components=1 -C "$folder/upstream"
        if [[ "$version" = 6.0.0 ]]; then
            # Closure's npm wrapper invokes its pinned platform compiler.
            (cd -- "$folder/upstream/emscripten"; npm ci --no-audit --no-fund)
        else
            (cd -- "$folder/upstream/emscripten"; npm ci --ignore-scripts --no-audit --no-fund)
        fi
        touch -- "$folder/.ready"
    fi
}

download node-v26.14.0-linux-x64.tar.xz \
    9d71dc178e15eb59247e7acfc863b1ad501d0c8feffbec81ff775d43cfb0e8f1 \
    https://nodejs.org/dist/v26.14.0/node-v26.14.0-linux-x64.tar.xz
if [[ ! -x "$cache/node-v26.14.0-linux-x64/bin/node" ]]; then
    tar -xJf "$cache/node-v26.14.0-linux-x64.tar.xz" -C "$cache"
fi
export PATH="$cache/node-v26.14.0-linux-x64/bin:$PATH"
[[ $(node --version) = v26.14.0 ]]

sdk 6.0.8 9d70dbe8860ccdd3595f6e6065d94bfb543ae955 \
    9bea769c189d9f52196e74283fb86937318cc24bf14879f2c6bdd19862131901
sdk 6.0.0 772bb4648be4a897ca062d6adc65bc70223d2703 \
    b5ed0963521f1d35b8967f20b1776327980bcfd5133166b40e018f27f2380e89
export EMSDK_608="$cache/emscripten-6.0.8" EMSDK_600="$cache/emscripten-6.0.0"

if ! command -v rustup >/dev/null; then
    export RUSTUP_HOME="$cache/rustup" CARGO_HOME="$cache/cargo"
    download rustup-init-1.29.3 \
        b1c8cb14e30889e7e2999e6b69e62d9e9b9ffc0f4df8180564d306d9680e6c55 \
        https://static.rust-lang.org/rustup/archive/1.29.3/x86_64-unknown-linux-gnu/rustup-init
    if [[ ! -x "$CARGO_HOME/bin/rustup" ]]; then
        chmod u+x -- "$cache/rustup-init-1.29.3"
        "$cache/rustup-init-1.29.3" -y --no-modify-path --default-toolchain none
    fi
    export PATH="$CARGO_HOME/bin:$PATH"
fi
rustup toolchain install 1.97.1 --profile minimal --target wasm32-unknown-unknown
export WASM_BINDGEN="$cache/build-tools/bin/wasm-bindgen"
if [[ ! -x "$WASM_BINDGEN" ]] || [[ $("$WASM_BINDGEN" --version) != 'wasm-bindgen 0.2.126' ]]; then
    cargo +1.97.1 install --root "$cache/build-tools" --locked --version 0.2.126 wasm-bindgen-cli
fi

download binaryen-130.0.0.tgz \
    127c4c2f06d4b802f5e507d6822d31bde1792d5af89a7d7e2444ef9c7899510b \
    https://registry.npmjs.org/binaryen/-/binaryen-130.0.0.tgz
if [[ ! -x "$cache/binaryen-130.0.0/bin/wasm-opt" ]]; then
    mkdir -p -- "$cache/binaryen-130.0.0"
    tar -xzf "$cache/binaryen-130.0.0.tgz" --strip-components=1 -C "$cache/binaryen-130.0.0"
fi
export WASM_OPT="$cache/binaryen-130.0.0/bin/wasm-opt"

"$project/packaging/fdroid/pdfjs-codecs.sh" "$tmp/codecs"
git init --quiet "$tmp/pdfjs"
git -C "$tmp/pdfjs" fetch --quiet --depth 1 https://github.com/mozilla/pdf.js.git 0a4153349dc473ba950fc17941c5ca7eda43c1de
git -C "$tmp/pdfjs" -c advice.detachedHead=false checkout --quiet --detach FETCH_HEAD
"$project/packaging/fdroid/pdfjs-rebuild.sh" "$tmp/pdfjs" "$tmp/viewer" "$tmp/codecs"
mv -- "$tmp/viewer" "$out"
