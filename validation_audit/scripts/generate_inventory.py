#!/usr/bin/env python3
"""
validation_audit/scripts/generate_inventory.py
Inventories all files in the original research directory, computes SHA-256 hashes,
file sizes, and accessibility status.
"""

import os
import sys
import hashlib
import json
import pandas as pd

def main():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    audit_dir = os.path.dirname(script_dir)
    base_dir = os.path.dirname(audit_dir)

    inventory = []

    for root, dirs, files in os.walk(base_dir):
        # Skip validation_audit directory
        if "validation_audit" in root:
            continue
        for f in files:
            fpath = os.path.join(root, f)
            rel_path = os.path.relpath(fpath, base_dir)
            size = os.path.getsize(fpath)

            sha256 = hashlib.sha256()
            try:
                with open(fpath, "rb") as fp:
                    while chunk := fp.read(65536):
                        sha256.update(chunk)
                hash_str = sha256.hexdigest()
                status = "ACCESSIBLE"
            except Exception as e:
                hash_str = str(e)
                status = "READ_ERROR"

            cat = rel_path.split(os.sep)[0] if os.sep in rel_path else "root"
            inventory.append({
                "relative_path": rel_path.replace("\\", "/"),
                "filename": f,
                "size_bytes": size,
                "sha256": hash_str,
                "status": status,
                "category": cat
            })

    df = pd.DataFrame(inventory).sort_values("relative_path")
    csv_out = os.path.join(audit_dir, "provenance", "artifact_inventory.csv")
    df.to_csv(csv_out, index=False)
    print(f"[INVENTORY SUCCESS] {len(df)} files inventoried -> {csv_out}")

if __name__ == "__main__":
    main()
