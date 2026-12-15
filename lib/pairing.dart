import 'dart:math' as math;
import 'dart:typed_data';
import 'package:flutter/material.dart';

const _ink = Color(0xff14382f);
const _leaf = Color(0xff06684d);
const _muted = Color(0xff536e65);

class PairingPage extends StatelessWidget {
  const PairingPage({
    super.key,
    required this.phase,
    this.code,
    this.qr,
    required this.onAction,
  });
  final String phase;
  final String? code;
  final Uint8List? qr;
  final ValueChanged<String> onAction;

  static const stages = {
    'device': ('正在检查手机', '正在检查 ARM64 支持和本地运行组件。', .04),
    'image': ('正在准备 Ubuntu', '正在校验安装包里的 Linux 镜像。', .10),
    'unpack': ('正在展开 Ubuntu', '首次准备需要一点时间，请保持应用打开。', .15),
    'binary': ('正在校验微信 CLI', '正在安装客户端和网络证书。', .74),
    'ubuntu': ('正在启动 Ubuntu', '正在检查 Linux 架构和终端连接。', .82),
    'checking': ('正在检查登录状态', '正在查找这台手机上保存的授权。', .90),
    'sync': ('正在恢复会话', '正在连接微信并检查保存的授权。', .94),
    'request': ('正在获取登录码', '请保持联网，准备好已登录微信的主手机。', .96),
    'qr': ('扫码登录微信', '在主手机上打开微信「扫一扫」，扫描下方二维码。', 1.0),
    'scanned': ('请在主手机上确认', '已扫码。请核对设备信息，再确认登录。', 1.0),
    'approved': ('正在确认授权', '主手机已确认，等待微信服务响应。', 1.0),
    'opening': ('正在打开微信终端', '已读取授权，正在启动会话列表。', 1.0),
    'stopping': ('正在停止运行', '正在关闭当前终端。', .0),
    'stopped': ('已停止运行', '本机登录状态和聊天存档已保留。', .0),
    'signedOut': ('已退出本机登录', '登录凭据已清除，本机聊天存档已保留。', .0),
  };
  static const failures = <String, (String, String)>{
    'NET': ('暂时无法连接微信', '检查 Wi-Fi 或移动网络，并确认允许本应用联网后重试。'),
    'DNS': ('无法解析服务地址', '当前网络无法解析微信服务地址。请更换网络后重试。'),
    'SPACE': ('可用空间不足', '建议至少预留 512 MB 可用空间后重试。'),
    'ABI': ('系统架构不支持', '本版需要支持 ARM64 应用的安卓系统。'),
    'RUNTIME': ('运行组件不可用', '请检查安装包完整性和系统的应用执行限制。'),
    'UNPACK': ('环境展开失败', '检查剩余空间，然后从右上角选择「修复环境」。'),
    'DIGEST': ('组件校验失败', '请使用完整安装包，重新安装或修复环境。'),
    'DISTRO': ('Ubuntu 自检失败', '请先尝试修复环境。若反复出现，请导出诊断。'),
    'VERSION': ('客户端自检失败', '程序没有正常返回版本信息。请查看诊断或修复环境。'),
    'EXEC': ('程序无法启动', '请在诊断中检查出错阶段。手机系统可能限制了本地 Linux 运行。'),
    'PTY': ('终端连接失败', '系统未能建立终端连接。请重试或导出诊断。'),
    'EXPIRED': ('登录码已失效', '登录超时或已取消，请重新获取二维码。'),
    'QR': ('登录码读取失败', '请重新获取二维码。'),
    'PAIR': ('登录未完成', '请检查网络与主手机提示。若反复出现，请查看诊断。'),
    'DENIED': ('登录请求未通过', '请先查看主手机的安全提示，勿连续尝试。'),
    'CHALLENGE': ('需要额外验证', '此客户端无法处理这次验证。请取消请求并在主手机上检查。'),
    'BUSY': ('会话正在使用', '请先停止运行，等待上一会话关闭后再试。'),
    'SYNC_WAIT': ('暂时无法同步', '本机授权仍保留。请检查网络，稍后重试。'),
    'SYNC_REJECT': ('同步没有通过', '请检查主手机授权状态。若已失效，可从右上角重新扫码。'),
    'CLOSED': ('终端已中断', '请重新启动并检查最后一条消息的发送结果。'),
    'TUI': ('会话未能打开', '请检查网络与账号授权，稍后重试。'),
    'LOGOUT': ('退出未完成', '暂时无法清除本地凭据。请检查存储后再次退出。'),
    'STATUS': ('无法读取登录状态', '请查看诊断。如有需要，可退出本机登录并重新扫码。'),
    'TIME': ('启动超时', '首次运行较慢。请保持应用在前台，稍后重试。'),
  };
  @override
  Widget build(BuildContext context) {
    final n = phase.startsWith('unpack_')
        ? int.tryParse(phase.substring(7))
        : null;
    final step = stages[n == null ? phase : 'unpack'] ?? stages['device']!;
    final failed = phase == 'error';
    final pairing = phase == 'qr' && qr != null;
    final paused = phase == 'stopped' || phase == 'signedOut';
    final waiting = [
      'request',
      'scanned',
      'approved',
      'opening',
      'sync',
      'stopping',
    ].contains(phase);
    final info = failures[code] ?? ('启动未完成', '请重试或查看运行诊断。修复环境会保留本机账号目录。');
    final progress = n != null ? 0.15 + 0.56 * n / 100 : step.$3;
    final action = phase == 'stopped'
        ? '恢复运行'
        : phase == 'signedOut'
        ? '扫码登录'
        : code == 'EXPIRED' || code == 'QR'
        ? '重新获取二维码'
        : '重试';
    final symbol = failed
        ? Icons.info_outline_rounded
        : phase == 'scanned'
        ? Icons.phonelink_ring_rounded
        : paused
        ? Icons.pause_circle_outline_rounded
        : Icons.terminal_rounded;
    return LayoutBuilder(
      builder: (ctx, c) => SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(22, 6, 22, 16),
        child: ConstrainedBox(
          constraints: BoxConstraints(minHeight: math.max(0, c.maxHeight - 22)),
          child: Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 402),
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                mainAxisSize: MainAxisSize.min,
                children: [
                  if (!pairing) ...[
                    Container(
                      width: 74,
                      height: 74,
                      decoration: BoxDecoration(
                        color: failed
                            ? const Color(0xfff9e8dd)
                            : const Color(0xffd9eee5),
                        borderRadius: BorderRadius.circular(24),
                      ),
                      child: Icon(
                        symbol,
                        color: failed ? const Color(0xff9a481f) : _leaf,
                        size: 36,
                      ),
                    ),
                    const SizedBox(height: 22),
                  ],
                  Text(
                    failed ? info.$1 : step.$1,
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      color: _ink,
                      fontSize: 25,
                      fontWeight: FontWeight.w700,
                      height: 1.4,
                    ),
                  ),
                  const SizedBox(height: 10),
                  Text(
                    failed ? info.$2 : step.$2,
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      color: _muted,
                      fontSize: 15,
                      height: 1.65,
                    ),
                  ),
                  const SizedBox(height: 24),
                  if (pairing) ...[
                    Semantics(
                      label: '微信登录二维码',
                      image: true,
                      child: Container(
                        width: math.min(304, c.maxWidth - 44),
                        padding: const EdgeInsets.all(10),
                        decoration: BoxDecoration(
                          color: Colors.white,
                          borderRadius: BorderRadius.circular(24),
                          border: Border.all(color: const Color(0xffdbe7df)),
                        ),
                        child: AspectRatio(
                          aspectRatio: 1,
                          child: Image.memory(
                            qr!,
                            fit: BoxFit.contain,
                            filterQuality: FilterQuality.none,
                            errorBuilder: (_, _, _) =>
                                const Center(child: Text('图片读取失败，请刷新')),
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(height: 8),
                    TextButton.icon(
                      onPressed: () => onAction('login'),
                      icon: const Icon(Icons.refresh_rounded, size: 19),
                      label: const Text('刷新二维码'),
                    ),
                  ] else if (paused || failed) ...[
                    if (failed) ...[
                      Text(
                        '错误码  ${code ?? 'UNKNOWN'}',
                        style: const TextStyle(
                          fontFamily: 'monospace',
                          color: _muted,
                          fontSize: 12,
                        ),
                      ),
                      const SizedBox(height: 16),
                    ],
                    if (code != 'ABI' &&
                        code != 'CHALLENGE' &&
                        code != 'DENIED')
                      SizedBox(
                        width: double.infinity,
                        child: FilledButton(
                          onPressed: () => onAction(
                            phase == 'signedOut' ||
                                    code == 'EXPIRED' ||
                                    code == 'QR'
                                ? 'login'
                                : 'start',
                          ),
                          child: Text(action),
                        ),
                      ),
                    if (failed)
                      TextButton(
                        onPressed: () => onAction('diagnostics'),
                        child: const Text('查看诊断'),
                      ),
                    if (phase == 'stopped')
                      TextButton(
                        onPressed: () => onAction('lab'),
                        child: const Text('设备与图形实验室'),
                      ),
                  ] else ...[
                    ClipRRect(
                      borderRadius: BorderRadius.circular(4),
                      child: LinearProgressIndicator(
                        value: waiting ? null : progress,
                        minHeight: 6,
                        backgroundColor: const Color(0xffdae7e1),
                      ),
                    ),
                    const SizedBox(height: 12),
                    Text(
                      waiting ? '正在处理…' : '准备进度  ${(progress * 100).round()}%',
                      style: const TextStyle(color: _muted, fontSize: 13),
                    ),
                  ],
                  const SizedBox(height: 30),
                  const Divider(color: Color(0xffdbe5df)),
                  const SizedBox(height: 9),
                  const Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Icon(
                        Icons.phone_android_rounded,
                        size: 15,
                        color: _muted,
                      ),
                      SizedBox(width: 6),
                      Flexible(
                        child: Text(
                          '第三方微信 CLI  ·  实验性平板登录',
                          style: TextStyle(color: _muted, fontSize: 12),
                        ),
                      ),
                    ],
                  ),
                  if (pairing || phase == 'scanned')
                    const Padding(
                      padding: EdgeInsets.only(top: 6),
                      child: Text(
                        '只确认本人发起的登录。请勿转发二维码。\n其他设备可能需要重新登录。',
                        textAlign: TextAlign.center,
                        style: TextStyle(
                          fontSize: 12,
                          height: 1.6,
                          color: _muted,
                        ),
                      ),
                    ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
