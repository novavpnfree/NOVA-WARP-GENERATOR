import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';
import 'package:cross_file/cross_file.dart';
import 'package:cryptography/cryptography.dart';
import 'package:file_selector/file_selector.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:share_plus/share_plus.dart';

void main() => runApp(const NovaApp());

class NovaApp extends StatelessWidget {
  const NovaApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'NOVA WARP GENERATOR',
    debugShowCheckedModeBanner: false,
    theme: ThemeData(
      brightness: Brightness.dark,
      colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF8057FF), brightness: Brightness.dark),
      scaffoldBackgroundColor: const Color(0xFF080B12),
      useMaterial3: true,
    ),
    home: const GeneratorScreen(),
  );
}

class WarpProfile {
  const WarpProfile({required this.privateKey, required this.addresses, required this.peerKey, required this.endpoint, required this.clientId});
  final String privateKey, addresses, peerKey, endpoint, clientId;

  String render({required bool awg, required String dns, required int mtu}) {
    final lines = <String>[
      '# NOVA WARP GENERATOR',
      if (clientId.isNotEmpty) '# Cloudflare client_id: ' + clientId,
      '[Interface]',
      'PrivateKey = ' + privateKey,
      'Address = ' + addresses,
      'DNS = ' + dns,
      'MTU = ' + mtu.toString(),
      if (awg) ...[
        '',
        '# AmneziaWG 3.1 compatibility mode; server-side masking disabled.',
        'Jc = 6', 'Jmin = 10', 'Jmax = 50',
        'S1 = 0', 'S2 = 0', 'S3 = 0', 'S4 = 0',
        'H1 = 1', 'H2 = 2', 'H3 = 3', 'H4 = 4',
      ],
      '',
      '[Peer]',
      'PublicKey = ' + peerKey,
      'AllowedIPs = 0.0.0.0/0, ::/0',
      'Endpoint = ' + endpoint,
      'PersistentKeepalive = 25',
      '',
    ];
    return lines.join('\n');
  }
}

class GeneratorScreen extends StatefulWidget {
  const GeneratorScreen({super.key});
  @override
  State<GeneratorScreen> createState() => _GeneratorScreenState();
}

class _GeneratorScreenState extends State<GeneratorScreen> {
  bool accepted = false, busy = false;
  String device = Platform.isAndroid ? 'Android' : 'Windows';
  String dns = '1.1.1.1, 1.0.0.1', mtu = '1280', status = 'Готово к генерации';
  String? error;
  WarpProfile? profile;

  Future<WarpProfile> register() async {
    final pair = await X25519().newKeyPair();
    final privateKey = base64Encode(await pair.extractPrivateKeyBytes());
    final publicKey = base64Encode((await pair.extractPublicKey()).bytes);
    final response = await http.post(
      Uri.parse('https://api.cloudflareclient.com/v0a4005/reg'),
      headers: {
        'Content-Type': 'application/json; charset=UTF-8',
        'Accept': 'application/json',
        'User-Agent': 'okhttp/3.12.1',
        'CF-Client-Version': 'a-6.30-3596',
      },
      body: jsonEncode({
        'key': publicKey, 'install_id': '', 'fcm_token': '',
        'warp_enabled': true, 'tos': DateTime.now().toUtc().toIso8601String(),
        'type': device == 'Android' ? 'Android' : 'PC',
        'model': device, 'locale': 'ru_RU',
      }),
    ).timeout(const Duration(seconds: 25));

    Map<String, dynamic> data;
    try { data = jsonDecode(response.body) as Map<String, dynamic>; }
    catch (_) { throw Exception('Некорректный ответ Cloudflare: HTTP ' + response.statusCode.toString()); }
    if (response.statusCode < 200 || response.statusCode >= 300) {
      final errors = data['errors'];
      final detail = errors is List && errors.isNotEmpty ? (errors.first as Map?)?['message'] : null;
      throw Exception('Cloudflare отклонил регистрацию: ' + (detail?.toString() ?? 'HTTP ' + response.statusCode.toString()));
    }
    final root = (data['result'] is Map ? data['result'] : data) as Map;
    final config = (root['config'] as Map?) ?? root;
    final iface = (config['interface'] as Map?) ?? const {};
    final addresses = (iface['addresses'] as Map?) ?? const {};
    final peers = config['peers'] as List? ?? const [];
    if (peers.isEmpty || peers.first is! Map) throw Exception('Cloudflare не вернул параметры сервера.');
    final peer = peers.first as Map;
    final ep = peer['endpoint'];
    String host = '';
    int port = 2408;
    if (ep is Map) {
      host = (ep['host'] ?? ep['v4'] ?? ep['ip'] ?? '').toString();
      final ports = ep['ports'];
      if (ports is List && ports.isNotEmpty) port = int.tryParse(ports.first.toString()) ?? port;
    } else if (ep is String) {
      final parts = ep.split(':');
      host = parts.first;
      if (parts.length > 1) port = int.tryParse(parts.last) ?? port;
    }
    final v4 = (addresses['v4'] ?? '').toString();
    final v6 = (addresses['v6'] ?? '').toString();
    final peerKey = (peer['public_key'] ?? '').toString();
    final clientId = (config['client_id'] ?? root['client_id'] ?? '').toString();
    if (v4.isEmpty || host.isEmpty || peerKey.isEmpty) throw Exception('Cloudflare вернул неполный профиль.');
    final endpointHost = host.contains(':') && !host.startsWith('[') ? '[' + host + ']' : host;
    return WarpProfile(
      privateKey: privateKey,
      addresses: [v4, if (v6.isNotEmpty) v6].join(', '),
      peerKey: peerKey,
      endpoint: endpointHost + ':' + port.toString(),
      clientId: clientId,
    );
  }

