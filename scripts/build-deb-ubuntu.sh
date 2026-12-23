#!/usr/bin/env bash
# Genera el paquete Debian desde Ubuntu/WSL2.
# La contraseña de sudo se solicita de forma interactiva por Ubuntu y no se
# guarda ni se transmite a ningún archivo del proyecto.
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export DEBIAN_FRONTEND=noninteractive

sudo apt-get update
sudo apt-get install -y \
  build-essential curl file pkg-config patchelf \
  libwebkit2gtk-4.1-dev libgtk-3-dev libayatana-appindicator3-dev \
  librsvg2-dev libssl-dev libxdo-dev openjdk-21-jdk

if ! command -v node >/dev/null 2>&1; then
  sudo apt-get install -y nodejs npm
fi

if ! command -v cargo >/dev/null 2>&1; then
  curl --proto '=https' --tlsv1.2 -sSf https://sh.rustup.rs | sh -s -- -y
fi
export PATH="$HOME/.cargo/bin:$PATH"

chmod +x "$ROOT/nightverix-hud-fabric/gradlew"
cd "$ROOT"
npm install
npm run build:deb

OUTPUT_DIR="$ROOT/src-tauri/target/release/bundle/deb"
DESTINATION="$ROOT/dist-linux"
mkdir -p "$DESTINATION"
VERSION="$(node -p "require('./package.json').version")"
cp -f "$OUTPUT_DIR/Nightverix Client_${VERSION}_amd64.deb" "$DESTINATION/Nightverix-Client_${VERSION}_amd64.deb"

echo
echo "Paquete generado en: $DESTINATION"
ls -lh "$DESTINATION"/*.deb
echo "Ahora ejecuta scripts/Build-Release.ps1 en Windows: lo firmará y lo añadirá a latest.json."
