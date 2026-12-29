package com.condominiovirtual.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceHashUtilTest {

  @Test
  fun computeDeviceHash_returns64CharLowercaseHexAndIsDeterministic() {
    val hash1 = DeviceHashUtil.computeDeviceHash("abc123device", "K7M2QP")
    val hash2 = DeviceHashUtil.computeDeviceHash("abc123device", " k7m2qp ")

    assertEquals(64, hash1.length)
    assertTrue(hash1.matches(Regex("^[0-9a-f]{64}$")))
    assertEquals(hash1, hash2)
  }

  @Test
  fun computeDeviceHash_differsAcrossCodesAndDevices() {
    val base = DeviceHashUtil.computeDeviceHash("device-A", "CODE1111")
    val differentCode = DeviceHashUtil.computeDeviceHash("device-A", "CODE2222")
    val differentDevice = DeviceHashUtil.computeDeviceHash("device-B", "CODE1111")

    assertNotEquals(base, differentCode)
    assertNotEquals(base, differentDevice)
  }

  @Test
  fun isValidAndroidId_rejectsNullBlankAndKnownBadValue() {
    assertFalse(DeviceHashUtil.isValidAndroidId(null))
    assertFalse(DeviceHashUtil.isValidAndroidId(""))
    assertFalse(DeviceHashUtil.isValidAndroidId("   "))
    assertFalse(DeviceHashUtil.isValidAndroidId("9774d56d682e549c"))
    assertFalse(DeviceHashUtil.isValidAndroidId("9774D56D682E549C"))
    assertTrue(DeviceHashUtil.isValidAndroidId("a1b2c3d4e5f60718"))
  }
}
