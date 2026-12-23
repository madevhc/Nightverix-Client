![Nightverix Logo](public/nightverix-logo.png)
# [Nightverix Client](https://nightverixclient.netlify.app/)
Launcher/Cliente alternativo y open source para Minecraft Java Edition.

![A1](https://img.shields.io/badge/Versi%C3%B3n-0.2.0%20Alpha-blue)
![A2](https://img.shields.io/badge/Estado-Alpha%20p%C3%BAblica-brightgreen)


> Nightverix Client no es un producto oficial de Minecraft. No está aprobado
> por ni asociado con Mojang o Microsoft.

```
 ⚠️ Source Code Notice

This repository is provided for educational, transparency, and portfolio purposes only.

The source code remains the exclusive intellectual property of Nightverix.

You may view and study the code, but you may **not**:

- Copy substantial parts of the project.
- Redistribute the source code.
- Create forks intended to build competing or derivative launchers.
- Reuse the code in your own software.
- Remove or modify copyright notices.

Any use beyond viewing the code requires prior written permission from the author.

© 2026 Nightverix. All rights reserved.

--SPANISH/ESPAÑOL--

⚠️ Aviso sobre el Código Fuente

Este repositorio se proporciona únicamente con fines educativos, de transparencia y para mostrar el proyecto como parte del portafolio del desarrollador.

El código fuente sigue siendo propiedad intelectual exclusiva de **Nightverix**.

Puedes ver y estudiar el código, pero **no** puedes:

* Copiar partes sustanciales del proyecto.
* Redistribuir el código fuente.
* Crear forks destinados a desarrollar lanzadores competidores o derivados.
* Reutilizar el código en tu propio software.
* Eliminar o modificar los avisos de derechos de autor.

Cualquier uso que vaya más allá de la simple visualización del código requiere la autorización previa y por escrito del autor.

**© 2026 Nightverix. Todos los derechos reservados.**

```

## Qué no está en este repositorio

Por seguridad, aquí no se publican:

- El módulo de inicio de sesión con Microsoft (`src-tauri/src/account/auth.rs`).
- Las claves y credenciales. Los nombres de las variables están en `.env.example`.
- La configuración del servidor de cuentas y su documentación interna.
- El script y la clave con los que se firman las versiones oficiales.

Sin el módulo de inicio de sesión, el launcher no compila tal cual: el código está publicado para que se pueda revisar.
Las versiones oficiales están en [Releases](https://github.com/madevhc/Nightverix-Client/releases).

¿Has encontrado un problema de seguridad? No abras una incidencia pública: escribe por privado a MA_Dev en
[Discord](https://discord.gg/DHZTtpN6br).

## Estructura del proyecto

```
nightverix-client/
├── index.html / developer.html   # Ventana principal y ventana de desarrollo
├── src/                          # Frontend (React + TypeScript)
│   ├── main.tsx, App.tsx, developer.tsx
│   ├── api/                      # Llamadas tipadas a los comandos de Rust, por dominio
│   ├── components/               # Componentes: ui, account, library, mods, onboarding, settings, social
│   ├── context/                  # Estado global: tema, descargas, instancias en ejecución, social
│   ├── layout/                   # MainLayout, Sidebar y TitleBar
│   ├── lib/                      # Utilidades y catálogos sin interfaz
│   ├── routes/                   # Una página por ruta
│   ├── styles/                   # Design tokens y estilos globales
│   ├── windows/                  # Ventanas auxiliares: fallo y desarrollo
│   └── Cinn/
├── src-tauri/src/                # Backend (Rust)
│   ├── lib.rs, main.rs, integrity.rs
│   ├── account/                  # Microsoft, skins y biblioteca de skins
│   ├── app/                      # Ajustes, almacenamiento, Discord, actualizaciones y diagnóstico
│   ├── content/                  # Mods, CurseForge e importación/exportación de instancias
│   ├── game/                     # Instancias, descarga, Java y lanzado de Minecraft
│   ├── loaders/                  # Fabric, Forge/NeoForge y Nightverix Runtime
│   └── minecraft/                # Formatos de datos de Mojang
├── nightverix-hud-fabric/        # Mod de HUD (Fabric)
├── nightverix-runtime/           # Menú y HUD dentro del juego
└── scripts/                      # Compilación del Runtime y del paquete para Ubuntu
```

## Skins del perfil local

En **Cuenta → Perfil local → Tu guardarropa local** (visible directamente sin cuenta Microsoft):

- Elige un PNG de 64×64, o 64×32 para el modelo clásico; máximo 1 MB.
- Puedes equipar, restablecer, guardar, renombrar y reutilizar skins. La biblioteca local es independiente de la de Microsoft y se conserva si cambias el nombre local.
- En **Ver mi skin dentro de Minecraft**, activa la integración por instancia con el juego cerrado. Instala CustomSkinLoader Universal 15.0.1 desde Modrinth, comprueba su SHA-1 y verifica que declara soporte para la versión/cargador exactos. Requiere Fabric, Forge o NeoForge, y una instancia ya descargada.
- Los cambios se aplican en la siguiente partida iniciada con el perfil local. No se necesitan permisos de administrador. Tras la activación, no se descarga el mod de nuevo al jugar.
- La skin es local a tu equipo: no la reciben automáticamente otros jugadores. La integración se aparta al jugar con Microsoft y no cambia la skin de esa cuenta.
- Desactivar retira el proveedor de Nightverix y su copia verificada del mod. Si ya existe otro CustomSkinLoader, se pide quitarlo antes de instalar para evitar duplicados. Se conservan los demás proveedores y hay copia de la configuración anterior.

Los datos se guardan en la carpeta de datos del launcher, o en la que indique `NIGHTVERIX_DATA_DIR`. La skin equipada está en `local-skin.json`; las favoritas, en `skin_library/nightverix-local`.

Referencia del mod: https://github.com/xfl03/MCCustomSkinLoader

## Importar y exportar instancias

En **Biblioteca → Importar / Exportar**:

- **ZIP · copia completa:** conserva mods, configuraciones, recursos, capturas y, por defecto, mundos. No consulta catálogos. Es la opción para copias personales.
- **Modrinth (.mrpack):** lee/escribe `modrinth.index.json`, descarga archivos comprobando SHA-1/SHA-512 y aplica `overrides` y `client-overrides`. Omite archivos exclusivos de servidor y permite elegir los opcionales.
- **CurseForge (.zip):** lee/escribe `manifest.json`, resuelve los archivos oficiales por proyecto/archivo y verifica SHA-1. La exportación identifica archivos mediante fingerprints y confirma sus hashes. Los archivos no identificados quedan en `overrides`.

Cada importación crea una instancia nueva; no sustituye partidas existentes. Los ZIP sin manifiesto piden Minecraft, cargador y su versión exacta. Se admiten Vanilla, Fabric, Forge y NeoForge; Quilt no está implementado.

El paquete conserva los datos de juego, pero no incluye Java, bibliotecas, assets de Minecraft, cuentas del launcher, cachés ni registros. Tras importar, se puede preparar Minecraft automáticamente o pulsar **Descargar** en la nueva instancia. Esa preparación requiere Internet. Los paquetes de catálogo también necesitan Internet; un archivo CurseForge con descarga restringida debe estar incluido en los overrides y coincidir con su hash, o la importación se detiene con una explicación.

Exporta con Minecraft cerrado. Puedes excluir los mundos. Las copias no reemplazan archivos existentes: escoge un nombre nuevo. No publiques mods o recursos incluidos sin sus permisos de distribución. Un ZIP personal puede incluir datos propios de tus mundos y configuraciones de mods.

Las transferencias rechazan rutas fuera del destino, enlaces, nombres no válidos de Windows y entradas duplicadas. Límites: 100.000 archivos, 64 GiB descomprimidos, 8 GiB por archivo y 10.000 descargas declaradas. La importación prepara una carpeta temporal y solo registra la instancia al terminar correctamente.

## Interfaz dentro del juego

Vive en `nightverix-runtime/src/main/java/net/nightverix/runtime/ui`. Se abre con **Mayús derecha** en instancias
de Vanilla, Fabric, Forge y NeoForge de la 1.16.5 a la 1.21.11, y de Vanilla en 1.7.10, 1.8.9 y 1.12.2. El mismo JAR sirve para todas: en Vanilla arranca el juego
(`NightverixBootstrap`) y en las demás se añade como agente de Java (`NightverixAgent`), sin instalar ningún mod.

En 1.16.5 y 1.17.1 no hay soporte para Forge.

El Runtime se compila para Java 8, que es el que usan las versiones antiguas. Las diferencias entre épocas del juego
están en `Platform` (ventana, teclado y ratón: LWJGL 3 o LWJGL 2) y en `GameBridge` (los datos de la partida), cada una
con su variante `Modern` y `Legacy`.

- `MenuView` y `EditorView`: el menú de módulos y el editor del HUD.
- `HudWidgets`: cada módulo que se dibuja en pantalla.
- `RuntimeModuleRegistry`: el catálogo de módulos y su configuración.
- `ChatClearance`: sube los módulos por encima del chat mientras hay mensajes.
- `NightverixTransformPipeline` y `NightverixHooks`: los puntos del juego donde se engancha la interfaz.
- `resources/nightverix/names/<versión>.tsv`: los nombres internos de cada versión de Minecraft. Los genera
  `nightverix-runtime/tools/build_names.py` a partir de `tools/names.tsv` y de las tablas públicas de Fabric y Forge; los
  de 1.7.10, 1.8.9 y 1.12.2 salen de `build_legacy_names.py` y `names_legacy.tsv`.
- Para añadir una versión: genera su tabla, añádela a la lista de `src-tauri/src/loaders/runtime.rs` y a la de
  `src/api/instances.ts`, y pruébala en el juego.

Tras cambiar el código, ejecuta `npm run build:runtime`. La letra y los iconos se empaquetan en
`resources/nightverix/ui-atlas.bin`, que genera `nightverix-runtime/tools/build_ui_atlas.py`.
