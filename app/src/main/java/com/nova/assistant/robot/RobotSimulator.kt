package com.nova.assistant.robot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class RobotState(
    val leftWheel: Float = 0f, val rightWheel: Float = 0f, val speed: Float = 0.5f,
    val pan: Float = 0f, val tilt: Float = 0f,
    val arm: List<Float> = listOf(0f, 0f, 0f, 0f), val gripper: Float = 0f,
    val battery: Float = 100f, val distanceCm: Float = 120f, val tempC: Float = 31f,
    val x: Float = 0f, val y: Float = 0f, val heading: Float = 0f,
)

/** Internal robot simulator: 4-wheel drive, PAN/TILT head, 4-DOF arm, gripper, battery and sensors. */
class RobotSimulator {
    val state = MutableStateFlow(RobotState())
    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch {
            var t = 0f
            while (isActive) {
                delay(500); t += 0.5f
                state.update { s ->
                    val dead = s.battery <= 0f
                    val l = if (dead) 0f else s.leftWheel
                    val r = if (dead) 0f else s.rightWheel
                    val moving = abs(l) + abs(r) > 0f
                    val v = (l + r) / 2f * s.speed * 0.5f
                    val hd = s.heading + (r - l) * s.speed * 20f
                    val rad = Math.toRadians(hd.toDouble())
                    s.copy(
                        leftWheel = l, rightWheel = r,
                        battery = (s.battery - if (moving) 0.08f else 0.01f).coerceAtLeast(0f),
                        distanceCm = (80f + 60f * sin(t / 3f)).coerceIn(5f, 200f),
                        tempC = 31f + (100f - s.battery) * 0.02f + if (moving) 1.5f else 0f,
                        x = s.x + v * cos(rad).toFloat(), y = s.y + v * sin(rad).toFloat(), heading = hd % 360f,
                    )
                }
            }
        }
    }

    fun drive(l: Float, r: Float) = state.update { it.copy(leftWheel = l.coerceIn(-1f, 1f), rightWheel = r.coerceIn(-1f, 1f)) }
    fun forward() = drive(1f, 1f)
    fun backward() = drive(-1f, -1f)
    fun turnLeft() = drive(-1f, 1f)
    fun turnRight() = drive(1f, -1f)
    fun stop() = drive(0f, 0f)
    fun setSpeed(v: Float) = state.update { it.copy(speed = v.coerceIn(0f, 1f)) }
    fun setHead(pan: Float, tilt: Float) = state.update { it.copy(pan = pan.coerceIn(-90f, 90f), tilt = tilt.coerceIn(-45f, 45f)) }
    fun setJoint(i: Int, deg: Float) = state.update { s ->
        if (i !in s.arm.indices) s else s.copy(arm = s.arm.toMutableList().also { it[i] = deg.coerceIn(-90f, 90f) })
    }
    fun setGripper(v: Float) = state.update { it.copy(gripper = v.coerceIn(0f, 1f)) }
    fun recharge() = state.update { it.copy(battery = 100f) }
}
