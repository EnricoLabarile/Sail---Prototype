# Copies index.html into the app's assets with android/inject.js added right after <head>.
# Usage: python3 copy_game.py index.html inject.js out/index.html
import sys

src, inject_path, out = sys.argv[1:4]
html = open(src, encoding='utf-8').read()
inject = open(inject_path, encoding='utf-8').read()
assert '<head>' in html, 'no <head> in index.html'
html = html.replace('<head>', '<head>\n' + inject, 1)
open(out, 'w', encoding='utf-8').write(html)
