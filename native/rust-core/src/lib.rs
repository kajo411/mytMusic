use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jlong, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

fn normalize(value: &str) -> String {
    value.chars().filter(|c| c.is_alphanumeric()).flat_map(char::to_lowercase).collect()
}

fn split_artists(value: &str) -> Vec<String> {
    value.split('\u{1f}').map(normalize).filter(|artist| !artist.is_empty()).collect()
}

pub fn exact_match(source_title: &str, source_artists: &str, candidate_title: &str,
    candidate_artists: &str, source_duration_ms: i64, candidate_duration_ms: i64) -> bool {
    let normalized_title = normalize(source_title);
    if normalized_title.is_empty() || normalized_title != normalize(candidate_title) { return false; }
    let source = split_artists(source_artists);
    let candidate = split_artists(candidate_artists);
    if source.is_empty() || source != candidate { return false; }
    if source_duration_ms > 0 && candidate_duration_ms > 0 {
        return (source_duration_ms - candidate_duration_ms).abs() <= 10_000;
    }
    true
}

#[no_mangle]
pub extern "system" fn Java_com_zionhuang_music_playback_RustMetadataCore_nativeIsExactMatch(
    mut env: JNIEnv, _class: JClass, source_title: JString, source_artists: JString,
    candidate_title: JString, candidate_artists: JString,
    source_duration_ms: jlong, candidate_duration_ms: jlong,
) -> jboolean {
    let st = match env.get_string(&source_title) { Ok(v) => v.to_string_lossy().into_owned(), Err(_) => return JNI_FALSE };
    let sa = match env.get_string(&source_artists) { Ok(v) => v.to_string_lossy().into_owned(), Err(_) => return JNI_FALSE };
    let ct = match env.get_string(&candidate_title) { Ok(v) => v.to_string_lossy().into_owned(), Err(_) => return JNI_FALSE };
    let ca = match env.get_string(&candidate_artists) { Ok(v) => v.to_string_lossy().into_owned(), Err(_) => return JNI_FALSE };
    if exact_match(&st, &sa, &ct, &ca, source_duration_ms, candidate_duration_ms) { JNI_TRUE } else { JNI_FALSE }
}

#[cfg(test)]
mod tests {
    use super::exact_match;

    #[test]
    fn accepts_exact_identity() {
        assert!(exact_match("Song!", "Artist A\u{1f}Artist B", "song", "artist a\u{1f}ARTIST B", 180_000, 185_000));
    }
    #[test]
    fn rejects_duration_mismatch() {
        assert!(!exact_match("Song", "Artist", "Song", "Artist", 180_000, 191_000));
    }
    #[test]
    fn rejects_remix_and_artist_mismatch() {
        assert!(!exact_match("Song", "Artist", "Song Remix", "Artist", 180_000, 180_000));
        assert!(!exact_match("Song", "Artist A", "Song", "Artist B", 180_000, 180_000));
    }
    #[test]
    fn tolerates_unknown_duration_only() {
        assert!(exact_match("Song", "Artist", "Song", "Artist", -1, 180_000));
        assert!(!exact_match("Song", "", "Song", "Artist", -1, 180_000));
    }
}
