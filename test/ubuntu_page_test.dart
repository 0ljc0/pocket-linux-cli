import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:pocket_linux/ubuntu_page.dart';

void main() {
  testWidgets('Open WeChat shows the viewer once the desktop is ready', (
    tester,
  ) async {
    const channel = MethodChannel('pocket_linux/ubuntu');
    final messenger =
        TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
    final calls = <String>[];
    var preparing = false;
    var ready = false;
    messenger.setMockMethodCallHandler(channel, (call) async {
      if (call.method == 'status') {
        return {
          'supported': true,
          'installed': ready,
          'running': ready,
          'desktopState': ready ? 'ready' : 'idle',
          'desktopPassword': ready ? 'TestOnly' : null,
          'operation': preparing ? 'openWechat' : null,
        };
      }
      calls.add(call.method);
      if (call.method == 'openWechat') preparing = true;
      return null;
    });
    addTearDown(() => messenger.setMockMethodCallHandler(channel, null));

    await tester.pumpWidget(const MaterialApp(home: UbuntuPage()));
    await tester.pumpAndSettle();
    await tester.tap(find.text('打开微信'));
    await tester.pumpAndSettle();
    expect(calls, ['openWechat']);
    preparing = false;
    ready = true;
    await tester.pump(const Duration(seconds: 1));
    await tester.pumpAndSettle();
    await tester.pump(const Duration(seconds: 1));
    expect(calls, ['openWechat', 'showDesktop']);
    await tester.pumpWidget(const SizedBox.shrink());
  });

  testWidgets('Ubuntu controls follow the native runtime state', (
    tester,
  ) async {
    const channel = MethodChannel('pocket_linux/ubuntu');
    final messenger =
        TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
    var installed = false;
    var running = false;
    var desktop = 'idle';
    final calls = <String>[];
    messenger.setMockMethodCallHandler(channel, (call) async {
      if (call.method == 'status') {
        return {
          'supported': true,
          'installed': installed,
          'active': running,
          'running': running,
          'desktopState': desktop,
          'desktopPassword': desktop == 'ready' ? 'TestOnly' : null,
          'log': '',
        };
      }
      calls.add(call.method);
      switch (call.method) {
        case 'install':
          installed = true;
        case 'start':
          running = true;
        case 'stop':
          running = false;
        case 'startDesktop':
          desktop = 'preparing';
        case 'stopDesktop':
          desktop = 'idle';
      }
      return null;
    });
    addTearDown(() => messenger.setMockMethodCallHandler(channel, null));

    await tester.pumpWidget(const MaterialApp(home: UbuntuPage()));
    await tester.pumpAndSettle();
    for (final label in ['安装 Ubuntu', '启动 Ubuntu', '写入测试文件', '启动图形界面']) {
      await tester.tap(find.text(label));
      await tester.pumpAndSettle();
    }
    expect(find.textContaining('本次连接密码'), findsNothing);
    expect(
      tester
          .widget<FilledButton>(find.widgetWithText(FilledButton, '停止 Ubuntu'))
          .onPressed,
      isNull,
    );
    desktop = 'ready';
    await tester.pump(const Duration(seconds: 1));
    await tester.pumpAndSettle();
    expect(find.textContaining('TestOnly'), findsOneWidget);
    await tester.tap(find.text('关闭图形界面'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('停止 Ubuntu'));
    await tester.pumpAndSettle();
    expect(calls, [
      'install',
      'start',
      'writeProbe',
      'startDesktop',
      'stopDesktop',
      'stop',
    ]);
    expect(find.text('已停止'), findsOneWidget);
    expect(find.text('读取测试文件'), findsNothing);
    await tester.pumpWidget(const SizedBox.shrink());
  });
}
