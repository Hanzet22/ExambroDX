import 'package:pigeon/pigeon.dart';

class ExamSnapshot {
  ExamSnapshot({
    required this.protocolVersion,
    required this.status,
    required this.currentUrl,
    required this.allowedHostCount,
  });

  int protocolVersion;
  String status;
  String currentUrl;
  int allowedHostCount;
}

@HostApi()
abstract class ExambroHostApi {
  ExamSnapshot getExamSnapshot();
}

@FlutterApi()
abstract class ExambroFlutterApi {
  @asyncCallback
  void nativeReady(ExamSnapshot snapshot);
}
