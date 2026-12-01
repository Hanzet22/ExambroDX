import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

const MethodChannel _hostChannel = MethodChannel('org.exambrodx/hybrid');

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

class _HybridDiagnosticsPageState extends State<HybridDiagnosticsPage> {
  Map<String, dynamic> _snapshot = const <String, dynamic>{};
  String _bridgeState = 'Waiting for native host';
  bool _loading = false;

  @override
  void initState() {
    super.initState();
    _hostChannel.setMethodCallHandler(_handleNativeCall);
  }

  Future<void> _handleNativeCall(MethodCall call) async {
    if (call.method == 'nativeReady' && call.arguments is Map) {
      final incoming = Map<String, dynamic>.from(call.arguments as Map);
      if (!mounted) return;
      setState(() {
        _snapshot = incoming;
        _bridgeState = 'Native host connected';
      });
    }
  }

  Future<void> _requestNativeSnapshot() async {
    setState(() => _loading = true);
    try {
      final result = await _hostChannel.invokeMapMethod<String, dynamic>('getExamSnapshot');
      if (!mounted) return;
      setState(() {
        _snapshot = result ?? const <String, dynamic>{};
        _bridgeState = 'Snapshot received from Kotlin';
      });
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
    _hostChannel.setMethodCallHandler(null);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final status = _snapshot['status']?.toString() ?? 'No status received';
    final currentUrl = _snapshot['currentUrl']?.toString() ?? 'Not loaded';
    final allowedHosts = _snapshot['allowedHostCount']?.toString() ?? '0';

    return Scaffold(
      appBar: AppBar(title: const Text('ExambroDX Hybrid Tools')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Text('Flutter Add-to-App surface', style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 8),
          Text(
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
                  Text('Browser status: $status'),
                  const SizedBox(height: 8),
                  Text('Current URL: $currentUrl'),
                  const SizedBox(height: 8),
                  Text('Allowed host entries: $allowedHosts'),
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
