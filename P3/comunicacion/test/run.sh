#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
repo_dir="$(cd -- "$project_dir/../.." && pwd)"
test_dir="$(mktemp -d -t clench-http-tests-XXXXXXXX)"
trap 'rm -rf -- "$test_dir"' EXIT
classpath="$repo_dir/JADE/lib/jade.jar:$project_dir/lib/gson-2.11.0.jar"
mapfile -d '' sources < <(find "$project_dir/src" "$project_dir/test" -name '*.java' -print0)
javac -encoding UTF-8 -cp "$classpath" -d "$test_dir" "${sources[@]}"
java -Djava.awt.headless=true -cp "$test_dir:$classpath" entorno.HttpCachingTest
