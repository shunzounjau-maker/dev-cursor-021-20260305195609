#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
TOOLS_DIR="$ROOT_DIR/.tools"
JDK_DIR="$TOOLS_DIR/jdk-21"
MAVEN_DIR="$TOOLS_DIR/apache-maven-3.9.9"
ARCH="$(uname -m)"

mkdir -p "$TOOLS_DIR"

download_if_missing() {
  local file="$1"
  local url="$2"
  if [ ! -f "$file" ]; then
    echo "[setup] downloading $(basename "$file") ..."
    curl -L -o "$file" "$url"
  fi
}

if [ ! -d "$JDK_DIR" ]; then
  if [ "$ARCH" = "aarch64" ] || [ "$ARCH" = "arm64" ]; then
    JDK_ARCH="aarch64"
  else
    JDK_ARCH="x64"
  fi
  download_if_missing "$TOOLS_DIR/jdk21.tar.gz" "https://api.adoptium.net/v3/binary/latest/21/ga/linux/$JDK_ARCH/jdk/hotspot/normal/eclipse"
  tar -xzf "$TOOLS_DIR/jdk21.tar.gz" -C "$TOOLS_DIR"
  MOVED="$(ls -d "$TOOLS_DIR"/jdk-21* 2>/dev/null | head -n 1 || true)"
  if [ -n "${MOVED:-}" ] && [ "$MOVED" != "$JDK_DIR" ]; then
    rm -rf "$JDK_DIR"
    mv "$MOVED" "$JDK_DIR"
  fi
fi

if [ ! -d "$MAVEN_DIR" ]; then
  download_if_missing "$TOOLS_DIR/maven.tar.gz" "https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.tar.gz"
  tar -xzf "$TOOLS_DIR/maven.tar.gz" -C "$TOOLS_DIR"
fi

export JAVA_HOME="$JDK_DIR"
export PATH="$JAVA_HOME/bin:$MAVEN_DIR/bin:$PATH"

echo "[start] Java: $(java -version 2>&1 | head -n 1)"
echo "[start] Maven: $(mvn -version | head -n 1)"

echo "[start] install frontend dependencies"
cd "$ROOT_DIR/frontend"
npm install

echo "[start] start backend"
cd "$ROOT_DIR/backend"
mvn -DskipTests package > "$ROOT_DIR/backend-build.log" 2>&1
java -jar target/cms-0.0.1-SNAPSHOT.jar > "$ROOT_DIR/backend.log" 2>&1 &
BACK_PID=$!
echo "$BACK_PID" > "$ROOT_DIR/backend.pid"

echo "[start] start frontend"
cd "$ROOT_DIR/frontend"
npm run dev > "$ROOT_DIR/frontend.log" 2>&1 &
FRONT_PID=$!
echo "$FRONT_PID" > "$ROOT_DIR/frontend.pid"

echo "backend pid=$BACK_PID, frontend pid=$FRONT_PID"
echo "backend: http://localhost:3000/api"
echo "frontend: http://localhost:5173"
