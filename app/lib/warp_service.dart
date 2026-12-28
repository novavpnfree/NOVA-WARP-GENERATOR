import 'dart:convert';
import 'dart:io';

import 'package:cryptography/cryptography.dart';
import 'package:http/http.dart' as http;

class WarpException implements Exception {
  const WarpException(this.message);
  final String message;

  @override
  String toString() => message;
}

class WarpProfile {
  const WarpProfile({
    required this.privateKey,
    required this.addresses,
    required this.peerPublicKey,
    required this.endpointHost,
    required this.endpointPort,
    required this.allowedIps,
  });

  final String privateKey;
  final List<String> addresses;
  final String peerPublicKey;
  final String endpointHost;
  final int endpointPort;
  final List<String> allowedIps;

  String wireGuardConfig({
    required List<String> dns,
    required int mtu,
  }) {
    return _buildConfig(dns: dns, mtu: mtu);
  }

  String amneziaWg31Config({
    required List<String> dns,
    required int mtu,
  }) {
    // WARP's peer speaks standard WireGuard. These values explicitly leave
    // AmneziaWG's packet-obfuscation mechanisms disabled for compatibility.
    return _buildConfig(
      dns: dns,
      mtu: mtu,
      awgParameters: const [
        'Jc = 0',
        'Jmin = 0',
        'Jmax = 0',
        'S1 = 0',
        'S2 = 0',
        'S3 = 0',
        'S4 = 0',
        'H1 = 1',
        'H2 = 2',
        'H3 = 3',
        'H4 = 4',
      ],
    );
  }

  String _buildConfig({
    required List<String> dns,
    required int mtu,
    List<String> awgParameters = const [],
  }) {
    final endpoint = endpointHost.contains(':')
        ? '[$endpointHost]:$endpointPort'
        : '$endpointHost:$endpointPort';
    final lines = <String>[
      '[Interface]',
      'PrivateKey = $privateKey',
      'Address = ${addresses.join(', ')}',
      'DNS = ${dns.join(', ')}',
      'MTU = $mtu',
      ...awgParameters,
      '',
      '[Peer]',
      'PublicKey = $peerPublicKey',
      'AllowedIPs = ${allowedIps.join(', ')}',
      'Endpoint = $endpoint',
      'PersistentKeepalive = 25',
      '',
    ];
    return lines.join('\n');
  }
}

class WarpService {
  static final Uri _registerUri =
      Uri.parse('https://api.cloudflareclient.com/v0a4005/reg');
  static const String _clientVersion = 'a-6.30-3596';
  static const String _userAgent = 'okhttp/3.12.1';
  static const Set<int> _allowedPorts = {2408, 500, 1701, 4500, 854};

