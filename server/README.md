# Effects on the server

The app has no pictures, models or scene shaders of its own. It asks `<effectServer>api/app93/effects` for the
list and downloads the files that the list names. Set `effectServer` in `gradle.properties`.

- `effects` is a copy of the files on the server, in the same folders.
- `effects.json` is a copy of what the server answers. The tests and `tools/scenes/preview.js` read it.

To change a file, upload it to a new folder, such as `v2`, and update `path`, `size_bytes` and `sha256` of its
row in the table. The app compares the last two and refuses a file that does not match. `sha256sum <file>`
prints the hash.

A new scene of Hand Tracking or Reverse Effects needs a row in both tables and its files. A new effect of
Effect Control also needs its motion in the app: an entry in `Effect` whose name in lower case is the `code`.

Keep this folder in step with the server, or `ServerFilesTest` checks the wrong files.

# Finger characters on the server

Finger Character asks `<effectServer>api/app93/characters` for its characters and its ready-made sets.
`characters.json` is a copy of what the server answers, with other addresses, for the tests. The pictures
themselves are only on the server.

- A character has a small still picture for the lists, an animated GIF for the camera, and the `color` of the
  trail behind the finger as `#RRGGBB`.
- A set has a picture and one character for each finger. The app names it after its category and its place
  there: `Cartoon 1`, `Cartoon 2`.

The app keeps every GIF by its address. To change one, upload it under a new name and update its row, or
phones that have the old one keep showing it.
