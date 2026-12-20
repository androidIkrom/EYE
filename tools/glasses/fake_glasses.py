"""A pair of glasses made of this computer: serves pictures the way an ESP32-CAM does (MJPEG over HTTP).

    python tools/glasses/fake_glasses.py PICTURES_OR_VIDEO [--port 81] [--fps 10] [--size 640x480]

PICTURES_OR_VIDEO is one picture, a folder of pictures (each shown for two seconds) or a video. Needs ffmpeg.
In the Android emulator this computer is 10.0.2.2, which "Find the glasses" tries by itself. On a phone type
this computer's address on the Wi-Fi. Like the real camera it serves one viewer at a time.
"""
import argparse
import pathlib
import subprocess
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

SUFFIXES = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}


def jpegs(source: pathlib.Path, size: str, fps: float) -> list[bytes]:
    """Every picture to show, as JPEG of one size."""
    w, h = size.split("x")
    fit = f"scale={w}:{h}:force_original_aspect_ratio=decrease,pad={w}:{h}:(ow-iw)/2:(oh-ih)/2"
    still = source.is_dir() or source.suffix.lower() in SUFFIXES
    files = sorted(p for p in source.iterdir() if p.suffix.lower() in SUFFIXES) if source.is_dir() else [source]
    out = []
    for file in files:
        rate = [] if still else ["-r", str(fps)]
        run = subprocess.run(
            ["ffmpeg", "-v", "error", "-i", str(file), "-vf", fit, *rate, "-f", "image2pipe", "-c:v", "mjpeg", "-q:v", "4", "-"],
            capture_output=True, check=True,
        )
        # Between two pictures an end mark is followed at once by a start mark.
        pictures = [b"\xff\xd8" + p for p in run.stdout.split(b"\xff\xd8\xff") if p]
        pictures = [p[:2] + b"\xff" + p[2:] for p in pictures]
        out += [p for p in pictures for _ in range(max(1, round(fps * 2)) if still else 1)]
    return out


def serve(pictures: list[bytes], port: int, fps: float) -> None:
    viewer = threading.Lock()

    class Camera(BaseHTTPRequestHandler):
        def do_GET(self):
            if self.path.split("?")[0] != "/stream":
                self.send_error(404)
                return
            if not viewer.acquire(timeout=3):
                self.send_error(503, "One viewer only")
                return
            try:
                self.send_response(200)
                self.send_header("Content-Type", "multipart/x-mixed-replace;boundary=frame")
                self.end_headers()
                n = 0
                while True:
                    jpeg = pictures[n % len(pictures)]
                    n += 1
                    self.wfile.write(b"--frame\r\nContent-Type: image/jpeg\r\nContent-Length: %d\r\n\r\n" % len(jpeg) + jpeg + b"\r\n")
                    time.sleep(1 / fps)
            except OSError:
                pass
            finally:
                viewer.release()

    print(f"{len(pictures)} pictures on http://0.0.0.0:{port}/stream", flush=True)
    ThreadingHTTPServer(("0.0.0.0", port), Camera).serve_forever()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("source", type=pathlib.Path)
    parser.add_argument("--port", type=int, default=81)
    parser.add_argument("--fps", type=float, default=10)
    parser.add_argument("--size", default="640x480")
    a = parser.parse_args()
    serve(jpegs(a.source, a.size, a.fps), a.port, a.fps)
