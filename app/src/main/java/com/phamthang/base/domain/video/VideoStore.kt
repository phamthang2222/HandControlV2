package com.phamthang.base.domain.video

import java.io.File

interface VideoStore {
    /** A new, not yet existing file for the next recording. */
    fun newVideoFile(): Result<File>
}
