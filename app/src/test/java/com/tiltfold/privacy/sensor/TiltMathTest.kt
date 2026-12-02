package com.tiltfold.privacy.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TiltMathTest {

    private val upright: Quaternion = Quaternion.fromAxisAngle(1f, 0f, 0f, 90f)

    @Test
    fun flatPhoneIsNotAUsableCalibration() {
        assertFalse(TiltMath.isUsableCalibration(Quaternion.IDENTITY))
    }

    @Test
    fun uprightPhoneIsAUsableCalibration() {
        assertTrue(TiltMath.isUsableCalibration(upright))
    }

    @Test
    fun matchingOrientationGivesZeroTilt() {
        assertEquals(0f, TiltMath.horizontalTiltDegrees(upright, upright), 0.01f)
    }

    @Test
    fun rotatingRightProducesPositiveTilt() {
        val rotated = Quaternion.fromAxisAngle(0f, 0f, 1f, 30f) * upright
        assertEquals(30f, TiltMath.horizontalTiltDegrees(upright, rotated), 0.2f)
    }

    @Test
    fun rotatingLeftProducesNegativeTilt() {
        val rotated = Quaternion.fromAxisAngle(0f, 0f, 1f, -25f) * upright
        assertEquals(-25f, TiltMath.horizontalTiltDegrees(upright, rotated), 0.2f)
    }

    @Test
    fun flatMeasurementIsIgnored() {
        assertEquals(0f, TiltMath.horizontalTiltDegrees(upright, Quaternion.IDENTITY), 0.01f)
    }

    @Test
    fun slerpHalfwayIsHalfTheRotation() {
        val target = Quaternion.fromAxisAngle(0f, 0f, 1f, 40f) * upright
        val halfway = Quaternion.slerp(upright, target, 0.5f)
        assertEquals(20f, TiltMath.horizontalTiltDegrees(upright, halfway), 0.4f)
    }

    @Test
    fun slerpEndpointsArePreserved() {
        val target = Quaternion.fromAxisAngle(0f, 0f, 1f, 40f) * upright
        assertEquals(
            0f,
            TiltMath.horizontalTiltDegrees(upright, Quaternion.slerp(upright, target, 0f)),
            0.2f,
        )
        assertEquals(
            40f,
            TiltMath.horizontalTiltDegrees(upright, Quaternion.slerp(upright, target, 1f)),
            0.2f,
        )
    }

    @Test
    fun rotationVectorUsesXyzWOrder() {
        val parsed = Quaternion.fromRotationVector(floatArrayOf(0f, 0f, 0f, 1f))
        assertEquals(1f, parsed?.w ?: 0f, 0.0001f)
        assertEquals(0f, parsed?.x ?: 1f, 0.0001f)
    }
}
