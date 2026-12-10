import 'package:bx_jeunes_impact/features/activities/data/registration.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../data/registration_repository.dart';
 
final myRegistrationsProvider = FutureProvider<List<Registration>>(
  (ref) => ref.read(registrationRepositoryProvider).fetchMine(),
);