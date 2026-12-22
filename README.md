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

Install mitmproxy first, then start MyProxy with one command.

macOS:

```bash
./start.sh
```

Windows:

```bat
start.bat
```

The desktop app starts `mitmdump` itself, listens on port 8080, and connects the UI to `127.0.0.1:9999`. On macOS it also turns on the system HTTP and HTTPS proxy while the window is open, once its certificate is trusted, then restores the previous proxy settings when you quit.

HTTPS pages need the mitmproxy CA trusted once. On macOS and Windows, click **Trust certificate** in MyProxy and confirm the system prompt, then restart open browsers. On Linux, trust `~/.mitmproxy/mitmproxy-ca-cert.pem` yourself.

To stop trusting it, delete the `mitmproxy` certificate in Keychain Access (macOS) or `certmgr.msc` (Windows).

### Android Studio emulator

1. Start the emulator. Use a **Google APIs** system image; **Google Play** images block system certificates.
2. In MyProxy, open **HTTPS & Android** and click **Connect**.

MyProxy finds `adb` in the Android SDK, adds the CA to the emulator's system store, and sets its proxy to `10.0.2.2:8080`. Apps need no network security config. The CA is gone after an emulator reboot, so click **Connect** again. **Disconnect**, or closing MyProxy, restores the emulator's proxy. Apps with certificate pinning still refuse the connection.

If MyProxy was killed and the emulator has no network, open MyProxy and click **Disconnect**.

Phone setup is in [docs/android-setup.md](docs/android-setup.md).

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
# congenial-lamp
