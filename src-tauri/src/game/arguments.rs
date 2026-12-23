use std::collections::HashMap;

use crate::minecraft::vanilla::{rules_allow, ArgValue, ArgValueInner};

pub fn substitute(template: &str, vars: &HashMap<&str, String>) -> String {
    let mut out = template.to_string();
    for (key, value) in vars {
        out = out.replace(&format!("${{{key}}}"), value);
    }
    out
}

pub fn replace_classpath(jvm_args: &mut Vec<String>, classpath: String) {
    let mut rewritten = Vec::with_capacity(jvm_args.len() + 2);
    let mut index = 0;
    while index < jvm_args.len() {
        if jvm_args[index] == "-cp" || jvm_args[index] == "-classpath" {
            index += 2;
            continue;
        }
        rewritten.push(jvm_args[index].clone());
        index += 1;
    }
    rewritten.push("-cp".to_string());
    rewritten.push(classpath);
    *jvm_args = rewritten;
}

pub fn collect_arg(arg: &ArgValue, vars: &HashMap<&str, String>, out: &mut Vec<String>) {
    match arg {
        ArgValue::Plain(s) => out.push(substitute(s, vars)),
        ArgValue::Conditional { rules, value } => {
            if rules_allow(&Some(rules.clone())) {
                match value {
                    ArgValueInner::Single(s) => out.push(substitute(s, vars)),
                    ArgValueInner::Multiple(items) => {
                        for item in items {
                            out.push(substitute(item, vars));
                        }
                    }
                }
            }
        }
    }
}

pub fn to_dashed_uuid(raw: &str) -> String {
    let clean: String = raw.chars().filter(|c| *c != '-').collect();
    if clean.len() != 32 {
        return raw.to_string();
    }
    format!(
        "{}-{}-{}-{}-{}",
        &clean[0..8],
        &clean[8..12],
        &clean[12..16],
        &clean[16..20],
        &clean[20..32]
    )
}

pub fn offline_uuid(username: &str) -> String {
    let digest = md5::compute(format!("OfflinePlayer:{username}"));
    let mut bytes = digest.0;
    bytes[6] = (bytes[6] & 0x0f) | 0x30;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;
    let hex_str = hex::encode(bytes);
    format!(
        "{}-{}-{}-{}-{}",
        &hex_str[0..8],
        &hex_str[8..12],
        &hex_str[12..16],
        &hex_str[16..20],
        &hex_str[20..32]
    )
}

pub fn classpath_separator() -> &'static str {
    if cfg!(target_os = "windows") {
        ";"
    } else {
        ":"
    }
}

pub fn jvm_preset_args(preset: &str) -> &'static [&'static str] {
    match preset {
        "aikar" => &[
            "-XX:+UseG1GC",
            "-XX:+ParallelRefProcEnabled",
            "-XX:MaxGCPauseMillis=200",
            "-XX:+UnlockExperimentalVMOptions",
            "-XX:+DisableExplicitGC",
            "-XX:+AlwaysPreTouch",
            "-XX:G1NewSizePercent=30",
            "-XX:G1MaxNewSizePercent=40",
            "-XX:G1ReservePercent=20",
            "-XX:G1HeapWastePercent=5",
            "-XX:G1MixedGCCountTarget=4",
            "-XX:InitiatingHeapOccupancyPercent=15",
            "-XX:G1MixedGCLiveThresholdPercent=90",
            "-XX:G1RSetUpdatingPauseTimePercent=5",
            "-XX:SurvivorRatio=32",
        ],
        "g1gc" => &["-XX:+UseG1GC", "-XX:+AlwaysPreTouch"],
        "shenandoah" => &[
            "-XX:+UnlockExperimentalVMOptions",
            "-XX:+UseShenandoahGC",
            "-XX:+AlwaysPreTouch",
        ],
        "zgc" => &["-XX:+UnlockExperimentalVMOptions", "-XX:+UseZGC"],
        _ => &[],
    }
}
