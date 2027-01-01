#!/bin/bash
# Compiles the project and starts the web page: bash run.sh
cd "$(dirname "$0")" || exit 1
out=/tmp/hospital-classes
javac -sourcepath "appointments:billing:pharmacy:Register patient:web" -d "$out" web/WebApp.java && java -cp "$out" WebApp
