# Nightverix Runtime

El menú de módulos y el HUD de Nightverix para Minecraft Java, de la 1.16.5 a la 1.21.11, y para Vanilla 1.7.10, 1.8.9 y 1.12.2. Un solo JAR sirve para todos los cargadores:

- **Vanilla**: `NightverixBootstrap` recibe el classpath ya resuelto por el launcher y abre el juego desde su propio
  classloader.
- **Fabric, Forge y NeoForge**: el launcher lo añade con `-javaagent:nightverix-runtime.jar=<cargador>@<versión>`
  (`NightverixAgent`). No se instala ningún mod en la instancia.

No descarga Minecraft ni autentica cuentas: eso es trabajo del launcher.

La descripción del código está en el README principal, en «Interfaz dentro del juego».
