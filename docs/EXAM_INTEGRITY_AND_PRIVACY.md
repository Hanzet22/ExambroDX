# ExambroDX — Exam Integrity, Privacy and Proportionate Controls

**Status:** Design baseline for the standalone Android client  
**Research reviewed:** 2026-12-02  
**Scope:** Local browser behavior and exam-environment controls; not an assessment platform or remote-proctoring service.

## Executive decision

ExambroDX should remain a privacy-minimizing exam browser, not become a remote-proctoring or surveillance product. Device focus, screen-capture protection, and Android Lock Task Mode are limited technical signals or deterrents. They do not prove academic misconduct and cannot guarantee exam integrity on a student-controlled device.

The strongest product direction is transparent, proportionate browser controls, secure server-side exam design by the assessment provider, accessibility and recovery paths, and no hidden monitoring.

## Evidence synthesis

### 1. Page focus is not proof of cheating

PageFocus measured whether a browser page lost and regained focus. The method cannot determine what happened outside the page, why a user switched away, or whether another device was used. Its studies reported strong agreement with their comparison measures, but the samples and browser versions were desktop-oriented; Android WebView was not validated. The paper's suggested three-second filter is a study-specific heuristic, not an Android accuracy guarantee. [Die16]

**Product decision:** Do not treat app backgrounding, page blur, interruptions, notification shade, or returning to the app as proof of cheating. ExambroDX does not currently collect a focus-loss event log. If a future feature ever exposes a focus signal, it must be clearly disclosed, minimally scoped, local-only by default, reviewable, and never trigger automatic exam invalidation or punishment.

### 2. BYOD lockdown is not a security boundary

A reverse-engineering study of four commercial exam suites found weaknesses in several device restrictions, process controls, clipboard controls, and network restrictions. The study is not a universal evaluation of all products, but it demonstrates why a client app running on a user-controlled device cannot promise undefeatable lockdown. [Daw16, Bur22]

**Product decision:** Android screen pinning, managed Lock Task Mode, and `FLAG_SECURE` must be described as platform controls with limitations. Managed Lock Task Mode depends on authorized device-owner / DPC provisioning. ExambroDX must not attempt to bypass device policy, hide system controls, or claim anti-cheat guarantees.

### 3. Monitoring effectiveness is uncertain and context-dependent

A systematic review of 19 studies and 4,672 participants found substantial methodological heterogeneity and non-representative sampling. Only two studies directly examined monitoring, and the reviewers could not draw definitive conclusions about its general causal effect on cheating. [New23]

**Product decision:** Do not add surveillance merely because it is technically possible. Assessment design, transparent rules, and proportionate controls should take priority. Any future integrity feature needs a defined threat model, measurable false-positive behavior, and an accessible appeal or recovery path.

### 4. Privacy and accessibility harms are real product risks

A scoping review covering 21 studies and 18,742 participants described recurring student concerns around privacy, surveillance, unequal access to suitable devices and exam spaces, anxiety, fairness, and technical failures. Experiences varied; some students valued flexibility and convenience. [Mar24]

A security and fairness analysis of four remote-proctoring suites documented privileged monitoring and privacy exposure, as well as limitations and unequal error patterns in facial-recognition checks. Its results apply to the products and configurations studied, not every exam application. [Bur22]

**Product decision:** ExambroDX must not introduce face recognition, biometric identity scoring, continuous audio/video recording, keystroke biometrics, covert screen recording, or continuous behavioral profiling. Keep the app's permissions narrow, explain user-facing controls, and preserve accessible alternatives and a documented exit/recovery path.

## Implementation rules

1. **No surveillance backend:** no ExambroDX accounts, remote proctoring server, telemetry, or upload of exam content.
2. **No sensitive behavioral collection:** no hidden focus log, keystroke profile, screen recording, microphone/camera stream, or biometric identifier.
3. **No automatic misconduct verdict:** no answer deletion, exam submission, lock escalation, or accusation based on one device signal.
4. **Honest control labels:** describe screen pinning as user-controlled, Lock Task Mode as administrator-configured, and screenshot blocking as best-effort.
5. **Provider-side responsibility:** exam origin, authentication, session integrity, and authorization must be enforced by the external exam provider. Client-side WebView URL checks are defense in depth, not a complete network firewall.
6. **Accessible recovery:** provide a clear exit, cancellation, interruption recovery, and technical-failure path. Test TalkBack, Switch Access, large text, keyboard navigation, rotation, and low-end Android hardware.
7. **Data minimization:** save only the state required for recovery. WebView page-state serialization remains off by default because it may include form inputs; users must explicitly opt in after a clear warning.
8. **User-mediated attachments:** only open picker modes are supported. Users select each file; app-side URI grants are checked. The external exam page may upload the selected file to its own server, which is governed by that site's privacy policy.

## Limitations and validation still required

- The cited studies do not validate ExambroDX, Android WebView, or the exact Android device matrix.
- No physical-device accessibility or security assessment is claimed.
- Screen pinning, Lock Task Mode, and `FLAG_SECURE` cannot prevent all forms of external capture or device-level circumvention.
- The URL allowlist does not constrain every subresource, POST flow, or redirect hop. Do not enable downloads until a redirect-aware policy exists.
- File-picker behavior must be checked on physical devices with representative exam pages and content providers. Keep broad file/content access disabled unless an explicitly tested compatibility need justifies a narrowly designed change.

## Scholarly references

- [Die16] Birk Diedenhofen and Jochen Musch, “PageFocus: Using paradata to detect and prevent cheating on online achievement tests,” *Behavior Research Methods* (2017). https://doi.org/10.3758/s13428-016-0800-7
- [Daw16] Philip Dawson, “Five ways to hack and cheat with bring-your-own-device electronic examinations,” *British Journal of Educational Technology* (2016). https://doi.org/10.1111/BJET.12246
- [Bur22] Ben Burgess et al., “Watching the watchers: bias and vulnerability in remote proctoring software,” USENIX Security Symposium (2022). https://doi.org/10.48550/arXiv.2205.03009
- [New23] Philip Newton and Keioni Essex, “How Common is Cheating in Online Exams and did it Increase During the COVID-19 Pandemic? A Systematic Review,” *Journal of Academic Ethics* (2023). https://doi.org/10.1007/s10805-023-09485-5
- [Mar24] E. Marano et al., “What is the student experience of remote proctoring? A pragmatic scoping review,” *Higher Education Quarterly* (2024). https://doi.org/10.1111/hequ.12506
