#!/usr/bin/env python3
"""Downloads the food photos listed in app/src/main/assets/food_photos/credits.json from Wikimedia
Commons, and cuts them to small squares. Photos that are already there are skipped: to change one,
change its entry (id, name, url, page, artist, license, licenseUrl) and delete its picture.
Needs Pillow: pip install pillow. Only free licences (CC0, public domain, CC BY), and every photo
needs its credit: the app shows them all on the page "Photo credits".
"""
import io
import json
import pathlib
import re
import time
import urllib.error
import urllib.request

from PIL import Image, ImageOps

FOLDER = pathlib.Path(__file__).parent.parent / "app/src/main/assets/food_photos"
SIZE = 560


def download(url):
    request = urllib.request.Request(url, headers={"User-Agent": "Swasthly-photo-tool/1.0"})
    for _ in range(8):
        time.sleep(0.5)
        try:
            return urllib.request.urlopen(request, timeout=30).read()
        except urllib.error.HTTPError as error:
            if error.code != 429:
                raise
            time.sleep(min(int(error.headers.get("Retry-After") or 15), 60))
    raise SystemExit("Too many downloads, try again later")


for photo in json.loads((FOLDER / "credits.json").read_text()):
    file = FOLDER / f"{photo['id']}.webp"
    if not re.fullmatch(r"[a-z]{1,10}", photo["id"]):
        raise SystemExit(f"Bad id: {photo['id']}")
    if file.exists():
        continue
    picture = ImageOps.exif_transpose(Image.open(io.BytesIO(download(photo["url"])))).convert("RGB")
    ImageOps.fit(picture, (SIZE, SIZE), Image.Resampling.LANCZOS).save(file, quality=72, method=6)
    print(photo["id"], flush=True)
