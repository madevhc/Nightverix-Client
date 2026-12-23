import { copyFile, mkdir } from "node:fs/promises";
import { spawnSync } from "node:child_process";
import { platform } from "node:os";
import { resolve } from "node:path";

const root = resolve(import.meta.dirname, "..");
const gradle = platform() === "win32"
  ? resolve(root, "nightverix-hud-fabric", "gradlew.bat")
  : resolve(root, "nightverix-hud-fabric", "gradlew");
const runtimeDir = resolve(root, "nightverix-runtime");
const output = resolve(runtimeDir, "build-hotfix", "libs", "nightverix-runtime-0.1.0.jar");
const destinationDir = resolve(root, "src-tauri", "resources", "runtime");
const destination = resolve(destinationDir, "nightverix-runtime.jar");

const gradleArgs = ["-p", runtimeDir, "-PnightverixBuildDir=build-hotfix", "build"];
const windows = platform() === "win32";
// `cmd /c call` es necesario para que un .bat con espacios en la ruta
// se ejecute y devuelva a Node su código.
const command = windows ? (process.env.ComSpec ?? "cmd.exe") : gradle;
const commandArgs = windows
  ? ["/d", "/c", "call", gradle, ...gradleArgs]
  : gradleArgs;

const result = spawnSync(command, commandArgs, {
  cwd: root,
  stdio: "inherit",
  shell: false,
});

if (result.error) {
  console.error(`No se pudo iniciar Gradle: ${result.error.message}`);
  process.exit(1);
}
if (result.status !== 0) process.exit(result.status ?? 1);
await mkdir(destinationDir, { recursive: true });
await copyFile(output, destination);
console.log(`Nightverix Runtime preparado: ${destination}`);
