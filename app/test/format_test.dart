import 'package:flutter_test/flutter_test.dart';
import 'package:nova_warp_generator/warp_service.dart';

void main() {
  const profile = WarpProfile(
    privateKey: 'PRIVATE_KEY',
    addresses: ['172.16.0.2/32', '2606:4700:110:8765::2/128'],
    peerPublicKey: 'PEER_PUBLIC_KEY',
    endpointHost: 'engage.cloudflareclient.com',
    endpointPort: 2408,
    allowedIps: ['0.0.0.0/0', '::/0'],
  );

  test('WireGuard export contains the required sections and values', () {
    final config = profile.wireGuardConfig(
      dns: const ['1.1.1.1', '1.0.0.1'],
      mtu: 1280,
    );

    expect(config, contains('[Interface]'));
    expect(config, contains('[Peer]'));
    expect(config, contains('PrivateKey = PRIVATE_KEY'));
    expect(config, contains('Address = 172.16.0.2/32, 2606:4700:110:8765::2/128'));
    expect(config, contains('Endpoint = engage.cloudflareclient.com:2408'));
    expect(config, contains('AllowedIPs = 0.0.0.0/0, ::/0'));
  });

  test('AmneziaWG export explicitly disables incompatible obfuscation', () {
    final config = profile.amneziaWg31Config(
      dns: const ['9.9.9.9'],
      mtu: 1280,
    );

    expect(config, contains('Jc = 0'));
    expect(config, contains('Jmin = 0'));
    expect(config, contains('Jmax = 0'));
    expect(config, contains('S1 = 0'));
    expect(config, contains('S4 = 0'));
    expect(config, contains('H1 = 1'));
    expect(config, contains('H4 = 4'));
    expect(config, contains('Endpoint = engage.cloudflareclient.com:2408'));
  });
}
