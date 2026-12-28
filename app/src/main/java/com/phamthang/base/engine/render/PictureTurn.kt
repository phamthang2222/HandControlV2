package com.phamthang.base.engine.render

/**
 * Tells whether a frame is drawn upside down compared with the preview.
 *
 * CameraView draws photos that way, because reading the pixels back turns them over once more. It only
 * does so in the matrix of the camera image, so all that a filter adds to it has to be turned as well.
 *
 * One object is shared by the filter of the preview and its copies, which run on other threads.
 */
internal class PictureTurn {

    @Volatile
    private var isPreviewMirrored = false

    /** @param transform from the view to the camera texture, as CameraView gives it to the preview */
    fun onPreview(transform: FloatArray) {
        isPreviewMirrored = isMirrored(transform)
    }

    /** Turning a picture over changes whether it is mirrored. Rotating or cropping it does not. */
    fun isUpsideDown(transform: FloatArray): Boolean = isMirrored(transform) != isPreviewMirrored

    private fun isMirrored(transform: FloatArray): Boolean =
        transform[0] * transform[5] - transform[1] * transform[4] < 0
}

/** The same column-major 4x4 matrix for a picture whose top and bottom have changed places. */
internal fun FloatArray.turnedOver(): FloatArray = copyOf().also { turned ->
    for (row in 0 until 4) {
        turned[4 + row] = -this[4 + row]
        turned[12 + row] = this[12 + row] + this[4 + row]
    }
}
