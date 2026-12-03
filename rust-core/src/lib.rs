use std::collections::HashSet;
use url::Url;

/// Parse a secure top-level URL accepted by the Student Version.
///
/// The policy intentionally accepts HTTPS only, rejects credentials, and
/// permits only the default HTTPS port. The returned URL is normalized by
/// the standards-aware `url` parser.
pub fn parse_https_url(raw: &str) -> Option<Url> {
    if raw.trim().is_empty() {
        return None;
    }

    let parsed = Url::parse(raw.trim()).ok()?;
    if parsed.scheme() != "https" {
        return None;
    }
    if !parsed.username().is_empty() || parsed.password().is_some() {
        return None;
    }
    let raw_authority = raw
        .trim()
        .split_once("://")?
        .1
        .split(|character| matches!(character, '/' | '?' | '#'))
        .next()?;
    if !raw_authority.is_ascii() || raw_authority.contains('@') {
        return None;
    }
    let _host = parsed.host_str().filter(|host| !host.is_empty())?;
    if parsed.port_or_known_default() != Some(443) {
        return None;
    }

    Some(parsed)
}

/// Validate and normalize a hostname-only allowlist entry.
///
/// Paths, ports, credentials, wildcards, queries, fragments and empty labels
/// are rejected. Matching remains exact; subdomains are not implicitly trusted.
pub fn parse_allowed_host(raw: &str) -> Option<String> {
    let candidate = raw.trim();
    if candidate.is_empty()
        || !candidate.is_ascii()
        || candidate
            .chars()
            .any(|ch| matches!(ch, '/' | ':' | '@' | '?' | '#' | '*'))
    {
        return None;
    }

    let parsed = Url::parse(&format!("https://{candidate}")).ok()?;
    if parsed.scheme() != "https"
        || !parsed.username().is_empty()
        || parsed.password().is_some()
        || parsed.port().is_some()
        || parsed.path() != "/"
        || parsed.query().is_some()
        || parsed.fragment().is_some()
    {
        return None;
    }

    let host = parsed.host_str()?.to_ascii_lowercase();
    if host.starts_with('.') || host.ends_with('.') || host.contains("..") {
        return None;
    }

    for label in host.split('.') {
        if label.is_empty()
            || label.len() > 63
            || !label.as_bytes()[0].is_ascii_alphanumeric()
            || !label.as_bytes()[label.len() - 1].is_ascii_alphanumeric()
        {
            return None;
        }
        if !label
            .bytes()
            .all(|byte| byte.is_ascii_alphanumeric() || byte == b'-')
        {
            return None;
        }
    }

    Some(host)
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

/// Permit only HTTPS navigation to an exact hostname in the local allowlist.
pub fn allows_main_frame_navigation(raw: &str, allowed_hosts: &HashSet<String>) -> bool {
    let Some(url) = parse_https_url(raw) else {
        return false;
    };
    let Some(host) = url.host_str() else {
        return false;
    };
    allowed_hosts.contains(&host.to_ascii_lowercase())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn hosts(values: &[&str]) -> HashSet<String> {
        values.iter().map(|value| value.to_string()).collect()
    }

    #[test]
    fn accepts_https_and_normalizes_host() {
        let parsed = parse_https_url("  HTTPS://EXAMPLE.COM/path  ").unwrap();
        assert_eq!(parsed.scheme(), "https");
        assert_eq!(parsed.host_str(), Some("example.com"));
    }

    #[test]
    fn rejects_insecure_schemes_credentials_and_non_default_ports() {
        assert!(parse_https_url("http://example.com").is_none());
        assert!(parse_https_url("file:///sdcard/exam.html").is_none());
        assert!(parse_https_url("https://user:pass@example.com").is_none());
        assert!(parse_https_url("https://@example.com").is_none());
        assert!(parse_https_url("https://例え.テスト").is_none());
        assert!(parse_https_url("https://example.com:8443").is_none());
    }

    #[test]
    fn normalizes_valid_allowlist_hosts() {
        assert_eq!(
            parse_allowed_host("  EXAMPLE.COM  ").as_deref(),
            Some("example.com")
        );
        assert_eq!(
            parse_allowed_host("sub.example.com").as_deref(),
            Some("sub.example.com")
        );
    }

    #[test]
    fn rejects_non_host_allowlist_entries() {
        for invalid in [
            "",
            "example.com/path",
            "example.com:443",
            "user@example.com",
            "*.example.com",
            ".example.com",
            "example.com.",
            "example..com",
            "example.com?x=1",
            "例え.テスト",
        ] {
            assert!(parse_allowed_host(invalid).is_none(), "{invalid}");
        }
    }

    #[test]
    fn allows_exact_host_only() {
        let allowed = hosts(&["example.com"]);
        assert!(allows_main_frame_navigation(
            "https://example.com/exam",
            &allowed
        ));
        assert!(!allows_main_frame_navigation(
            "https://sub.example.com/exam",
            &allowed
        ));
        assert!(!allows_main_frame_navigation(
            "http://example.com/exam",
            &allowed
        ));
    }
}
