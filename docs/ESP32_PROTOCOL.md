# NOVA ⇄ ESP32 WebSocket protocol (v1)

Transport: WebSocket (`ws://<robot-ip>:81`), one JSON object per text frame. Field `v` = protocol version.

## Phone → Robot
| type | fields | notes |
|---|---|---|
| `drive` | `left`, `right` (-1..1), `speed` (0..1) | 4-wheel differential drive |
| `head` | `pan` (-90..90), `tilt` (-45..45) | degrees |
| `arm` | `joints` [4 × -90..90] | 4-DOF arm, degrees |
| `gripper` | `value` (0..1) | 0 open, 1 closed |
| `ping` | – | robot answers with telemetry |

## Robot → Phone
`{"v":1,"type":"telemetry","battery":87.5,"distance_cm":42}` — send every ~500 ms.

Safety recommendation for firmware: stop wheels if no frame is received for 1 s.
Implementation: `robot/RobotProtocol.kt` (encoding, unit-tested), `robot/RobotLink.kt` (OkHttp WebSocket, disabled by default).
