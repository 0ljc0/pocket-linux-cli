#!/bin/bash
set -euo pipefail
umask 077
vnc_pid=
xterm_pid=
session=

cleanup() {
    trap - EXIT
    for pid in "$xterm_pid" "$vnc_pid"; do
        if [ -n "$pid" ]; then kill "$pid" 2>/dev/null || true; fi
    done
    if [ -n "$xterm_pid" ]; then wait "$xterm_pid" 2>/dev/null || true; fi
    if [ -n "$vnc_pid" ]; then wait "$vnc_pid" 2>/dev/null || true; fi
    if [ -n "$session" ]; then rm -rf -- "$session"; fi
    echo __POCKET_DESKTOP_CLOSED__
}
trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
session="/tmp/pocket-vnc.$1"
mkdir -- "$session"

install -d /usr/local/bin
cat > /usr/local/bin/pocket-wechat <<'WECHAT_SCRIPT'
#!/bin/bash
set -euo pipefail
umask 077
log_dir="$HOME/.local/state/pocket-linux"
mkdir -p "$log_dir"
exec > >(tee "$log_dir/wechat.log") 2>&1
trap 'echo "操作失败（第 $LINENO 行），日志：$log_dir/wechat.log"' ERR

test -n "${DISPLAY:-}" && test -r "${XAUTHORITY:-}" || {
    echo '请从 Pocket Linux 的 VNC 终端运行此命令。'
    exit 1
}

if [ "$(dpkg-query -W -f='${Status}' wechat 2>/dev/null || true)" != 'install ok installed' ] ||
   ! command -v wechat >/dev/null; then
    export DEBIAN_FRONTEND=noninteractive
    echo '正在准备依赖并下载腾讯 Linux ARM64 微信，需要联网。'
    apt-get -o Acquire::Retries=2 -o APT::Update::Error-Mode=any update
    if ! command -v curl >/dev/null; then
        apt-get -y --no-install-recommends install ca-certificates curl
    fi
    package_dir=/var/cache/pocket-linux
    install -d -m 755 "$package_dir"
    package="$package_dir/WeChatLinux_arm64.deb"
    if [ ! -f "$package" ]; then
        trap 'rm -f -- "$package.part"' EXIT
        curl --fail --location --proto '=https' --retry 2 --connect-timeout 20 \
            --output "$package.part" https://dldir1v6.qq.com/weixin/Universal/Linux/WeChatLinux_arm64.deb
        test "$(dpkg-deb --field "$package.part" Package)" = wechat
        test "$(dpkg-deb --field "$package.part" Architecture)" = arm64
        chmod 644 "$package.part"
        mv -- "$package.part" "$package"
    fi
    dpkg-deb --field "$package" Package Version Architecture
    sha256sum "$package"
    apt-get -y --fix-broken --reinstall --no-install-recommends install "$package" fonts-noto-cjk
    test "$(dpkg-query -W -f='${Status}' wechat)" = 'install ok installed'
    rm -f -- "$package"
fi

echo "正在启动 Linux 微信，日志：$log_dir/wechat.log"
wechat
WECHAT_SCRIPT
chmod 755 /usr/local/bin/pocket-wechat

if ! command -v Xtigervnc >/dev/null || ! command -v tigervncpasswd >/dev/null ||
   ! command -v xterm >/dev/null || ! command -v xauth >/dev/null ||
   ! test -d /usr/share/fonts/X11/misc; then
    echo '正在下载 Ubuntu 图形组件，首次启动需要联网。'
    export DEBIAN_FRONTEND=noninteractive
    dpkg --configure -a
    apt-get -o Acquire::Retries=2 -o Acquire::http::Timeout=20 \
        -o Acquire::Languages=none -o APT::Update::Error-Mode=any update
    apt-get -o Acquire::Retries=2 -o Acquire::http::Timeout=20 \
        -y --no-install-recommends install tigervnc-standalone-server \
        tigervnc-tools xterm xauth xfonts-base
fi

printf '%s\n' "$1" | tigervncpasswd -f > "$session/passwd"
export DISPLAY=:1
export XAUTHORITY="$session/Xauthority"
touch "$XAUTHORITY"
xauth add "$DISPLAY" MIT-MAGIC-COOKIE-1 "$(mcookie)"
export LANG=C.UTF-8
Xtigervnc "$DISPLAY" -localhost -rfbport 5901 -SecurityTypes VncAuth \
    -PasswordFile "$session/passwd" -auth "$XAUTHORITY" -nolisten tcp \
    -geometry 960x600 -depth 24 -fp /usr/share/fonts/X11/misc -extension MIT-SHM &
vnc_pid=$!

# Android can provide the abstract X11 socket without a filesystem entry.
sleep 2
for ((attempt=0; attempt<5; attempt++)); do
    kill -0 "$vnc_pid" 2>/dev/null || { echo 'TigerVNC 启动失败。'; exit 1; }
    xterm -geometry 92x28+8+8 -title 'Pocket Linux - Ubuntu' \
        -e bash -c 'echo "Run pocket-wechat to install or launch WeChat."; exec bash' &
    xterm_pid=$!
    sleep 1
    if kill -0 "$xterm_pid" 2>/dev/null; then
        kill -0 "$vnc_pid" 2>/dev/null || exit 1
        echo __POCKET_DESKTOP_READY__
        wait "$vnc_pid"
        exit
    fi
    wait "$xterm_pid" 2>/dev/null || true
    xterm_pid=
done
echo '图形窗口未能启动。'
exit 1
