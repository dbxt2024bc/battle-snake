#!/usr/bin/env bash
# Build the runnable fat jar at target/royale-snake.jar.
#
# Maven on this machine defaults to a JRE 8 (JAVA_HOME points there), so we override
# JAVA_HOME to the installed JDK 21 for the build. Pass extra args through, e.g.
#   ./build.sh -DskipTests
set -euo pipefail

JDK21="${JDK21:-C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.8.9-hotspot}"
export JAVA_HOME="$JDK21"

cd "$(dirname "$0")"
mvn clean package "$@"
