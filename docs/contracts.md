# GameEmuAndroid contracts

The app uses Clean Architecture + MVVM with the ProjMaker layout. See [the app guide](development.md) for Koin modules,
screen packages, typed navigation and the SDK setup. [Player](gba.md) covers the native cores.

- Keep ROM access behind the domain cartridge contract. Store ordinary preferences with
  DataStore. Keep Room cache data separate from cartridge saves and encrypted credentials.
- Keep the dev, staging and production application IDs stable. Each owns its private storage.
- Import an uncompressed cartridge through the system picker. Validate the format and size before opening.
  Update the recent cartridge after the engine accepts it. Preserve `last.gba` for GBA and
  use `last.rom` for other systems. Keep saves under `files/saves` keyed by ROM hash.
- Pause on foreground or surface loss. Keep one paused session per saved player entry;
  close it once on quit or when the entry's ViewModel is cleared.
- Keep UI messages in English and Vietnamese resources. Report import, save and audio failures
  with local messages. Never show raw exceptions or include ROM contents in logs.
- Keep the native smoke test and JVM checks green. Cross-platform save compatibility
  requires a separate interoperability test.
