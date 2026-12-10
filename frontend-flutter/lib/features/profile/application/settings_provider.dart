import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../features/profile/data/user_preferences.dart';
import '../data/profile_repository.dart';

final settingsProvider =
    AsyncNotifierProvider<SettingsNotifier, UserPreferences>(SettingsNotifier.new);

class SettingsNotifier extends AsyncNotifier<UserPreferences> {
  @override
  Future<UserPreferences> build() =>
      ref.read(profileRepositoryProvider).getPreferences();

  Future<void> save(UserPreferences preferences) async {
    final updated =
        await ref.read(profileRepositoryProvider).updatePreferences(preferences);
    state = AsyncData(updated);
  }
}
