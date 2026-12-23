use std::path::PathBuf;

use crate::app::platform::hide_console;

fn parse_java_major(version_output: &str) -> Option<u32> {
    let start = version_output.find('"')?;
    let rest = &version_output[start + 1..];
    let end = rest.find('"')?;
    let version_str = &rest[..end];

    let mut parts = version_str.split(['.', '_', '-', '+']);
    let first: u32 = parts.next()?.parse().ok()?;
    if first == 1 {
        parts.next()?.parse().ok()
    } else {
        Some(first)
    }
}

fn probe_java_major(path: &str) -> Option<u32> {
    let mut command = std::process::Command::new(path);
    command.arg("-version");
    hide_console(&mut command);
    let output = command.output().ok()?;
    parse_java_major(&String::from_utf8_lossy(&output.stderr))
}

/// Versiones de Java con las que puede arrancar una partida.
#[derive(Clone, Copy)]
pub struct JavaRange {
    minimum: Option<u32>,
    maximum: Option<u32>,
}

impl JavaRange {
    pub fn at_least(minimum: Option<u32>) -> Self {
        Self {
            minimum,
            maximum: None,
        }
    }

    /// Forge y NeoForge modifican las clases de Java y fallan con versiones posteriores a la suya.
    pub fn only(version: Option<u32>) -> Self {
        Self {
            minimum: version,
            maximum: version.map(installable),
        }
    }

    fn accepts(self, major: u32) -> bool {
        self.minimum.map_or(true, |minimum| major >= minimum)
            && self.maximum.map_or(true, |maximum| major <= maximum)
    }
}

/// Java 16 dejó de publicarse; su sustituto es Java 17.
fn installable(major: u32) -> u32 {
    if major == 16 {
        17
    } else {
        major
    }
}

pub fn find_java(range: JavaRange) -> Result<String, String> {
    let perf = crate::app::settings::load();
    if !perf.custom_java_path.trim().is_empty() {
        let candidate = PathBuf::from(perf.custom_java_path.trim());
        if candidate.exists() {
            return Ok(candidate.to_string_lossy().to_string());
        }
    }
    let mut candidates: Vec<String> = vec![];
    if let Some(minimum) = range.minimum {
        for major in [minimum, installable(minimum)] {
            if let Some(managed) = crate::game::java_runtime::managed_java_path(major) {
                candidates.push(managed.to_string_lossy().to_string());
            }
        }
    }
    candidates.push("java".to_string());
    if let Ok(home) = std::env::var("JAVA_HOME") {
        let bin = if cfg!(target_os = "windows") {
            "bin/java.exe"
        } else {
            "bin/java"
        };
        let candidate = PathBuf::from(home).join(bin);
        if candidate.exists() {
            candidates.push(candidate.to_string_lossy().to_string());
        }
    }

    let mut found: Vec<(String, Option<u32>)> = vec![];
    for path in &candidates {
        if let Some(major) = probe_java_major(path) {
            if range.accepts(major) {
                return Ok(path.clone());
            }
            found.push((path.clone(), Some(major)));
        }
    }

    let install_target = installable(range.minimum.unwrap_or(8));

    if let Some(req) = range.minimum {
        let needed = match range.maximum {
            Some(_) => format!("Java {install_target}"),
            None => format!("Java {req} o superior"),
        };
        if !found.is_empty() {
            let versions: Vec<String> = found
                .iter()
                .map(|(_, m)| {
                    m.map(|v| format!("Java {v}"))
                        .unwrap_or_else(|| "versión desconocida".to_string())
                })
                .collect();
            return Err(format!(
                "JAVA_MISSING:{install_target}::Esta versión de Minecraft necesita {needed}, \
                 pero en tu sistema solo se encontró {}.",
                versions.join(", ")
            ));
        }
    }

    Err(format!(
        "JAVA_MISSING:{install_target}::No se encontró ninguna instalación de Java en tu sistema."
    ))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn vanilla_accepts_newer_java_but_forge_does_not() {
        assert!(JavaRange::at_least(Some(17)).accepts(25));
        assert!(!JavaRange::at_least(Some(17)).accepts(8));
        assert!(JavaRange::only(Some(17)).accepts(17));
        assert!(!JavaRange::only(Some(17)).accepts(25));
        assert!(JavaRange::only(Some(16)).accepts(17));
    }
}
