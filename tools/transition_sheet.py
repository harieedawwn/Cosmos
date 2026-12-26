#!/usr/bin/env python3
"""Draws every transition with WebGL (GL ES 2 rules) in headless Edge and checks the ends.

Run after `./gradlew :core:engine:testDebugUnitTest --tests '*TransitionShadersTest'`, which
writes the programs. Progress 0 (and 0.001) must show A, progress 1 (and 0.999) must show B.
Writes the sheet of every transition at 0.5 to the path given (default docs/ref/p04-transitions.png).
"""
import base64, html, json, os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

root = Path(__file__).resolve().parent.parent
frags = sorted((root / "core/engine/build/transitions").glob("*.frag"))
if not frags:
    sys.exit("no programs: run the TransitionShadersTest first")
out = Path(sys.argv[1]) if len(sys.argv) > 1 else root / "docs/ref/p04-transitions.png"
browser = next((p for p in [
    shutil.which("msedge"), shutil.which("chrome"),
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
] if p and os.path.exists(p)), None) or sys.exit("no Edge or Chrome")
shaders = [{"id": f.stem.split("-", 1)[1], "src": f.read_text(encoding="utf-8")} for f in frags]

page = """<!doctype html><meta charset="utf-8"><pre id="out"></pre><script>
const W = 192, H = 108, shaders = %s;
const c = document.createElement('canvas'); c.width = W; c.height = H;
const gl = c.getContext('webgl', {premultipliedAlpha: false, preserveDrawingBuffer: true});
function picture(kind) {
  const p = document.createElement('canvas'); p.width = W; p.height = H;
  const x = p.getContext('2d');
  const g = x.createLinearGradient(0, 0, W, H);
  g.addColorStop(0, kind ? '#0b3d91' : '#ffb347'); g.addColorStop(1, kind ? '#3ddc97' : '#c2185b');
  x.fillStyle = g; x.fillRect(0, 0, W, H);
  x.fillStyle = kind ? '#fff' : '#111';
  for (let i = 0; i < 6; i++) x.fillRect(i * 34 + (kind ? 14 : 0), kind ? 70 : 12, 16, 24);
  x.font = 'bold 52px sans-serif'; x.fillText(kind ? 'B' : 'A', kind ? 120 : 40, 68);
  return p;
}
function texture(unit, image) {
  const t = gl.createTexture(); gl.activeTexture(gl.TEXTURE0 + unit); gl.bindTexture(gl.TEXTURE_2D, t);
  gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, image);
  for (const [k, v] of [[gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE],
       [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
}
const A = picture(0), B = picture(1); texture(0, A); texture(1, B);
const buffer = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1,-1, 1,-1, -1,1, 1,1]), gl.STATIC_DRAW);
function compile(type, src) {
  const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s);
  if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw gl.getShaderInfoLog(s);
  return s;
}
const vertex = 'attribute vec2 p; varying vec2 vTex; void main(){ vTex = p*0.5+0.5; gl_Position = vec4(p,0.,1.); }';
const flat = 'precision highp float; uniform sampler2D uA; varying vec2 vTex; void main(){ gl_FragColor = texture2D(uA, vTex); }';
function program(frag) {
  const p = gl.createProgram();
  gl.attachShader(p, compile(gl.VERTEX_SHADER, vertex)); gl.attachShader(p, compile(gl.FRAGMENT_SHADER, frag));
  gl.bindAttribLocation(p, 0, 'p'); gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw gl.getProgramInfoLog(p);
  return p;
}
function draw(p, progress, type) {
  gl.useProgram(p);
  const u = n => gl.getUniformLocation(p, n);
  gl.uniform1i(u('uA'), 0); gl.uniform1i(u('uB'), 1); gl.uniform1f(u('uProgress'), progress);
  gl.uniform4f(u('uRegion'), 0, 0, 1, 1); gl.uniform1f(u('uAspect'), W / H);
  gl.uniform1i(u('uType'), type); gl.uniform1f(u('uTime'), 3.3);
  gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
  gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
  const px = new Uint8Array(W * H * 4); gl.readPixels(0, 0, W, H, gl.RGBA, gl.UNSIGNED_BYTE, px);
  return px;
}
const still = program(flat);
const refA = draw(still, 0, 0);
gl.useProgram(still); gl.uniform1i(gl.getUniformLocation(still, 'uA'), 1);
gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
const refB = new Uint8Array(W * H * 4); gl.readPixels(0, 0, W, H, gl.RGBA, gl.UNSIGNED_BYTE, refB);
const diff = (a, b) => { let s = 0, m = 0; for (let i = 0; i < a.length; i++) { const d = Math.abs(a[i]-b[i]); s += d; m = Math.max(m, d); } return [s / a.length, m]; };
const COLS = 6, sheet = document.createElement('canvas');
sheet.width = COLS * W; sheet.height = Math.ceil(shaders.length / COLS) * (H + 16);
const x = sheet.getContext('2d'); x.fillStyle = '#000'; x.fillRect(0, 0, sheet.width, sheet.height);
const report = [];
shaders.forEach((s, i) => {
  const row = {id: s.id};
  try {
    const type = +s.src.match(/uType=(-?\\d+)/)[1];
    const p = program(s.src);
    row.a0 = diff(draw(p, 0, type), refA); row.b1 = diff(draw(p, 1, type), refB);
    row.a1 = diff(draw(p, 0.001, type), refA); row.b9 = diff(draw(p, 0.999, type), refB);
    draw(p, 0.5, type);
    const cx = (i %% COLS) * W, cy = Math.floor(i / COLS) * (H + 16);
    x.drawImage(c, cx, cy); x.fillStyle = '#fff'; x.font = '12px sans-serif'; x.fillText(s.id, cx + 4, cy + H + 12);
  } catch (e) { row.error = String(e); }
  report.push(row);
});
document.getElementById('out').textContent = JSON.stringify({report, png: sheet.toDataURL('image/png')});
</script>""" % json.dumps(shaders).replace("</", "<\\/")

with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
    file = Path(tmp) / "sheet.html"
    file.write_text(page, encoding="utf-8")
    dom = subprocess.run(
        [browser, "--headless=new", f"--user-data-dir={tmp}/profile", "--enable-unsafe-swiftshader",
         "--virtual-time-budget=60000", "--dump-dom", file.as_uri()],
        capture_output=True, text=True, encoding="utf-8", timeout=240,
    ).stdout
found = re.search(r'<pre id="out">(.*?)</pre>', dom, re.S)
if not found or not found[1]:
    sys.exit("the page drew nothing (no WebGL?)")
result = json.loads(html.unescape(found[1]))
bad = []
for row in result["report"]:
    if "error" in row:
        bad.append(f"{row['id']}: {row['error'].strip()[:300]}")
        continue
    # Exact ends; just inside them nearly the same picture (a few noise pixels may differ).
    for key, mean in (("a0", 0.6), ("b1", 0.6), ("a1", 4.0), ("b9", 4.0)):
        if row[key][0] > mean:
            bad.append(f"{row['id']} {key}: mean difference {row[key][0]:.2f}, max {row[key][1]}")
out.parent.mkdir(parents=True, exist_ok=True)
out.write_bytes(base64.b64decode(result["png"].split(",", 1)[1]))
print("\n".join(bad) or f"ok: {len(result['report'])} transitions start on A and end on B")
print(out)
sys.exit(1 if bad else 0)
