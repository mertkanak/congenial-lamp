"""MyProxy bridge: a mitmproxy addon that streams captured HTTP flows to the desktop UI.

Run:
    mitmdump -s bridge/bridge.py --listen-port 8080

The addon listens on 127.0.0.1:9999 and writes one JSON object per line (NDJSON).
Message types are ``request``, ``response``, and ``error``. Every message carries
``flow.id`` so the UI can join a request with its response or error.

This process never reads commands from the UI. The desktop app only writes files
under ``~/.myproxy``; later milestones reload Map Local rules from that directory.
"""

from __future__ import annotations

import asyncio
import fnmatch
import json
import logging
from pathlib import Path
from typing import Any

from mitmproxy import http

logger = logging.getLogger("myproxy.bridge")

BRIDGE_HOST = "127.0.0.1"
BRIDGE_PORT = 9999
BODY_LIMIT = 512 * 1024
MAP_LOCAL_PATH = Path.home() / ".myproxy" / "maplocal.json"

_TEXT_TYPE_MARKERS = (
    "json",
    "xml",
    "javascript",
    "ecmascript",
    "x-www-form-urlencoded",
    "graphql",
    "csv",
    "yaml",
    "svg",
)


def _headers(message: http.Message) -> list[list[str]]:
    return [[name, value] for name, value in message.headers.items(multi=True)]


def _content_type(message: http.Message) -> str:
    return message.headers.get("content-type", "")


def is_binary_body(raw: bytes, content_type: str) -> bool:
    """Return True when a body should not be sent to the UI as text."""
    if not raw:
        return False
    lowered = content_type.lower()
    if lowered.startswith("text/") or any(marker in lowered for marker in _TEXT_TYPE_MARKERS):
        try:
            raw.decode("utf-8")
        except UnicodeDecodeError:
            return True
        return b"\x00" in raw
    if b"\x00" in raw:
        return True
    try:
        raw.decode("utf-8")
    except UnicodeDecodeError:
        return True
    if lowered.startswith(("image/", "audio/", "video/", "font/")):
        return True
    if any(token in lowered for token in ("octet-stream", "protobuf", "zip", "pdf", "gzip")):
        return True
    return False


def encode_body(message: http.Message | None) -> dict[str, Any]:
    """Describe a body for the UI: text, truncated text, binary size, or empty."""
    raw = b""
    if message is not None:
        # Prefer the decoded body so gzip/deflate responses stay readable in the UI.
        if message.content is not None:
            raw = message.content
        elif message.raw_content is not None:
            raw = message.raw_content
    size = len(raw)
    if size == 0:
        return {"body": None, "bodySize": 0, "bodyKind": "empty", "truncated": False}

    truncated = size > BODY_LIMIT
    sample = raw[:BODY_LIMIT]
    if is_binary_body(sample, _content_type(message) if message is not None else ""):
        return {"body": None, "bodySize": size, "bodyKind": "binary", "truncated": truncated}

    text = sample.decode("utf-8")
    return {"body": text, "bodySize": size, "bodyKind": "text", "truncated": truncated}


def duration_ms(flow: http.HTTPFlow) -> int | None:
    start = flow.request.timestamp_start if flow.request is not None else None
    end = None
    if flow.response is not None:
        end = flow.response.timestamp_end or flow.response.timestamp_start
    elif flow.error is not None:
        end = flow.error.timestamp
    if start is None or end is None:
        return None
    return max(0, int(round((end - start) * 1000)))


def request_message(flow: http.HTTPFlow) -> dict[str, Any]:
    request = flow.request
    payload: dict[str, Any] = {
        "type": "request",
        "flow": {"id": flow.id},
        "method": request.method,
        "url": request.pretty_url,
        "host": request.pretty_host,
        "path": request.path,
        "httpVersion": request.http_version,
        "headers": _headers(request),
        "timestamp": request.timestamp_start,
        "mapped": bool(flow.metadata.get("mapped", False)),
    }
    payload.update(encode_body(request))
    return payload


def response_message(flow: http.HTTPFlow) -> dict[str, Any]:
    response = flow.response
    if response is None:
        raise ValueError("response_message requires flow.response")
    payload: dict[str, Any] = {
        "type": "response",
        "flow": {"id": flow.id},
        "status": response.status_code,
        "reason": response.reason,
        "httpVersion": response.http_version,
        "headers": _headers(response),
        "durationMs": duration_ms(flow),
        "mapped": bool(flow.metadata.get("mapped", False)),
    }
    payload.update(encode_body(response))
    return payload


def error_message(flow: http.HTTPFlow) -> dict[str, Any]:
    message = flow.error.msg if flow.error is not None else "unknown error"
    return {
        "type": "error",
        "flow": {"id": flow.id},
        "message": message,
        "durationMs": duration_ms(flow),
        "mapped": bool(flow.metadata.get("mapped", False)),
    }


def load_map_local_rules(path: Path) -> list[dict[str, Any]]:
    """Read Map Local rules. A missing or invalid file means no rules."""
    if not path.is_file():
        return []
    try:
        payload = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        logger.warning("Could not read Map Local rules from %s: %s", path, exc)
        return []
    if isinstance(payload, dict):
        payload = payload.get("rules", [])
    if not isinstance(payload, list):
        return []
    rules = []
    for item in payload:
        if isinstance(item, dict) and item.get("urlPattern"):
            rules.append(item)
    return rules


