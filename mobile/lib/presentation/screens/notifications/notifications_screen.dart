import 'package:flutter/material.dart';
import '../../../core/constants.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../data/models.dart';
import '../../../domain/providers/core_providers.dart';
import '../../widgets/app_scaffold.dart';
import '../../widgets/ui.dart';

final notificationsProvider = FutureProvider<ApiPage<AppNotification>>(
  (ref) => ref.read(notificationRepositoryProvider).list());

class NotificationsScreen extends ConsumerWidget {
  const NotificationsScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final notifications = ref.watch(notificationsProvider);
    return AppScaffold(
      title: 'Notifications',
      child: notifications.when(
        loading: () => const LoadingView(message: 'Loading notifications...'),
        error: (e, _) => ErrorView(message: e.toString(),
          onRetry: () => ref.invalidate(notificationsProvider)),
        data: (page) => page.content.isEmpty
            ? const EmptyView(icon: Icons.notifications_none,
                message: 'No notifications yet. Booking, payment and journey alerts appear here.')
            : RefreshIndicator(
                onRefresh: () async => ref.invalidate(notificationsProvider),
                child: ListView.builder(
                  itemCount: page.content.length,
                  itemBuilder: (_, i) {
                    final n = page.content[i];
                    return Card(
                      child: ListTile(
                        leading: CircleAvatar(
                          backgroundColor: n.isRead ? Colors.grey.shade200 : AppColors.primaryLight,
                          child: Icon(_icon(n.type), color: n.isRead ? Colors.grey : Colors.white, size: 18)),
                        title: Text(n.title, style: TextStyle(
                          fontWeight: n.isRead ? FontWeight.normal : FontWeight.bold)),
                        subtitle: Text('${n.body}\n${n.type}'),
                        isThreeLine: true,
                        trailing: n.isRead ? null : TextButton(
                          onPressed: () async {
                            await ref.read(notificationRepositoryProvider).markRead(n.id);
                            ref.invalidate(notificationsProvider);
                          }, child: const Text('Mark read')),
                      ),
                    );
                  },
                ),
              ),
      ),
    );
  }

  IconData _icon(String type) {
    if (type.contains('PAYMENT')) return Icons.payment;
    if (type.contains('TRAIN')) return Icons.train;
    if (type.contains('REFUND')) return Icons.account_balance_wallet;
    if (type.contains('WAITLIST')) return Icons.groups;
    if (type.contains('JOURNEY')) return Icons.calendar_month;
    return Icons.notifications;
  }
}
