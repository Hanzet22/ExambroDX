# ExambroDX Terms of Use

**Status:** Development draft  
**Product:** ExambroDX Android exam browser

## 1. Purpose

ExambroDX is a standalone Android browser application intended to open web-based examination pages in a focused native Android interface. It is not an exam provider, learning-management system, school identity provider, or proctoring service.

## 2. External examination websites

The examination website is operated by a third party. Its accounts, exam rules, content, submissions, scoring, availability, privacy terms, and support are controlled by that operator.

Users must follow the instructions and rules provided by their school, examination organizer, and the external examination website. Only open websites that the user is authorized to access.

## 3. Security and device limitations

ExambroDX uses HTTPS-first navigation, an exact-host allowlist, Android WebView Safe Browsing, and native permission boundaries. These controls reduce certain risks but do not make a device tamper-proof or guarantee that every external exam website is secure. Android WebView has documented navigation-callback limitations (including POST and redirect behavior), so ExambroDX's exact-host checks are defense in depth rather than a complete network firewall. The external exam provider must enforce origin, authentication, and session integrity server-side.

Fullscreen is a presentation feature. Screen pinning is user-controlled. Stronger managed Lock Task Mode requires authorized Android device-owner provisioning. ExambroDX does not claim that an ordinary app can universally prevent a user from leaving a personal device.

Camera and microphone access are denied by default. Downloads remain disabled until redirect-aware validation can be enforced.

## 4. Availability and compatibility

Behavior depends on Android version, device configuration, the installed Android System WebView provider, network conditions, and the external examination website. ExambroDX does not guarantee compatibility with every examination platform or uninterrupted service.

## 5. Open-source license

The ExambroDX source code is distributed under GNU Affero General Public License version 3 only (AGPL-3.0-only). Third-party dependencies retain their own licenses and notices. The applicable source license governs use, modification, and redistribution of the code.

## 6. Responsible use

Do not use ExambroDX to bypass examination rules, access systems without authorization, or interfere with third-party websites. Do not misrepresent fullscreen, screen pinning, or other presentation controls as guaranteed anti-cheat enforcement.

## 7. Development status

ExambroDX is under active development. Features, limitations, and this document may change before a public release. This draft should receive appropriate legal and product review before release.
