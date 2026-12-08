# Hollow Knight Clone

A non-commercial university project based on Hollow Knight, built in Java with LibGDX and LWJGL3. Explore Forgotten Crossroads and Crystal Peak, fight the False Knight and the Drifting Warden, and find charms and hidden rooms.

![Fighting the False Knight](docs/screenshots/false-knight.jpg)

## Screenshots

| | |
|:---:|:---:|
| ![Title screen](docs/screenshots/main-menu.jpg) | ![The Drifting Warden](docs/screenshots/drifting-warden.jpg) |
| **Title screen** | **The Drifting Warden**, a hidden boss in a dream arena |
| ![Forgotten Crossroads](docs/screenshots/forgotten-crossroads.jpg) | ![Crystal Peak lasers](docs/screenshots/crystal-peak-lasers.jpg) |
| **Forgotten Crossroads** with parallax caves and flying enemies | **Crystal Peak**, where ceiling lasers charge and fire on staggered timers |
| ![Rotating platform puzzle](docs/screenshots/platform-puzzle.jpg) | ![Charm shrine](docs/screenshots/charm-shrine.jpg) |
| **Platform puzzle** opened by a pressure plate | **Charm shrine** guarding a new charm |
| ![Charm inventory](docs/screenshots/charms.jpg) | |
| **Charm inventory** for equipping and inspecting charms | |

## Play

Install Java 17 or newer and run the standalone desktop JAR:

```sh
java -jar game.jar
```

The JAR includes game assets and native libraries for supported Windows, Linux, and macOS desktops. You can move it to any folder. Saves are stored in `~/.ap-graphic-project/saves/`.

If you cloned the repo without Git LFS, install it and run `git lfs pull` to download the JAR.

## Build from source

Run `./gradlew lwjgl3:jar` on macOS or Linux, or `.\gradlew.bat lwjgl3:jar` on Windows. The build writes a standalone JAR under `lwjgl3/build/libs/`. Use `lwjgl3:run` to launch from source.

## Credits and license

Hollow Knight and its related artwork, music, and sound belong to Team Cherry. This project is unaffiliated with Team Cherry and uses those assets for educational purposes.

Project code is distributed under the [MIT License](LICENSE). The desktop startup helper retains its Apache 2.0 license notice.
