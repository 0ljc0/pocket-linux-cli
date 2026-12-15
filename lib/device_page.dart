import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'ubuntu_page.dart';

void main() => runApp(const PocketLinuxApp());

class PocketLinuxApp extends StatelessWidget {
  const PocketLinuxApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Pocket Linux',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xff23745d)),
      ),
      home: const DevicePage(),
    );
  }
}

class DevicePage extends StatefulWidget {
  const DevicePage({super.key});

  @override
  State<DevicePage> createState() => _DevicePageState();
}

class _DevicePageState extends State<DevicePage> {
  static const _channel = MethodChannel('pocket_linux/device');
  bool _checking = false;
  String? _error;
  Map<String, Object?>? _device;

  Future<void> _check() async {
    setState(() {
      _checking = true;
      _error = null;
      _device = null;
    });
    try {
      final device = await _channel.invokeMapMethod<String, Object?>('check');
      if (!mounted) return;
      setState(() {
        _device = device;
        if (device == null) _error = '设备未返回检测结果，请再试一次。';
      });
    } on PlatformException {
      if (!mounted) return;
      setState(() => _error = '读取设备信息失败，请再试一次。');
    } on MissingPluginException {
      if (!mounted) return;
      setState(() => _error = '设备检查需要在 Pocket Linux 的 Android APK 中运行。');
    } finally {
      if (mounted) setState(() => _checking = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final device = _device;
    return Scaffold(
      appBar: AppBar(title: const Text('Pocket Linux')),
      body: ListView(
        padding: const EdgeInsets.all(24),
        children: [
          Text('设备检查', style: Theme.of(context).textTheme.headlineMedium),
          const SizedBox(height: 8),
          const Text('检查这台设备能否进入 Ubuntu ARM64 的部署准备。'),
          const SizedBox(height: 20),
          FilledButton.icon(
            onPressed: _checking ? null : _check,
            icon: const Icon(Icons.fact_check_outlined),
            label: Text(_checking ? '检查中…' : '检查设备'),
          ),
          if (_checking) const LinearProgressIndicator(),
          if (_error case final error?)
            Padding(
              padding: const EdgeInsets.only(top: 16),
              child: Text(
                error,
                style: TextStyle(color: Theme.of(context).colorScheme.error),
              ),
            ),
          if (device != null) ...[
            const SizedBox(height: 20),
            Card(
              child: Column(
                children: [
                  _item('设备', '${device['manufacturer']} ${device['model']}'),
                  _item(
                    'Android',
                    '${device['androidVersion']}（API ${device['sdkInt']}）',
                  ),
                  _item('CPU 架构', (device['abis'] as List).join('、')),
                  _item('应用存储可用空间', _gib(device['availableBytes'] as int)),
                  _item('总内存', _gib(device['memoryBytes'] as int)),
                ],
              ),
            ),
            const SizedBox(height: 12),
            Text(
              device['arm64Supported'] == true
                  ? '设备报告支持 arm64-v8a。Ubuntu 启动和安装所需空间将在部署阶段验证。'
                  : '设备未报告 arm64-v8a 支持，无法使用计划中的 ARM64 运行环境。',
            ),
            if (device['arm64Supported'] == true)
              FilledButton.tonal(
                onPressed: () => Navigator.of(context).push(
                  MaterialPageRoute<void>(builder: (_) => const UbuntuPage()),
                ),
                child: const Text('管理 Ubuntu'),
              ),
          ],
        ],
      ),
    );
  }

  Widget _item(String label, String value) =>
      ListTile(title: Text(label), subtitle: Text(value));

  String _gib(int bytes) =>
      '${(bytes / (1024 * 1024 * 1024)).toStringAsFixed(2)} GiB';
}
