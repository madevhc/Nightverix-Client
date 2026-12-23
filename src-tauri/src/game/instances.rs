use serde::{Deserialize, Serialize};

use crate::app::platform::now_unix;
use crate::app::storage;
use crate::content::packs;
use crate::game::default_servers;
static MUTATION_LOCK: std::sync::Mutex<()> = std::sync::Mutex::new(());

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct Instance {
    pub id: String,
    pub name: String,
    pub version_id: String,
    pub loader: String,
    #[serde(default)]
    pub loader_version: Option<String>,
    pub created_at: i64,
    pub installed: bool,
}

#[derive(Serialize, Deserialize, Default)]
struct InstancesFile {
    instances: Vec<Instance>,
}

fn instances_path() -> std::path::PathBuf {
    storage::app_data_dir().join("instances.json")
}

fn load() -> InstancesFile {
    storage::read_json(&instances_path()).unwrap_or_default()
}

fn save(file: &InstancesFile) -> Result<(), String> {
    storage::write_json(&instances_path(), file).map_err(|e| e.to_string())
}

pub fn instance_game_dir(instance_id: &str) -> std::path::PathBuf {
    let dir = storage::instances_dir().join(instance_id);
    let _ = std::fs::create_dir_all(&dir);
    dir
}

#[tauri::command]
pub fn list_instances() -> Vec<Instance> {
    load().instances
}

#[tauri::command]
pub fn create_instance(
    name: String,
    version_id: String,
    loader: String,
    loader_version: Option<String>,
) -> Result<Instance, String> {
    let _guard = MUTATION_LOCK.lock().map_err(|e| e.to_string())?;
    if name.trim().is_empty() {
        return Err("El nombre de la instancia no puede estar vacío.".to_string());
    }

    let loader = match loader.as_str() {
        "fabric" => "fabric",
        "forge" => "forge",
        "neoforge" => "neoforge",
        _ => "vanilla",
    }
    .to_string();
    let loader_version = if loader == "vanilla" {
        None
    } else {
        loader_version
    };
    if loader_version
        .as_deref()
        .is_some_and(|version| !packs::token(version))
    {
        return Err("La versión del cargador no es válida.".to_string());
    }

    let instance = Instance {
        id: uuid::Uuid::new_v4().to_string(),
        name,
        version_id,
        loader,
        loader_version,
        created_at: now_unix(),
        installed: false,
    };

    let mut file = load();
    file.instances.push(instance.clone());
    save(&file)?;

    default_servers::ensure_default_servers(&instance_game_dir(&instance.id));

    Ok(instance)
}

#[tauri::command]
pub fn delete_instance(id: String) -> Result<(), String> {
    let _transfer = packs::hold(&id)?;
    get_instance(&id)?;
    let _guard = MUTATION_LOCK.lock().map_err(|e| e.to_string())?;
    let mut file = load();
    file.instances.retain(|i| i.id != id);
    save(&file)?;
    let _ = std::fs::remove_dir_all(storage::instances_dir().join(&id));
    Ok(())
}

pub fn get_instance(id: &str) -> Result<Instance, String> {
    uuid::Uuid::parse_str(id).map_err(|_| "Identificador de instancia no válido.".to_string())?;
    load()
        .instances
        .into_iter()
        .find(|i| i.id == id)
        .ok_or_else(|| "Instancia no encontrada.".to_string())
}

pub fn mark_installed(id: &str) -> Result<(), String> {
    let _guard = MUTATION_LOCK.lock().map_err(|e| e.to_string())?;
    let mut file = load();
    if let Some(inst) = file.instances.iter_mut().find(|i| i.id == id) {
        inst.installed = true;
    }
    save(&file)
}

#[tauri::command]
pub fn open_instance_folder(app: tauri::AppHandle, instance_id: String) -> Result<(), String> {
    use tauri_plugin_opener::OpenerExt;

    get_instance(&instance_id)?;
    let dir = instance_game_dir(&instance_id);
    let path_str = dir.to_string_lossy().to_string();

    app.opener()
        .open_path(&path_str, None::<&str>)
        .map_err(|e| format!("No se pudo abrir la carpeta: {e}"))
}

pub(crate) fn register_import(instance: Instance) -> Result<(), String> {
    let _guard = MUTATION_LOCK.lock().map_err(|e| e.to_string())?;
    let path = instances_path();
    let mut file = if path.exists() {
        storage::read_json::<InstancesFile>(&path)
            .ok_or("No se pudo leer instances.json; no se sobrescribirá.")?
    } else {
        InstancesFile::default()
    };
    if file.instances.iter().any(|i| i.id == instance.id) {
        return Err("La instancia ya existe.".into());
    }
    file.instances.push(instance);
    let temp = path.with_extension(format!("{}.tmp", uuid::Uuid::new_v4()));
    storage::write_json(&temp, &file).map_err(|e| e.to_string())?;
    if let Err(e) = std::fs::rename(&temp, &path) {
        let _ = std::fs::remove_file(temp);
        return Err(e.to_string());
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn deleting_requires_a_registered_instance() {
        let dir = std::env::temp_dir().join(format!("nv-instances-{}", uuid::Uuid::new_v4()));
        std::fs::create_dir_all(&dir).unwrap();
        {
            let _root = storage::test_support::DataRoot::new(&dir);
            let kept =
                create_instance("Mundo".into(), "1.21.1".into(), "vanilla".into(), None).unwrap();
            let unknown = uuid::Uuid::new_v4().to_string();
            for id in ["", ".", "..", "../..", "C:/", unknown.as_str()] {
                assert!(delete_instance(id.to_string()).is_err(), "{id}");
            }
            assert!(storage::instances_dir().join(&kept.id).is_dir());
            assert_eq!(list_instances().len(), 1);

            delete_instance(kept.id.clone()).unwrap();
            assert!(!storage::instances_dir().join(&kept.id).exists());
            assert!(create_instance(
                "Forge".into(),
                "1.20.1".into(),
                "forge".into(),
                Some("../../x".into())
            )
            .is_err());
        }
        std::fs::remove_dir_all(dir).unwrap();
    }
}
