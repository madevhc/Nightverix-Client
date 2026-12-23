use serde::Serialize;
use std::collections::HashMap;
use std::sync::{Mutex, OnceLock};

use crate::app::platform::hide_console;

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct RunningInstance {
    pub instance_id: String,
    pub version_id: String,
    pub pid: u32,
    pub started_at: i64,
}

static RUNNING: OnceLock<Mutex<HashMap<String, RunningInstance>>> = OnceLock::new();

pub fn running_registry() -> &'static Mutex<HashMap<String, RunningInstance>> {
    RUNNING.get_or_init(|| Mutex::new(HashMap::new()))
}

#[tauri::command]
pub fn list_running_instances() -> Vec<RunningInstance> {
    running_registry()
        .lock()
        .unwrap()
        .values()
        .cloned()
        .collect()
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct InstanceStats {
    pub memory_mb: u64,
    pub cpu_percent: f32,
    pub gpu_percent: Option<f32>,
    pub gpu_memory_mb: Option<u64>,
}

fn find_dominant_pid(sys: &sysinfo::System, root: sysinfo::Pid) -> sysinfo::Pid {
    use std::collections::{HashSet, VecDeque};

    let mut visited: HashSet<sysinfo::Pid> = HashSet::new();
    let mut queue: VecDeque<sysinfo::Pid> = VecDeque::new();
    queue.push_back(root);
    visited.insert(root);

    let mut best = root;
    let mut best_mem = sys.process(root).map(|p| p.memory()).unwrap_or(0);

    while let Some(pid) = queue.pop_front() {
        for (candidate_pid, proc) in sys.processes() {
            if proc.parent() == Some(pid) && visited.insert(*candidate_pid) {
                queue.push_back(*candidate_pid);
                let mem = proc.memory();
                if mem > best_mem {
                    best_mem = mem;
                    best = *candidate_pid;
                }
            }
        }
    }
    best
}

async fn query_gpu_stats() -> Option<(f32, u64)> {
    let mut command = tokio::process::Command::new("nvidia-smi");
    command.args([
        "--query-gpu=utilization.gpu,memory.used",
        "--format=csv,noheader,nounits",
    ]);

    hide_console(command.as_std_mut());

    let output = command.output().await.ok()?;

    if !output.status.success() {
        return None;
    }

    let text = String::from_utf8_lossy(&output.stdout);
    let first_line = text.lines().next()?;
    let mut parts = first_line.split(',').map(|s| s.trim());
    let util: f32 = parts.next()?.parse().ok()?;
    let mem_mb: u64 = parts.next()?.parse().ok()?;
    Some((util, mem_mb))
}

#[tauri::command]
pub async fn get_instance_stats(instance_id: String) -> Result<InstanceStats, String> {
    let pid = {
        let reg = running_registry().lock().unwrap();
        reg.get(&instance_id).map(|r| r.pid)
    };
    let Some(pid) = pid else {
        return Err("La instancia no está en ejecución.".to_string());
    };
    let sys_pid = sysinfo::Pid::from_u32(pid);

    let mut sys = sysinfo::System::new_all();
    sys.refresh_processes(sysinfo::ProcessesToUpdate::All);
    tokio::time::sleep(std::time::Duration::from_millis(300)).await;
    sys.refresh_processes(sysinfo::ProcessesToUpdate::All);

    let target = find_dominant_pid(&sys, sys_pid);

    let core_count = sys.cpus().len().max(1) as f32;
    let (memory_mb, cpu_percent) = match sys.process(target) {
        Some(proc) => (proc.memory() / 1024 / 1024, proc.cpu_usage() / core_count),
        None => return Err("El proceso ya no existe (¿se cerró el juego?).".to_string()),
    };

    let (gpu_percent, gpu_memory_mb) = match query_gpu_stats().await {
        Some((util, mem)) => (Some(util), Some(mem)),
        None => (None, None),
    };

    Ok(InstanceStats {
        memory_mb,
        cpu_percent,
        gpu_percent,
        gpu_memory_mb,
    })
}
