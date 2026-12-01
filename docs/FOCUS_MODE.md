# Focus mode and Android task pinning

ExambroDX provides two distinct presentation/focus controls:

## Fullscreen presentation

Fullscreen hides Android system bars using the documented window-insets API. Users can reveal system bars with the system edge gesture. Web pages can also request HTML fullscreen content; ExambroDX displays that custom view over the browser controls and lets the Android Back action exit it. The prior native fullscreen state is restored afterward. Fullscreen is a presentation setting, not an anti-cheat boundary.

## Screen pinning / Lock Task

The native **Focus mode** action checks whether the device administrator has allowlisted ExambroDX through Android's `isLockTaskPermitted()` API before calling `startLockTask()`. It distinguishes the resulting managed Lock Task Mode from ordinary screen pinning.

- On an ordinary personal device, Android may ask the user to confirm screen pinning.
- Screen pinning remains user-controlled and can be exited using Android's system controls.
- If an authorized device owner / Device Policy Controller has allowlisted ExambroDX, Android can enter managed Lock Task Mode and apply administrator-configured restrictions.
- ExambroDX does not claim that an ordinary app can universally prevent a user from leaving a personal device.
- The app provides an explicit exit action when Android reports that a task-pinning mode is active.

Do not describe either feature as undefeatable kiosk mode or as proof that exam rules cannot be bypassed. Keep an accessible exit and recovery path.
