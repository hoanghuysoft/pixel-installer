package com.techfox.pixelinstaller.presentation.install

import android.content.Context
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

data class DeviceUserProfile(
    val id: Int,
    val displayName: String,
    val isOwner: Boolean,
    val isWorkProfile: Boolean,
    val isCurrent: Boolean = false,
    val isSecureFolder: Boolean = false,
)

fun isKnoxOrSecureFolder(userId: Int): Boolean {
    return userId > 0 && try {
        val clazz = Class.forName("com.samsung.android.knox.SemPersonaManager")
        val isSecure = clazz.getMethod("isSecureFolderId", Int::class.javaPrimitiveType).invoke(null, userId) as? Boolean ?: false
        val isKnox = clazz.getMethod("isKnoxId", Int::class.javaPrimitiveType).invoke(null, userId) as? Boolean ?: false
        isSecure || isKnox
    } catch (_: Throwable) {
        userId in 150..160
    }
}

@Composable
fun rememberDeviceUserProfiles(): List<DeviceUserProfile> {
    val context = LocalContext.current
    val ownId = remember { getUserId(Process.myUserHandle()) }
    return remember(context) { getUsersFromUserManager(context, ownId) }
}

fun loadDeviceUserProfiles(context: Context): List<DeviceUserProfile> {
    val ownId = getUserId(Process.myUserHandle())
    return getUsersFromUserManager(context, ownId)
}

private fun getUsersFromUserManager(context: Context, ownId: Int): List<DeviceUserProfile> {
    val um = context.getSystemService(Context.USER_SERVICE) as? UserManager ?: return emptyList()
    val ownHandle = Process.myUserHandle()
    val ownName = try {
        um.userName.takeIf { it.isNotBlank() }
    } catch (_: SecurityException) {
        null
    } catch (_: Exception) {
        null
    }
    val handles: List<UserHandle> = runCatching { um.userProfiles }.getOrElse { listOf(ownHandle) }
    return handles.map { handle ->
        val id = getUserId(handle)
        val isOwner = id == ownId
        val isCurrent = id == ownId
        val isSecureFolder = isKnoxOrSecureFolder(id)
        val name = if (isCurrent) {
            ownName ?: "Owner"
        } else if (isSecureFolder) {
            "Secure Folder"
        } else {
            "Work profile ($id)"
        }
        DeviceUserProfile(
            id = id,
            displayName = name,
            isOwner = isOwner,
            isWorkProfile = !isOwner,
            isCurrent = isCurrent,
            isSecureFolder = isSecureFolder,
        )
    }
}

private fun getUserId(handle: UserHandle): Int {
    return try {
        val method = UserHandle::class.java.getDeclaredMethod("getIdentifier")
        method.invoke(handle) as Int
    } catch (e: Exception) {
        val str = handle.toString()
        val start = str.indexOf('{')
        val end = str.indexOf('}')
        if (start != -1 && end > start) {
            str.substring(start + 1, end).toIntOrNull() ?: 0
        } else {
            0
        }
    }
}