  Future<void> generate() async {
    if (!accepted || busy) return;
    setState(() { busy = true; error = null; profile = null; status = 'Создаём ключи и регистрируем устройство…'; });
    try {
      final result = await register();
      if (!mounted) return;
      setState(() { profile = result; status = 'Регистрация завершена'; });
    } catch (e) {
      if (!mounted) return;
      setState(() { error = e.toString().replaceFirst('Exception: ', ''); status = 'Генерация не удалась'; });
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Future<void> export(bool awg) async {
    final p = profile;
    if (p == null) return;
    final name = awg ? 'NOVA-WARP-AWG31.conf' : 'NOVA-WARP-WireGuard.conf';
    final bytes = Uint8List.fromList(utf8.encode(p.render(awg: awg, dns: dns, mtu: int.tryParse(mtu) ?? 1280)));
    try {
      if (Platform.isWindows) {
        final location = await getSaveLocation(suggestedName: name, acceptedTypeGroups: [const XTypeGroup(label: 'VPN config', extensions: ['conf'])]);
        if (location == null) return;
        await XFile.fromData(bytes, mimeType: 'text/plain', name: name).saveTo(location.path);
      } else {
        await Share.shareXFiles([XFile.fromData(bytes, mimeType: 'text/plain', name: name)], subject: name, text: 'Конфигурация NOVA WARP');
      }
    } catch (e) {
      if (mounted) setState(() => error = 'Ошибка экспорта: ' + e.toString());
    }
  }

  Future<void> copyConfig() async {
    final p = profile;
    if (p == null) return;
    await Clipboard.setData(ClipboardData(text: p.render(awg: false, dns: dns, mtu: int.tryParse(mtu) ?? 1280)));
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Конфигурация скопирована')));
  }

  @override
  Widget build(BuildContext context) {
    final p = profile;
    return Scaffold(
      appBar: AppBar(title: const Text('NOVA WARP GENERATOR', style: TextStyle(fontWeight: FontWeight.w800, letterSpacing: 1))),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 740),
          child: ListView(padding: const EdgeInsets.all(18), children: [
            Container(
              padding: const EdgeInsets.all(24),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(22),
                border: Border.all(color: const Color(0xFF3A4167)),
                gradient: const LinearGradient(colors: [Color(0xFF17294A), Color(0xFF21153A), Color(0xFF111827)], begin: Alignment.topLeft, end: Alignment.bottomRight),
              ),
              child: const Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text('NOVA • CONFIG STUDIO', style: TextStyle(color: Color(0xFFB4A5FF), letterSpacing: 2, fontWeight: FontWeight.bold)),
                SizedBox(height: 12),
                Text('Создай свой WARP-профиль.', style: TextStyle(fontSize: 30, height: 1.1, fontWeight: FontWeight.w800)),
                SizedBox(height: 10),
                Text('Ключи создаются локально. Регистрация идёт напрямую в Cloudflare — отдельный сервер NOVA не нужен.', style: TextStyle(color: Color(0xFFB0BDD0), height: 1.5)),
              ]),
            ),
            const SizedBox(height: 18),
            _Panel(title: 'Параметры', child: Column(children: [
              DropdownButtonFormField<String>(
                value: device, decoration: const InputDecoration(labelText: 'Устройство'),
                items: const [DropdownMenuItem(value: 'Android', child: Text('Android')), DropdownMenuItem(value: 'Windows', child: Text('Windows'))],
                onChanged: busy ? null : (v) => setState(() => device = v ?? device),
              ),
              const SizedBox(height: 12),
              DropdownButtonFormField<String>(
                value: dns, decoration: const InputDecoration(labelText: 'DNS'),
                items: const [
                  DropdownMenuItem(value: '1.1.1.1, 1.0.0.1', child: Text('Cloudflare')),
                  DropdownMenuItem(value: '9.9.9.9, 149.112.112.112', child: Text('Quad9')),
                  DropdownMenuItem(value: '8.8.8.8, 8.8.4.4', child: Text('Google')),
                ],
                onChanged: (v) => setState(() => dns = v ?? dns),
              ),
              const SizedBox(height: 12),
              DropdownButtonFormField<String>(
                value: mtu, decoration: const InputDecoration(labelText: 'MTU'),
                items: const [
                  DropdownMenuItem(value: '1280', child: Text('1280 — совместимый вариант')),
                  DropdownMenuItem(value: '1320', child: Text('1320')),
                  DropdownMenuItem(value: '1380', child: Text('1380')),
                  DropdownMenuItem(value: '1420', child: Text('1420')),
                ],
                onChanged: (v) => setState(() => mtu = v ?? mtu),
              ),
              const SizedBox(height: 10),
              CheckboxListTile(
                value: accepted, onChanged: busy ? null : (v) => setState(() => accepted = v ?? false),
                contentPadding: EdgeInsets.zero, controlAffinity: ListTileControlAffinity.leading,
                title: const Text('Принимаю условия Cloudflare WARP'),
                subtitle: const Text('Будет создана регистрация устройства Cloudflare.', style: TextStyle(fontSize: 12)),
              ),
              const SizedBox(height: 8),
              SizedBox(width: double.infinity, child: FilledButton.icon(
                onPressed: accepted && !busy ? generate : null,
                icon: busy ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2)) : const Icon(Icons.bolt),
                label: Text(busy ? 'РЕГИСТРАЦИЯ…' : 'СОЗДАТЬ WARP-КОНФИГ'),
                style: FilledButton.styleFrom(backgroundColor: const Color(0xFF7257E8), padding: const EdgeInsets.symmetric(vertical: 17)),
              )),
              const SizedBox(height: 10),
              Row(children: [Icon(error == null ? Icons.circle : Icons.error, size: 9, color: error == null ? Colors.greenAccent : Colors.redAccent), const SizedBox(width: 8), Expanded(child: Text(status, style: const TextStyle(color: Color(0xFF91A1B6), fontSize: 12)))]),
              if (error != null) Container(width: double.infinity, margin: const EdgeInsets.only(top: 10), padding: const EdgeInsets.all(12), decoration: BoxDecoration(color: const Color(0xFF351C28), borderRadius: BorderRadius.circular(10)), child: Text(error!, style: const TextStyle(color: Color(0xFFFFB6C1), fontSize: 12))),
            ])),
            if (p != null) ...[
              const SizedBox(height: 18),
              _Panel(title: 'Профиль готов', child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                _Info(label: 'Endpoint', value: p.endpoint),
                _Info(label: 'Address', value: p.addresses),
                _Info(label: 'Peer key', value: p.peerKey.substring(0, 12) + '…'),
                const SizedBox(height: 12),
                SizedBox(width: double.infinity, child: FilledButton.icon(onPressed: () => export(false), icon: const Icon(Icons.download), label: const Text('ЭКСПОРТ WIREGUARD'))),
                const SizedBox(height: 8),
                SizedBox(width: double.infinity, child: OutlinedButton.icon(onPressed: () => export(true), icon: const Icon(Icons.shield_outlined), label: const Text('ЭКСПОРТ AMNEZIAWG 3.1'))),
                TextButton.icon(onPressed: copyConfig, icon: const Icon(Icons.copy, size: 17), label: const Text('Копировать WireGuard-конфигурацию')),
              ])),
            ],
            const SizedBox(height: 18),
            const _Panel(title: 'Ограничения совместимости', child: Text(
              'AWG-файл создаётся в режиме совместимости с обычным WireGuard: включены только клиентские junk-пакеты, а серверные параметры маскировки выключены. Это не превращает Cloudflare WARP в полноценный AmneziaWG-сервер. Кроме того, WARP использует routing tag регистрации; не каждый сторонний WireGuard-клиент умеет его применять. Поэтому генерация файла ещё не гарантирует подключение во всех клиентах.',
              style: TextStyle(color: Color(0xFF9EACC0), height: 1.5, fontSize: 12),
            )),
            const SizedBox(height: 16),
            const Center(child: Text('NOVA VPN • независимый проект', style: TextStyle(color: Color(0xFF65748A), fontSize: 11))),
          ]),
        ),
      ),
    );
  }
}

class _Panel extends StatelessWidget {
  const _Panel({required this.title, required this.child});
  final String title;
  final Widget child;
  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.all(18),
    decoration: BoxDecoration(color: const Color(0xFF111925), borderRadius: BorderRadius.circular(18), border: Border.all(color: const Color(0xFF29384D))),
    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(title, style: const TextStyle(fontWeight: FontWeight.w800, fontSize: 17)),
      const SizedBox(height: 15),
      child,
    ]),
  );
}

class _Info extends StatelessWidget {
  const _Info({required this.label, required this.value});
  final String label, value;
  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 8),
    child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
      SizedBox(width: 85, child: Text(label, style: const TextStyle(color: Color(0xFF8798AE), fontSize: 12))),
      Expanded(child: SelectableText(value, style: const TextStyle(fontSize: 12))),
    ]),
  );
}
