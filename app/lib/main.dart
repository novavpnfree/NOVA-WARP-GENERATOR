import 'dart:convert';
import 'dart:io';

import 'package:cross_file/cross_file.dart';
import 'package:file_selector/file_selector.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import 'warp_service.dart';

void main() {
  runApp(const NovaWarpApp());
}

class NovaWarpApp extends StatelessWidget {
  const NovaWarpApp({super.key});

  @override
  Widget build(BuildContext context) {
    final scheme = ColorScheme.fromSeed(
      seedColor: const Color(0xFF8B5CF6),
      brightness: Brightness.dark,
    );
    return MaterialApp(
      title: 'NOVA WARP GENERATOR',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: true,
        colorScheme: scheme,
        scaffoldBackgroundColor: const Color(0xFF07080D),
        cardTheme: CardTheme(
          color: const Color(0xFF11131D),
          elevation: 0,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(22),
            side: const BorderSide(color: Color(0xFF29263B)),
          ),
        ),
        inputDecorationTheme: InputDecorationTheme(
          filled: true,
          fillColor: const Color(0xFF090A11),
          border: OutlineInputBorder(
            borderRadius: BorderRadius.circular(13),
            borderSide: const BorderSide(color: Color(0xFF343047)),
          ),
          enabledBorder: OutlineInputBorder(
            borderRadius: BorderRadius.circular(13),
            borderSide: const BorderSide(color: Color(0xFF343047)),
          ),
          focusedBorder: OutlineInputBorder(
            borderRadius: BorderRadius.circular(13),
            borderSide: const BorderSide(color: Color(0xFF9B7BFF)),
          ),
        ),
      ),
      home: const GeneratorPage(),
    );
  }
}

class GeneratorPage extends StatefulWidget {
  const GeneratorPage({super.key});

  @override
  State<GeneratorPage> createState() => _GeneratorPageState();
}

class _GeneratorPageState extends State<GeneratorPage> {
  final WarpService _service = WarpService();
  final TextEditingController _dnsController =
      TextEditingController(text: '1.1.1.1, 1.0.0.1');

  bool _acceptedTerms = false;
  bool _busy = false;
  int _port = 2408;
  int _mtu = Platform.isAndroid ? 1280 : 1420;
  WarpProfile? _profile;
  String? _error;
  String _stage = '';

  bool get _isAndroid => Platform.isAndroid;
  String get _platformName => _isAndroid ? 'Android' : 'Windows';

  @override
  void dispose() {
    _dnsController.dispose();
    super.dispose();
  }

  List<String> _readDns() {
    final values = _dnsController.text
        .split(RegExp(r'[,;\s]+'))
        .map((value) => value.trim())
        .where((value) => value.isNotEmpty)
        .toList();
    if (values.isEmpty) {
      throw const WarpException('Укажи хотя бы один DNS-сервер.');
    }
    for (final value in values) {
      if (InternetAddress.tryParse(value) == null) {
        throw WarpException('Неверный DNS-адрес: $value. Нужен IP, а не DoH-ссылка.');
      }
    }
    return values;
  }

