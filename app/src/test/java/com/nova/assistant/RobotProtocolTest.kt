package com.nova.assistant

import com.nova.assistant.robot.RobotProtocol
import com.nova.assistant.robot.RobotSimulator
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RobotProtocolTest {
    @Test fun driveMessage() {
        val o = JSONObject(RobotProtocol.drive(1f, -1f, 0.5f))
        assertEquals(1, o.getInt("v")); assertEquals("drive", o.getString("type")); assertEquals(-1.0, o.getDouble("right"), 0.001)
    }
    @Test fun armMessage() { assertEquals(4, JSONObject(RobotProtocol.arm(listOf(0f, 10f, 20f, 30f))).getJSONArray("joints").length()) }
    @Test fun telemetryParsing() {
        val t = RobotProtocol.parseTelemetry("""{"v":1,"type":"telemetry","battery":87.5,"distance_cm":42}""")
        assertNotNull(t); assertEquals(87.5f, t!!.battery, 0.01f)
        assertNull(RobotProtocol.parseTelemetry("not json"))
    }
    @Test fun simulatorClampsAndDrives() {
        val s = RobotSimulator()
        s.setHead(500f, -500f); assertEquals(90f, s.state.value.pan, 0f); assertEquals(-45f, s.state.value.tilt, 0f)
        s.forward(); assertEquals(1f, s.state.value.leftWheel, 0f)
        s.stop(); assertEquals(0f, s.state.value.rightWheel, 0f)
        s.setJoint(9, 10f); assertEquals(4, s.state.value.arm.size)
    }
}
