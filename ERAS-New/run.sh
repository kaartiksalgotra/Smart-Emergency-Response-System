#!/bin/bash
# Smart Emergency Response System (ERAS) Console Runner

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

JAVA_CMD=""

if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    JAVA_CMD="$JAVA_HOME/bin/java"
elif java -version &>/dev/null; then
    JAVA_CMD="java"
elif [ -x "/Applications/IntelliJ IDEA.app/Contents/jbr/Contents/Home/bin/java" ]; then
    JAVA_CMD="/Applications/IntelliJ IDEA.app/Contents/jbr/Contents/Home/bin/java"
fi

if [ -z "$JAVA_CMD" ]; then
    echo "[!] Error: No working Java runtime found."
    exit 1
fi

CLASSPATH="out/production/Smart-Emergency-Response-System:lib/mysql-connector-j-26.10.0.jar:lib/mysql-connector-j.jar"

"$JAVA_CMD" -cp "$CLASSPATH" com.emergency.Main "$@"
