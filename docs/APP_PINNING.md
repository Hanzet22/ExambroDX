# Android App Pinning

ExambroDX exposes a user-invoked request to Android screen pinning.

## Behavior
- The user taps **Pin app** from the native browser controls.
- ExambroDX calls Activity.startLockTask().
- On a normally configured device, Android presents or enters user-controlled screen pinning. The user can leave using the OS's pinning exit gesture or confirmation.
- If a device-owner Device Policy Controller (DPC) has allowlisted ExambroDX, the same API can enter managed Lock Task Mode under that administrator's policy.
- A normal app cannot grant itself device-owner status, silently enable managed Lock Task Mode, or promise an undefeatable kiosk.

## User and administrator control
Screen pinning is not the same as enterprise kiosk provisioning. Schools that require managed dedicated-device behavior must provision the device through an authorized DPC and publish a recovery/support process. ExambroDX does not hide Android's exit affordances or interfere with system navigation beyond the OS-supported pinning API.

## Validation
1. Tap Pin app on an unmanaged Android device and follow the system UI.
2. Confirm the user can exit screen pinning with the device's configured OS gesture.
3. On a managed test device, verify DPC allowlisting and policy with the administrator.
4. Verify that returning to ExambroDX does not silently restart pinning.
