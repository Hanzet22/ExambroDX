use url::{Host, Url};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct HttpsTarget {
    pub host: String,
    pub port: u16,
}

fn raw_authority(raw: &str) -> Option<&str> {
    let (_, remainder) = raw.trim().split_once("://")?;
    Some(
        remainder
            .split(|character| {
                character == '/' || character == '?' || character == '#'
                    || character as u32 == 92
            })
            .next()
            .unwrap_or_default(),
    )
}

fn authority_contains_userinfo(raw: &str) -> bool {
    raw_authority(raw).map_or(true, |authority| authority.contains('@'))
}

fn is_valid_ascii_domain(host: &str) -> bool {
    !host.is_empty()
        && host.len() <= 253
        && !host.ends_with('.')
        && host.split('.').all(|label| {
            !label.is_empty()
                && label.len() <= 63
                && label.as_bytes().first().is_some_and(|byte| byte.is_ascii_alphanumeric())
                && label.as_bytes().last().is_some_and(|byte| byte.is_ascii_alphanumeric())
                && label.bytes().all(|byte| byte.is_ascii_alphanumeric() || byte == b'-')
        })
}

/// Parse an HTTPS URL using the WHATWG URL parser.
/// Credentials, malformed DNS labels and non-default ports are rejected.
pub fn parse_https_target(raw: &str) -> Option<HttpsTarget> {
    if authority_contains_userinfo(raw)
        || !raw_authority(raw).is_some_and(str::is_ascii)
    {
        return None;
    }
    let parsed = Url::parse(raw.trim()).ok()?;
    if parsed.scheme() != "https" || !parsed.username().is_empty() || parsed.password().is_some() {
        return None;
    }
    if parsed.port_or_known_default()? != 443 {
        return None;
    }
    let host = match parsed.host()? {
        Host::Domain(value) => {
            let normalized = value.to_ascii_lowercase();
            if !is_valid_ascii_domain(&normalized) {
                return None;
            }
            normalized
        }
        Host::Ipv4(value) => value.to_string(),
        Host::Ipv6(value) => format!("[{value}]"),
    };
    Some(HttpsTarget { host, port: 443 })
}

/// Validate a bare hostname for an exact-match allowlist.
pub fn normalize_allowed_host(raw: &str) -> Option<String> {
    let candidate = raw.trim();
    if candidate.is_empty()
        || !candidate.is_ascii()
        || candidate.chars().any(|c| matches!(c, '/' | ':' | '@' | '?' | '#' | '*'))
        || candidate.chars().any(char::is_whitespace)
    {
        return None;
    }
    let parsed = Url::parse(&format!("https://{candidate}")).ok()?;
    if !parsed.username().is_empty()
        || parsed.password().is_some()
        || parsed.port().is_some()
        || parsed.path() != "/"
        || parsed.query().is_some()
        || parsed.fragment().is_some()
    {
        return None;
    }
    let host = match parsed.host()? {
        Host::Domain(value) => {
            let normalized = value.to_ascii_lowercase();
            if !is_valid_ascii_domain(&normalized) {
                return None;
            }
            normalized
        }
        Host::Ipv4(value) => value.to_string(),
        Host::Ipv6(_) => return None,
    };
    Some(host)
}

/// Allow only HTTPS top-level destinations whose normalized host is an exact entry.
pub fn allows_main_frame_navigation(raw: &str, allowed_hosts: &[String]) -> bool {
    let Some(target) = parse_https_target(raw) else {
        return false;
    };
    allowed_hosts
        .iter()
        .filter_map(|host| normalize_allowed_host(host))
        .any(|host| host == target.host)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn accepts_https_and_normalizes_host() {
        let target = parse_https_target("HTTPS://EXAMPLE.COM/exam").unwrap();
        assert_eq!(target.host, "example.com");
        assert_eq!(target.port, 443);
    }

    #[test]
    fn rejects_http_credentials_and_non_default_ports() {
        assert!(parse_https_target("http://example.com").is_none());
        assert!(parse_https_target("https://user:pass@example.com").is_none());
        assert!(parse_https_target("https://@example.com").is_none());
        assert!(parse_https_target("https://example.com:8443").is_none());
        assert!(parse_https_target("https://bad_host.example").is_none());
        assert!(parse_https_target("https://example.com.").is_none());
        assert!(parse_https_target("https://bücher.example").is_none());
        assert!(parse_https_target("https://xn--bcher-kva.example").is_some());
    }

    #[test]
    fn validates_bare_exact_hosts() {
        assert_eq!(normalize_allowed_host(" EXAMPLE.com "), Some("example.com".into()));
        assert!(normalize_allowed_host("*.example.com").is_none());
        assert!(normalize_allowed_host("https://example.com/path").is_none());
        assert!(normalize_allowed_host("example.com:443").is_none());
        assert!(normalize_allowed_host("bad_host.example").is_none());
        assert!(normalize_allowed_host("..example.com").is_none());
        assert!(normalize_allowed_host("bücher.example").is_none());
    }

    #[test]
    fn rejects_malformed_dns_labels_and_overlong_labels() {
        let invalid = vec![
            "https://-exam.example/".to_string(),
            "https://exam-.example/".to_string(),
            "https://exam..example/".to_string(),
            format!("https://{}.example/", "a".repeat(64)),
        ];
        for candidate in invalid {
            assert!(
                parse_https_target(&candidate).is_none(),
                "expected malformed hostname to be rejected: {candidate}"
            );
        }

        assert!(normalize_allowed_host("-exam.example").is_none());
        assert!(normalize_allowed_host("exam-.example").is_none());
        assert!(normalize_allowed_host("exam..example").is_none());
        assert!(normalize_allowed_host(&format!("{}.example", "a".repeat(64))).is_none());
    }

    #[test]
    fn matching_is_exact_not_suffix_based() {
        let allowed = vec!["example.com".to_string()];
        assert!(allows_main_frame_navigation("https://example.com/test", &allowed));
        assert!(!allows_main_frame_navigation("https://evil-example.com", &allowed));
        assert!(!allows_main_frame_navigation("https://sub.example.com", &allowed));
        assert!(!allows_main_frame_navigation("https://example.com.", &allowed));
        assert!(!allows_main_frame_navigation("https://@example.com", &allowed));
    }
}

/// Narrow JNI adapter. DNS and network resolution remain owned by Android.
#[cfg(target_os = "android")]
#[no_mangle]
pub extern "system" fn Java_org_exambrodx_security_RustUrlPolicy_nativeAllowsMainFrameNavigation<'local>(
    mut env: jni::JNIEnv<'local>,
    _class: jni::objects::JClass<'local>,
    raw_url: jni::objects::JString<'local>,
    raw_allowed_hosts: jni::objects::JString<'local>,
) -> jni::sys::jboolean {
    let url: String = match env.get_string(&raw_url) {
        Ok(value) => value.into(),
        Err(_) => return 0,
    };
    let hosts_text: String = match env.get_string(&raw_allowed_hosts) {
        Ok(value) => value.into(),
        Err(_) => return 0,
    };
    let hosts: Vec<String> = hosts_text.lines().map(str::to_owned).collect();
    if allows_main_frame_navigation(&url, &hosts) { 1 } else { 0 }
}
