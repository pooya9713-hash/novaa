# Architecture

```
User voice → VoiceEngine (SpeechRecognizer) → NovaBrain
   → custom commands (Room) → IntentParser (offline) → AIEngine (optional, online)
   → CommandValidator → confirmation (SMS / call) → PhoneActions → TTS reply
```
- `core/` RobotStateManager (face + status + mic level), NovaBrain (dialogue state machine), Action whitelist, validator
- `voice/` VoiceEngine (STT + TTS), WakeWordEngine (replaceable detector)
- `ai/` AIEngine: OpenAI-compatible API; the model only returns JSON that is mapped to the whitelist — it never runs code
- `phone/` IntentParser, PhoneActions (SmsManager, Intents, ContactsContract)
- `data/` DataStore settings, Room (custom commands + history), Keystore-encrypted API key
- `robot/` RobotSimulator, RobotProtocol, RobotLink (WebSocket, off by default)
- `service/` ListeningService (microphone foreground service + persistent notification + Stop action)
- `ui/` Compose screens: Home (full-screen Canvas face), Settings, Phone Assistant (permissions, contacts, history, commands, robot simulator)
