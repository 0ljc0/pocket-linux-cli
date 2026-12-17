import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:pocket_linux/main.dart';
import 'package:pocket_linux/chat_terminal.dart';
import 'package:xterm/xterm.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  const ch = MethodChannel('pocket_linux/cli');
  const security = MethodChannel('pocket_linux/security');
  final securityCalls = <MethodCall>[];
  final messenger =
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
  final calls = <MethodCall>[];
  setUp(() {
    calls.clear();
    securityCalls.clear();
    messenger.setMockMethodCallHandler(security, (call) async {
      securityCalls.add(call);
      return null;
    });
    messenger.setMockMethodCallHandler(ch, (call) async {
      calls.add(call);
      if (call.method == 'diagnostics') {
        return 'Android API 36 · arm64-v8a\nDNS';
      }
      if (call.method == 'write') return true;
      return null;
    });
  });
  tearDown(() {
    messenger.setMockMethodCallHandler(ch, null);
    messenger.setMockMethodCallHandler(security, null);
  });
  Future<void> emit(String method, Object args) async {
    await messenger.handlePlatformMessage(
      ch.name,
      ch.codec.encodeMethodCall(MethodCall(method, args)),
      (data) {},
    );
  }

  Future<void> phase(
    WidgetTester t,
    String name, {
    int id = 1,
    String? code,
    Uint8List? qr,
  }) async {
    await emit('state', {'phase': name, 'id': id, 'code': code, 'qr': qr});
    await t.pump();
  }

  void size(WidgetTester t) {
    t.view.devicePixelRatio = 1;
    t.view.physicalSize = const Size(360, 720);
    addTearDown(t.view.resetPhysicalSize);
    addTearDown(t.view.resetDevicePixelRatio);
  }

  testWidgets('automatic attach, QR refresh and stale event rejection', (
    t,
  ) async {
    size(t);
    await t.pumpWidget(const PocketLinuxApp());
    expect(calls.single.method, 'attach');
    await phase(t, 'unpack_32');
    expect(find.text('正在展开 Ubuntu'), findsOneWidget);
    final pixel = base64Decode(
      'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVQIW2P4//8/AwAI/AL+KDvXAAAAAElFTkSuQmCC',
    );
    await phase(t, 'qr', qr: pixel);
    expect(find.byType(Image), findsOneWidget);
    await t.tap(find.text('刷新二维码'));
    await t.pump();
    expect(calls.last.method, 'login');
    await phase(t, 'scanned', id: 2);
    await phase(t, 'qr', id: 1, qr: pixel);
    expect(find.byType(Image), findsNothing);
    expect(find.text('请在主手机上确认'), findsOneWidget);
    for (final s in [
      const Size(320, 560),
      const Size(760, 325),
      const Size(390, 860),
    ]) {
      t.view.physicalSize = s;
      await t.pump();
      expect(t.takeException(), isNull);
    }
    expect(calls.where((c) => c.method == 'attach').length, 1);
  });
  testWidgets('retry, diagnostics and explicit logout confirmation', (t) async {
    size(t);
    await t.pumpWidget(const PocketLinuxApp());
    await phase(t, 'error', code: 'DNS');
    await t.tap(find.text('重试'));
    await t.pump();
    expect(calls.last.method, 'start');
    await t.tap(find.text('查看诊断'));
    await t.pumpAndSettle();
    expect(find.text('运行诊断'), findsOneWidget);
    expect(find.text('复制诊断'), findsOneWidget);
    Navigator.of(t.element(find.text('运行诊断'))).pop();
    await t.pumpAndSettle();
    await phase(t, 'error', id: 2, code: 'CHALLENGE');
    expect(find.text('需要额外验证'), findsOneWidget);
    await t.tap(find.byTooltip('更多操作'));
    await t.pumpAndSettle();
    await t.tap(find.text('退出本机登录'));
    await t.pumpAndSettle();
    expect(calls.where((c) => c.method == 'logout'), isEmpty);
    await t.tap(find.text('退出登录'));
    await t.pumpAndSettle();
    expect(calls.last.method, 'logout');
  });
  testWidgets('split UTF8, mobile geometry, paste stays a draft', (t) async {
    size(t);
    await t.pumpWidget(const PocketLinuxApp());
    await phase(t, 'chat');
    await t.pump();
    final bytes = utf8.encode('收到中文');
    await emit('data', Uint8List.sublistView(bytes, 0, 4));
    await emit('data', Uint8List.sublistView(bytes, 4));
    await t.pump();
    final term = t.widget<TerminalView>(find.byType(TerminalView)).terminal;
    expect(term.buffer.getText(), contains('收到中文'));
    for (final s in [
      const Size(320, 555),
      const Size(390, 650),
      const Size(860, 335),
      const Size(720, 220),
      const Size(360, 720),
    ]) {
      t.view.physicalSize = s;
      await t.pump();
      await t.pump();
      expect(term.viewWidth, greaterThanOrEqualTo(64));
      expect(term.viewHeight, greaterThanOrEqualTo(18));
      expect(t.takeException(), isNull);
    }
    expect(calls.where((c) => c.method == 'resize'), isNotEmpty);
    await t.tap(find.byTooltip('编辑多行文字'));
    await t.pumpAndSettle();
    await t.enterText(find.byType(TextField), '第一行\n第二行');
    await t.tap(find.text('填入终端'));
    await t.pumpAndSettle();
    final writes = calls.where((c) => c.method == 'write');
    expect(
      utf8.decode(writes.last.arguments as Uint8List),
      '\x1b[200~第一行\n第二行\x1b[201~',
    );
    await t.tap(find.text('回车'));
    await t.pump();
    expect(utf8.decode(writes.last.arguments as Uint8List), '\r');
    await phase(t, 'stopped', id: 2);
    expect(find.byType(TerminalView), findsNothing);
    expect(find.text('恢复运行'), findsOneWidget);
  });
  testWidgets('frame requires visible TUI, resume keeps terminal and session', (
    t,
  ) async {
    size(t);
    await t.pumpWidget(const PocketLinuxApp());
    await emit('state', {'phase': 'chat', 'id': 8, 'run': 11});
    await emit('data', utf8.encode('\x1b[?1049h'));
    await t.pump();
    final term = t.widget<TerminalView>(find.byType(TerminalView)).terminal;
    final frames = calls.where((c) => c.method == 'frame');
    expect(frames, isEmpty);
    await emit('data', utf8.encode('WeChat\r\nCONVERS'));
    await t.pump();
    expect(frames, isEmpty);
    await emit('data', utf8.encode('ATIONS\r\nfixture'));
    await t.pump();
    expect(frames.single.arguments, {'id': 8, 'run': 11});
    await emit('data', utf8.encode('buffered'));
    await t.pump();
    expect(frames.length, 1);
    t.binding.handleAppLifecycleStateChanged(AppLifecycleState.inactive);
    t.binding.handleAppLifecycleStateChanged(AppLifecycleState.paused);
    await emit('frameRequest', {'id': 8, 'run': 12});
    await t.pump();
    expect(frames.length, 1);
    t.binding.handleAppLifecycleStateChanged(AppLifecycleState.inactive);
    t.binding.handleAppLifecycleStateChanged(AppLifecycleState.resumed);
    await t.pump();
    expect(frames.last.arguments, {'id': 8, 'run': 12});
    expect(frames.length, 2);
    expect(
      identical(
        t.widget<TerminalView>(find.byType(TerminalView)).terminal,
        term,
      ),
      isTrue,
    );
    expect(term.buffer.getText(), contains('buffered'));
    await emit('frameRequest', {'id': 7, 'run': 13});
    await t.pump();
    expect(frames.length, 2);
    expect(calls.where((c) => c.method == 'attach').length, 1);
    expect(
      calls.where((c) => ['start', 'repair', 'login'].contains(c.method)),
      isEmpty,
    );
  });

  testWidgets('late frame cannot acknowledge superseded session', (t) async {
    size(t);
    await t.pumpWidget(const PocketLinuxApp());
    await emit('state', {'phase': 'chat', 'id': 1, 'run': 1});
    await emit('data', utf8.encode('WeChat\r\nCONVERSATIONS'));
    await phase(t, 'stopped', id: 2);
    expect(calls.where((c) => c.method == 'frame'), isEmpty);
    expect(find.byType(TerminalView), findsNothing);
    await t.tap(find.text('恢复运行'));
    await t.pump();
    expect(calls.last.method, 'start');
  });

  testWidgets('repair needs confirmation and does not log out', (t) async {
    size(t);
    await t.pumpWidget(const PocketLinuxApp());
    await phase(t, 'error', code: 'VERSION');
    await t.tap(find.byTooltip('更多操作'));
    await t.pumpAndSettle();
    await t.tap(find.text('修复环境'));
    await t.pumpAndSettle();
    expect(calls.where((c) => c.method == 'repair'), isEmpty);
    await t.tap(find.text('修复环境'));
    await t.pumpAndSettle();
    expect(calls.last.method, 'repair');
    expect(calls.where((c) => c.method == 'logout'), isEmpty);
  });

  test('paste filters control characters and embedded escape sequences', () {
    expect(asDraft('a\r\nb\u001b[201~\x11'), '\x1b[200~a\nb[201~\x1b[201~');
  });


  testWidgets('terminal surface uses hardware keyboard only', (t) async {
    size(t);
    await t.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: ChatTerminal(
            terminal: Terminal(),
            send: (_) async {},
          ),
        ),
      ),
    );
    final view = t.widget<TerminalView>(find.byType(TerminalView));
    expect(view.hardwareKeyboardOnly, isTrue);
    expect(find.byTooltip('打开键盘'), findsOneWidget);
  });


  testWidgets('only a visible login QR enables screenshot protection', (t) async {
    size(t);
    await t.pumpWidget(const PocketLinuxApp());
    final pixel = base64Decode(
      'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVQIW2P4//8/AwAI/AL+KDvXAAAAAElFTkSuQmCC',
    );
    await phase(t, 'qr', qr: pixel);
    await t.pump();
    expect(
      securityCalls.last.arguments,
      {'enabled': true},
    );

    await phase(t, 'chat', id: 2);
    await t.pump();
    expect(
      securityCalls.last.arguments,
      {'enabled': false},
    );
  });
}
