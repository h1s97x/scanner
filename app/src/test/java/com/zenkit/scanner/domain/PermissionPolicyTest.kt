package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionPolicyTest {

    @Test
    fun cameraIsTheOnlyRequestedPermission() {
        assertEquals(listOf(PermissionPolicy.CAMERA), PermissionPolicy.requested())
    }

    @Test
    fun cameraAccessRequiresCameraGrant() {
        assertTrue(PermissionPolicy.hasCameraAccess(setOf(PermissionPolicy.CAMERA)))
        assertFalse(PermissionPolicy.hasCameraAccess(emptySet()))
        assertFalse(PermissionPolicy.hasCameraAccess(setOf("android.permission.READ_MEDIA_IMAGES")))
    }
}
