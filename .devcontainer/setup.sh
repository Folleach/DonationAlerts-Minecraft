#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/../Modifications"

sudo chown -R "$(id -u):$(id -g)" "$HOME/.gradle" 2>/dev/null || true

wrapper_commit=60fdaa75228f5601e29af8611dbc0c5560e1544d
wrapper_base="https://github.com/FabricMC/fabric-example-mod/raw/${wrapper_commit}/gradle/wrapper"

mkdir -p gradle/wrapper
for file in gradle-wrapper.jar gradle-wrapper.properties; do
    if [ ! -s "gradle/wrapper/${file}" ]; then
        echo "Downloading ${file}"
        curl -fsSL "${wrapper_base}/${file}" -o "gradle/wrapper/${file}"
    fi
done

chmod +x gradlew
echo
echo "Ready. Build the mod with:"
echo "  cd Modifications && ./gradlew fabric_1.20:build"
echo "The jar will be in Modifications/fabric_1.20/build/libs/"
