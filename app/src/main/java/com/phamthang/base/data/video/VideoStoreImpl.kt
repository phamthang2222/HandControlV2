package com.phamthang.base.data.video

import android.content.Context
import com.phamthang.base.domain.video.VideoStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

class VideoStoreImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : VideoStore {

    override fun newVideoFile(): Result<File> = newFile("mp4")

    override fun newPhotoFile(): Result<File> = newFile("jpg")

    private fun newFile(extension: String): Result<File> = runCatching {
        val folder = File(context.cacheDir, FOLDER)
        // Whatever is left there was not saved.
        folder.listFiles()?.forEach(File::delete)
        check(folder.isDirectory || folder.mkdirs()) { "Cannot create $folder" }
        File(folder, "effect_${System.currentTimeMillis()}.$extension")
    }

    private companion object {
        const val FOLDER = "captures"
    }
}
