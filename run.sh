#!/bin/bash
# Compiles the project and starts the web page: bash run.sh
cd "$(dirname "$0")" || exit 1
out=/tmp/hospital-classes
# The address n8n (in Docker) uses to reach this laptop, if n8n is running
export CHAT_HOST="${CHAT_HOST:-$(docker network inspect n8n_default -f '{{(index .IPAM.Config 0).Gateway}}' 2>/dev/null)}"
javac -sourcepath "appointments:billing:pharmacy:Register patient:chatbot:web" -d "$out" web/WebApp.java && java -cp "$out" WebApp
