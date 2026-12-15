#!/usr/bin/env bash
set -euo pipefail

repo_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
project_dir="$repo_dir/P3/comunicacion"
classes_dir="$project_dir/build/console-classes"
classpath="$repo_dir/JADE/lib/jade.jar:$project_dir/lib/gson-2.11.0.jar"

mkdir -p "$classes_dir"
mapfile -d '' sources < <(find "$project_dir/src" -name '*.java' -print0)
javac -encoding UTF-8 -cp "$classpath" -d "$classes_dir" "${sources[@]}"
exec java -Djava.awt.headless=true -cp "$classes_dir:$classpath" entorno.Main
