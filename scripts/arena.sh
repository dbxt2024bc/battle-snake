#!/usr/bin/env bash
# Run local Royale games in-process (no external CLI needed).
#   ./scripts/arena.sh [games] [seed] [mirror]
# Examples:
#   ./scripts/arena.sh 20 1          # reflex vs random-safe, 20 games (renders game 0)
#   ./scripts/arena.sh 20 1 mirror   # reflex vs reflex (stability / termination check)
set -euo pipefail

JDK21="${JDK21:-C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.8.9-hotspot}"
JAVA="$JDK21/bin/java"

cd "$(dirname "$0")/.."
exec "$JAVA" -cp target/royale-snake.jar com.battlesnake.bot.engine.Arena "$@"
