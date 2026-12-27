#!/data/data/com.termux/files/usr/bin/bash
export HOME="/data/data/com.termux/files/home"
export PATH="$HOME/.local/bin:/data/data/com.termux/files/usr/bin:$PATH"

# Check if port 4400 is already listening (pure bash, zero extra dependencies)
if (: < /dev/tcp/127.0.0.1/4400) 2>/dev/null; then
  exit 0
fi

mkdir -p "$HOME/.cache"
cd "$HOME/work" || cd "$HOME"
nohup "$HOME/.local/bin/agy" --hub > "$HOME/.cache/agy-hub.log" 2>&1 < /dev/null &
disown
