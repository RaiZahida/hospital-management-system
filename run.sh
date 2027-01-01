#!/bin/bash
# Compiles the project and starts the website: bash run.sh
cd "$(dirname "$0")" || exit 1
out=/tmp/hospital-classes
javac -sourcepath "appointments:billing:pharmacy:Register patient:chatbot:web" -d "$out" web/WebApp.java && java -cp "$out" WebApp
