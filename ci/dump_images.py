"""Prints the screenshots into the job log as base64 JPEG chunks."""
import base64
import io
import pathlib

from PIL import Image

for path in sorted(pathlib.Path("run/screenshots").glob("*.png")):
    buffer = io.BytesIO()
    Image.open(path).convert("RGB").save(buffer, "JPEG", quality=82)
    data = base64.b64encode(buffer.getvalue()).decode()
    for index in range(0, len(data), 8000):
        print(f"KAMADO-IMG {path.stem} {index // 8000:04d} {data[index:index + 8000]}")
