#!/usr/bin/env python3
"""Static HTTP server with byte-range support for Neave TV video seeking."""
from __future__ import annotations

import argparse
import os
import re
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path


class RangeRequestHandler(SimpleHTTPRequestHandler):
    extensions_map = {
        **SimpleHTTPRequestHandler.extensions_map,
        ".mp4": "video/mp4",
        ".m4v": "video/mp4",
        ".webm": "video/webm",
        ".ogv": "video/ogg",
        ".ogg": "video/ogg",
    }

    def __init__(self, *args, directory=None, **kwargs):
        self._response_length = None
        super().__init__(*args, directory=directory, **kwargs)

    def _send_range_error(self, source, size: int):
        source.close()
        self.send_response(416)
        self.send_header("Content-Range", f"bytes */{size}")
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", "0")
        self.end_headers()
        return None

    def send_head(self):
        path = self.translate_path(self.path)
        if os.path.isdir(path) or not os.path.isfile(path):
            self._response_length = None
            return super().send_head()

        try:
            source = open(path, "rb")
        except OSError:
            self._response_length = None
            return super().send_head()

        stat = os.fstat(source.fileno())
        size = stat.st_size
        start = 0
        end = size - 1
        status = 200
        range_header = self.headers.get("Range")

        if range_header:
            match = re.fullmatch(r"bytes=(\\d*)-(\\d*)", range_header.strip())
            if not match or size == 0:
                return self._send_range_error(source, size)

            first, last = match.groups()
            if first == "":
                suffix_length = int(last or "0")
                if suffix_length <= 0:
                    return self._send_range_error(source, size)
                start = max(0, size - suffix_length)
                end = size - 1
            else:
                start = int(first)
                end = int(last) if last else size - 1
                if start >= size or end < start:
                    return self._send_range_error(source, size)
                end = min(end, size - 1)

            status = 206

        length = max(0, end - start + 1) if size else 0
        source.seek(start)
        self._response_length = length
        self.send_response(status)
        self.send_header("Content-Type", self.guess_type(path))
        self.send_header("Content-Length", str(length))
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Last-Modified", self.date_time_string(stat.st_mtime))
        self.send_header("Cache-Control", "no-cache")
        if status == 206:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.end_headers()
        return source

    def copyfile(self, source, outputfile):
        remaining = self._response_length
        if remaining is None:
            return super().copyfile(source, outputfile)

        while remaining > 0:
            chunk = source.read(min(256 * 1024, remaining))
            if not chunk:
                break
            try:
                outputfile.write(chunk)
            except (BrokenPipeError, ConnectionResetError):
                break
            remaining -= len(chunk)


def main() -> None:
    parser = argparse.ArgumentParser(description="Neave TV HTTP server with video byte-range seeking")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8000)
    parser.add_argument("--directory", default=str(Path(__file__).resolve().parent))
    args = parser.parse_args()
    directory = str(Path(args.directory).resolve())

    server = ThreadingHTTPServer(
        (args.host, args.port),
        lambda *handler_args, **handler_kwargs: RangeRequestHandler(
            *handler_args, directory=directory, **handler_kwargs
        ),
    )
    print(f"NEAVE TV disponible en http://localhost:{args.port}")
    print("Servidor con soporte HTTP Range (206 Partial Content) para adelantar/retroceder videos.")
    print(f"Directorio: {directory}")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nServidor detenido.")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
