#!/usr/bin/env bash
# Run the server. The `java` on PATH is Java 8 (can't run our Java 21 bytecode),
# so we invoke the JDK 21 launcher explicitly. Override the port with PORT=xxxx.
set -euo pipefail

JDK21="${JDK21:-C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.8.9-hotspot}"
JAVA="$JDK21/bin/java"

cd "$(dirname "$0")"
export PORT="${PORT:-8080}"
echo "Starting Battlesnake on port $PORT ..."
exec "$JAVA" -jar target/royale-snake.jar
