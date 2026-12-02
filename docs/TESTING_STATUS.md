# Honest testing status

NOT verified in the environment that generated this project (no Android SDK, no network, no device):
- Gradle build / APK generation — still never executed here (no Gradle, no Android SDK, no network). The workflow was updated, the sources were reviewed by hand, but the first real build happens in GitHub Actions; if it fails, send the first `e:` / `error:` / `What went wrong` lines of the log.
- Face animations on a device, Persian speech recognition, Persian TTS voice availability, wake word accuracy.
- Foreground service behaviour with screen off / locked phone, battery usage.
- Direct SMS sending, calls, alarms, opening apps from the background.
- WebSocket link to a real ESP32.

Checked offline: Kotlin/Gradle bracket balance, XML validity, workflow YAML validity, and the expected results of IntentParserTest were re-computed with an equivalent Python port (all matched).
Covered by JUnit tests (written, not yet executed by Gradle): intent parsing, validator, wake-phrase fuzzy match, text normalisation,
robot protocol encode/decode, simulator limits.