  Future<void> _generate() async {
    if (_busy) return;
    if (!_acceptedTerms) {
      setState(() => _error = 'Сначала подтверди согласие с условиями Cloudflare.');
      return;
    }

    List<String> dns;
    try {
      dns = _readDns();
    } on WarpException catch (error) {
      setState(() => _error = error.message);
      return;
    }

    setState(() {
      _busy = true;
      _error = null;
      _profile = null;
      _stage = 'Создаём ключи на этом устройстве…';
    });

    try {
      await Future<void>.delayed(const Duration(milliseconds: 120));
      if (!mounted) return;
      setState(() => _stage = 'Регистрируем публичный ключ в Cloudflare…');

      final profile = await _service.generate(
        android: _isAndroid,
        requestedPort: _port,
      );

      if (!mounted) return;
      setState(() {
        _profile = profile;
        _busy = false;
        _stage = 'Профили готовы. Приватный ключ не отправлялся в Cloudflare.';
      });
    } on WarpException catch (error) {
      if (!mounted) return;
      setState(() {
        _busy = false;
        _error = error.message;
        _stage = '';
      });
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _busy = false;
        _error = 'Ошибка генерации: $error';
        _stage = '';
      });
    }
  }

  Future<void> _copy(String value, String label) async {
    await Clipboard.setData(ClipboardData(text: value));
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('$label скопирован в буфер обмена.')),
    );
  }

  Future<void> _export(String fileName, String value) async {
    try {
      final bytes = utf8.encode(value);
      if (Platform.isAndroid) {
        final directory = await getTemporaryDirectory();
        final path = directory.path + Platform.pathSeparator + fileName;
        final file = File(path);
        await file.writeAsBytes(bytes, flush: true);
        await Share.shareXFiles(
          [XFile(file.path, mimeType: 'text/plain')],
          text: 'NOVA WARP GENERATOR — $fileName',
        );
      } else {
        final location = await getSaveLocation(
          suggestedName: fileName,
          acceptedTypeGroups: const [
            XTypeGroup(label: 'VPN configuration', extensions: ['conf']),
          ],
        );
        if (location == null) return;
        await File(location.path).writeAsBytes(bytes, flush: true);
        if (!mounted) return;
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Файл сохранён: $fileName')),
        );
      }
    } catch (error) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Не удалось сохранить файл: $error')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    if (!Platform.isAndroid && !Platform.isWindows) {
      return const Scaffold(
        body: Center(
          child: Text('Эта сборка предназначена для Android и Windows.'),
        ),
      );
    }

    return Scaffold(
      appBar: AppBar(
        backgroundColor: const Color(0xFF07080D),
        titleSpacing: 18,
        title: const Row(
          children: [
            Icon(Icons.bolt_rounded, color: Color(0xFFB99BFF), size: 25),
            SizedBox(width: 9),
            Text(
              'NOVA WARP',
              style: TextStyle(fontWeight: FontWeight.w800, letterSpacing: 1.1),
            ),
            SizedBox(width: 7),
            Text(
              'GENERATOR',
              style: TextStyle(
                color: Color(0xFF9B8ABF),
                fontSize: 12,
                letterSpacing: 1.4,
              ),
            ),
          ],
        ),
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 900),
          child: ListView(
            padding: const EdgeInsets.fromLTRB(18, 12, 18, 34),
            children: [
              _hero(),
              const SizedBox(height: 16),
              _generatorCard(),
              if (_error != null) ...[
                const SizedBox(height: 12),
                _errorCard(_error!),
              ],
              if (_profile != null) ...[
                const SizedBox(height: 14),
                _resultCards(_profile!),
              ],
              const SizedBox(height: 16),
              _infoCard(),
              const SizedBox(height: 15),
              const Center(
                child: Text(
                  'NOVA VPN PROJECT  •  LOCAL KEY GENERATION',
                  style: TextStyle(
                    color: Color(0xFF69657B),
                    fontSize: 10,
                    letterSpacing: 1.2,
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _hero() {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(22),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            DecoratedBox(
              decoration: BoxDecoration(
                color: const Color(0xFF1A1530),
                borderRadius: BorderRadius.circular(30),
                border: Border.all(color: const Color(0xFF49377C)),
              ),
              child: const Padding(
                padding: EdgeInsets.symmetric(horizontal: 11, vertical: 6),
                child: Text(
                  'LOCAL GENERATOR',
                  style: TextStyle(
                    color: Color(0xFFC5AEFF),
                    fontSize: 10,
                    letterSpacing: 1.5,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
            ),
            const SizedBox(height: 15),
            const Text(
              'Создай WARP-конфигурацию',
              style: TextStyle(fontSize: 25, fontWeight: FontWeight.w800),
            ),
            const SizedBox(height: 7),
            Text(
              'Генерация ключей выполняется на устройстве. '
              'Для регистрации нужен прямой доступ к API Cloudflare.',
              style: TextStyle(
                color: Colors.white.withValues(alpha: 0.66),
                height: 1.45,
              ),
            ),
            const SizedBox(height: 16),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                _tag(Icons.phone_android, _platformName),
                _tag(Icons.vpn_key_outlined, 'Ключ локально'),
                _tag(Icons.file_download_outlined, '2 формата'),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Widget _tag(IconData icon, String label) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
      decoration: BoxDecoration(
        color: const Color(0xFF171522),
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: const Color(0xFF302A43)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 15, color: const Color(0xFFBBA4FF)),
          const SizedBox(width: 6),
          Text(label, style: const TextStyle(fontSize: 12)),
        ],
      ),
    );
  }

  Widget _generatorCard() {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const _SectionHeading(
              number: '01',
              title: 'Параметры профиля',
              subtitle: 'Настройки будущей конфигурации.',
            ),
            const SizedBox(height: 18),
            Row(
              children: [
                Expanded(
                  child: _dropdown<int>(
                    label: 'Порт WARP',
                    value: _port,
                    values: const [2408, 500, 1701, 4500, 854],
                    onChanged: (value) => setState(() => _port = value),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: _dropdown<int>(
                    label: 'MTU',
                    value: _mtu,
                    values: const [1280, 1320, 1360, 1400, 1420],
                    onChanged: (value) => setState(() => _mtu = value),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 14),
            TextField(
              controller: _dnsController,
              keyboardType: TextInputType.text,
              decoration: const InputDecoration(
                labelText: 'DNS-серверы',
                hintText: '1.1.1.1, 1.0.0.1',
                helperText: 'Указывай IP-адреса через запятую. DoH/DoT URL не подходят.',
                prefixIcon: Icon(Icons.dns_outlined),
              ),
            ),
            const SizedBox(height: 12),
            CheckboxListTile(
              value: _acceptedTerms,
              onChanged: _busy
                  ? null
                  : (value) => setState(() => _acceptedTerms = value ?? false),
              contentPadding: EdgeInsets.zero,
              dense: true,
              controlAffinity: ListTileControlAffinity.leading,
              title: const Text(
                'Я принимаю условия использования Cloudflare WARP.',
                style: TextStyle(fontSize: 13),
              ),
            ),
            const SizedBox(height: 7),
            SizedBox(
              width: double.infinity,
              child: FilledButton.icon(
                onPressed: _busy ? null : _generate,
                icon: _busy
                    ? const SizedBox(
                        width: 17,
                        height: 17,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Icon(Icons.auto_awesome_rounded),
                label: Text(_busy ? 'ГЕНЕРАЦИЯ…' : 'СОЗДАТЬ КОНФИГУРАЦИИ'),
                style: FilledButton.styleFrom(
                  minimumSize: const Size.fromHeight(54),
                  backgroundColor: const Color(0xFF8B5CF6),
                  foregroundColor: Colors.white,
                  textStyle: const TextStyle(
                    fontWeight: FontWeight.w800,
                    letterSpacing: 0.5,
                  ),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(14),
                  ),
                ),
              ),
            ),
            if (_busy || _stage.isNotEmpty) ...[
              const SizedBox(height: 15),
              if (_busy) const LinearProgressIndicator(minHeight: 3),
              const SizedBox(height: 8),
              Text(
                _stage,
                style: const TextStyle(
                  color: Color(0xFFBDAAFF),
                  fontSize: 12,
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }

  Widget _dropdown<T>({
    required String label,
    required T value,
    required List<T> values,
    required ValueChanged<T> onChanged,
  }) {
    return DropdownButtonFormField<T>(
      value: value,
      isExpanded: true,
      decoration: InputDecoration(labelText: label),
      items: values
          .map(
            (item) => DropdownMenuItem<T>(
              value: item,
              child: Text(item.toString()),
            ),
          )
          .toList(),
      onChanged: (next) {
        if (next != null) onChanged(next);
      },
    );
  }

  Widget _errorCard(String message) {
    return Card(
      color: const Color(0xFF2A131B),
      child: Padding(
        padding: const EdgeInsets.all(15),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Icon(Icons.error_outline, color: Color(0xFFFF8799)),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                message,
                style: const TextStyle(color: Color(0xFFFFC3CC)),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _resultCards(WarpProfile profile) {
    final dns = _readDns();
    final wireGuard = profile.wireGuardConfig(dns: dns, mtu: _mtu);
    final awg = profile.amneziaWg31Config(dns: dns, mtu: _mtu);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const _SectionHeading(
          number: '02',
          title: 'Конфигурации готовы',
          subtitle: 'Приватный ключ хранится только в памяти приложения.',
        ),
        const SizedBox(height: 12),
        _configCard(
          title: 'WireGuard',
          subtitle: 'Стандартный профиль Cloudflare WARP.',
          icon: Icons.shield_outlined,
          fileName: 'NOVA-WARP-WireGuard.conf',
          content: wireGuard,
        ),
        const SizedBox(height: 10),
        _configCard(
          title: 'AmneziaWG 3.1',
          subtitle: 'Файл для импорта в AmneziaWG с отключённой маскировкой.',
          icon: Icons.layers_outlined,
          fileName: 'NOVA-WARP-AmneziaWG-3.1.conf',
          content: awg,
        ),
        const SizedBox(height: 10),
        Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: const Color(0xFF211B12),
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: const Color(0xFF66502E)),
          ),
          child: const Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(Icons.info_outline, color: Color(0xFFFFCF82)),
              SizedBox(width: 10),
              Expanded(
                child: Text(
                  'Важно: Cloudflare WARP поддерживает здесь обычный WireGuard. '
                  'AmneziaWG-файл предназначен для импорта в приложение AmneziaWG, '
                  'но параметры обфускации выключены. Ненулевые AWG-параметры '
                  'не сделают сервер Cloudflare совместимым с AmneziaWG.',
                  style: TextStyle(
                    color: Color(0xFFFFE2B5),
                    fontSize: 12,
                    height: 1.45,
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),
        Text(
          'Endpoint: ${profile.endpointHost}:${profile.endpointPort}  •  '
          'Адрес: ${profile.addresses.join(', ')}',
          style: const TextStyle(
            color: Color(0xFF8E89A0),
            fontSize: 11,
          ),
        ),
      ],
    );
  }

  Widget _configCard({
    required String title,
    required String subtitle,
    required IconData icon,
    required String fileName,
    required String content,
  }) {
    return Card(
      child: ExpansionTile(
        leading: Icon(icon, color: const Color(0xFFBBA3FF)),
        title: Text(title, style: const TextStyle(fontWeight: FontWeight.w700)),
        subtitle: Text(
          subtitle,
          style: const TextStyle(fontSize: 11, color: Color(0xFF9D97AD)),
        ),
        childrenPadding: const EdgeInsets.fromLTRB(14, 0, 14, 14),
        children: [
          Container(
            width: double.infinity,
            constraints: const BoxConstraints(maxHeight: 210),
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: const Color(0xFF07080D),
              borderRadius: BorderRadius.circular(10),
              border: Border.all(color: const Color(0xFF302A43)),
            ),
            child: SingleChildScrollView(
              child: SelectableText(
                content,
                style: const TextStyle(
                  fontFamily: 'monospace',
                  fontSize: 11,
                  height: 1.5,
                ),
              ),
            ),
          ),
          const SizedBox(height: 11),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              OutlinedButton.icon(
                onPressed: () => _copy(content, title),
                icon: const Icon(Icons.copy, size: 16),
                label: const Text('Копировать'),
              ),
              FilledButton.icon(
                onPressed: () => _export(fileName, content),
                icon: const Icon(Icons.save_alt, size: 16),
                label: const Text('Экспорт .conf'),
              ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _infoCard() {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(17),
        child: const Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(Icons.lock_outline, color: Color(0xFF9F83FF)),
                SizedBox(width: 9),
                Text(
                  'Конфиденциальность',
                  style: TextStyle(fontWeight: FontWeight.w700),
                ),
              ],
            ),
            SizedBox(height: 9),
            Text(
              'Приватный ключ создаётся на устройстве и не отправляется '
              'на сервер NOVA. Cloudflare получает только публичный ключ, '
              'необходимый для регистрации WARP. Экспортированный .conf '
              'содержит приватный ключ — не публикуй его и не пересылай незнакомым людям.',
              style: TextStyle(
                color: Color(0xFFAAA5B8),
                fontSize: 12,
                height: 1.5,
              ),
            ),
            SizedBox(height: 10),
            Text(
              'Регистрация использует внутренний API Cloudflare WARP. '
              'Он не является стабильным публичным API и может измениться '
              'или перестать принимать такие запросы.',
              style: TextStyle(
                color: Color(0xFFE2BC86),
                fontSize: 11,
                height: 1.45,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _SectionHeading extends StatelessWidget {
  const _SectionHeading({
    required this.number,
    required this.title,
    required this.subtitle,
  });

  final String number;
  final String title;
  final String subtitle;

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Container(
          width: 38,
          height: 38,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: const Color(0xFF211A35),
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: const Color(0xFF57418B)),
          ),
          child: Text(
            number,
            style: const TextStyle(
              color: Color(0xFFC9B5FF),
              fontWeight: FontWeight.w800,
            ),
          ),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                title,
                style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w800),
              ),
              const SizedBox(height: 3),
              Text(
                subtitle,
                style: const TextStyle(
                  color: Color(0xFF9D97AD),
                  fontSize: 12,
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}
