import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'src/pigeon/messages.g.dart';

void main() => runApp(const ExambroDxFlutterModule());

class ExambroDxFlutterModule extends StatelessWidget {
  const ExambroDxFlutterModule({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
        debugShowCheckedModeBanner: false,
        theme: ThemeData(
          colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF2457C5)),
          useMaterial3: true,
        ),
        home: const HybridDiagnosticsPage(),
      );
}

class HybridDiagnosticsPage extends StatefulWidget {
  const HybridDiagnosticsPage({super.key});

  @override
  State<HybridDiagnosticsPage> createState() => _HybridDiagnosticsPageState();
}

class _HybridDiagnosticsPageState extends State<HybridDiagnosticsPage>
    implements ExambroFlutterApi {
  static const int _supportedProtocolVersion = 2;

  final ExambroHostApi _hostApi = ExambroHostApi();
  ExamSnapshot? _snapshot;
  String _bridgeState = 'Waiting for native host';
  bool _loading = false;

  @override
  void initState() {
    super.initState();
    ExambroFlutterApi.setUp(this);
  }

  @override
  Future<void> nativeReady(ExamSnapshot snapshot) async {
    _acceptSnapshot(snapshot, 'Native host connected');
  }

  void _acceptSnapshot(ExamSnapshot snapshot, String bridgeState) {
    if (!mounted) return;
    final versionIsSupported = snapshot.protocolVersion == _supportedProtocolVersion;
    setState(() {
      _snapshot = snapshot;
      _bridgeState = versionIsSupported
          ? bridgeState
          : 'Unsupported bridge protocol: ${snapshot.protocolVersion}';
    });
  }

  Future<void> _requestNativeSnapshot() async {
    setState(() => _loading = true);
    try {
      final result = await _hostApi.getExamSnapshot();
      _acceptSnapshot(result, 'Snapshot received from Kotlin');
    } on PlatformException catch (error) {
      if (!mounted) return;
      setState(() => _bridgeState = 'Native request failed: ${error.code}');
    } on MissingPluginException {
      if (!mounted) return;
      setState(() => _bridgeState = 'Native bridge is unavailable');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  void dispose() {
    ExambroFlutterApi.setUp(null);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final snapshot = _snapshot;
    final status = snapshot?.status ?? 'No status received';
    final currentUrl = snapshot?.currentUrl.isNotEmpty == true
        ? snapshot!.currentUrl
        : 'Not loaded';
    final allowedHosts = snapshot?.allowedHostCount.toString() ?? '0';
    final policyEngine = snapshot?.policyEngine ?? 'Unknown';
    final originHost = snapshot?.originHost.isNotEmpty == true
        ? snapshot!.originHost
        : 'Not pinned';
    final protocolVersion = snapshot?.protocolVersion.toString() ?? 'Unknown';

    return Scaffold(
      appBar: AppBar(title: const Text('ExambroDX Hybrid Tools')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Text('Flutter Add-to-App surface', style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 8),
          const Text(
            'This screen runs inside the ExambroDX Android application. '
            'Kotlin remains the authority for exam and security state.',
          ),
          const SizedBox(height: 20),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('Bridge: $_bridgeState'),
                  const SizedBox(height: 12),
                  Text('Protocol version: $protocolVersion'),
                  const SizedBox(height: 8),
                  Text('Browser status: $status'),
                  const SizedBox(height: 8),
                  Text('Current URL: $currentUrl'),
                  const SizedBox(height: 8),
                  Text('Allowed host entries: $allowedHosts'),
                  const SizedBox(height: 8),
                  Text('Policy engine: $policyEngine'),
                  const SizedBox(height: 8),
                  Text('Exam origin: $originHost'),
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          FilledButton.icon(
            onPressed: _loading ? null : _requestNativeSnapshot,
            icon: const Icon(Icons.sync),
            label: Text(_loading ? 'Requesting…' : 'Request native snapshot'),
          ),
        ],
      ),
    );
  }
}
