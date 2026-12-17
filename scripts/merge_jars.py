#!/usr/bin/env python3
"""Merge the mapping sub-builds (yarn core + mojmap rejects + mojmap christmas-gift) into one addon jar."""
import argparse
import json
import os
import sys
import zipfile

SKIP_PREFIXES = ("META-INF/maven/", )


def read_zip(path):
    entries = {}
    order = []
    with zipfile.ZipFile(path) as z:
        for info in z.infolist():
            if info.is_dir():
                continue
            entries[info.filename] = z.read(info.filename)
            order.append(info.filename)
    return entries, order


def merge_access_widener(core_aw: bytes, rejects_aw: bytes) -> bytes:
    lines = []
    seen = set()
    for raw in (core_aw + b"\n" + rejects_aw).decode("utf-8").splitlines():
        line = raw.rstrip("\r")
        if not line.strip():
            continue
        low = line.strip().lower()
        if low.startswith("accesswidener"):
            continue
        key = " ".join(line.split())
        if key in seen:
            continue
        seen.add(key)
        lines.append(line)
    return ("accessWidener\tv2\tintermediary\n" + "\n".join(lines) + "\n").encode("utf-8")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--core", required=True)
    ap.add_argument("--rejects", required=True)
    ap.add_argument("--christmas-gift", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--version", required=True)
    ap.add_argument("--license", default=None)
    args = ap.parse_args()

    core, core_order = read_zip(args.core)
    rejects, rejects_order = read_zip(args.rejects)
    christmas, christmas_order = read_zip(args.christmas_gift)

    core_fmj = json.loads(core["fabric.mod.json"])
    rejects_fmj = json.loads(rejects["fabric.mod.json"])
    christmas_fmj = json.loads(christmas["fabric.mod.json"])

    core_aw_name = core_fmj.get("accessWidener")
    rejects_aw_name = rejects_fmj.get("accessWidener")
    merged_aw = merge_access_widener(
        core[core_aw_name] if core_aw_name else b"",
        rejects[rejects_aw_name] if rejects_aw_name else b"",
    )

    out = {}

    def add(name, data, src):
        if name in out:
            if out[name] != data:
                print(f"WARNING: conflicting duplicate entry {name} ({src}); keeping first", file=sys.stderr)
            return
        out[name] = data

    # ---- core entries ----
    for name in core_order:
        if name in ("fabric.mod.json", "META-INF/MANIFEST.MF", core_aw_name, "LICENSE"):
            continue
        if name.startswith("LICENSE"):
            continue
        add(name, core[name], "core")

    # ---- extra sub-build entries ----
    for entries, order, fmj, src in (
        (rejects, rejects_order, rejects_fmj, "rejects"),
        (christmas, christmas_order, christmas_fmj, "christmas-gift"),
    ):
        aw_name = fmj.get("accessWidener")
        for name in order:
            if name in ("fabric.mod.json", "META-INF/MANIFEST.MF", aw_name, "LICENSE"):
                continue
            if name.startswith("LICENSE"):
                continue
            if any(name.startswith(p) for p in SKIP_PREFIXES):
                continue
            add(name, entries[name], src)

    # ---- manifest (keep core's Loom manifest) ----
    out["META-INF/MANIFEST.MF"] = core["META-INF/MANIFEST.MF"]

    # ---- access widener ----
    aw_out_name = "skid.accesswidener"
    out[aw_out_name] = merged_aw

    # ---- licenses ----
    if args.license and os.path.exists(args.license):
        lic = open(args.license, "rb").read()
        out["LICENSE"] = lic
        out["LICENSE_skid-core"] = lic
        out["LICENSE_skid-rejects"] = lic

    # ---- fabric.mod.json ----
    jars = []
    seen_jars = set()
    for fmj in (core_fmj, rejects_fmj, christmas_fmj):
        for j in fmj.get("jars", []):
            f = j["file"]
            if f not in seen_jars:
                seen_jars.add(f)
                jars.append(j)

    entrypoints = {
        "main": core_fmj["entrypoints"].get("main", []),
        "meteor": (
            core_fmj["entrypoints"].get("meteor", [])
            + rejects_fmj["entrypoints"].get("meteor", [])
            + christmas_fmj["entrypoints"].get("meteor", [])
        ),
        "seedcrackerx": rejects_fmj["entrypoints"].get("seedcrackerx", []),
    }
    mixins = (
        core_fmj.get("mixins", [])
        + rejects_fmj.get("mixins", [])
        + christmas_fmj.get("mixins", [])
    )

    authors = ["piolunson"]

    fmj = {
        "schemaVersion": 1,
        "id": "skid",
        "version": args.version,
        "name": "#1 skid by piolunson",
        "description": "All-in-one Meteor Client addon: Skid (Genyo 2.2.2) + Vector + Meteor Rejects + Book Dupe + Christmas Gift.",
        "authors": authors,
        "contact": {
            "homepage": "https://github.com/piolunson/skid-addon",
            "repo": "https://github.com/piolunson/skid-addon",
            "sources": "https://github.com/piolunson/skid-addon",
        },
        "license": "GPL-3.0",
        "icon": "assets/skid/icon.png",
        "environment": "client",
        "entrypoints": entrypoints,
        "mixins": mixins,
        "accessWidener": aw_out_name,
        "custom": {
            "meteor-client:color": "0,242,255",
            "github:sha": os.environ.get("GITHUB_SHA", ""),
        },
        "depends": {
            "java": ">=21",
            "minecraft": ["1.21.11"],
            "meteor-client": "*",
        },
        "suggests": {
            "exploitpreventer": "*",
        },
    }
    if jars:
        fmj["jars"] = jars
    out["fabric.mod.json"] = (json.dumps(fmj, indent=2) + "\n").encode("utf-8")

    # sanity: every listed mixin config and jar exists in the merged output
    for m in mixins:
        if m not in out:
            sys.exit(f"ERROR: missing mixin config {m}")
    for j in jars:
        if j["file"] not in out:
            sys.exit(f"ERROR: missing nested jar {j['file']}")

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    with zipfile.ZipFile(args.out, "w", zipfile.ZIP_DEFLATED) as z:
        # fabric.mod.json first
        z.writestr("fabric.mod.json", out["fabric.mod.json"])
        for name, data in out.items():
            if name == "fabric.mod.json":
                continue
            z.writestr(name, data)

    total = len(out)
    print(f"Merged jar written: {args.out} ({total} entries, {len(mixins)} mixin configs, {len(jars)} nested jars)")


if __name__ == "__main__":
    main()
