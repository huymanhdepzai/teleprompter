"""Chép theme/tokens.css vào <style data-tokens>…</style> của mọi screens/*.dc.html.
Chạy lại mỗi khi sửa tokens.css:  python tools/inject-tokens.py
"""
import pathlib, re, sys
sys.stdout.reconfigure(encoding="utf-8")

root = pathlib.Path(__file__).resolve().parent.parent
tokens = (root / "theme" / "tokens.css").read_text(encoding="utf-8").strip()
pattern = re.compile(r"<style data-tokens>.*?</style>", re.S)
for f in sorted((root / "screens").glob("*.dc.html")):
    html = f.read_text(encoding="utf-8")
    if not pattern.search(html):
        print(f"bỏ qua (chưa phải v2): {f.name}")
        continue
    f.write_text(pattern.sub(lambda _: f"<style data-tokens>\n{tokens}\n</style>", html), encoding="utf-8")
    print(f"đã cập nhật: {f.name}")
