#!/usr/bin/env python3
"""Test the real ARM64 executable against an isolated, artificial offline archive.
No QR request, external account, or message transmission. Linux only."""
import base64, fcntl, json, os, pathlib, platform, pty, re, select, shutil, signal, struct, subprocess, tempfile, termios, time

binary=pathlib.Path(__file__).resolve().parents[1]/'android/app/src/main/assets/wechat-arm64'
cmd=[] if platform.machine() in ('arm64','aarch64') else [shutil.which("qemu-aarch64") or "qemu-aarch64"]
cmd.append(str(binary))
def zeros(n):return base64.b64encode(bytes(n)).decode()
def put(p,obj):p.write_text(json.dumps(obj),encoding="utf8")

with tempfile.TemporaryDirectory() as d:
    os.environ['HOME']=d
    cmd.extend(['--config-dir',d,'--profile','tablet'])
    def run(arg):
        return subprocess.check_output(cmd+[arg],timeout=20,stderr=subprocess.PIPE).decode()
    assert 'wechat-cli 0.3.0' in run('version')
    assert json.loads(run('status'))['logged_in'] is False
    print('PASS: version, logged_out on empty profile')
    here=pathlib.Path(d)/'native'
    (here/'batches').mkdir(exist_ok=True,parents=True)
    put(here/'state.json',{'account':{'host':'long.weixin.qq.com','profile':'android-tablet','username':'fixture','device':zeros(16),'uin':1,'cookie':'','session_key':zeros(16),'request_key':zeros(24),'response_key':zeros(24)}})
    put(here/'batches'/'00000000001234567890-a.json',{'owner':'fixture','messages':[{'from':'peer','to':'fixture','peer':'peer','timestamp':1000,'id':'1','type':1,'text':'sample42'}]})
    assert json.loads(run('status'))['logged_in'] is True
    master,slave=pty.openpty()
    def resize(w,h):fcntl.ioctl(master,termios.TIOCSWINSZ,struct.pack('HHHH',h,w,0,0))
    resize(80,26)
    def start():
        os.setsid()
        fcntl.ioctl(0,termios.TIOCSCTTY,0)
    proc=subprocess.Popen(cmd+['tui','--offline'],stdin=slave,stdout=slave,stderr=slave,preexec_fn=start,env={'HOME':d,'PATH':os.environ['PATH'],'LANG':'C.UTF-8','TERM':'tmux-256color','COLORTERM':'truecolor','COLORFGBG':'15;0','GOMAXPROCS':'2'})
    os.close(slave)
    def expect(pattern,tm=15):
        end=time.monotonic()+tm
        out=b''
        while time.monotonic()<end:
            if select.select([master],[],[],.2)[0]:
                try:part=os.read(master,65536)
                except OSError:break
                if not part:break
                out+=part
                if pattern in out:return out
        raise AssertionError((pattern,repr(out[-300:])))
    try:
        first=expect(b'sample42')
        assert b'\x1b[?1049h' in first
        assert b'\x1b]11;?' not in first and b'\x1b[6n' not in first
        assert b'CONVERSATIONS' in first and b'WeChat' in first
        assert b'38;2;' in first
        print('PASS: real PTY, truecolor, alternate screen, offline conversation, no OSC delay')
        resize(40,26)
        expect(b'Resize the terminal')
        resize(68,22)
        expect(b'sample42')
        print('PASS: resize 80x26 -> 40x26 (upstream warning) -> 68x22')
        os.write(master,'\x1b[200~中文草稿\n第二行\x1b[201~'.encode())
        expect('第二行'.encode())
        print('PASS: Chinese multiline paste without sending')
        os.write(master,b'\x11')
        assert proc.wait(timeout=10)==0
        print('PASS: Ctrl+Q and clean exit')
    finally:
        if proc.poll() is None:
            os.killpg(proc.pid,signal.SIGKILL)
            proc.wait()
        os.close(master)
    run('logout')
    assert json.loads(run('status'))['logged_in'] is False and not (here/'state.json').exists()
    assert list((here/'batches').glob('*.json'))
    print('PASS: logout removes test state but keeps synthetic archive')
