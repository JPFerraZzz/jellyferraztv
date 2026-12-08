#!/bin/sh
# Troca o logótipo de arranque do Jellyfin web pela montanha FerrazTV.
# Uso, no servidor: sudo sh logo-montanha.sh          (aplicar)
#                   sudo sh logo-montanha.sh desfazer
# Uma atualização do Jellyfin repõe a página: basta correr outra vez.
set -eu
svg="%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 400 300'%3E%3Cpath d='M10 270L120 150L200 270Z' fill='%235b21b6'/%3E%3Cpath d='M250 270L330 160L395 270Z' fill='%234c1d95'/%3E%3Cpath d='M70 270L200 40V270Z' fill='%23a78bfa'/%3E%3Cpath d='M200 40L330 270H200Z' fill='%235b21b6'/%3E%3Cpath d='M200 40L168 98L186 88L200 108L216 86L232 98Z' fill='%23fff'/%3E%3C/svg%3E"
estilo="<style id=\"ftv-splash\">.splashLogo{background-image:url(\"data:image/svg+xml,$svg\")!important}</style>"

alterar() { # $1 = ficheiro, $2 = aplicar ou desfazer
  [ -f "$1.ftv-original" ] || cp -p "$1" "$1.ftv-original"
  sed -i 's|<style id="ftv-splash">[^<]*\(<[^/][^<]*\)*</style>||g' "$1"
  sed -i 's|<style id="ftv-splash">.*</style></head>|</head>|' "$1"
  if [ "$2" = aplicar ]; then
    esc=$(printf '%s' "$estilo" | sed 's/[&|\\]/\\&/g')
    sed -i "s|</head>|$esc</head>|" "$1"
  fi
}
modo=aplicar; [ "${1:-}" = desfazer ] && modo=desfazer

for f in /usr/share/jellyfin/web/index.html /usr/lib/jellyfin/bin/jellyfin-web/index.html; do
  if [ -f "$f" ]; then alterar "$f" "$modo"; echo "$modo: $f"; exit 0; fi
done
c=$(docker ps --format '{{.Names}} {{.Image}}' 2>/dev/null | grep -i jellyfin | head -1 | cut -d' ' -f1 || true)
if [ -n "$c" ]; then
  for f in /jellyfin/jellyfin-web/index.html /usr/share/jellyfin/web/index.html; do
    if docker exec "$c" test -f "$f"; then
      t=$(mktemp -d); docker cp "$c:$f" "$t/index.html"
      [ -f /root/jellyfin-index.ftv-original ] || cp "$t/index.html" /root/jellyfin-index.ftv-original
      alterar "$t/index.html" "$modo"; docker cp "$t/index.html" "$c:$f"; rm -rf "$t"
      echo "$modo: contentor $c, $f"; exit 0
    fi
  done
fi
echo "Não encontrei o index.html do Jellyfin. Nada foi alterado." >&2; exit 1
