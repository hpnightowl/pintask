#!/usr/bin/env python3
"""Seed pintask's DataStore with demo content for store screenshots.

Writes androidx.datastore preferences protobuf directly — driving the UI with `adb input`
would be slow and fragile, and this puts the app in exactly the state we want to photograph.

Schema (androidx.datastore.preferences.PreferencesProto):
    PreferenceMap { map<string, Value> preferences = 1; }
    Value { oneof { ... string = 5; bool = 1; ... } }
"""
import json
import sys
import uuid
from datetime import date, datetime, timedelta, timezone


def varint(n: int) -> bytes:
    out = b""
    while True:
        b = n & 0x7F
        n >>= 7
        out += bytes([b | (0x80 if n else 0)])
        if not n:
            return out


def tag(field: int, wire: int) -> bytes:
    return varint((field << 3) | wire)


def ld(field: int, payload: bytes) -> bytes:
    """Length-delimited field."""
    return tag(field, 2) + varint(len(payload)) + payload


def string_value(s: str) -> bytes:
    return ld(5, s.encode("utf8"))          # Value.string = 5


def bool_value(v: bool) -> bytes:
    return tag(1, 0) + varint(1 if v else 0)  # Value.boolean = 1


def preferences(entries: dict) -> bytes:
    out = b""
    for key, value in entries.items():
        entry = ld(1, key.encode("utf8")) + ld(2, value)
        out += ld(1, entry)                  # PreferenceMap.preferences = 1
    return out


def utc_millis(d: date) -> int:
    return int(datetime(d.year, d.month, d.day, tzinfo=timezone.utc).timestamp() * 1000)


def task(text, priority="MEDIUM", label="", due=None, repeat="NONE", repeat_days=0, done=False):
    return {
        "id": str(uuid.uuid4()),
        "text": text,
        "isDone": done,
        "priority": priority,
        "label": label,
        "dueDate": utc_millis(due) if due else None,
        "repeat": repeat,
        "repeatDays": repeat_days,
    }


def task_list(name, tasks, pinned=False, quick=False):
    return {
        "id": str(uuid.uuid4()),
        "name": name,
        "tasks": tasks,
        "isPinned": pinned,
        "isQuickList": quick,
        "notificationPage": 0,
        "lastModifiedAt": int(datetime.now(timezone.utc).timestamp() * 1000),
    }


today = date.today()
WEEKDAYS = 0b0011111

app_data = {
    "version": 3,
    "lists": [
        task_list("Today", [
            task("Morning run", "HIGH", "Health", repeat="DAILY"),
            task("Send the design review notes", "HIGH", "Work", due=today),
            task("Pick up parcel", "MEDIUM", "Errand", due=today),
            task("Water the plants", "LOW", "Home", done=True),
            task("Read 20 pages", "LOW", "", repeat="WEEKLY", repeat_days=WEEKDAYS),
        ], pinned=True),
        task_list("Groceries", [
            task("Coffee beans", "MEDIUM"),
            task("Olive oil", "MEDIUM"),
            task("Rice", "LOW"),
            task("Oat milk", "LOW", done=True),
            task("Tomatoes", "MEDIUM"),
            task("Parmesan", "LOW"),
        ], pinned=True, quick=True),
        task_list("This weekend", [
            task("Fix the bike brakes", "HIGH", "Home", due=today + timedelta(days=2)),
            task("Call mum", "MEDIUM", "", repeat="WEEKLY", repeat_days=0b1000000),
            task("Book the dentist", "MEDIUM", "Health", due=today + timedelta(days=4)),
            task("Return library books", "LOW", "Errand", due=today - timedelta(days=1)),
        ]),
    ],
    "customLabels": ["Health", "Errand"],
}

blob = preferences({
    "app_data": string_value(json.dumps(app_data, separators=(",", ":"))),
    "theme_mode": string_value(sys.argv[1] if len(sys.argv) > 1 else "dark"),
    "dynamic_color": bool_value(False),
})

out = sys.argv[2] if len(sys.argv) > 2 else "pintask_data.preferences_pb"
with open(out, "wb") as f:
    f.write(blob)
print(f"wrote {out}: {len(blob)} bytes, {len(app_data['lists'])} lists")
