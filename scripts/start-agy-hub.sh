#!/data/data/com.termux/files/usr/bin/bash
# Standalone helper script (optional; v3.0 APK runs the same logic inline automatically).
# Usage: ./start-agy-hub.sh [auto|restart]
export HOME="/data/data/com.termux/files/home"
export PREFIX="/data/data/com.termux/files/usr"
export PATH="$HOME/.local/bin:$HOME/.agy/bin:$PREFIX/bin:$PATH"

MODE="${1:-auto}"
LOG="$HOME/.cache/agy-hub.log"
PIDFILE="$HOME/.cache/agy-hub.pid"
mkdir -p "$HOME/.cache"
ESC=$(printf '\033')

find_token() {
  [ -f "$LOG" ] || return 1
  sed "s/${ESC}\[[0-9;]*[a-zA-Z]//g" "$LOG" | tr -d '\r' | grep -Eo 'http://(localhost|127\.0\.0\.1):4400/#t=[^[:space:]"'\''<>]+' | tail -n 1
}

find_auth() {
  [ -f "$LOG" ] || return 1
  sed "s/${ESC}\[[0-9;]*[a-zA-Z]//g" "$LOG" | tr -d '\r' | grep -Eo 'https://accounts\.google\.com/[^[:space:]"'\''<>]+' | tail -n 1
}

port_open() {
  (: < /dev/tcp/127.0.0.1/4400) 2>/dev/null
}

stop_existing() {
  if [ -f "$PIDFILE" ]; then
    OLD_PID=$(cat "$PIDFILE" 2>/dev/null || true)
    [ -n "$OLD_PID" ] && kill "$OLD_PID" 2>/dev/null || true
  fi
  for p in /proc/[0-9]*; do
    pid="${p#/proc/}"
    [ "$pid" = "$$" ] && continue
    cmd="$(tr '\0' ' ' < "$p/cmdline" 2>/dev/null || true)"
    case "$cmd" in
      *agy*" --hub"*)
        case "$cmd" in
          *"/bash "*|*"bash -c"*) ;;
          *) kill "$pid" 2>/dev/null || true ;;
        esac
        ;;
    esac
  done
  for i in 1 2 3 4 5 6 7 8; do
    port_open || break
    sleep 0.25
  done
}

AGY_BIN="$(command -v agy 2>/dev/null || true)"
if [ -z "$AGY_BIN" ]; then
  echo "ERR=AGY_NOT_FOUND"
  exit 127
fi

if [ "$MODE" = "restart" ]; then
  stop_existing
elif port_open; then
  T="$(find_token || true)"
  if [ -n "$T" ]; then
    echo "TOKEN_URL=$T"
    exit 0
  fi
  echo "STATUS=RUNNING_NO_LOG"
  exit 0
fi

: > "$LOG"
cd "$HOME/work" 2>/dev/null || cd "$HOME"
nohup "$AGY_BIN" --hub > "$LOG" 2>&1 < /dev/null &
PID=$!
echo "$PID" > "$PIDFILE"
disown "$PID" 2>/dev/null || true

i=0
while [ "$i" -lt 60 ]; do
  T="$(find_token || true)"
  if [ -n "$T" ]; then
    j=0
    while [ "$j" -lt 12 ]; do
      port_open && break
      sleep 0.25
      j=$((j + 1))
    done
    echo "TOKEN_URL=$T"
    exit 0
  fi
  A="$(find_auth || true)"
  if [ -n "$A" ]; then
    echo "AUTH_URL=$A"
    exit 0
  fi
  if ! kill -0 "$PID" 2>/dev/null; then
    echo "ERR=EXITED"
    tail -n 6 "$LOG" 2>/dev/null || true
    exit 1
  fi
  sleep 0.25
  i=$((i + 1))
done

if port_open; then
  echo "STATUS=RUNNING_NO_TOKEN"
  exit 0
fi
echo "ERR=TIMEOUT"
tail -n 6 "$LOG" 2>/dev/null || true
exit 1
