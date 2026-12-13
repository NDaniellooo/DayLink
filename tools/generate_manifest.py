#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Genera dist/manifest.json calculando sha256 y tamaño real de cada .jar compilado."""
from __future__ import annotations

import hashlib
import json
from pathlib import Path
import sys


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    dist_dir = root / "dist"
    meta_path = root / "tools" / "targets_metadata.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))

    base_url = str(meta.get("base_release_url", "")).rstrip("/")
    targets = []
    for rule in meta.get("rules", []):
        jar = dist_dir / rule["file"]
        if not jar.is_file():
            print(f"[SKIP] No encontrado en dist/: {jar.name}")
            continue
        targets.append({
            "mc": list(rule["mc"]),
            "loader": str(rule["loader"]),
            "file": jar.name,
            "url": f"{base_url}/{jar.name}",
            "sha256": sha256_file(jar),
            "size": jar.stat().st_size,
            "java_min": int(rule.get("java_min", 17)),
            "dependencies": list(rule.get("dependencies", [])),
        })

    manifest = {
        "schema": 1,
        "daylink_version": str(meta.get("daylink_version", "7.0.0")),
        "min_launcher_version": str(meta.get("min_launcher_version", "5.0")),
        "targets": targets,
    }
    dist_dir.mkdir(parents=True, exist_ok=True)
    out = dist_dir / "manifest.json"
    out.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"[OK] manifest.json generado con {len(targets)} target(s): {out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
