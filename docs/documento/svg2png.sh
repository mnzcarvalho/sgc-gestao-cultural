#!/bin/bash
# Uso: svg2png.sh entrada.svg saida.png larguraFinal
# Converte SVG em PNG com o Chrome headless, mantendo a proporção.
in="$1"; out="$2"; w="${3:-1800}"
read W H < <(head -c 300 "$in" | sed -E 's/.*width="([0-9.]+)" height="([0-9.]+)".*/\1 \2/')
h=$(awk -v W="$W" -v H="$H" -v w="$w" 'BEGIN{printf "%d", H*w/W+0.5}')
dir=$(cd "$(dirname "$in")" && pwd -W)
html="$dir/_tmp_$(basename "$in").html"
printf '<html><body style="margin:0;background:#fff"><img src="%s" style="width:%spx;height:%spx;display:block"></body></html>' "$(basename "$in")" "$w" "$h" > "$html"
"/c/Program Files/Google/Chrome/Application/chrome.exe" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
  --window-size="$w,$h" --screenshot="$(cd "$(dirname "$out")" && pwd -W)/$(basename "$out")" "file:///$html" >/dev/null 2>&1
rm -f "$html"
ls -la "$out"
