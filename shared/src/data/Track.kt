package com.tutupai.newnana.data

enum class TrackSource { Bundled, Imported }

/**
 * [path] 为播放源标识：内置音频是音频桶根目录（R2）下的相对路径，
 * 导入音频是 [IMPORTED_PATH_PREFIX] 加上存储引用（Android 为文件绝对路径）。
 */
data class Track(
    val name: String,
    val path: String,
    val source: TrackSource = TrackSource.Bundled,
)

data class Category(
    val id: String,
    val title: String,
    val tracks: List<Track>,
)

const val IMPORTED_PATH_PREFIX = "imported:"

fun importedTrackPath(storedRef: String): String = IMPORTED_PATH_PREFIX + storedRef

fun Track.isImported(): Boolean = path.startsWith(IMPORTED_PATH_PREFIX)

fun importedStoredRef(path: String): String = if (path.startsWith(IMPORTED_PATH_PREFIX)) path.removePrefix(IMPORTED_PATH_PREFIX) else ""

fun ImportedTrack.toPlayableTrack(): Track =
    Track(
        name = title.ifBlank { fileName.substringBeforeLast('.') },
        path = importedTrackPath(storedRef),
        source = TrackSource.Imported,
    )
