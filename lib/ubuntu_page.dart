import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

class UbuntuPage extends StatefulWidget {
  const UbuntuPage({super.key});

  @override
  State<UbuntuPage> createState() => _UbuntuPageState();
}

class _UbuntuPageState extends State<UbuntuPage> {
  static const _channel = MethodChannel('pocket_linux/ubuntu');
  late final Timer _timer;
  Map<String, Object?>? _status;
  String? _error;
  bool _sending = false;
  bool _showWhenReady = false;

  @override
  void initState() {
    super.initState();
    unawaited(_refresh());
    _timer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (!_sending) unawaited(_refresh());
    });
  }

  @override
  void dispose() {
    _timer.cancel();
    super.dispose();
  }

  Future<void> _refresh() async {
    try {
      final status = await _channel.invokeMapMethod<String, Object?>('status');
      if (!mounted) return;
      setState(() => _status = status);
      if (_showWhenReady && status?['operation'] == null) {
        _showWhenReady = false;
        if (status?['desktopState'] == 'ready') {
          await _channel.invokeMethod<void>('showDesktop');
        }
      }
    } on PlatformException catch (error) {
      if (mounted) setState(() => _error = error.message ?? '读取状态失败。');
    } on MissingPluginException {
      if (mounted) setState(() => _error = '请在 Android APK 中运行。');
    }
  }

  Future<void> _run(String method) async {
    setState(() {
      _error = null;
      _sending = true;
      if (method == 'openWechat') _showWhenReady = true;
    });
    try {
      await _channel.invokeMethod<void>(method);
      await _refresh();
    } on PlatformException catch (error) {
      _showWhenReady = false;
      if (mounted) setState(() => _error = error.message ?? '操作失败。');
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final status = _status;
    final supported = status?['supported'] == true;
    final installed = status?['installed'] == true;
    final active = status?['active'] == true;
    final running = status?['running'] == true;
    final operation = status?['operation'];
    final busy = _sending || operation != null;
    final log = status?['log'] as String? ?? '';
    final desktop = status?['desktopState'];
    final desktopPassword = status?['desktopPassword'] as String?;
    final label = switch ((operation, supported, installed, active, running)) {
      ('openWechat', _, _, _, _) => '正在准备微信运行环境…',
      ('install', _, _, _, _) => '正在安装…',
      ('stop', _, _, _, _) => '正在停止…',
      (_, false, _, _, _) =>
        status == null ? '正在读取状态…' : '此 APK 缺少设备所需的 PRoot 组件',
      (_, _, false, _, _) => '尚未安装',
      (_, _, _, _, true) => '运行中',
      ('start', _, _, _, _) || (_, _, _, true, _) => '正在启动…',
      _ => '已停止',
    };
    return Scaffold(
      appBar: AppBar(title: const Text('Ubuntu 24.04 ARM64')),
      body: ListView(
        padding: const EdgeInsets.all(24),
        children: [
          Text(label, style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 12),
          if (supported)
            FilledButton.icon(
              onPressed: busy || desktop == 'preparing'
                  ? null
                  : () => _run('openWechat'),
              icon: const Icon(Icons.chat_bubble_outline),
              label: const Text('打开微信'),
            ),
          if (supported && !installed)
            FilledButton(
              onPressed: busy ? null : () => _run('install'),
              child: const Text('安装 Ubuntu'),
            ),
          if (supported && installed)
            FilledButton(
              onPressed: busy || desktop == 'preparing'
                  ? null
                  : () => _run(active ? 'stop' : 'start'),
              child: Text(active ? '停止 Ubuntu' : '启动 Ubuntu'),
            ),
          if (running)
            Wrap(
              spacing: 8,
              children: [
                OutlinedButton(
                  onPressed: busy ? null : () => _run('writeProbe'),
                  child: const Text('写入测试文件'),
                ),
                OutlinedButton(
                  onPressed: busy ? null : () => _run('readProbe'),
                  child: const Text('读取测试文件'),
                ),
              ],
            ),
          if (running) ...[
            const SizedBox(height: 16),
            Text('图形界面', style: Theme.of(context).textTheme.titleMedium),
            if (desktop == 'preparing')
              const Text('正在准备图形界面。首次安装组件需要联网，可在下方查看进度。')
            else if (desktop == 'ready' && desktopPassword != null) ...[
              const Text('在本机 VNC 客户端中连接 127.0.0.1，端口 5901。'),
              SelectableText('本次连接密码  $desktopPassword'),
              OutlinedButton(
                onPressed: busy ? null : () => _run('showDesktop'),
                child: const Text('显示图形界面'),
              ),
              OutlinedButton(
                onPressed: busy ? null : () => _run('stopDesktop'),
                child: const Text('关闭图形界面'),
              ),
            ] else
              FilledButton.tonal(
                onPressed: busy ? null : () => _run('startDesktop'),
                child: const Text('启动图形界面'),
              ),
          ],
          if (_error case final error?) Text(error),
          if (log.isNotEmpty) ...[
            const SizedBox(height: 16),
            Text('运行日志', style: Theme.of(context).textTheme.titleMedium),
            const SizedBox(height: 8),
            SelectableText(log),
          ],
        ],
      ),
    );
  }
}