  Future<WarpProfile> generate({
    required bool android,
    required int requestedPort,
  }) async {
    final algorithm = X25519();
    final keyPair = await algorithm.newKeyPair();
    final privateKeyBytes = await keyPair.extractPrivateKeyBytes();
    final publicKey = await keyPair.extractPublicKey();
    final privateKey = base64Encode(privateKeyBytes);
    final publicKeyText = base64Encode(publicKey.bytes);

    final payload = <String, Object>{
      'key': publicKeyText,
      'install_id': '',
      'fcm_token': '',
      'warp_enabled': true,
      'tos': DateTime.now().toUtc().toIso8601String(),
      'type': android ? 'Android' : 'PC',
      'model': android ? 'Android' : 'Windows',
      'locale': 'ru_RU',
    };

    final client = http.Client();
    try {
      final response = await client
          .post(
            _registerUri,
            headers: const {
              'Content-Type': 'application/json; charset=UTF-8',
              'Accept': 'application/json',
              'User-Agent': _userAgent,
              'CF-Client-Version': _clientVersion,
            },
            body: jsonEncode(payload),
          )
          .timeout(const Duration(seconds: 20));

      Map<String, dynamic> data;
      try {
        final decoded = jsonDecode(response.body);
        if (decoded is! Map<String, dynamic>) {
          throw const FormatException('Expected JSON object');
        }
        data = decoded;
      } catch (_) {
        throw WarpException(
          'Cloudflare вернул непонятный ответ (HTTP ${response.statusCode}).',
        );
      }

      if (response.statusCode < 200 || response.statusCode >= 300 ||
          data['success'] == false) {
        final errors = data['errors'];
        var detail = '';
        if (errors is List && errors.isNotEmpty && errors.first is Map) {
          detail = (errors.first as Map)['message']?.toString() ?? '';
        }
        throw WarpException(
          detail.isNotEmpty
              ? 'Cloudflare отклонил регистрацию: $detail'
              : 'Cloudflare отклонил регистрацию (HTTP ${response.statusCode}).',
        );
      }

      final result = data['result'] is Map
          ? Map<String, dynamic>.from(data['result'] as Map)
          : data;
      final config = result['config'] is Map
          ? Map<String, dynamic>.from(result['config'] as Map)
          : <String, dynamic>{};
      final iface = config['interface'] is Map
          ? Map<String, dynamic>.from(config['interface'] as Map)
          : <String, dynamic>{};
      final peers = config['peers'];
      if (peers is! List || peers.isEmpty || peers.first is! Map) {
        throw const WarpException(
          'В ответе Cloudflare отсутствуют данные WireGuard-пира.',
        );
      }
      final peer = Map<String, dynamic>.from(peers.first as Map);
      final addresses = iface['addresses'] is Map
          ? Map<String, dynamic>.from(iface['addresses'] as Map)
          : <String, dynamic>{};
      final ipv4 = _normaliseAddress(addresses['v4']?.toString(), 32);
      final ipv6Raw = addresses['v6']?.toString();
      final ipv6 = ipv6Raw == null || ipv6Raw.isEmpty
          ? null
          : _normaliseAddress(ipv6Raw, 128);
      final peerKey = peer['public_key']?.toString() ?? '';

      if (ipv4 == null || !_isWireGuardKey(peerKey)) {
        throw const WarpException(
          'Cloudflare вернул неполные параметры конфигурации.',
        );
      }
      if (ipv6Raw != null && ipv6 == null) {
        throw const WarpException('Cloudflare вернул некорректный IPv6-адрес.');
      }

      final endpointInfo = peer['endpoint'];
      final candidates = <String>[];
      if (endpointInfo is String) {
        candidates.add(endpointInfo);
      } else if (endpointInfo is Map) {
        for (final name in const ['v4', 'host', 'ip', 'v6']) {
          final candidate = endpointInfo[name];
          if (candidate is String && candidate.isNotEmpty) {
            candidates.add(candidate);
          }
        }
      }
      _ParsedEndpoint? parsedEndpoint;
      for (final candidate in candidates) {
        parsedEndpoint = _parseEndpoint(candidate);
        if (parsedEndpoint != null) break;
      }
      if (parsedEndpoint == null) {
        throw const WarpException(
          'Cloudflare не вернул адрес VPN-сервера.',
        );
      }

      final advertised = endpointInfo is Map &&
              endpointInfo['ports'] is List
          ? (endpointInfo['ports'] as List)
              .map((value) => int.tryParse(value.toString()))
              .whereType<int>()
              .where(_allowedPorts.contains)
              .toSet()
              .toList()
          : <int>[];
      final availablePorts = advertised.isNotEmpty
          ? advertised
          : <int>[
              parsedEndpoint.port != null &&
                      _allowedPorts.contains(parsedEndpoint.port)
                  ? parsedEndpoint.port!
                  : 2408,
            ];
      final selectedPort = availablePorts.contains(requestedPort)
          ? requestedPort
          : availablePorts.first;

      final rawAllowed = peer['allowed_ips'];
      final allowedIps = rawAllowed is List
          ? rawAllowed.map((value) => value.toString()).where((v) => v.isNotEmpty).toList()
          : <String>['0.0.0.0/0', '::/0'];

      return WarpProfile(
        privateKey: privateKey,
        addresses: [ipv4, if (ipv6 != null) ipv6],
        peerPublicKey: peerKey,
        endpointHost: parsedEndpoint.host,
        endpointPort: selectedPort,
        allowedIps: allowedIps.isEmpty
            ? const ['0.0.0.0/0', '::/0']
            : allowedIps,
      );
    } on WarpException {
      rethrow;
    } on SocketException {
      throw const WarpException(
        'Нет соединения с Cloudflare. Проверь интернет и повтори попытку.',
      );
    } on HttpException {
      throw const WarpException(
        'Сетевое соединение с Cloudflare завершилось ошибкой.',
      );
    } on FormatException {
      throw const WarpException('Cloudflare вернул некорректные данные.');
    } catch (error) {
      if (error.toString().contains('TimeoutException')) {
        throw const WarpException(
          'Cloudflare не ответил за 20 секунд. Попробуй ещё раз позже.',
        );
      }
      throw WarpException('Не удалось создать конфигурацию: $error');
    } finally {
      client.close();
    }
  }

  static String? _normaliseAddress(String? value, int prefix) {
    if (value == null || value.isEmpty) return null;
    final address = value.split('/').first.trim();
    final parsed = InternetAddress.tryParse(address);
    if (parsed == null) return null;
    return value.contains('/') ? value : '$address/$prefix';
  }

  static bool _isWireGuardKey(String value) {
    try {
      return base64Decode(value).length == 32;
    } catch (_) {
      return false;
    }
  }

  static _ParsedEndpoint? _parseEndpoint(String value) {
    final raw = value.trim();
    if (raw.isEmpty) return null;
    final bracketed = RegExp(r'^\[([0-9a-fA-F:]+)\](?::(\d{1,5}))?$')
        .firstMatch(raw);
    if (bracketed != null) {
      final host = bracketed.group(1)!;
      final port = int.tryParse(bracketed.group(2) ?? '');
      return InternetAddress.tryParse(host)?.type == InternetAddressType.IPv6
          ? _ParsedEndpoint(host, port)
          : null;
    }

    var host = raw;
    int? port;
    final colon = raw.lastIndexOf(':');
    if (colon > 0 && raw.indexOf(':') == colon) {
      final possiblePort = int.tryParse(raw.substring(colon + 1));
      if (possiblePort != null) {
        host = raw.substring(0, colon);
        port = possiblePort;
      }
    }
    if (host.isEmpty || host.contains('/') || host.contains(' ')) return null;
    final ip = InternetAddress.tryParse(host);
    final isDomain = RegExp(
      r'^(?=.{1,253}$)[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?$',
    ).hasMatch(host);
    if (ip == null && !isDomain) return null;
    return _ParsedEndpoint(host, port);
  }
}

class _ParsedEndpoint {
  const _ParsedEndpoint(this.host, this.port);
  final String host;
  final int? port;
}
