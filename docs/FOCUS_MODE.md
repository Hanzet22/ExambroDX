# Focus mode and Android task pinning

ExambroDX provides two distinct presentation/focus controls:

## Fullscreen presentation

Fullscreen hides Android system bars using the documented window-insets API. Users can reveal system bars with the system edge gesture. Web pages can also request HTML fullscreen content; ExambroDX displays that custom view over the browser controls and lets the Android Back action exit it. The prior native fullscreen state is restored afterward. Fullscreen is a presentation setting, not an anti-cheat boundary.

## Screen pinning / Lock Task

The native **Screen pinning** action explains the limits before calling Android's `startLockTask()` API.

- On an ordinary personal device, Android may ask the user to confirm screen pinning.
- Screen pinning remains user-controlled and can be exited using Android's system controls.
- A stronger managed Lock Task Mode requires an authorized device owner / Device Policy Controller to provision and allowlist the app.
- ExambroDX does not claim that an ordinary app can universally prevent a user from leaving a personal device.
- The app provides an explicit exit action when Android reports that a task-pinning mode is active.

Do not describe either feature as undefeatable kiosk mode or as proof that exam rules cannot be bypassed. Keep an accessible exit and recovery path.
