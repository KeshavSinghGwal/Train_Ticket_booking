import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api_exception.dart';
import '../../data/models.dart';
import 'core_providers.dart';

class PassengerDraft {
  final String name;
  final int age;
  final String gender;
  final String seatPreference;
  const PassengerDraft({
    this.name = '', this.age = 25, this.gender = 'MALE', this.seatPreference = 'NO_PREFERENCE',
  });
  PassengerDraft copyWith({String? name, int? age, String? gender, String? seatPreference}) =>
      PassengerDraft(
        name: name ?? this.name, age: age ?? this.age, gender: gender ?? this.gender,
        seatPreference: seatPreference ?? this.seatPreference,
      );
  Map<String, dynamic> toJson() => {
    'name': name, 'age': age, 'gender': gender, 'seatPreference': seatPreference,
  };
}

class BookingDraft {
  final int? trainId;
  final String trainNumber;
  final String trainName;
  final String fromCode;
  final String toCode;
  final String journeyDate;
  final String classCode;
  final String coachNumber;
  final String seatPreference;
  final bool adjacentSeats;
  final List<SeatInfo> seats;
  final List<PassengerDraft> passengers;
  final Booking? booking;
  final PaymentOrder? order;

  const BookingDraft({
    this.trainId, this.trainNumber = '', this.trainName = '', this.fromCode = '',
    this.toCode = '', this.journeyDate = '', this.classCode = 'SL', this.coachNumber = '',
    this.seatPreference = 'NO_PREFERENCE', this.adjacentSeats = false,
    this.seats = const [], this.passengers = const [], this.booking, this.order,
  });

  BookingDraft copyWith({
    int? trainId, String? trainNumber, String? trainName, String? fromCode, String? toCode,
    String? journeyDate, String? classCode, String? coachNumber, String? seatPreference,
    bool? adjacentSeats, List<SeatInfo>? seats, List<PassengerDraft>? passengers,
    Booking? booking, PaymentOrder? order,
  }) => BookingDraft(
    trainId: trainId ?? this.trainId, trainNumber: trainNumber ?? this.trainNumber,
    trainName: trainName ?? this.trainName, fromCode: fromCode ?? this.fromCode,
    toCode: toCode ?? this.toCode, journeyDate: journeyDate ?? this.journeyDate,
    classCode: classCode ?? this.classCode, coachNumber: coachNumber ?? this.coachNumber,
    seatPreference: seatPreference ?? this.seatPreference, adjacentSeats: adjacentSeats ?? this.adjacentSeats,
    seats: seats ?? this.seats, passengers: passengers ?? this.passengers,
    booking: booking ?? this.booking, order: order ?? this.order,
  );

  Map<String, dynamic> toRequest() => {
    'trainId': trainId,
    'journeyDate': journeyDate,
    'fromStationCode': fromCode,
    'toStationCode': toCode,
    'classCode': classCode,
    'passengers': passengers.map((p) => p.toJson()).toList(),
    'seatPreference': seatPreference,
    'adjacentSeats': adjacentSeats,
    'coachNumber': coachNumber.isEmpty ? null : coachNumber,
  };
}

class BookingDraftNotifier extends Notifier<BookingDraft> {
  @override
  BookingDraft build() => const BookingDraft();

  void startSearch({required String from, required String to, required String date, required String clazz}) {
    state = BookingDraft(fromCode: from, toCode: to, journeyDate: date, classCode: clazz);
  }

  void updateClass(String clazz) => state = state.copyWith(classCode: clazz);

  void chooseTrain(TrainSearchResult train) {
    state = state.copyWith(
      trainId: train.trainId, trainNumber: train.trainNumber, trainName: train.trainName,
      classCode: state.classCode.isEmpty ? 'SL' : state.classCode,
    );
  }

  void chooseSeats(String coach, String preference, bool adjacent, List<SeatInfo> seats) {
    state = state.copyWith(
      coachNumber: coach, seatPreference: preference, adjacentSeats: adjacent, seats: seats,
      passengers: List.generate(seats.length, (_) => const PassengerDraft()),
    );
  }

  void setPassenger(int index, PassengerDraft passenger) {
    final list = List<PassengerDraft>.from(state.passengers);
    if (index >= 0 && index < list.length) list[index] = passenger;
    state = state.copyWith(passengers: list);
  }

  void setBooking(Booking booking) => state = state.copyWith(booking: booking);
  void setOrder(PaymentOrder order) => state = state.copyWith(order: order);
  void clear() => state = const BookingDraft();
}

final bookingDraftProvider = NotifierProvider<BookingDraftNotifier, BookingDraft>(BookingDraftNotifier.new);

class SearchState {
  final String from;
  final String to;
  final String date;
  final String classCode;
  final String sortBy;
  final String sortDir;
  final List<TrainSearchResult> results;
  final bool loading;
  final String? error;

  const SearchState({
    this.from = 'NDLS', this.to = 'JP', this.date = '', this.classCode = '',
    this.sortBy = 'departure', this.sortDir = 'asc', this.results = const [],
    this.loading = false, this.error,
  });

  SearchState copyWith({
    String? from, String? to, String? date, String? classCode, String? sortBy, String? sortDir,
    List<TrainSearchResult>? results, bool? loading, String? error,
  }) => SearchState(
    from: from ?? this.from, to: to ?? this.to, date: date ?? this.date,
    classCode: classCode ?? this.classCode, sortBy: sortBy ?? this.sortBy,
    sortDir: sortDir ?? this.sortDir, results: results ?? this.results,
    loading: loading ?? this.loading, error: error,
  );
}

class SearchNotifier extends Notifier<SearchState> {
  @override
  SearchState build() => SearchState();

  void setRoute({required String from, required String to, required String date, String? classCode}) {
    state = state.copyWith(from: from, to: to, date: date, classCode: classCode);
  }

  void setClass(String? clazz) => state = state.copyWith(classCode: clazz);

  void setSort(String sortBy, String sortDir) => state = state.copyWith(sortBy: sortBy, sortDir: sortDir);

  Future<void> search() async {
    if (state.from.trim().isEmpty || state.to.trim().isEmpty) {
      state = state.copyWith(error: 'Select source and destination stations');
      return;
    }
    state = state.copyWith(loading: true, error: null);
    try {
      final page = await ref.read(trainRepositoryProvider).searchTrains(
        from: state.from.toUpperCase(), to: state.to.toUpperCase(), date: state.date,
        classCode: state.classCode, sortBy: state.sortBy, sortDir: state.sortDir,
      );
      state = state.copyWith(results: page.content, loading: false);
    } on ApiException catch (e) {
      state = state.copyWith(loading: false, error: e.message, results: const []);
    }
  }
}

final searchProvider = NotifierProvider<SearchNotifier, SearchState>(SearchNotifier.new);
