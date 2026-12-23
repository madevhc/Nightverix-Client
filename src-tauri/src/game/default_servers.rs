use fastnbt::Value;
use std::collections::HashMap;
use std::path::Path;

const DEFAULT_SERVERS: &[(&str, &str)] = &[("★ TetoCraft.live", "TetoCraft.live:33639")];

fn servers_dat_path(instance_dir: &Path) -> std::path::PathBuf {
    instance_dir.join("servers.dat")
}

pub fn ensure_default_servers(instance_dir: &Path) {
    let path = servers_dat_path(instance_dir);

    let mut root: HashMap<String, Value> = std::fs::read(&path)
        .ok()
        .and_then(|bytes| fastnbt::from_bytes(&bytes).ok())
        .unwrap_or_default();

    let mut servers: Vec<Value> = match root.remove("servers") {
        Some(Value::List(list)) => list,
        _ => Vec::new(),
    };
    let original = servers.clone();

    for (name, ip) in DEFAULT_SERVERS.iter().rev() {
        if let Some(pos) = servers.iter().position(|entry| server_has_ip(entry, ip)) {
            servers.remove(pos);
        }

        let mut compound = HashMap::new();
        compound.insert("name".to_string(), Value::String((*name).to_string()));
        compound.insert("ip".to_string(), Value::String((*ip).to_string()));
        compound.insert("acceptTextures".to_string(), Value::Byte(1));
        servers.insert(0, Value::Compound(compound));
    }

    if servers == original {
        return;
    }

    root.insert("servers".to_string(), Value::List(servers));
    if let Ok(bytes) = fastnbt::to_bytes(&root) {
        let _ = std::fs::write(&path, bytes);
    }
}

fn server_has_ip(entry: &Value, ip: &str) -> bool {
    match entry {
        Value::Compound(map) => match map.get("ip") {
            Some(Value::String(existing)) => existing.eq_ignore_ascii_case(ip),
            _ => false,
        },
        _ => false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn read_servers(dir: &Path) -> Vec<HashMap<String, Value>> {
        let bytes = std::fs::read(servers_dat_path(dir)).expect("servers.dat debería existir");
        let root: HashMap<String, Value> = fastnbt::from_bytes(&bytes).expect("NBT inválido");
        match root.get("servers") {
            Some(Value::List(list)) => list
                .iter()
                .map(|v| match v {
                    Value::Compound(map) => map.clone(),
                    _ => panic!("cada entrada debería ser un compound"),
                })
                .collect(),
            _ => panic!("falta la lista `servers`"),
        }
    }

    #[test]
    fn crea_el_archivo_si_no_existe() {
        let dir = std::env::temp_dir().join(format!("nightverix-test-{}", uuid::Uuid::new_v4()));
        std::fs::create_dir_all(&dir).unwrap();

        ensure_default_servers(&dir);

        let servers = read_servers(&dir);
        assert_eq!(servers.len(), 1);
        assert_eq!(
            servers[0].get("ip"),
            Some(&Value::String("TetoCraft.live:33639".to_string()))
        );

        std::fs::remove_dir_all(&dir).ok();
    }

    #[test]
    fn no_duplica_y_preserva_lo_demas_del_jugador() {
        let dir = std::env::temp_dir().join(format!("nightverix-test-{}", uuid::Uuid::new_v4()));
        std::fs::create_dir_all(&dir).unwrap();

        let mut jugador = HashMap::new();
        jugador.insert("name".to_string(), Value::String("Mi server".to_string()));
        jugador.insert("ip".to_string(), Value::String("mi.server.com".to_string()));
        jugador.insert(
            "icon".to_string(),
            Value::String("data:base64stuff".to_string()),
        );
        let mut root = HashMap::new();
        root.insert(
            "servers".to_string(),
            Value::List(vec![Value::Compound(jugador)]),
        );
        std::fs::write(servers_dat_path(&dir), fastnbt::to_bytes(&root).unwrap()).unwrap();

        ensure_default_servers(&dir);
        ensure_default_servers(&dir);

        let servers = read_servers(&dir);
        assert_eq!(
            servers.len(),
            2,
            "el del jugador + el nuestro, sin duplicar"
        );

        assert_eq!(
            servers[0].get("ip"),
            Some(&Value::String("TetoCraft.live:33639".to_string())),
            "el nuestro va fijado arriba del todo"
        );
        assert_eq!(
            servers[0].get("name"),
            Some(&Value::String("★ TetoCraft.live".to_string()))
        );

        let del_jugador = servers
            .iter()
            .find(|s| s.get("ip") == Some(&Value::String("mi.server.com".to_string())))
            .expect("el servidor del jugador debería seguir estando");
        assert_eq!(
            del_jugador.get("icon"),
            Some(&Value::String("data:base64stuff".to_string())),
            "un campo que no modelamos (icon) no debería perderse al reescribir"
        );

        std::fs::remove_dir_all(&dir).ok();
    }

    #[test]
    fn re_fija_arriba_si_el_jugador_lo_movio_o_venia_sin_estrella() {
        let dir = std::env::temp_dir().join(format!("nightverix-test-{}", uuid::Uuid::new_v4()));
        std::fs::create_dir_all(&dir).unwrap();

        let mut viejo = HashMap::new();
        viejo.insert(
            "name".to_string(),
            Value::String("TetoCraft.live".to_string()),
        );
        viejo.insert(
            "ip".to_string(),
            Value::String("TetoCraft.live:33639".to_string()),
        );

        let mut arriba_jugador = HashMap::new();
        arriba_jugador.insert("name".to_string(), Value::String("Arriba".to_string()));
        arriba_jugador.insert("ip".to_string(), Value::String("arriba.com".to_string()));

        let mut abajo_jugador = HashMap::new();
        abajo_jugador.insert("name".to_string(), Value::String("Abajo".to_string()));
        abajo_jugador.insert("ip".to_string(), Value::String("abajo.com".to_string()));

        let mut root = HashMap::new();
        root.insert(
            "servers".to_string(),
            Value::List(vec![
                Value::Compound(arriba_jugador),
                Value::Compound(viejo),
                Value::Compound(abajo_jugador),
            ]),
        );
        std::fs::write(servers_dat_path(&dir), fastnbt::to_bytes(&root).unwrap()).unwrap();

        ensure_default_servers(&dir);

        let servers = read_servers(&dir);
        assert_eq!(servers.len(), 3, "no se duplica, solo se reubica");
        assert_eq!(
            servers[0].get("name"),
            Some(&Value::String("★ TetoCraft.live".to_string())),
            "queda primero y con la estrella actualizada"
        );
        assert_eq!(
            servers[1].get("ip"),
            Some(&Value::String("arriba.com".to_string()))
        );
        assert_eq!(
            servers[2].get("ip"),
            Some(&Value::String("abajo.com".to_string()))
        );

        std::fs::remove_dir_all(&dir).ok();
    }
}
