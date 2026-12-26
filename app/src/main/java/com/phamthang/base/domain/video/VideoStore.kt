package com.phamthang.base.domain.video

import java.io.File

/** Hands out files for new captures. They are temporary until they are saved in the collection. */
interface VideoStore {

    /** A new, not yet existing file for the next recording. */
    fun newVideoFile(): Result<File>

    /** A new, not yet existing file for the next photo. */
    fun newPhotoFile(): Result<File>
}
