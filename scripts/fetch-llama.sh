#!/usr/bin/env bash
set -euo pipefail
root=app/src/main/cpp/llama.cpp
ref=7258196bf3df9cd7d78e8a00111f5412cf8c55da77
if [ ! -e "$root/.git" ]; then git init -q "$root"; fi
git -C "$root" fetch --depth 1 https://github.com/ggml-org/llama.cpp.git "$ref"
git -C "$root" checkout --detach "$ref"
test "$(git -C "$root" rev-parse HEAD)" = "$ref"
mkdir -p app/src/main/assets/licenses
cp "$root/LICENSE" app/src/main/assets/licenses/llama.cpp-MIT.txt
