import 'package:flutter_test/flutter_test.dart';
import 'package:exambrodx_flutter/main.dart';

void main() {
  testWidgets('renders hybrid diagnostics screen', (tester) async {
    await tester.pumpWidget(const ExambroDxFlutterModule());
    expect(find.text('ExambroDX Hybrid Tools'), findsOneWidget);
    expect(find.text('Request native snapshot'), findsOneWidget);
  });
}
