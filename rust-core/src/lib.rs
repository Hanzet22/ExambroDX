//! Deterministic, platform-independent URL policy for ExambroDX.
//!
//! This crate handles URL metadata only. It must never receive credentials,
//! exam answers, cookies, page contents, or file contents.

use url::{Host, Url};

/// A validated HTTPS origin used by the native application.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ExamOrigin {
    /// Canonical ASCII hostname (IDNA domains are represented as punycode).
    pub host: String,
    /// Effective HTTPS port. This policy currently permits only 443.
    pub port: u16,
}

/// A validated initial examination URL.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ValidatedExamUrl {
    /// URL serialized by the standards-aware URL parser.
    pub normalized_url: String,
    pub origin: ExamOrigin,
}

/// Parse an initial examination URL.
///
/// Only HTTPS on the default port is accepted. User information and IP
/// address literals are rejected; domain names are canonicalized by url.
pub fn parse_initial_url(raw: &str) -> Option<ValidatedExamUrl> {
    let input = raw.trim();
    if input.is_empty() || input.chars().any(char::is_whitespace) || input.contains('\\') {
        return None;
    }

    let authority = raw_authority(input)?;
    if authority.contains('%') {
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

/// Validate a hostname-only allowlist entry.
///
/// Schemes, paths, ports, credentials, wildcards, IP literals, query strings,
/// fragments, and trailing-dot aliases are not accepted.
pub fn parse_allowed_host(raw: &str) -> Option<String> {
    let candidate = raw.trim();
    if candidate.is_empty()
        || candidate.chars().any(char::is_whitespace)
        || candidate.ends_with('.')
        || candidate.contains('%')
        || candidate
            .chars()
            .any(|ch| matches!(ch, '/' | ':' | '@' | '?' | '#' | '*' | '\\'))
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

/// Decide whether a top-level HTTPS navigation matches an exact allowed host.
///
/// Subdomains are not implicitly trusted. Allowing example.com does not
/// allow login.example.com.
pub fn allows_main_frame_navigation(raw: &str, allowed_hosts: &[String]) -> bool {
    let Some(target) = parse_initial_url(raw) else {
        return false;
    };
    allowed_hosts
        .iter()
        .any(|entry| parse_allowed_host(entry).as_deref() == Some(target.origin.host.as_str()))
}

fn validated_domain(url: &Url) -> Option<String> {
    let Host::Domain(domain) = url.host()? else {
        return None;
    };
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
    Some(domain.to_ascii_lowercase())
}

fn raw_authority(raw: &str) -> Option<&str> {
    let (_, after_scheme) = raw.split_once("://")?;
    after_scheme.split(['/', '?', '#']).next()
}

fn has_userinfo(raw: &str) -> bool {
    raw_authority(raw).is_some_and(|authority| authority.contains('@'))
}

#[cfg(test)]
mod tests {
    use super::*;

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
        assert_eq!(parsed.origin.port, 443);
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
            "[::1]",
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
        let kotlin_idna2003_host = vec!["fass.de".to_string()];
        let whatwg_host = vec!["xn--fa-hia.de".to_string()];

        assert!(!allows_main_frame_navigation(
            "https://faß.de/",
            &kotlin_idna2003_host
        ));
        assert!(allows_main_frame_navigation(
            "https://faß.de/",
            &whatwg_host
        ));
    }

    #[test]
    fn exact_host_matching_does_not_trust_subdomains() {
        let allowed = vec!["example.com".to_string()];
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
            "https://[::1]/",
            "https://-bad.example/",
            "https://bad-.example/",
            "https://bad..example/",
        ] {
            assert!(parse_initial_url(input).is_none(), "accepted: {input}");
        }
    }
}

#[cfg(target_os = "android")]
mod android_jni {
    use super::allows_main_frame_navigation;
    use jni::{
        errors::ThrowRuntimeExAndDefault,
        objects::{JClass, JObjectArray, JString},
        sys::{jboolean, JNI_FALSE, JNI_TRUE},
        EnvUnowned,
    };

    /// JNI adapter for the Java NativeExamUrlPolicy class.
    ///
    /// The boundary accepts only one URL and a list of host strings. It does
    /// not expose page content, credentials, cookies, or exam data.
    #[no_mangle]
    pub extern "system" fn Java_org_exambrodx_security_NativeExamUrlPolicy_allowsMainFrameNavigation<
        'local,
    >(
        mut unowned_env: EnvUnowned<'local>,
        _class: JClass<'local>,
        raw_url: JString<'local>,
        allowed_hosts: JObjectArray<'local, JString<'local>>,
    ) -> jboolean {
        let outcome = unowned_env.with_env(|env| -> jni::errors::Result<_> {
            let raw_url = raw_url.try_to_string(env)?;
            let count = allowed_hosts.len(env)?;
            let mut entries = Vec::with_capacity(count as usize);
            for index in 0..count {
                let host = allowed_hosts.get_element(env, index)?;
                entries.push(host.try_to_string(env)?);
            }

            Ok(if allows_main_frame_navigation(&raw_url, &entries) {
                JNI_TRUE
            } else {
                JNI_FALSE
            })
        });

        outcome.resolve::<ThrowRuntimeExAndDefault>()
    }
}
