# MyProxy

MyProxy is a local HTTP debugging proxy. It shows requests and responses on your machine and can answer matching requests from a local file with Map Local.

The proxy engine is [mitmproxy](https://mitmproxy.org/) 12.3.x. This repository does not bundle mitmproxy. The desktop UI is Kotlin and Compose Multiplatform.

## What it does

- Lists captured flows with method, host, path, status, and duration
- Shows request and response headers and bodies, and pretty-prints JSON
- Maps a matching URL to a local file before the request reaches the server

Breakpoint, rewrite, and installer packaging are out of scope for v0.1.

## Requirements

- Python 3.12 or newer
- mitmproxy 12.3.x, installed separately
- A JDK to run Gradle. The UI compiles with JDK 21. If JDK 21 is missing, Gradle downloads it. Gradle itself needs a JVM it supports: Java 25 requires the Gradle 9 wrapper in this repo.
- macOS or Windows for day-to-day use. The same commands work on Linux.

Install mitmproxy with pip:

```bash
python3 -m pip install "mitmproxy==12.3.2"
```

On macOS you can also use Homebrew:

```bash
brew install mitmproxy
mitmdump --version
```

Confirm the version is 12.3.x.

## Run

From the repository root, start the bridge:

```bash
mitmdump -s bridge/bridge.py --listen-port 8080
```

The addon listens for the UI on `127.0.0.1:9999`. Point a client at the proxy on port 8080.

In another terminal, start the desktop UI:

```bash
cd desktop
./gradlew run
```

On Windows:

```bat
cd desktop
gradlew.bat run
```

To capture traffic from a phone on the same network, bind the proxy to the LAN and allow non-local clients:

```bash
mitmdump -s bridge/bridge.py --listen-host 0.0.0.0 --listen-port 8080 --set block_global=false
```

Android setup, including the mitmproxy CA, is in [docs/android-setup.md](docs/android-setup.md).

A quick local check, with a site already listening on port 8765:

```bash
curl --noproxy '' -x http://127.0.0.1:8080 http://127.0.0.1:8765/hello.json
```

`--noproxy ''` matters because `NO_PROXY` can exclude localhost from the proxy.

## Map Local

The UI writes rules to `~/.myproxy/maplocal.json`. On Windows that file is under your user profile. The addon reloads the file when its modification time changes. The UI does not send commands to the bridge.

Right-click a flow and choose **Map Local** to prefill the URL and save the response body under `~/.myproxy/maplocal/`.

## Tests

```bash
python3 -m pip install -r bridge/requirements-dev.txt
python3 -m pytest bridge/tests
cd desktop && ./gradlew build
```

## Screenshot

![MyProxy traffic list and detail panel](docs/screenshot.png)

## Privacy

Do not commit the mitmproxy CA private key, captured traffic, tokens, or personal data. Those files belong on the machine that ran the proxy, not in this repository.

## License

MyProxy is released under the [MIT License](LICENSE).

This project uses mitmproxy, which is maintained by the mitmproxy project and licensed separately. See [https://mitmproxy.org/](https://mitmproxy.org/) and the mitmproxy license for that dependency. mitmproxy is installed by the user and is not vendored here.
