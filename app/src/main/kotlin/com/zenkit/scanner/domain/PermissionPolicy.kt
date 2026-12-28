package com.zenkit.scanner.domain

/** 权限策略：扫码只需要相机权限；相册选图走系统照片选择器，不申请存储权限。 */
object PermissionPolicy {

    const val CAMERA = "android.permission.CAMERA"

    fun requested(): List<String> = listOf(CAMERA)

    fun hasCameraAccess(granted: Set<String>): Boolean = CAMERA in granted
}
