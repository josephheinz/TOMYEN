import http.server, socketserver, json, os, hashlib
from pathlib import Path
from urllib.parse import urlparse

REPO = Path(r"C:\Users\unima\github\TOMYEN")
RES = REPO / "src/main/resources/assets/tomyen"
OVERHAUL = REPO / "docs/art-overhaul"
PORT = 8765

def file_md5(p: Path):
    if not p.exists(): return None
    return hashlib.md5(p.read_bytes()).hexdigest()

def build_live_status():
    cat = json.loads((OVERHAUL / "catalog.json").read_text(encoding="utf-8"))
    # Dynamically detect every completed 2D sprite by comparing MD5(before) vs MD5(current)!
    sprites_done = 0
    for s in cat["sprites_2d"]:
        rel = s["texture_file"]
        b_path = OVERHAUL / "before" / rel
        a_path = RES / rel
        b_h = file_md5(b_path)
        a_h = file_md5(a_path)
        changed = (b_h is not None and a_h is not None and b_h != a_h)
        s["changed"] = changed
        if changed:
            s["status"] = "done"
        if s["status"] == "done":
            sprites_done += 1
        # Concept sheet lookup
        bid = s.get("batch_id") or ""
        for ext in ("png", "jpg"):
            cp = OVERHAUL / "concepts/sprites" / f"{bid}.{ext}"
            if cp.exists():
                s["concept_url"] = f"/concepts/sprites/{bid}.{ext}"
                break

    def enrich_3d(items):
        done_cnt = 0
        for m in items:
            pm = m["primary_model"]
            b_h = file_md5(OVERHAUL / "before" / pm)
            a_h = file_md5(RES / pm)
            changed = (b_h is not None and a_h is not None and b_h != a_h)
            if not changed:
                for t in m.get("textures", []):
                    if isinstance(t, str) and t.startswith("tomyen:"):
                        trel = "textures/" + t[len("tomyen:"):] + ".png"
                        tb = file_md5(OVERHAUL / "before" / trel)
                        ta = file_md5(RES / trel)
                        if tb is not None and ta is not None and tb != ta:
                            changed = True
                            break
            m["changed"] = changed
            if changed:
                m["status"] = "done"
            if m["status"] == "done":
                done_cnt += 1
            mid = m["id"].replace("/", "_")
            rb = OVERHAUL / "renders/before" / f"{mid}.png"
            ra = OVERHAUL / "renders/after" / f"{mid}.png"
            if rb.exists(): m["before_render"] = f"/renders/before/{mid}.png"
            if ra.exists(): m["after_render"] = f"/renders/after/{mid}.png"
            for ext in ("png", "jpg"):
                cp = OVERHAUL / "concepts/models" / f"{mid}.{ext}"
                if cp.exists():
                    m["concept_url"] = f"/concepts/models/{mid}.{ext}"
                    break
            # Also check docs/concept-art/<id>_3d_concept.png
            if "concept_url" not in m:
                cp2 = REPO / "docs/concept-art" / f"{mid}_3d_concept.png"
                if cp2.exists():
                    m["concept_url"] = f"/concept-art/{mid}_3d_concept.png"
        return done_cnt

    i3d_done = enrich_3d(cat["models_3d_items"])
    b3d_done = enrich_3d(cat["models_3d_blocks"])

    cat["summary"]["sprites_2d_done"] = sprites_done
    cat["summary"]["sprites_2d_pending"] = cat["summary"]["sprites_2d_total"] - sprites_done
    cat["summary"]["models_3d_items_done"] = i3d_done
    cat["summary"]["models_3d_blocks_done"] = b3d_done
    return cat

class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        pass

    def send_file(self, p: Path):
        if not p.exists() or not p.is_file():
            self.send_error(404)
            return
        ext = p.suffix.lower()
        ctype = {
            ".html": "text/html; charset=utf-8",
            ".js": "application/javascript",
            ".css": "text/css",
            ".json": "application/json",
            ".png": "image/png",
            ".jpg": "image/jpeg",
            ".jpeg": "image/jpeg",
        }.get(ext, "application/octet-stream")
        data = p.read_bytes()
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        parsed = urlparse(self.path)
        path = parsed.path
        if path in ("/", "/index.html"):
            return self.send_file(OVERHAUL / "viewer.html")
        if path == "/api/catalog":
            data = json.dumps(build_live_status()).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return
        if path.startswith("/before/"):
            return self.send_file(OVERHAUL / "before" / path[len("/before/"):])
        if path.startswith("/after/"):
            return self.send_file(RES / path[len("/after/"):])
        if path.startswith("/concepts/"):
            return self.send_file(OVERHAUL / "concepts" / path[len("/concepts/"):])
        if path.startswith("/concept-art/"):
            return self.send_file(REPO / "docs/concept-art" / path[len("/concept-art/"):])
        if path.startswith("/renders/"):
            return self.send_file(OVERHAUL / "renders" / path[len("/renders/"):])
        self.send_error(404)

class ReusableTCPServer(socketserver.ThreadingTCPServer):
    allow_reuse_address = True

if __name__ == "__main__":
    print(f"TOMYEN Art Overhaul Viewer running at http://localhost:{PORT}", flush=True)
    with ReusableTCPServer(("127.0.0.1", PORT), Handler) as httpd:
        httpd.serve_forever()
