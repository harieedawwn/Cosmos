package tech.idct.clipra.core.testing

import android.net.Uri
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.File

/**
 * `Uri.fromFile` for unit tests on any computer. Android joins `file://` and the path, which on
 * Windows gives a link whose drive reads as a host and whose path is empty. Here a drive's path
 * starts with a slash, as in `file:///C:/clip.mp4`; elsewhere the link is Android's own.
 */
@Implements(Uri::class)
class HostUri {
    companion object {
        @Implementation
        @JvmStatic
        fun fromFile(file: File): Uri {
            val path = file.absolutePath.replace(File.separatorChar, '/')
            val rooted = if (path.startsWith("/")) path else "/$path"
            return Uri.parse("file://" + Uri.encode(rooted, "/:"))
        }
    }
}

/** The path in this file's link: what the engine opens an original by. Not [File.path] on Windows. */
val File.linkPath: String get() = Uri.fromFile(this).path!!
