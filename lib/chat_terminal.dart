import 'dart:math' as math;
import 'dart:ui' as ui;
import 'package:flutter/material.dart';
import 'package:xterm/xterm.dart';

/// Treat a pasted message as a draft. Strip control bytes to prevent arbitrary
/// pasted text terminating bracketed paste or acting as a terminal shortcut.
String asDraft(String text) {
  final body = text
      .replaceAll('\r\n', '\n')
      .replaceAll('\r', '\n')
      .replaceAll('\t', '    ')
      .replaceAll(RegExp(r'[\x00-\x09\x0b-\x1f\x7f-\x9f]'), '');
  return '\x1b[200~$body\x1b[201~';
}

class ChatTerminal extends StatefulWidget {
  const ChatTerminal({super.key, required this.terminal, required this.send});
  final Terminal terminal;
  final Future<void> Function(String) send;
  @override
  State<ChatTerminal> createState() => _ChatState();
}

class _ChatState extends State<ChatTerminal> {
  final _view = GlobalKey<TerminalViewState>();
  int zoom = 0;
  Future<void> _compose() async {
    _view.currentState?.closeKeyboard();
    final text = await showModalBottomSheet<String>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: (_) => const _Draft(),
    );
    if (!mounted || text == null || text.isEmpty) return;
    await widget.send(asDraft(text));
  }

  Size _cell(TerminalStyle style) {
    final t = style.toTextStyle();
    final b = ui.ParagraphBuilder(t.getParagraphStyle())
      ..pushStyle(t.getTextStyle(textScaler: TextScaler.noScaling))
      ..addText('mmmmmmmmmm');
    final p = b.build()
      ..layout(const ui.ParagraphConstraints(width: double.infinity));
    final size = Size(p.maxIntrinsicWidth / 10, p.height);
    p.dispose();
    return size;
  }

  @override
  Widget build(BuildContext context) {
    final ime = MediaQuery.viewInsetsOf(context).bottom > 0;
    Widget button(String label, IconData icon, VoidCallback action) =>
        IconButton(
          tooltip: label,
          onPressed: action,
          color: const Color(0xffe1f2ea),
          icon: Icon(icon, size: 21),
        );
    Widget key(String label, String seq) => TextButton(
      onPressed: () => widget.send(seq),
      style: TextButton.styleFrom(
        foregroundColor: const Color(0xffd5ede2),
        padding: const EdgeInsets.symmetric(horizontal: 9),
        minimumSize: const Size(42, 42),
      ),
      child: Text(label),
    );
    return Column(
      children: [
        Expanded(
          child: LayoutBuilder(
            builder: (ctx, c) {
              if (c.maxHeight <= 1 || c.maxWidth <= 1) {
                return const SizedBox.shrink();
              }
              final ratio = _cell(const TerminalStyle(fontSize: 14)).width / 14;
              final base = math.min(
                15.0,
                math.min(c.maxWidth / (64.3 * ratio), c.maxHeight / 22.5),
              );
              final font = (base + zoom * 1.5).clamp(7.0, 20.0).toDouble();
              final style = TerminalStyle(fontSize: font);
              final cell = _cell(style);
              final w = math.max(c.maxWidth, cell.width * 64 + .5);
              final h = math.max(c.maxHeight, cell.height * 18 + .5);
              // The upstream client needs at least 64 columns and 18 rows.
              // Shrink vertically for a landscape keyboard. Allow horizontal panning at larger sizes.
              final scale = c.maxHeight / h;
              final width = math.max(c.maxWidth, w * scale);
              return SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: SizedBox(
                  width: width,
                  height: c.maxHeight,
                  child: FittedBox(
                    fit: BoxFit.fill,
                    alignment: Alignment.topLeft,
                    child: SizedBox(
                      width: width / scale,
                      height: h,
                      child: TerminalView(
                        widget.terminal,
                        key: _view,
                        autofocus: false,
                        deleteDetection: true,
                        keyboardType: TextInputType.text,
                        padding: EdgeInsets.zero,
                        textScaler: TextScaler.noScaling,
                        textStyle: style,
                      ),
                    ),
                  ),
                ),
              );
            },
          ),
        ),
        Container(
          height: 48,
          color: const Color(0xff102c28),
          child: ListView(
            scrollDirection: Axis.horizontal,
            children: [
              button(
                ime ? '收起键盘' : '打开键盘',
                ime
                    ? Icons.keyboard_hide_outlined
                    : Icons.keyboard_alt_outlined,
                () {
                  if (ime) {
                    _view.currentState?.closeKeyboard();
                    FocusScope.of(context).unfocus();
                  } else {
                    _view.currentState?.requestKeyboard();
                  }
                },
              ),
              button('编辑多行文字', Icons.edit_note_rounded, _compose),
              button('查找会话', Icons.search_rounded, () => widget.send('\x0b')),
              button(
                '上一会话',
                Icons.keyboard_arrow_up_rounded,
                () => widget.send('\x1b[A'),
              ),
              button(
                '下一会话',
                Icons.keyboard_arrow_down_rounded,
                () => widget.send('\x1b[B'),
              ),
              key('回车', '\r'),
              key('返回', '\x1b'),
              key('换行', '\n'),
              key('回复', '\x12'),
              key('上翻', '\x1b[5~'),
              key('下翻', '\x1b[6~'),
              key('帮助', '\x07'),
              button(
                '放大',
                Icons.text_increase_rounded,
                () => setState(() => zoom = math.min(6, zoom + 1)),
              ),
              button(
                '缩小',
                Icons.text_decrease_rounded,
                () => setState(() => zoom = math.max(-1, zoom - 1)),
              ),
              key('退格', '\x7f'),
            ],
          ),
        ),
      ],
    );
  }
}

class _Draft extends StatefulWidget {
  const _Draft();
  @override
  State<_Draft> createState() => _DraftState();
}

class _DraftState extends State<_Draft> {
  final text = TextEditingController();
  @override
  void dispose() {
    text.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Padding(
    padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
    child: SingleChildScrollView(
      padding: const EdgeInsets.fromLTRB(18, 0, 18, 16),
      child: SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text(
              '编辑文字',
              style: TextStyle(fontSize: 20, fontWeight: FontWeight.w700),
            ),
            const SizedBox(height: 6),
            const Text(
              '填入当前光标位置。请核对会话，再按回车发送。',
              style: TextStyle(fontSize: 13),
            ),
            const SizedBox(height: 14),
            TextField(
              controller: text,
              keyboardType: TextInputType.multiline,
              textInputAction: TextInputAction.newline,
              autofocus: true,
              minLines: 2,
              maxLines: 5,
              maxLength: 4000,
              decoration: const InputDecoration(
                hintText: '输入或粘贴文字',
                border: OutlineInputBorder(),
              ),
            ),
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                TextButton(
                  onPressed: () => Navigator.pop(context),
                  child: const Text('取消'),
                ),
                const SizedBox(width: 10),
                FilledButton(
                  onPressed: () => Navigator.pop(context, text.text),
                  child: const Text('填入终端'),
                ),
              ],
            ),
          ],
        ),
      ),
    ),
  );
}
