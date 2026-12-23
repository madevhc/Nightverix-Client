use serde::Deserialize;

use super::vanilla::{ArgumentsSection, LibraryEntry};

#[derive(Deserialize)]
pub struct LoaderVersionJson {
    #[serde(rename = "mainClass")]
    pub main_class: String,
    #[serde(default)]
    pub libraries: Vec<LibraryEntry>,
    #[serde(default)]
    pub arguments: Option<ArgumentsSection>,
}
