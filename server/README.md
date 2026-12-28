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
