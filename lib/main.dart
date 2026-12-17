import 'dart:async';
import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:xterm/xterm.dart';

import 'chat_terminal.dart';
import 'device_page.dart' show DevicePage;
import 'pairing.dart';

void main() => runApp(const PocketLinuxApp());

class PocketLinuxApp extends StatelessWidget {
  const PocketLinuxApp({super.key});
  @override
  Widget build(BuildContext context) {
    final palette = ColorScheme.fromSeed(
      seedColor: const Color(0xff00694e),
      brightness: Brightness.light,
    );
    return MaterialApp(
      title: '终端版微信 · 实验版',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: true,
        colorScheme: palette.copyWith(primary: const Color(0xff06684d)),
        scaffoldBackgroundColor: const Color(0xfff2f6f4),
        appBarTheme: const AppBarTheme(
          backgroundColor: Color(0xfff2f6f4),
          surfaceTintColor: Colors.transparent,
          foregroundColor: Color(0xff17352d),
        ),
        filledButtonTheme: FilledButtonThemeData(
          style: FilledButton.styleFrom(
            minimumSize: const Size(96, 50),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(14),
            ),
          ),
        ),
      ),
      home: const SessionPage(),
    );
  }
}

class _TerminalText implements Sink<String> {
  _TerminalText(this.terminal);
  final Terminal terminal;
  @override
  void add(String data) => terminal.write(data);
  @override
  void close() {}
}

class SessionPage extends StatefulWidget {
  const SessionPage({super.key});
  @override
  State<SessionPage> createState() => _SessionPageState();
}

class _SessionPageState extends State<SessionPage> with WidgetsBindingObserver {
  static const channel = MethodChannel('pocket_linux/cli');
  static const securityChannel = MethodChannel('pocket_linux/security');
  String phase = 'device';
  String? code;
  int epoch = -1;
  Uint8List? qr;
  Terminal? term;
  ByteConversionSink? decoder;
  bool get chat => phase == 'chat';
  bool get stopped => phase == 'signedOut' || phase == 'stopped';
  int lastNotice = 0;
  int? measuring;
  bool listSeen = false;
  bool queued = false;
  bool foreground = true;

  // The alternate-screen escape alone can precede the first actual view.
  // Acknowledge after a frame with rendered TUI content, not on method receipt.
  void _checkFrame() {
    if (queued || measuring == null || !foreground || !chat) return;
    queued = true;
    WidgetsBinding.instance.addPostFrameCallback((_) {
      queued = false;
      final token = measuring;
      final terminal = term;
      if (!mounted ||
          !foreground ||
          token == null ||
          terminal == null ||
          !chat ||
          terminal.viewWidth < 64 ||
          terminal.viewHeight < 18 ||
          ModalRoute.of(context)?.isCurrent != true) {
        return;
      }
      if (!listSeen) {
        final text = terminal.buffer.getText();
        if (!text.contains('CONVERSATIONS') || !text.contains('WeChat')) return;
        listSeen = true;
      }
      measuring = null;
      unawaited(_ackFrame(epoch, token));
    });
    WidgetsBinding.instance.ensureVisualUpdate();
  }

  Future<void> _setWindowSecure(bool enabled) async {
    try {
      await securityChannel.invokeMethod<void>(
        'setSecure',
        {'enabled': enabled},
      );
    } on PlatformException {
      // Security bridge failures must not interrupt the terminal session.
    } on MissingPluginException {
      // Allows the Flutter layer to run against an older Android host.
    }
  }

