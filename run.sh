#!/usr/bin/env bash

set -euo pipefail

project_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
jar_path="$project_dir/target/redis-server.jar"

if [[ ! -f "$jar_path" ]] \
    || [[ "$project_dir/pom.xml" -nt "$jar_path" ]] \
    || [[ -n "$(find "$project_dir/src/main" -type f -newer "$jar_path" -print -quit)" ]]; then
    mvn -q -f "$project_dir/pom.xml" clean install -DskipTests
fi

exec java -jar "$jar_path" "$@"