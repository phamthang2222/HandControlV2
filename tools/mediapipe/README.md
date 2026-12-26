# Hand models

Both are Google's MediaPipe hand models, under the Apache License 2.0.

- `hand_landmarker.task` is the bundle that Google offers for download. Effect Control reads gestures with it.
- `hand_landmarker_lite.task` is made by `lite_bundle.py` from the lite variants of the same two models. Hand
  Tracking and Reverse Effects follow the fingertips with it.

Measured on a computer with two hands in view: 20 ms for the first, 11 ms for the second. The fingertips
differ by about 0.5% of the picture's width. The lite one takes some fists for a raised finger, so do not use
it for gestures.

The models inside a bundle must start at a multiple of 4 bytes. Otherwise they fail to load on 32-bit phones
only, such as the vivo V2120, with "The supplied buffer is not 4-bytes aligned". `HandModelsTest` checks it.