def rule_matches(rule: dict[str, Any], flow: http.HTTPFlow) -> bool:
    if not rule.get("enabled", True):
        return False
    method = rule.get("method")
    if method and str(method).upper() != flow.request.method.upper():
        return False
    pattern = str(rule.get("urlPattern", ""))
    return fnmatch.fnmatchcase(flow.request.pretty_url, pattern)


def mapped_response(rule: dict[str, Any]) -> http.Response:
    status = int(rule.get("status") or 200)
    headers = rule.get("headers") or {}
    if not isinstance(headers, dict):
        headers = {}
    file_path = Path(str(rule.get("filePath", ""))).expanduser()
    try:
        content = file_path.read_bytes()
    except OSError as exc:
        content = f"MyProxy Map Local could not read {file_path}: {exc}".encode("utf-8")
        status = 502
        headers = {"Content-Type": "text/plain; charset=utf-8"}
    normalized = {str(key): str(value) for key, value in headers.items()}
    return http.Response.make(status, content, normalized)


class Bridge:
    """Streams flow events to local TCP clients. Binds only to loopback."""

    def __init__(
        self,
        host: str = BRIDGE_HOST,
        port: int = BRIDGE_PORT,
        map_local_path: Path | None = None,
    ) -> None:
        if host != BRIDGE_HOST:
            raise ValueError("bridge binds only to 127.0.0.1")
        self.host = host
        self.port = port
        self.map_local_path = map_local_path or MAP_LOCAL_PATH
        self.bound_port: int | None = None
        self._server: asyncio.AbstractServer | None = None
        self._clients: set[asyncio.StreamWriter] = set()
        self._rules: list[dict[str, Any]] = []
        self._rules_stamp: tuple[int, int] | None = None

    async def running(self) -> None:
        self._server = await asyncio.start_server(self._handle_client, self.host, self.port)
        sockets = self._server.sockets or []
        if not sockets:
            raise RuntimeError("bridge server started without a socket")
        bound_host, bound_port = sockets[0].getsockname()[:2]
        if bound_host != BRIDGE_HOST:
            self._server.close()
            raise RuntimeError(f"bridge bound to unexpected host {bound_host}")
        self.bound_port = int(bound_port)
        logger.info("MyProxy bridge listening on %s:%s", self.host, self.bound_port)

    def done(self) -> None:
        if self._server is not None:
            self._server.close()
            self._server = None
        for writer in list(self._clients):
            writer.close()
        self._clients.clear()

    def request(self, flow: http.HTTPFlow) -> None:
        self._reload_rules_if_changed()
        self._apply_map_local(flow)
        self.broadcast(request_message(flow))

    def _reload_rules_if_changed(self) -> None:
        path = self.map_local_path
        try:
            stat = path.stat()
        except FileNotFoundError:
            if self._rules_stamp is not None or self._rules:
                self._rules = []
                self._rules_stamp = None
            return
        # mtime is the reload signal. Size is included because some filesystems
        # keep the same timestamp when the UI rewrites the file immediately.
        stamp = (stat.st_mtime_ns, stat.st_size)
        if stamp == self._rules_stamp:
            return
        self._rules = load_map_local_rules(path)
        self._rules_stamp = stamp

    def _apply_map_local(self, flow: http.HTTPFlow) -> None:
        for rule in self._rules:
            if rule_matches(rule, flow):
                flow.response = mapped_response(rule)
                flow.metadata["mapped"] = True
                return

    def response(self, flow: http.HTTPFlow) -> None:
        self.broadcast(response_message(flow))

    def error(self, flow: http.HTTPFlow) -> None:
        self.broadcast(error_message(flow))

    def broadcast(self, message: dict[str, Any]) -> None:
        if not self._clients:
            return
        line = (json.dumps(message, ensure_ascii=False, separators=(",", ":")) + "\n").encode("utf-8")
        try:
            loop = asyncio.get_running_loop()
        except RuntimeError:
            logger.debug("bridge broadcast skipped: no running event loop")
            return
        for writer in list(self._clients):
            loop.create_task(self._send(writer, line))

    async def _handle_client(self, reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
        peer = writer.get_extra_info("peername")
        if not peer or peer[0] != BRIDGE_HOST:
            writer.close()
            await writer.wait_closed()
            return
        self._clients.add(writer)
        try:
            # The UI does not send commands. Reading until EOF detects disconnect.
            while True:
                data = await reader.read(1024)
                if not data:
                    break
        except (ConnectionError, asyncio.IncompleteReadError):
            pass
        finally:
            self._clients.discard(writer)
            writer.close()
            try:
                await writer.wait_closed()
            except ConnectionError:
                pass

    async def _send(self, writer: asyncio.StreamWriter, line: bytes) -> None:
        try:
            writer.write(line)
            await writer.drain()
        except (ConnectionError, RuntimeError):
            self._clients.discard(writer)
            writer.close()


addons = [Bridge()]
