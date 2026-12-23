use std::path::Path;

#[cfg(target_os = "windows")]
pub fn protect(plain: &[u8]) -> Result<Vec<u8>, String> {
    dpapi::transform(plain, dpapi::Direction::Protect)
}

#[cfg(target_os = "windows")]
pub fn unprotect(protected: &[u8]) -> Result<Vec<u8>, String> {
    dpapi::transform(protected, dpapi::Direction::Unprotect)
}

#[cfg(not(target_os = "windows"))]
pub fn protect(plain: &[u8]) -> Result<Vec<u8>, String> {
    Ok(plain.to_vec())
}

#[cfg(not(target_os = "windows"))]
pub fn unprotect(protected: &[u8]) -> Result<Vec<u8>, String> {
    Ok(protected.to_vec())
}

pub fn write_private_file(path: &Path, bytes: &[u8]) -> std::io::Result<()> {
    use std::io::Write;

    let temporary = path.with_extension(format!("{}.tmp", uuid::Uuid::new_v4()));
    let mut options = std::fs::OpenOptions::new();
    options.write(true).create_new(true);
    #[cfg(unix)]
    {
        use std::os::unix::fs::OpenOptionsExt;
        options.mode(0o600);
    }

    let result = options
        .open(&temporary)
        .and_then(|mut file| {
            file.write_all(bytes)?;
            file.sync_all()
        })
        .and_then(|_| std::fs::rename(&temporary, path));
    if result.is_err() {
        let _ = std::fs::remove_file(&temporary);
    }
    result
}

#[cfg(target_os = "windows")]
mod dpapi {
    use std::ptr::{null, null_mut};
    use windows_sys::Win32::Foundation::LocalFree;
    use windows_sys::Win32::Security::Cryptography::{
        CryptProtectData, CryptUnprotectData, CRYPTPROTECT_UI_FORBIDDEN, CRYPT_INTEGER_BLOB,
    };

    pub enum Direction {
        Protect,
        Unprotect,
    }

    pub fn transform(input: &[u8], direction: Direction) -> Result<Vec<u8>, String> {
        let source = CRYPT_INTEGER_BLOB {
            cbData: u32::try_from(input.len()).map_err(|e| e.to_string())?,
            pbData: input.as_ptr().cast_mut(),
        };
        let mut output = CRYPT_INTEGER_BLOB {
            cbData: 0,
            pbData: null_mut(),
        };

        let succeeded = unsafe {
            match direction {
                Direction::Protect => CryptProtectData(
                    &source,
                    null(),
                    null(),
                    null(),
                    null(),
                    CRYPTPROTECT_UI_FORBIDDEN,
                    &mut output,
                ),
                Direction::Unprotect => CryptUnprotectData(
                    &source,
                    null_mut(),
                    null(),
                    null(),
                    null(),
                    CRYPTPROTECT_UI_FORBIDDEN,
                    &mut output,
                ),
            }
        };
        if succeeded == 0 {
            return Err(format!(
                "Windows no pudo proteger las credenciales: {}",
                std::io::Error::last_os_error()
            ));
        }

        let bytes = unsafe {
            let bytes = std::slice::from_raw_parts(output.pbData, output.cbData as usize).to_vec();
            LocalFree(output.pbData.cast());
            bytes
        };
        Ok(bytes)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn protected_data_can_be_recovered() {
        let secret = b"token de prueba";
        let protected = protect(secret).unwrap();
        assert_eq!(unprotect(&protected).unwrap(), secret);
        #[cfg(target_os = "windows")]
        {
            assert!(!protected.windows(secret.len()).any(|part| part == secret));
            assert!(unprotect(b"datos ajenos").is_err());
        }
    }
}
