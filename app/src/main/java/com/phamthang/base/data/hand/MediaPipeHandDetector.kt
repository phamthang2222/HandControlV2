package com.phamthang.base.data.hand

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.phamthang.base.domain.character.Hand
import com.phamthang.base.domain.hand.HandDetector
import com.phamthang.base.domain.hand.HandObservation
import com.phamthang.base.domain.hand.HandPoint
import com.phamthang.base.domain.hand.HandSearch
import com.phamthang.base.domain.hand.UprightImage
import com.phamthang.base.domain.hand.Vec3
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class MediaPipeHandDetector @Inject constructor(
    @param:ApplicationContext private val context: Context
) : HandDetector {

    /** Follows one hand. Takes about half as long as [pairLandmarker] while there is only one. */
    private var singleLandmarker: HandLandmarker? = null
    private var pairLandmarker: HandLandmarker? = null
    private var fingertipLandmarker: HandLandmarker? = null
    private val secondHand = SecondHandSearch()
    private var bitmap: Bitmap? = null
    private var lastTimeMillis = 0L

    override fun load(search: HandSearch): Result<Unit> = runCatching {
        when (search) {
            HandSearch.GESTURES -> {
                loadSingle()
                loadPair()
            }
            HandSearch.FINGERTIPS -> loadFingertips()
        }
    }

    override fun detect(
        image: UprightImage,
        timeMillis: Long,
        search: HandSearch
    ): Result<List<HandObservation>> = runCatching {
        val landmarker = when (search) {
            HandSearch.GESTURES -> if (secondHand.isDue(timeMillis)) loadPair() else loadSingle()
            HandSearch.FINGERTIPS -> loadFingertips()
        }
        val bitmap = bitmap?.takeIf { it.width == image.width && it.height == image.height }
            ?: createBitmap(image.width, image.height).also { bitmap = it }
        bitmap.setPixels(image.pixels, 0, image.width, 0, 0, image.width, image.height)
        // MediaPipe fails unless the time of every frame is later than the one before.
        lastTimeMillis = maxOf(timeMillis, lastTimeMillis + 1)
        landmarker.detectForVideo(BitmapImageBuilder(bitmap).build(), lastTimeMillis).hands()
            .also { secondHand.onResult(it.size, timeMillis) }
    }

    private fun loadSingle(): HandLandmarker = singleLandmarker
        ?: createLandmarker(MODEL_PATH, hands = 1, MIN_CONFIDENCE).also { singleLandmarker = it }

    private fun loadPair(): HandLandmarker = pairLandmarker
        ?: createLandmarker(MODEL_PATH, hands = 2, MIN_CONFIDENCE).also { pairLandmarker = it }

    private fun loadFingertips(): HandLandmarker = fingertipLandmarker
        ?: createLandmarker(LITE_MODEL_PATH, hands = 2, LITE_MIN_FOLLOW_CONFIDENCE).also { fingertipLandmarker = it }

    override fun close() {
        singleLandmarker?.close()
        singleLandmarker = null
        pairLandmarker?.close()
        pairLandmarker = null
        fingertipLandmarker?.close()
        fingertipLandmarker = null
        bitmap = null
    }

    /**
     * Slow, because it loads the model.
     *
     * @param minFollowConfidence below this, a hand counts as lost and is searched for again
     */
    private fun createLandmarker(
        modelPath: String,
        hands: Int,
        minFollowConfidence: Float
    ): HandLandmarker = HandLandmarker.createFromOptions(
        context,
        HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(modelPath).build())
            .setRunningMode(RunningMode.VIDEO)
            // While fewer hands than this are in view, it searches the whole image on every frame.
            .setNumHands(hands)
            .setMinHandDetectionConfidence(MIN_CONFIDENCE)
            .setMinHandPresenceConfidence(minFollowConfidence)
            .setMinTrackingConfidence(minFollowConfidence)
            .build()
    )

    // Not worldLandmarks(): with one side of the hand towards the camera, they come out so distorted
    // that an open hand looks closed.
    private fun HandLandmarkerResult.hands(): List<HandObservation> = landmarks()
        .zip(handedness())
        .filter { (points, _) -> points.size >= HandPoint.COUNT }
        .map { (points, sides) ->
            HandObservation(
                points = points.map { Vec3(it.x(), it.y(), it.z()) },
                looksLike = when (sides.firstOrNull()?.categoryName()) {
                    "Left" -> Hand.LEFT
                    "Right" -> Hand.RIGHT
                    else -> null
                }
            )
        }

    private companion object {
        const val MODEL_PATH = "mediapipe/hand_landmarker.task"
        const val MIN_CONFIDENCE = 0.5f

        /**
         * Twice as fast with two hands, and nearly as exact at the fingertips. But it takes some fists
         * for a raised finger, so it is no good for gestures. See tools/mediapipe.
         */
        const val LITE_MODEL_PATH = "mediapipe/hand_landmarker_lite.task"

        /** The lite model is less sure of itself. With more than this, it often drops one hand. */
        const val LITE_MIN_FOLLOW_CONFIDENCE = 0.3f
    }
}
