package com.tutupai.newnana.testing

import android.util.AtomicFile
import android.util.Log
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/**
 * API33 AtomicFile relies on Android/POSIX rename replacing an existing destination atomically.
 * Windows File.renameTo cannot do that. This test-only primitive supplies the same filesystem
 * contract without replacing startWrite/finishWrite/failWrite or faking data. Failed renames remain
 * logged just as in API33; the production store's unchanged commit verification must reject them.
 */
@Implements(value = AtomicFile::class, minSdk = 33, maxSdk = 33)
class AndroidAtomicFileRenameShadow {
    companion object {
        @JvmStatic
        @Implementation
        fun rename(
            source: File,
            target: File,
        ) {
            try {
                // Check the exact adjacent AtomicFile paths before any move/delete; never recurse.
                val from = source.canonicalFile
                val to = target.canonicalFile
                if (from.parentFile != to.parentFile ||
                    (from.name != "${to.name}.new" && from.name != "${to.name}.bak")
                ) {
                    throw IOException("Refuse non-AtomicFile rename: $from -> $to")
                }
                if (to.isDirectory && !to.delete()) {
                    Log.e("AtomicFile", "Failed to delete directory target $to")
                }
                Files.move(from.toPath(), to.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (error: IOException) {
                // The real API33 helper logs rename failures; the store must verify the commit.
                Log.e("AtomicFile", "Failed to rename $source to $target", error)
            }
        }
    }
}