  Future<void> _ackFrame(int id, int run) async {
    try {
      await channel.invokeMethod<void>('frame', {'id': id, 'run': run});
    } on Exception {
      // A missing diagnostic channel must not interrupt an interactive terminal.
    }
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    foreground = state == AppLifecycleState.resumed;
    if (foreground) {
      unawaited(_setWindowSecure(phase == 'qr' && qr != null));
      _checkFrame();
    }
  }

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    final lifecycle = WidgetsBinding.instance.lifecycleState;
    foreground = lifecycle == null || lifecycle == AppLifecycleState.resumed;
    channel.setMethodCallHandler(_event);
    unawaited(_command('attach'));
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    channel.setMethodCallHandler(null);
    _discard();
    super.dispose();
  }

  void _discard() {
    measuring = null;
    listSeen = false;
    term?.onOutput = null;
    term?.onResize = null;
    decoder?.close();
    decoder = null;
    term = null;
  }

  Future<void> _event(MethodCall call) async {
    if (!mounted) return;
    if (call.method == 'frameRequest') {
      final request = call.arguments as Map;
      if (chat && request['id'] == epoch) {
        measuring = request['run'] as int?;
        _checkFrame();
      }
      return;
    }
    if (call.method == 'data') {
      if (chat) {
        decoder?.add(call.arguments as Uint8List);
        _checkFrame();
      }
      return;
    }
    if (call.method != 'state') return;
    final value = call.arguments as Map;
    final id = value['id'] as int;
    if (id < epoch) return;
    final next = value['phase'] as String;
    if (next != 'chat' || id != epoch) _discard();
    if (next == 'chat' && term == null) {
      final target = Terminal(maxLines: 800);
      target.onOutput = (s) => unawaited(_send(s));
      target.onResize = (w, h, _, _) => unawaited(_resize(w, h));
      decoder = const Utf8Decoder(
        allowMalformed: true,
      ).startChunkedConversion(_TerminalText(target));
      term = target;
      measuring = value['run'] as int?;
    }
    final previous = qr;
    setState(() {
      epoch = id;
      phase = next;
      code = value['code'] as String?;
      qr = value['qr'] as Uint8List?;
    });
    // Only the actual QR-code screen is protected. Once the QR disappears,
    // screenshots and screen sharing are available in chat and other pages.
    unawaited(_setWindowSecure(next == 'qr' && value['qr'] is Uint8List));
    if (chat) _checkFrame();
    if (previous != null && !identical(previous, qr)) {
      unawaited(MemoryImage(previous).evict());
    }
  }

  Future<void> _command(String op) async {
    try {
      await channel.invokeMethod<void>(op);
    } on Exception {
      if (mounted) {
        setState(() {
          phase = 'error';
          code = 'BRIDGE';
          qr = null;
        });
      }
    }
  }

  Future<void> _send(String data) async {
    if (!chat || data.isEmpty) return;
    try {
      final accepted = await channel.invokeMethod<bool>(
        'write',
        utf8.encode(data),
      );
      if (accepted != true) _notice('输入未送达终端，请检查当前会话');
    } on Exception {
      _notice('终端连接中断');
    }
  }

  Future<void> _resize(int cols, int rows) async {
    if (!chat) return;
    try {
      await channel.invokeMethod<void>('resize', {'cols': cols, 'rows': rows});
    } on Exception {
      _notice('窗口调整失败，请重新打开终端');
    }
  }

  void _notice(String text) {
    if (!mounted) return;
    final now = DateTime.now().millisecondsSinceEpoch;
    if (now - lastNotice < 650) return;
    lastNotice = now;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(text)));
  }

  Future<bool> _confirm(String title, String message, String action) async {
    return await showDialog<bool>(
          context: context,
          builder: (ctx) => AlertDialog(
            title: Text(title),
            content: Text(message),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx, false),
                child: const Text('取消'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(ctx, true),
                child: Text(action),
              ),
            ],
          ),
        ) ??
        false;
  }

  Future<void> _diagnostics() async {
    String report;
    try {
      report = await channel.invokeMethod<String>('diagnostics') ?? '没有可用的诊断记录';
    } on Exception {
      _notice('无法读取运行诊断');
      return;
    }
    if (!mounted) return;
    await showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: (ctx) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(22, 0, 22, 18),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                '运行诊断',
                style: TextStyle(fontSize: 22, fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 6),
              const Text(
                '包含启动耗时、设备参数、运行阶段与错误码。请勿分享登录码或聊天画面。',
                style: TextStyle(height: 1.45),
              ),
              const SizedBox(height: 12),
              Flexible(
                child: Container(
                  width: double.infinity,
                  padding: const EdgeInsets.all(14),
                  constraints: BoxConstraints(
                    maxHeight: MediaQuery.sizeOf(ctx).height * .5,
                  ),
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(14),
                    color: const Color(0xff102e29),
                  ),
                  child: SingleChildScrollView(
                    child: SelectableText(
                      report,
                      style: const TextStyle(
                        fontSize: 12,
                        fontFamily: 'monospace',
                        height: 1.6,
                        color: Color(0xffd5f4e8),
                      ),
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 12),
              Wrap(
                spacing: 12,
                runSpacing: 6,
                children: [
                  OutlinedButton.icon(
                    onPressed: () async {
                      try {
                        final ok = await channel.invokeMethod<bool>('export');
                        if (ok == true) _notice('已导出诊断文件');
                      } on Exception {
                        _notice('导出失败，可改用复制诊断');
                      }
                    },
                    icon: const Icon(Icons.file_download_outlined),
                    label: const Text('导出文件'),
                  ),
                  FilledButton.icon(
                    onPressed: () async {
                      await Clipboard.setData(ClipboardData(text: report));
                      if (ctx.mounted) Navigator.pop(ctx);
                      _notice('已复制脱敏诊断');
                    },
                    icon: const Icon(Icons.copy_rounded, size: 17),
                    label: const Text('复制诊断'),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  Future<void> _choose(String op) async {
    if (op == 'diagnostics') {
      await _diagnostics();
      return;
    }
    if (op == 'lab') {
      if (stopped) {
        await Navigator.push(
          context,
          MaterialPageRoute<void>(builder: (_) => const DevicePage()),
        );
      }
      return;
    }
    if (op == 'help') {
      showAboutDialog(
        context: context,
        applicationName: '终端版微信 · 实验版',
        applicationVersion: '0.2.0-fast.2  ·  ARM64',
        children: const [
          Text(
            '本机运行第三方 wechat-cli，使用实验性平板登录。其他设备能否同时在线和可同步的历史范围由微信决定。遇到陌生登录提示请取消。',
          ),
          SizedBox(height: 12),
          Text('用上下键选择会话。搜索后按回车进入聊天，编辑按钮可输入中文或粘贴多行文字。核对当前会话后按回车发送。横屏可以显示更多内容。'),
          SizedBox(height: 12),
          Text('停止运行会保留登录状态。退出本机登录会清除凭据、保留存档。清除应用数据会删除本机文件。后台或锁屏时可能停止同步。'),
        ],
      );
      return;
    }
    if (op == 'logout' &&
        !await _confirm(
          '退出本机登录？',
          '将停止微信并清除本机登录凭据，保留聊天存档。主手机上的设备授权需要另行管理。',
          '退出登录',
        )) {
      return;
    }
    if (op == 'repair' &&
        !await _confirm(
          '重新展开运行环境？',
          '将从安装包重新展开 Ubuntu 和微信 CLI，保留本机登录信息和聊天存档。',
          '修复环境',
        )) {
      return;
    }
    if (op == 'login' &&
        chat &&
        !await _confirm('重新扫码？', '当前终端将停止。新授权通过后才会替换现有登录信息。', '重新扫码')) {
      return;
    }
    if (mounted) await _command(op);
  }

  @override
  Widget build(BuildContext context) {
    PopupMenuItem<String> item(String key, IconData icon, String label) =>
        PopupMenuItem(
          value: key,
          child: Row(
            children: [
              Icon(icon, size: 19, color: const Color(0xff275d4d)),
              const SizedBox(width: 14),
              Text(label),
            ],
          ),
        );
    return Scaffold(
      backgroundColor: chat ? const Color(0xff10191d) : null,
      appBar: AppBar(
        backgroundColor: chat ? const Color(0xff102c28) : null,
        foregroundColor: chat ? Colors.white : null,
        toolbarHeight: chat ? 44 : 58,
        titleSpacing: 18,
        title: Row(
          children: [
            Icon(
              Icons.terminal_rounded,
              size: 24,
              color: chat ? const Color(0xff83e1b1) : const Color(0xff00664e),
            ),
            const SizedBox(width: 10),
            Flexible(
              child: Text(
                '终端版微信',
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  fontWeight: FontWeight.w700,
                  fontSize: 19,
                ),
              ),
            ),
            if (!chat) ...[
              const SizedBox(width: 6),
              const Text(
                '实验版',
                style: TextStyle(
                  fontFamily: 'monospace',
                  fontSize: 12,
                  color: Color(0xff567469),
                ),
              ),
            ],
          ],
        ),
        actions: [
          if (chat)
            IconButton(
              tooltip: '重试同步',
              onPressed: () => _send('\x1bs'),
              icon: const Icon(Icons.sync_rounded, size: 20),
            ),
          PopupMenuButton<String>(
            tooltip: '更多操作',
            onSelected: _choose,
            icon: const Icon(Icons.more_horiz_rounded),
            itemBuilder: (_) => [
              if (!stopped) item('stop', Icons.stop_circle_outlined, '停止运行'),
              if (stopped) item('lab', Icons.devices_rounded, '设备与图形实验室'),
              if (chat || phase == 'error')
                item('login', Icons.qr_code_rounded, '重新扫码'),
              item('diagnostics', Icons.monitor_heart_outlined, '查看诊断'),
              item('repair', Icons.build_outlined, '修复环境'),
              item('help', Icons.help_outline_rounded, '使用说明'),
              if (phase != 'signedOut')
                item('logout', Icons.logout_rounded, '退出本机登录'),
            ],
          ),
          const SizedBox(width: 6),
        ],
      ),
      body: SafeArea(
        top: false,
        child: chat && term != null
            ? ChatTerminal(key: ValueKey(epoch), terminal: term!, send: _send)
            : PairingPage(phase: phase, code: code, qr: qr, onAction: _choose),
      ),
    );
  }
}
