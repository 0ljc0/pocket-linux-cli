import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:pocket_linux/device_page.dart';

void main() {
  testWidgets('device check displays the hardware values returned by Android', (
    tester,
  ) async {
    const channel = MethodChannel('pocket_linux/device');
    final messenger =
        TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
    messenger.setMockMethodCallHandler(channel, (call) async {
      expect(call.method, 'check');
      return {
        'manufacturer': 'iQOO',
        'model': 'Z9 Turbo',
        'androidVersion': '15',
        'sdkInt': 35,
        'abis': ['arm64-v8a'],
        'availableBytes': 20 * 1024 * 1024 * 1024,
        'memoryBytes': 12 * 1024 * 1024 * 1024,
        'arm64Supported': true,
      };
    });
    addTearDown(() => messenger.setMockMethodCallHandler(channel, null));

    await tester.pumpWidget(const PocketLinuxApp());
    await tester.tap(find.byType(FilledButton));
    await tester.pumpAndSettle();

    expect(find.text('iQOO Z9 Turbo'), findsOneWidget);
    expect(find.text('arm64-v8a'), findsOneWidget);
    expect(find.text('20.00 GiB'), findsOneWidget);
    expect(find.text('12.00 GiB'), findsOneWidget);
  });
}
