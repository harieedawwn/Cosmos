package tech.idct.clipra.core.testing

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView

/**
 * Lets this folder take new files or not, as on a full phone, and says whether that worked.
 * Windows has no read-only folders, only access lists, so there the list refuses them.
 */
fun File.takeWrites(allowed: Boolean): Boolean {
    if (!exists()) return false
    val view = Files.getFileAttributeView(toPath(), AclFileAttributeView::class.java)
        ?: return setWritable(allowed)
    val user = toPath().fileSystem.userPrincipalLookupService
        .lookupPrincipalByName(System.getProperty("user.name"))
    val refuse = AclEntry.newBuilder()
        .setType(AclEntryType.DENY)
        .setPrincipal(user)
        .setPermissions(AclEntryPermission.ADD_FILE, AclEntryPermission.ADD_SUBDIRECTORY)
        .build()
    val others = view.acl.filter { it.type() != AclEntryType.DENY }
    view.acl = if (allowed) others else listOf(refuse) + others
    return true
}
