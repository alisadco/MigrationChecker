#!/bin/sh
cd "$(dirname "$0")" || exit 1
javac --release 21 -encoding UTF-8 -cp "lib/*" -d out src/checker/*.java && java -cp "out:lib/*" checker.Main "$@"
