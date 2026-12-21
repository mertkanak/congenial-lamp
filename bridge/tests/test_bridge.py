import asyncio
import json
import os

import pytest
from mitmproxy.test import taddons, tflow

import bridge


def test_bridge_rejects_non_loopback_bind():
    with pytest.raises(ValueError, match="127.0.0.1"):
        bridge.Bridge(host="0.0.0.0")


def test_request_message_uses_flow_id():
    flow = tflow.tflow()
    with taddons.context():
        message = bridge.request_message(flow)

    assert message["type"] == "request"
    assert message["flow"]["id"] == flow.id
    assert message["method"] == "GET"
    assert message["host"] == "address"
    assert message["path"] == "/path"
    assert message["body"] == "content"
    assert message["bodyKind"] == "text"
    assert message["mapped"] is False
    assert ["header", "qvalue"] in message["headers"]


def test_response_message_includes_status_and_duration():
    flow = tflow.tflow(resp=True)
    message = bridge.response_message(flow)

    assert message["type"] == "response"
    assert message["flow"]["id"] == flow.id
    assert message["status"] == 200
    assert message["body"] == "message"
    assert message["durationMs"] == 3000


def test_error_message_includes_flow_id():
    flow = tflow.tflow(err=True)
    message = bridge.error_message(flow)

    assert message["type"] == "error"
    assert message["flow"]["id"] == flow.id
    assert message["message"] == "error"


def test_body_over_limit_is_truncated():
    flow = tflow.tflow(resp=True)
    flow.response.headers["content-type"] = "text/plain"
    flow.response.content = b"a" * (bridge.BODY_LIMIT + 25)

    encoded = bridge.encode_body(flow.response)

    assert encoded["truncated"] is True
    assert encoded["bodyKind"] == "text"
    assert encoded["bodySize"] == bridge.BODY_LIMIT + 25
    assert encoded["body"] == "a" * bridge.BODY_LIMIT


def test_binary_body_is_not_sent_as_text():
    flow = tflow.tflow(resp=True)
    flow.response.headers["content-type"] = "image/png"
    flow.response.content = b"\x89PNG\r\n\x1a\n" + b"\x00\x01\x02"

    encoded = bridge.encode_body(flow.response)

    assert encoded["bodyKind"] == "binary"
    assert encoded["body"] is None
    assert encoded["bodySize"] == len(flow.response.content)


def test_request_hook_emits_ndjson_to_local_client():
    asyncio.run(_request_hook_roundtrip())


async def _request_hook_roundtrip():
    addon = bridge.Bridge(port=0)
    with taddons.context(addon):
        await addon.running()
        assert addon.bound_port is not None
        reader, writer = await asyncio.open_connection(bridge.BRIDGE_HOST, addon.bound_port)
        await _wait_for_client(addon)

        flow = tflow.tflow()
        addon.request(flow)
        line = await asyncio.wait_for(reader.readline(), timeout=2)
        writer.close()
        await writer.wait_closed()
        addon.done()

    message = json.loads(line.decode("utf-8"))
    assert message["type"] == "request"
    assert message["flow"]["id"] == flow.id
    assert line.endswith(b"\n")


def test_response_and_error_hooks_share_flow_id():
    asyncio.run(_response_and_error_roundtrip())


async def _response_and_error_roundtrip():
    addon = bridge.Bridge(port=0)
    with taddons.context(addon):
        await addon.running()
        reader, writer = await asyncio.open_connection(bridge.BRIDGE_HOST, addon.bound_port)
        await _wait_for_client(addon)

        ok = tflow.tflow(resp=True)
        addon.request(ok)
        addon.response(ok)
        failed = tflow.tflow(err=True)
        addon.request(failed)
        addon.error(failed)

        lines = []
        for _ in range(4):
            lines.append(await asyncio.wait_for(reader.readline(), timeout=2))
        writer.close()
        await writer.wait_closed()
        addon.done()

    messages = [json.loads(line.decode("utf-8")) for line in lines]
    assert [item["type"] for item in messages] == ["request", "response", "request", "error"]
    assert messages[0]["flow"]["id"] == messages[1]["flow"]["id"] == ok.id
    assert messages[2]["flow"]["id"] == messages[3]["flow"]["id"] == failed.id


def test_map_local_short_circuits_matching_request(tmp_path):
    body = tmp_path / "local.json"
    body.write_text('{"mapped":true}', encoding="utf-8")
    rules = tmp_path / "maplocal.json"
    rules.write_text(
        json.dumps(
            [
                {
                    "id": "rule-1",
                    "enabled": True,
                    "method": "GET",
                    "urlPattern": "http://address:22/path",
                    "status": 201,
                    "headers": {"Content-Type": "application/json"},
                    "filePath": str(body),
                }
            ]
        ),
        encoding="utf-8",
    )
    addon = bridge.Bridge(port=0, map_local_path=rules)
    flow = tflow.tflow()
    with taddons.context(addon):
        addon.request(flow)

    assert flow.response is not None
    assert flow.response.status_code == 201
    assert flow.response.content == b'{"mapped":true}'
    assert flow.metadata["mapped"] is True
    assert bridge.request_message(flow)["mapped"] is True


def test_map_local_ignores_disabled_or_other_method(tmp_path):
    body = tmp_path / "local.json"
    body.write_text("nope", encoding="utf-8")
    rules = tmp_path / "maplocal.json"
    rules.write_text(
        json.dumps(
            [
                {
                    "id": "off",
                    "enabled": False,
                    "urlPattern": "*",
                    "status": 200,
                    "headers": {},
                    "filePath": str(body),
                },
                {
                    "id": "post-only",
                    "enabled": True,
                    "method": "POST",
                    "urlPattern": "*",
                    "status": 200,
                    "headers": {},
                    "filePath": str(body),
                },
            ]
        ),
        encoding="utf-8",
    )
    addon = bridge.Bridge(port=0, map_local_path=rules)
    flow = tflow.tflow()
    with taddons.context(addon):
        addon.request(flow)
    assert flow.response is None
    assert flow.metadata.get("mapped") is not True


def test_map_local_reloads_when_mtime_changes(tmp_path):
    body = tmp_path / "local.txt"
    body.write_text("first", encoding="utf-8")
    rules = tmp_path / "maplocal.json"
    rules.write_text("[]", encoding="utf-8")
    addon = bridge.Bridge(port=0, map_local_path=rules)

    first = tflow.tflow()
    with taddons.context(addon):
        addon.request(first)
    assert first.response is None

    rules.write_text(
        json.dumps(
            [
                {
                    "id": "later",
                    "enabled": True,
                    "urlPattern": "http://address:*/path",
                    "status": 200,
                    "headers": {"Content-Type": "text/plain"},
                    "filePath": str(body),
                }
            ]
        ),
        encoding="utf-8",
    )
    bumped = rules.stat().st_mtime_ns + 1_000_000
    os.utime(rules, ns=(bumped, bumped))
    second = tflow.tflow()
    with taddons.context(addon):
        addon.request(second)
    assert second.response is not None
    assert second.response.content == b"first"
    assert second.metadata["mapped"] is True


async def _wait_for_client(addon: bridge.Bridge) -> None:
    for _ in range(50):
        if addon._clients:
            return
        await asyncio.sleep(0.01)
    raise AssertionError("bridge client did not connect")
