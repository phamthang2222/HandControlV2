"""Makes hand_landmarker_lite.task from the lite hand models of MediaPipe.

Google only bundles the full models. The lite ones have the same inputs and outputs, but lack the
metadata that the hand landmarker asks for, so it is copied over from the full ones.

    pip install mediapipe==1.5.0
    python lite_bundle.py <hand_landmarker.task> <hand_landmarker_lite.task>
"""

import struct
import sys
import types
import urllib.request
import zipfile

# MediaPipe's own metadata writer needs this module, but its Python package comes without it.
version = types.SimpleNamespace(GetMinimumMetadataParserVersion=lambda metadata: "1.0.0")
for name in ("mediapipe.tasks.cc", "mediapipe.tasks.cc.metadata", "mediapipe.tasks.cc.metadata.python"):
    sys.modules[name] = types.ModuleType(name)
sys.modules["mediapipe.tasks.cc.metadata.python"]._pywrap_metadata_version = version

from mediapipe.tasks.python.metadata import metadata  # noqa: E402

ALIGNMENT = 16
ALIGNMENT_FIELD = 0xD935  # The id that Android's zipalign uses for the same purpose.
EXTRA_HEADER = struct.Struct("<HH")

LITE_MODELS = {
    "hand_detector.tflite": "https://storage.googleapis.com/mediapipe-assets/palm_detection_lite.tflite",
    "hand_landmarks_detector.tflite": "https://storage.googleapis.com/mediapipe-assets/hand_landmark_lite.tflite",
}


def with_metadata(lite: bytes, full: bytes) -> bytes:
    source = metadata.MetadataDisplayer.with_model_buffer(full)
    target = metadata.MetadataPopulator.with_model_buffer(lite)
    target.load_metadata_buffer(source.get_metadata_buffer())
    for file in source.get_packed_associated_file_list():
        target.load_associated_file_buffers({file: source.get_associated_file_buffer(file)})
    target.populate()
    return bytes(target.get_model_buffer())


def padding(offset: int) -> bytes:
    """Returns an extra field that moves the data after [offset] to the next multiple of ALIGNMENT.

    TensorFlow Lite refuses models that do not start at a multiple of 4 bytes, but only on 32-bit
    phones: everywhere else, a wrong bundle seems to work.
    """
    size = -(offset + EXTRA_HEADER.size) % ALIGNMENT
    return EXTRA_HEADER.pack(ALIGNMENT_FIELD, size) + bytes(size)


def main(full_path: str, lite_path: str) -> None:
    # MediaPipe maps the models straight from the file, so they must not be compressed.
    with zipfile.ZipFile(full_path) as full, zipfile.ZipFile(lite_path, "w", zipfile.ZIP_STORED) as bundle:
        for name, url in LITE_MODELS.items():
            with urllib.request.urlopen(url) as response:
                lite = response.read()
            entry = zipfile.ZipInfo(name, (2023, 4, 26, 0, 0, 0))
            entry.extra = padding(bundle.fp.tell() + zipfile.sizeFileHeader + len(name))
            bundle.writestr(entry, with_metadata(lite, full.read(name)))


if __name__ == "__main__":
    main(*sys.argv[1:])
