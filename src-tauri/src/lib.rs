use std::{fs, path::PathBuf};
use tauri::{AppHandle, Manager};

fn full(app: &AppHandle, rel: &str) -> Result<PathBuf, String> {
    if rel.contains("..") { return Err("geçersiz yol".into()); }
    let root = if cfg!(target_os = "android") {
        PathBuf::from("/storage/emulated/0/Documents")
    } else {
        app.path().document_dir().map_err(|e| e.to_string())?
    };
    Ok(root.join("BilirkisiTakip").join(rel))
}
fn s<E: ToString>(e: E) -> String { e.to_string() }

#[tauri::command]
fn fs_write(app: AppHandle, path: String, data: Vec<u8>) -> Result<(), String> {
    let p = full(&app, &path)?;
    fs::create_dir_all(p.parent().ok_or("yol")?).map_err(s)?;
    let t = p.with_extension("tmp");
    fs::write(&t, data).map_err(s)?;
    fs::rename(t, p).map_err(s)
}
#[tauri::command]
fn fs_read(app: AppHandle, path: String) -> Result<Option<Vec<u8>>, String> {
    match fs::read(full(&app, &path)?) {
        Ok(v) => Ok(Some(v)),
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(None),
        Err(e) => Err(s(e)),
    }
}
#[tauri::command]
fn fs_list(app: AppHandle, path: String) -> Vec<String> {
    let Ok(p) = full(&app, &path) else { return vec![] };
    let Ok(d) = fs::read_dir(p) else { return vec![] };
    d.flatten().map(|e| e.file_name().to_string_lossy().into_owned()).collect()
}
#[tauri::command]
fn fs_move(app: AppHandle, from: String, to: String) -> Result<(), String> {
    let (a, b) = (full(&app, &from)?, full(&app, &to)?);
    if !a.exists() { return Ok(()); }
    if b.exists() { return Err("hedef klasör zaten var".into()); }
    fs::rename(a, b).map_err(s)
}
#[tauri::command]
fn fs_open(app: AppHandle, path: String) -> Result<String, String> {
    let p = full(&app, &path)?;
    #[cfg(desktop)]
    tauri_plugin_opener::open_path(&p, None::<&str>).map_err(s)?;
    Ok(p.display().to_string())
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_opener::init())
        .plugin(tauri_plugin_notification::init())
        .invoke_handler(tauri::generate_handler![fs_write, fs_read, fs_list, fs_move, fs_open])
        .run(tauri::generate_context!())
        .expect("uygulama başlatılamadı");
}
