#!/bin/sh
# Minimal Maven Wrapper (script-only): downloads the Maven distribution
# named in .mvn/wrapper/maven-wrapper.properties and runs it.
set -e

BASEDIR=$(cd "$(dirname "$0")" && pwd)
PROPS="$BASEDIR/.mvn/wrapper/maven-wrapper.properties"
DIST_URL=$(sed -n 's/^distributionUrl=//p' "$PROPS" | tr -d '\r')
DIST_ZIP=$(basename "$DIST_URL")
DIST_NAME=${DIST_ZIP%-bin.zip}
WRAPPER_HOME="${MAVEN_USER_HOME:-$HOME/.m2}/wrapper/dists"
MAVEN_HOME="$WRAPPER_HOME/$DIST_NAME"

if [ ! -x "$MAVEN_HOME/bin/mvn" ]; then
  echo "Downloading $DIST_URL" >&2
  mkdir -p "$WRAPPER_HOME"
  TMP_DIR=$(mktemp -d)
  trap 'rm -rf "$TMP_DIR"' EXIT
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL -o "$TMP_DIR/$DIST_ZIP" "$DIST_URL"
  else
    wget -q -O "$TMP_DIR/$DIST_ZIP" "$DIST_URL"
  fi
  unzip -q "$TMP_DIR/$DIST_ZIP" -d "$TMP_DIR"
  rm -rf "$MAVEN_HOME"
  mv "$TMP_DIR/$DIST_NAME" "$MAVEN_HOME"
fi

export MAVEN_PROJECTBASEDIR="$BASEDIR"
exec "$MAVEN_HOME/bin/mvn" "$@"
