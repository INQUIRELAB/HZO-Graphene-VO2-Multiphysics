#!/usr/bin/env python3
"""
generate_handwritten_digits_dataset.py
======================================
1) Default (--render):
   Reads drivers/Handwritten_Digits_20Samples_8x8.csv and renders the 20 8x8
   handwritten digit images (Set 1 and Set 2, digits 0-9) as a PNG grid so
   reviewers/users can inspect the exact inputs used by
   drivers/SimulateHandwrittenDigits64x10Crossbar3D.java.

2) Optional (--generate-sklearn):
   Generates a reproducible 20-sample 8x8 normalized [0, 1] CSV from
   scikit-learn's load_digits() dataset (first 2 instances per digit class 0-9).

Usage (from repository root):
  python scripts/generate_handwritten_digits_dataset.py --render
  python scripts/generate_handwritten_digits_dataset.py --generate-sklearn --out drivers/Handwritten_Digits_20Samples_sklearn.csv
"""

import argparse
import os
import numpy as np
import pandas as pd
import matplotlib.pyplot as plt


def render_csv_grid(csv_path: str, out_png: str) -> None:
    df = pd.read_csv(csv_path)
    pixel_cols = [f"P{i}" for i in range(64)]

    fig, axes = plt.subplots(2, 10, figsize=(15, 3.6), dpi=200)
    for row_idx, (_, row) in enumerate(df.iterrows()):
        set_id = int(row["Set_ID"]) - 1  # 0 or 1
        digit = int(row["Digit_Class"])
        img = row[pixel_cols].to_numpy(dtype=float).reshape(8, 8)
        ax = axes[set_id, digit]
        ax.imshow(img, cmap="gray_r", vmin=0.0, vmax=1.0, interpolation="nearest")
        ax.set_xticks([])
        ax.set_yticks([])
        if set_id == 0:
            ax.set_title(f"Digit {digit}", fontsize=10, fontweight="bold")
        if digit == 0:
            ax.set_ylabel(f"Set {set_id + 1}", fontsize=10, fontweight="bold")

    fig.suptitle("8x8 Handwritten Digit Inputs (20 Samples: 2 Sets x 10 Classes)", fontsize=12, fontweight="bold")
    plt.tight_layout()
    plt.savefig(out_png, bbox_inches="tight")
    plt.close(fig)
    print(f"Saved digit grid image to: {out_png}")


def generate_sklearn_csv(out_csv: str) -> None:
    try:
        from sklearn.datasets import load_digits
    except ImportError as exc:
        raise SystemExit("scikit-learn is required for --generate-sklearn: pip install scikit-learn") from exc

    digits = load_digits()
    rows = []
    pixel_cols = [f"P{i}" for i in range(64)]

    for set_id in (1, 2):
        for digit_cls in range(10):
            indices = np.where(digits.target == digit_cls)[0]
            idx = indices[set_id - 1]
            pixels = np.round(digits.data[idx] / 16.0, 4)
            row = {
                "Sample_ID": f"Digit_{digit_cls}_Set{set_id}",
                "Digit_Class": digit_cls,
                "Set_ID": set_id,
            }
            for i, col in enumerate(pixel_cols):
                row[col] = float(pixels[i])
            rows.append(row)

    pd.DataFrame(rows).to_csv(out_csv, index=False)
    print(f"Generated 20-sample 8x8 CSV from sklearn.datasets.load_digits -> {out_csv}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Render or generate 8x8 handwritten digit inputs.")
    parser.add_argument("--render", action="store_true", help="Render PNG grid from CSV (default if no flag given).")
    parser.add_argument("--generate-sklearn", action="store_true", help="Generate 20-sample CSV from sklearn load_digits.")
    parser.add_argument("--csv", default="drivers/Handwritten_Digits_20Samples_8x8.csv", help="Input CSV path for --render.")
    parser.add_argument("--png", default="results/Handwritten_Digits_20Samples_Grid.png", help="Output PNG path for --render.")
    parser.add_argument("--out", default="drivers/Handwritten_Digits_20Samples_sklearn.csv", help="Output CSV path for --generate-sklearn.")
    args = parser.parse_args()

    if args.generate_sklearn:
        os.makedirs(os.path.dirname(args.out) or ".", exist_ok=True)
        generate_sklearn_csv(args.out)
    else:
        os.makedirs(os.path.dirname(args.png) or ".", exist_ok=True)
        render_csv_grid(args.csv, args.png)


if __name__ == "__main__":
    main()
