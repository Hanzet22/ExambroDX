//! Deterministic URL and exact-host policy for ExambroDX.
//!
//! This crate handles URL metadata only. It must never receive credentials,
//! exam answers, cookies, page contents, or file contents.

use std::collections::HashSet;
use url::{Host, Url};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ExamOrigin {
    pub host: String,
    pub port: u16,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ValidatedExamUrl {
    pub normalized_url: String,
    pub origin: ExamOrigin,
}

/// Parse an HTTPS URL on the default port and canonicalize its domain using
/// the WHATWG-compatible URL parser.
pub fn parse_initial_url(raw: &str) -> Option<ValidatedExamUrl> {
    let input = raw.trim();
    if input.is_empty() || input.chars().any(char::is_whitespace) || input.contains('\\') {
        return None;
    }

    let authority = raw_authority(input)?;
    if authority.contains('%') || authority.contains('@') {
        return None;
    }

    let url = Url::parse(input).ok()?;
    if url.scheme() != "https" || has_userinfo(input) {
        return None;
    }
    if !url.username().is_empty() || url.password().is_some() {
        return None;
    }
    if url.port_or_known_default() != Some(443) {
        return None;
    }

    let host = validated_domain(&url)?;
    Some(ValidatedExamUrl {
        normalized_url: url.to_string(),
        origin: ExamOrigin { host, port: 443 },
    })
}

/// Compatibility helper for callers which only need the normalized URL.
pub fn parse_https_url(raw: &str) -> Option<Url> {
    let parsed = parse_initial_url(raw)?;
    Url::parse(&parsed.normalized_url).ok()
}

/// Validate a hostname-only allowlist entry. Paths, ports, credentials,
/// wildcards, IP literals, percent encoding, and trailing-dot aliases fail.
pub fn parse_allowed_host(raw: &str) -> Option<String> {
    let candidate = raw.trim();
    if candidate.is_empty()
        || candidate.chars().any(char::is_whitespace)
        || candidate.ends_with('.')
        || candidate.contains('%')
        || candidate
            .chars()
            .any(|ch| matches!(ch, '/' | ':' | '@' | '?' | '#' | '*' | '\\' | '[' | ']'))
    {
        return None;
    }

    let candidate_url = format!("https://{candidate}");
    let url = Url::parse(&candidate_url).ok()?;
    if url.scheme() != "https"
        || has_userinfo(&candidate_url)
        || !url.username().is_empty()
        || url.password().is_some()
        || url.port().is_some()
        || url.path() != "/"
        || url.query().is_some()
        || url.fragment().is_some()
    {
        return None;
    }

    validated_domain(&url)
}

/// Permit only HTTPS navigation to an exact hostname in the local allowlist.
/// Subdomains are never implicitly trusted.
pub fn allows_main_frame_navigation(raw: &str, allowed_hosts: &HashSet<String>) -> bool {
    let Some(target) = parse_initial_url(raw) else {
        return false;
    };
    allowed_hosts
        .iter()
        .any(|entry| parse_allowed_host(entry).as_deref() == Some(target.origin.host.as_str()))
}

/// Report whether a navigation target lands on a proctor-blocked hostname.
/// Blocklist entries use the same hostname-only validation as allowlist
/// entries and the blocklist wins over the allowlist. Both sets are
/// provisioned exclusively by the Proctor Version; the student UI never
/// edits them.
pub fn blocks_main_frame_navigation(raw: &str, blocked_hosts: &HashSet<String>) -> bool {
    let Some(target) = parse_initial_url(raw) else {
        return false;
    };
    blocked_hosts
        .iter()
        .any(|entry| parse_allowed_host(entry).as_deref() == Some(target.origin.host.as_str()))
}

/// Real-time session continuity check: verify a navigation target still
/// belongs to the exam origin captured when the session opened. The exact-host
/// allowlist remains the authority for what may load; this check only reports
/// that the examination moved to a different allowlisted origin.
pub fn allows_session_origin(raw: &str, pinned_host: &str) -> bool {
    let Some(pinned) = parse_allowed_host(pinned_host) else {
        return false;
    };
    match parse_initial_url(raw) {
        Some(target) => target.origin.host == pinned,
        None => false,
    }
}

fn validated_domain(url: &Url) -> Option<String> {
    let Host::Domain(domain) = url.host()? else {
        return None;
    };
    let domain = domain.to_ascii_lowercase();
    if domain.is_empty() || domain.len() > 253 || domain.ends_with('.') {
        return None;
    }

    for label in domain.split('.') {
        if label.is_empty()
            || label.len() > 63
            || label.starts_with('-')
            || label.ends_with('-')
            || !label
                .bytes()
                .all(|byte| byte.is_ascii_alphanumeric() || byte == b'-')
        {
            return None;
        }
    }

    // WHATWG treats a numeric final label as an IPv4 candidate, including
    // decimal and hexadecimal integer forms. Keep that behavior explicit.
    let final_label = domain.rsplit('.').next()?;
    if final_label.bytes().all(|byte| byte.is_ascii_digit())
        || (final_label.starts_with("0x")
            && final_label[2..]
                .bytes()
                .all(|byte| byte.is_ascii_hexdigit()))
    {
        return None;
    }

    Some(domain)
}

fn raw_authority(raw: &str) -> Option<&str> {
    let (_, after_scheme) = raw.split_once("://")?;
    after_scheme.split(['/', '?', '#']).next()
}

fn has_userinfo(raw: &str) -> bool {
    raw_authority(raw).is_some_and(|authority| authority.contains('@'))
}

/// C ABI entry point used by the Android JNI bridge.
///
/// # Safety
/// `raw_url` must be null or point to a valid NUL-terminated UTF-8 C string.
/// When `host_count` is non-zero, `allowed_hosts` must point to an array of
/// `host_count` pointers, each null or a valid NUL-terminated UTF-8 C string.
#[no_mangle]
pub unsafe extern "C" fn edx_allows_main_frame_navigation(
    raw_url: *const std::ffi::c_char,
    allowed_hosts: *const *const std::ffi::c_char,
    host_count: usize,
) -> bool {
    if raw_url.is_null() || (host_count > 0 && allowed_hosts.is_null()) {
        return false;
    }

    let raw = match unsafe { std::ffi::CStr::from_ptr(raw_url) }.to_str() {
        Ok(value) => value,
        Err(_) => return false,
    };

    let host_pointers = if host_count == 0 {
        &[][..]
    } else {
        unsafe { std::slice::from_raw_parts(allowed_hosts, host_count) }
    };

    let mut normalized_hosts = HashSet::with_capacity(host_count);
    for pointer in host_pointers {
        if pointer.is_null() {
            continue;
        }
        if let Ok(host) = unsafe { std::ffi::CStr::from_ptr(*pointer) }.to_str() {
            if let Some(normalized) = parse_allowed_host(host) {
                normalized_hosts.insert(normalized);
            }
        }
    }

    allows_main_frame_navigation(raw, &normalized_hosts)
}

/// C ABI entry point for the proctor-provisioned blocklist check.
///
/// # Safety
/// `raw_url` must be null or point to a valid NUL-terminated UTF-8 C string.
/// When `host_count` is non-zero, `blocked_hosts` must point to an array of
/// `host_count` pointers, each null or a valid NUL-terminated UTF-8 C string.
#[no_mangle]
pub unsafe extern "C" fn edx_blocks_main_frame_navigation(
    raw_url: *const std::ffi::c_char,
    blocked_hosts: *const *const std::ffi::c_char,
    host_count: usize,
) -> bool {
    if raw_url.is_null() || (host_count > 0 && blocked_hosts.is_null()) {
        return false;
    }

    let raw = match unsafe { std::ffi::CStr::from_ptr(raw_url) }.to_str() {
        Ok(value) => value,
        Err(_) => return false,
    };

    let host_pointers = if host_count == 0 {
        &[][..]
    } else {
        unsafe { std::slice::from_raw_parts(blocked_hosts, host_count) }
    };

    let mut normalized_hosts = HashSet::with_capacity(host_count);
    for pointer in host_pointers {
        if pointer.is_null() {
            continue;
        }
        if let Ok(host) = unsafe { std::ffi::CStr::from_ptr(*pointer) }.to_str() {
            if let Some(normalized) = parse_allowed_host(host) {
                normalized_hosts.insert(normalized);
            }
        }
    }

    blocks_main_frame_navigation(raw, &normalized_hosts)
}

/// C ABI entry point for the real-time session-origin continuity check.
///
/// # Safety
/// Both pointers must be null or point to valid NUL-terminated UTF-8 C strings.
#[no_mangle]
pub unsafe extern "C" fn edx_allows_session_origin(
    raw_url: *const std::ffi::c_char,
    pinned_host: *const std::ffi::c_char,
) -> bool {
    if raw_url.is_null() || pinned_host.is_null() {
        return false;
    }

    let raw = match unsafe { std::ffi::CStr::from_ptr(raw_url) }.to_str() {
        Ok(value) => value,
        Err(_) => return false,
    };
    let pinned = match unsafe { std::ffi::CStr::from_ptr(pinned_host) }.to_str() {
        Ok(value) => value,
        Err(_) => return false,
    };

    allows_session_origin(raw, pinned)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn hosts(values: &[&str]) -> HashSet<String> {
        values.iter().map(|value| value.to_string()).collect()
    }

    #[test]
    fn accepts_https_default_port_and_normalizes_host() {
        let parsed = parse_initial_url("https://EXAMPLE.com/exam?attempt=1").unwrap();
        assert_eq!(parsed.origin.host, "example.com");
        assert_eq!(parsed.origin.port, 443);
        assert_eq!(parsed.normalized_url, "https://example.com/exam?attempt=1");
    }

    #[test]
    fn accepts_explicit_default_port() {
        let parsed = parse_initial_url("https://example.com:443/exam").unwrap();
        assert_eq!(parsed.origin.port, 443);
    }

    #[test]
    fn preserves_query_and_fragment_while_normalizing_dot_segments() {
        let parsed =
            parse_initial_url("https://EXAM.example:443/a/../paper?attempt=7#section").unwrap();
        assert_eq!(parsed.origin.host, "exam.example");
        assert_eq!(
            parsed.normalized_url,
            "https://exam.example/paper?attempt=7#section"
        );
    }

    #[test]
    fn rejects_unsafe_or_unsupported_initial_urls() {
        for input in [
            "http://example.com",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "https://example.com:444/exam",
            "https://user@example.com/exam",
            "https://:secret@example.com/exam",
            "https://example.com\\@evil.test/",
            "https://example.com/white space",
            "https://%65xample.com/",
            "https://example.0x/",
            "",
        ] {
            assert!(parse_initial_url(input).is_none(), "accepted: {input}");
        }
    }

    #[test]
    fn validates_hostname_only_allowlist_entries() {
        assert_eq!(
            parse_allowed_host("EXAMPLE.com"),
            Some("example.com".into())
        );
        assert_eq!(
            parse_allowed_host("login.example.com"),
            Some("login.example.com".into())
        );
        for input in [
            "",
            "https://example.com",
            "example.com/path",
            "example.com:443",
            "*.example.com",
            ".example.com",
            "example.com.",
            "user@example.com",
            "example.com?x=1",
            "example.com#fragment",
            "%65xample.com",
            "127.0.0.1",
            "2130706433",
            "0x7f000001",
            "example.123",
            "example.0x",
            "[::1]",
            "example..com",
            "-bad.example",
            "bad-.example",
        ] {
            assert!(parse_allowed_host(input).is_none(), "accepted: {input}");
        }
    }

    #[test]
    fn canonicalizes_idna_domain_names() {
        assert_eq!(
            parse_allowed_host("bücher.example"),
            Some("xn--bcher-kva.example".into())
        );
    }

    #[test]
    fn rejects_idna2003_sharp_s_mapping_when_it_disagrees_with_whatwg() {
        let java_idna2003_host = hosts(&["fass.de"]);
        let whatwg_host = hosts(&["xn--fa-hia.de"]);
        assert!(!allows_main_frame_navigation(
            "https://faß.de/",
            &java_idna2003_host
        ));
        assert!(allows_main_frame_navigation(
            "https://faß.de/",
            &whatwg_host
        ));
    }

    #[test]
    fn exact_host_matching_does_not_trust_subdomains() {
        let allowed = hosts(&["example.com"]);
        assert!(allows_main_frame_navigation(
            "https://example.com/exam",
            &allowed
        ));
        assert!(!allows_main_frame_navigation(
            "https://login.example.com/exam",
            &allowed
        ));
        assert!(!allows_main_frame_navigation(
            "https://example.com.evil.test/",
            &allowed
        ));
        assert!(!allows_main_frame_navigation(
            "http://example.com/",
            &allowed
        ));
    }

    #[test]
    fn rejects_ip_literals_and_malformed_domains() {
        for input in [
            "https://127.0.0.1/",
            "https://2130706433/",
            "https://0x7f000001/",
            "https://example.123/",
            "https://example.0x/",
            "https://[::1]/",
            "https://-bad.example/",
            "https://bad-.example/",
            "https://bad..example/",
        ] {
            assert!(parse_initial_url(input).is_none(), "accepted: {input}");
        }
    }

    #[test]
    fn blocklist_wins_over_the_allowlist() {
        let blocked = hosts(&["evil.test"]);
        assert!(blocks_main_frame_navigation(
            "https://evil.test/exam",
            &blocked
        ));
        assert!(blocks_main_frame_navigation(
            "https://EVIL.test:443/exam?x=1",
            &blocked
        ));
        assert!(!blocks_main_frame_navigation(
            "https://login.evil.test/",
            &blocked
        ));
        assert!(!blocks_main_frame_navigation(
            "https://example.com/",
            &blocked
        ));
        assert!(!blocks_main_frame_navigation(
            "https://evil.test/",
            &hosts(&["*.evil.test", "evil.test.", "not a host"])
        ));
        assert!(!blocks_main_frame_navigation("not a url", &blocked));
    }

    #[test]
    fn session_origin_pins_the_opened_host() {
        assert!(allows_session_origin(
            "https://example.com/exam?attempt=7",
            "EXAMPLE.com"
        ));
        assert!(allows_session_origin(
            "https://example.com:443/submit",
            "example.com"
        ));
        assert!(!allows_session_origin(
            "https://login.example.com/exam",
            "example.com"
        ));
        assert!(!allows_session_origin("http://example.com/", "example.com"));
        assert!(!allows_session_origin("https://evil.test/", "example.com"));
        assert!(!allows_session_origin("https://example.com/", "not a host"));
        assert!(!allows_session_origin("not a url", "example.com"));
    }
}
