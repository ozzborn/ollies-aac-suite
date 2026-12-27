import asyncio, io, os, re, urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import edge_tts
import segno

VOICE = "en-US-AnaNeural"
AUDIO_DIR = "/opt/aac-ota/releases/uat/audio"
os.makedirs(AUDIO_DIR, exist_ok=True)

def slugify(text: str) -> str:
    return re.sub(r"[^a-z0-9]+", "_", text.lower()).strip("_") + ".mp3"

class LocalApiHandler(BaseHTTPRequestHandler):
    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        params = urllib.parse.parse_qs(parsed.query)

        # 1. Local Offline QR Generator (/qr?data=...)
        if parsed.path.startswith("/qr"):
            data = params.get("data", [""])[0].strip()
            if not data or len(data) > 2048:
                self.send_response(400)
                self.end_headers()
                return

            qr = segno.make(data, error="m")
            buf = io.BytesIO()
            qr.save(buf, kind="svg", scale=8, border=2, xmldecl=False)
            svg_bytes = buf.getvalue()

            self.send_response(200)
            self.send_header("Content-Type", "image/svg+xml")
            self.send_header("Content-Length", str(len(svg_bytes)))
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            self.wfile.write(svg_bytes)
            return

        # 2. Local On-Demand Neural TTS (/tts?text=...)
        text = params.get("text", [""])[0].strip()
        if not text or len(text) > 120:
            self.send_response(400)
            self.end_headers()
            return

        filename = slugify(text)
        filepath = os.path.join(AUDIO_DIR, filename)

        if not os.path.exists(filepath):
            asyncio.run(edge_tts.Communicate(text, VOICE, rate="-5%").save(filepath))

        with open(filepath, "rb") as f:
            audio_bytes = f.read()

        self.send_response(200)
        self.send_header("Content-Type", "audio/mpeg")
        self.send_header("Content-Length", str(len(audio_bytes)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(audio_bytes)

if __name__ == "__main__":
    print("Ollie Local TTS + QR server listening on 0.0.0.0:8086")
    ThreadingHTTPServer(("0.0.0.0", 8086), LocalApiHandler).serve_forever()
