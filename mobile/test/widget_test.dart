import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:bookbyown/presentation/widgets/ui.dart';

void main() {
  testWidgets('Loading view renders a progress indicator', (tester) async {
    await tester.pumpWidget(const Directionality(
      textDirection: TextDirection.ltr,
      child: LoadingView(message: 'Loading...'),
    ));
    expect(find.byType(CircularProgressIndicator), findsOneWidget);
    expect(find.text('Loading...'), findsOneWidget);
  });
}
