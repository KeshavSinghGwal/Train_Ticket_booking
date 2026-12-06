import 'dart:convert';

// Small JSON helpers keep model parsing explicit and null-safe.
String str(Map<String, dynamic> j, String k) => (j[k] ?? '').toString();
int intOf(Map<String, dynamic> j, String k) =>
    j[k] == null ? 0 : (j[k] is num ? (j[k] as num).round() : int.tryParse(j[k].toString()) ?? 0);
double doubleOf(Map<String, dynamic> j, String k) =>
    j[k] == null ? 0.0 : (j[k] is num ? (j[k] as num).toDouble() : double.tryParse(j[k].toString()) ?? 0.0);
bool boolOf(Map<String, dynamic> j, String k) => j[k] == true || j[k] == 'true';
List<Map<String, dynamic>> listOf(Map<String, dynamic> j, String k) =>
    (j[k] as List? ?? []).map((e) => Map<String, dynamic>.from(e as Map)).toList();
Map<String, dynamic> mapOf(Map<String, dynamic> j, String k) =>
    j[k] == null ? <String, dynamic>{} : Map<String, dynamic>.from(j[k] as Map);

class ApiPage<T> {
  final List<T> content;
  final int page;
  final int totalPages;
  ApiPage(this.content, this.page, this.totalPages);
}

ApiPage<T> parsePage<T>(Map<String, dynamic> json, T Function(Map<String, dynamic>) factory) {
  return ApiPage(
    listOf(json, 'content').map(factory).toList(),
    intOf(json, 'page'),
    intOf(json, 'totalPages'),
  );
}

class AuthResponse {
  final String accessToken;
  final String refreshToken;
  final String tokenType;
  final int userId;
  final String fullName;
  final List<String> roles;
  final bool verified;
  AuthResponse({
    required this.accessToken, required this.refreshToken, required this.tokenType,
    required this.userId, required this.fullName, required this.roles, required this.verified,
  });
  factory AuthResponse.fromJson(Map<String, dynamic> j) => AuthResponse(
    accessToken: str(j, 'accessToken'), refreshToken: str(j, 'refreshToken'),
    tokenType: str(j, 'tokenType'), userId: intOf(j, 'userId'), fullName: str(j, 'fullName'),
    roles: (j['roles'] as List? ?? []).map((e) => e.toString()).toList(),
    verified: boolOf(j, 'verified'),
  );
  bool get isAdmin => roles.contains('ROLE_ADMIN');
}

class TravelPreference {
  final String? preferredClass;
  final String? seatPreference;
  final int? favouriteStationId;
  TravelPreference({this.preferredClass, this.seatPreference, this.favouriteStationId});
  factory TravelPreference.fromJson(Map<String, dynamic> j) => TravelPreference(
    preferredClass: j['preferredClass']?.toString(),
    seatPreference: j['seatPreference']?.toString(),
    favouriteStationId: j['favouriteStationId'] == null ? null : intOf(j, 'favouriteStationId'),
  );
}

class SavedRoute {
  final int id;
  final int fromStationId;
  final String fromCode;
  final int toStationId;
  final String toCode;
  final String? classCode;
  SavedRoute({required this.id, required this.fromStationId, required this.fromCode,
    required this.toStationId, required this.toCode, this.classCode});
  factory SavedRoute.fromJson(Map<String, dynamic> j) => SavedRoute(
    id: intOf(j, 'id'), fromStationId: intOf(j, 'fromStationId'), fromCode: str(j, 'fromCode'),
    toStationId: intOf(j, 'toStationId'), toCode: str(j, 'toCode'), classCode: j['classCode']?.toString(),
  );
}

class FrequentPassenger {
  final int id;
  final String name;
  final int age;
  final String gender;
  final String? seatPreference;
  FrequentPassenger({required this.id, required this.name, required this.age,
    required this.gender, this.seatPreference});
  factory FrequentPassenger.fromJson(Map<String, dynamic> j) => FrequentPassenger(
    id: intOf(j, 'id'), name: str(j, 'name'), age: intOf(j, 'age'), gender: str(j, 'gender'),
    seatPreference: j['seatPreference']?.toString(),
  );
}

class UserProfile {
  final int id;
  final String fullName;
  final String? email;
  final String? mobile;
  final bool verified;
  final List<String> roles;
  final TravelPreference? preferences;
  final List<SavedRoute> savedRoutes;
  final List<FrequentPassenger> frequentPassengers;
  UserProfile({
    required this.id, required this.fullName, this.email, this.mobile, required this.verified,
    required this.roles, this.preferences, required this.savedRoutes, required this.frequentPassengers,
  });
  factory UserProfile.fromJson(Map<String, dynamic> j) {
    final prefs = j['preferences'];
    return UserProfile(
      id: intOf(j, 'id'), fullName: str(j, 'fullName'), email: j['email']?.toString(),
      mobile: j['mobile']?.toString(), verified: boolOf(j, 'verified'),
      roles: (j['roles'] as List? ?? []).map((e) => e.toString()).toList(),
      preferences: prefs == null ? null : TravelPreference.fromJson(Map<String, dynamic>.from(prefs as Map)),
      savedRoutes: listOf(j, 'savedRoutes').map(SavedRoute.fromJson).toList(),
      frequentPassengers: listOf(j, 'frequentPassengers').map(FrequentPassenger.fromJson).toList(),
    );
  }
}

class Station {
  final int id;
  final String code;
  final String name;
  final String city;
  final String? state;
  Station({required this.id, required this.code, required this.name, required this.city, this.state});
  factory Station.fromJson(Map<String, dynamic> j) => Station(
    id: intOf(j, 'id'), code: str(j, 'code'), name: str(j, 'name'), city: str(j, 'city'),
    state: j['state']?.toString(),
  );
  String get label => '$code - $name';
}

class AvailableClass {
  final String classCode;
  final int availableSeats;
  final double farePerPassenger;
  final String? coachPositionNote;
  AvailableClass({required this.classCode, required this.availableSeats,
    required this.farePerPassenger, this.coachPositionNote});
  factory AvailableClass.fromJson(Map<String, dynamic> j) => AvailableClass(
    classCode: str(j, 'classCode'), availableSeats: intOf(j, 'availableSeats'),
    farePerPassenger: doubleOf(j, 'farePerPassenger'), coachPositionNote: j['coachPositionNote']?.toString(),
  );
}

class TrainSearchResult {
  final int trainId;
  final String trainNumber;
  final String trainName;
  final String fromCode;
  final String toCode;
  final String departure;
  final String arrival;
  final int durationMinutes;
  final int distanceKm;
  final List<AvailableClass> classes;
  final double minFare;
  final String scheduleStatus;
  final int delayMinutes;
  TrainSearchResult({
    required this.trainId, required this.trainNumber, required this.trainName,
    required this.fromCode, required this.toCode, required this.departure, required this.arrival,
    required this.durationMinutes, required this.distanceKm, required this.classes, required this.minFare,
    required this.scheduleStatus, required this.delayMinutes,
  });
  factory TrainSearchResult.fromJson(Map<String, dynamic> j) => TrainSearchResult(
    trainId: intOf(j, 'trainId'), trainNumber: str(j, 'trainNumber'), trainName: str(j, 'trainName'),
    fromCode: str(j, 'fromCode'), toCode: str(j, 'toCode'), departure: str(j, 'departure'),
    arrival: str(j, 'arrival'), durationMinutes: intOf(j, 'durationMinutes'),
    distanceKm: intOf(j, 'distanceKm'),
    classes: listOf(j, 'classes').map(AvailableClass.fromJson).toList(),
    minFare: doubleOf(j, 'minFare'), scheduleStatus: str(j, 'scheduleStatus'),
    delayMinutes: intOf(j, 'delayMinutes'),
  );
  String get durationLabel => '${durationMinutes ~/ 60}h ${durationMinutes % 60}m';
}

class Stop {
  final int stopNumber;
  final String stationCode;
  final String stationName;
  final String? arrival;
  final String departure;
  final int distanceKm;
  final int haltMinutes;
  Stop({required this.stopNumber, required this.stationCode, required this.stationName,
    this.arrival, required this.departure, required this.distanceKm, required this.haltMinutes});
  factory Stop.fromJson(Map<String, dynamic> j) => Stop(
    stopNumber: intOf(j, 'stopNumber'), stationCode: str(j, 'stationCode'), stationName: str(j, 'stationName'),
    arrival: j['arrival']?.toString(), departure: str(j, 'departure'),
    distanceKm: intOf(j, 'distanceKm'), haltMinutes: intOf(j, 'haltMinutes'),
  );
}

class TrainDetails {
  final int trainId;
  final String trainNumber;
  final String trainName;
  final String trainType;
  final List<Stop> stops;
  final List<AvailableClass> classes;
  final String disclaimer;
  TrainDetails({required this.trainId, required this.trainNumber, required this.trainName,
    required this.trainType, required this.stops, required this.classes, required this.disclaimer});
  factory TrainDetails.fromJson(Map<String, dynamic> j) => TrainDetails(
    trainId: intOf(j, 'trainId'), trainNumber: str(j, 'trainNumber'), trainName: str(j, 'trainName'),
    trainType: str(j, 'trainType'), stops: listOf(j, 'stops').map(Stop.fromJson).toList(),
    classes: listOf(j, 'classes').map(AvailableClass.fromJson).toList(), disclaimer: str(j, 'disclaimer'),
  );
}

class SeatInfo {
  final String number;
  final String type;
  final bool occupied;
  SeatInfo({required this.number, required this.type, required this.occupied});
  factory SeatInfo.fromJson(Map<String, dynamic> j) => SeatInfo(
    number: str(j, 'number'), type: str(j, 'type'), occupied: boolOf(j, 'occupied'),
  );
}

class CoachSeatMap {
  final int coachId;
  final String coachNumber;
  final String classCode;
  final String? positionNote;
  final List<SeatInfo> seats;
  CoachSeatMap({required this.coachId, required this.coachNumber, required this.classCode,
    this.positionNote, required this.seats});
  factory CoachSeatMap.fromJson(Map<String, dynamic> j) => CoachSeatMap(
    coachId: intOf(j, 'coachId'), coachNumber: str(j, 'coachNumber'), classCode: str(j, 'classCode'),
    positionNote: j['positionNote']?.toString(),
    seats: listOf(j, 'seats').map(SeatInfo.fromJson).toList(),
  );
}

class SeatMap {
  final int trainId;
  final String trainNumber;
  final String journeyDate;
  final String fromCode;
  final String toCode;
  final String classCode;
  final List<CoachSeatMap> coaches;
  final int availableSeats;
  SeatMap({required this.trainId, required this.trainNumber, required this.journeyDate,
    required this.fromCode, required this.toCode, required this.classCode,
    required this.coaches, required this.availableSeats});
  factory SeatMap.fromJson(Map<String, dynamic> j) => SeatMap(
    trainId: intOf(j, 'trainId'), trainNumber: str(j, 'trainNumber'), journeyDate: str(j, 'journeyDate'),
    fromCode: str(j, 'fromCode'), toCode: str(j, 'toCode'), classCode: str(j, 'classCode'),
    coaches: listOf(j, 'coaches').map(CoachSeatMap.fromJson).toList(),
    availableSeats: intOf(j, 'availableSeats'),
  );
}

class FareBreakdown {
  final double baseFare;
  final double tax;
  final double serviceFee;
  final double total;
  final String currency;
  FareBreakdown({required this.baseFare, required this.tax, required this.serviceFee,
    required this.total, required this.currency});
  factory FareBreakdown.fromJson(Map<String, dynamic> j) => FareBreakdown(
    baseFare: doubleOf(j, 'baseFare'), tax: doubleOf(j, 'tax'), serviceFee: doubleOf(j, 'serviceFee'),
    total: doubleOf(j, 'total'), currency: j['currency']?.toString() ?? 'INR',
  );
  static FareBreakdown empty() => FareBreakdown(
    baseFare: 0, tax: 0, serviceFee: 0, total: 0, currency: 'INR');
}

class BookingPassenger {
  final int id;
  final String name;
  final int age;
  final String gender;
  final String? seatPreference;
  final String? coachNumber;
  final String? seatNumber;
  final String status;
  BookingPassenger({required this.id, required this.name, required this.age, required this.gender,
    this.seatPreference, this.coachNumber, this.seatNumber, required this.status});
  factory BookingPassenger.fromJson(Map<String, dynamic> j) => BookingPassenger(
    id: intOf(j, 'id'), name: str(j, 'name'), age: intOf(j, 'age'), gender: str(j, 'gender'),
    seatPreference: j['seatPreference']?.toString(), coachNumber: j['coachNumber']?.toString(),
    seatNumber: j['seatNumber']?.toString(), status: str(j, 'status'),
  );
}

class Booking {
  final int id;
  final String pnr;
  final String status;
  final String trainNumber;
  final String trainName;
  final String journeyDate;
  final String fromCode;
  final String toCode;
  final String classCode;
  final List<BookingPassenger> passengers;
  final FareBreakdown fare;
  final String paymentStatus;
  final String disclaimer;
  final String? createdAt;
  Booking({required this.id, required this.pnr, required this.status, required this.trainNumber,
    required this.trainName, required this.journeyDate, required this.fromCode, required this.toCode,
    required this.classCode, required this.passengers, required this.fare, required this.paymentStatus,
    required this.disclaimer, this.createdAt});
  factory Booking.fromJson(Map<String, dynamic> j) => Booking(
    id: intOf(j, 'id'), pnr: str(j, 'pnr'), status: str(j, 'status'), trainNumber: str(j, 'trainNumber'),
    trainName: str(j, 'trainName'), journeyDate: str(j, 'journeyDate'), fromCode: str(j, 'fromCode'),
    toCode: str(j, 'toCode'), classCode: str(j, 'classCode'),
    passengers: listOf(j, 'passengers').map(BookingPassenger.fromJson).toList(),
    fare: j['fare'] == null ? FareBreakdown.empty()
        : FareBreakdown.fromJson(Map<String, dynamic>.from(j['fare'] as Map)),
    paymentStatus: str(j, 'paymentStatus'), disclaimer: str(j, 'disclaimer'),
    createdAt: j['createdAt']?.toString(),
  );
}

class PaymentOrder {
  final String orderId;
  final double amount;
  final String currency;
  final String keyId;
  final int bookingId;
  final bool demoMode;
  final String? note;
  PaymentOrder({required this.orderId, required this.amount, required this.currency,
    required this.keyId, required this.bookingId, required this.demoMode, this.note});
  factory PaymentOrder.fromJson(Map<String, dynamic> j) => PaymentOrder(
    orderId: str(j, 'orderId'), amount: doubleOf(j, 'amount'), currency: str(j, 'currency'),
    keyId: str(j, 'keyId'), bookingId: intOf(j, 'bookingId'), demoMode: boolOf(j, 'demoMode'),
    note: j['note']?.toString(),
  );
}

class QrTicket {
  final String pnr;
  final String signedPayload;
  final String imageBase64;
  final String trainNumber;
  final String journeyDate;
  final List<String> passengers;
  final bool demonstrationOnly;
  final String disclaimer;
  QrTicket({required this.pnr, required this.signedPayload, required this.imageBase64,
    required this.trainNumber, required this.journeyDate, required this.passengers,
    required this.demonstrationOnly, required this.disclaimer});
  factory QrTicket.fromJson(Map<String, dynamic> j) => QrTicket(
    pnr: str(j, 'pnr'), signedPayload: str(j, 'signedPayload'), imageBase64: str(j, 'imageBase64'),
    trainNumber: str(j, 'trainNumber'), journeyDate: str(j, 'journeyDate'),
    passengers: (j['passengers'] as List? ?? []).map((e) => e.toString()).toList(),
    demonstrationOnly: boolOf(j, 'demonstrationOnly'), disclaimer: str(j, 'disclaimer'),
  );
}

class AppNotification {
  final int id;
  final String title;
  final String body;
  final String type;
  final bool isRead;
  final String? createdAt;
  AppNotification({required this.id, required this.title, required this.body, required this.type,
    required this.isRead, this.createdAt});
  factory AppNotification.fromJson(Map<String, dynamic> j) => AppNotification(
    id: intOf(j, 'id'), title: str(j, 'title'), body: str(j, 'body'), type: str(j, 'type'),
    isRead: boolOf(j, 'isRead'), createdAt: j['createdAt']?.toString(),
  );
}

class AdminStats {
  final int users, trains, stations, bookings, confirmedBookings, waitlistedBookings;
  final int cancelledBookings, capturedPayments, processedRefunds, activeWaitlistEntries;
  final double revenue, refundedAmount;
  AdminStats({required this.users, required this.trains, required this.stations, required this.bookings,
    required this.confirmedBookings, required this.waitlistedBookings, required this.cancelledBookings,
    required this.capturedPayments, required this.processedRefunds, required this.activeWaitlistEntries,
    required this.revenue, required this.refundedAmount});
  factory AdminStats.fromJson(Map<String, dynamic> j) => AdminStats(
    users: intOf(j, 'users'), trains: intOf(j, 'trains'), stations: intOf(j, 'stations'),
    bookings: intOf(j, 'bookings'), confirmedBookings: intOf(j, 'confirmedBookings'),
    waitlistedBookings: intOf(j, 'waitlistedBookings'), cancelledBookings: intOf(j, 'cancelledBookings'),
    capturedPayments: intOf(j, 'capturedPayments'), processedRefunds: intOf(j, 'processedRefunds'),
    activeWaitlistEntries: intOf(j, 'activeWaitlistEntries'), revenue: doubleOf(j, 'revenue'),
    refundedAmount: doubleOf(j, 'refundedAmount'),
  );
}

class AlternativeLeg {
  final String trainNumber, trainName, fromCode, toCode, departure, arrival;
  final int distanceKm;
  final double fare;
  AlternativeLeg({required this.trainNumber, required this.trainName, required this.fromCode,
    required this.toCode, required this.departure, required this.arrival, required this.distanceKm,
    required this.fare});
  factory AlternativeLeg.fromJson(Map<String, dynamic> j) => AlternativeLeg(
    trainNumber: str(j, 'trainNumber'), trainName: str(j, 'trainName'), fromCode: str(j, 'fromCode'),
    toCode: str(j, 'toCode'), departure: str(j, 'departure'), arrival: str(j, 'arrival'),
    distanceKm: intOf(j, 'distanceKm'), fare: doubleOf(j, 'fare'),
  );
}

class AlternativeJourney {
  final String fromCode, toCode, journeyDate;
  final List<AlternativeLeg> legs;
  final int totalDurationMinutes, transferWaitMinutes;
  final double estimatedFare;
  final List<String> transferStations;
  AlternativeJourney({required this.fromCode, required this.toCode, required this.journeyDate,
    required this.legs, required this.totalDurationMinutes, required this.transferWaitMinutes,
    required this.estimatedFare, required this.transferStations});
  factory AlternativeJourney.fromJson(Map<String, dynamic> j) => AlternativeJourney(
    fromCode: str(j, 'fromCode'), toCode: str(j, 'toCode'), journeyDate: str(j, 'journeyDate'),
    legs: listOf(j, 'legs').map(AlternativeLeg.fromJson).toList(),
    totalDurationMinutes: intOf(j, 'totalDurationMinutes'),
    transferWaitMinutes: intOf(j, 'transferWaitMinutes'),
    estimatedFare: doubleOf(j, 'estimatedFare'),
    transferStations: (j['transferStations'] as List? ?? []).map((e) => e.toString()).toList(),
  );
}

class RefundQuote {
  final double estimatedRefund, fee, refundPercent, bookingAmount;
  final int hoursBeforeDeparture;
  final String ruleDescription;
  RefundQuote({required this.estimatedRefund, required this.fee, required this.refundPercent,
    required this.bookingAmount, required this.hoursBeforeDeparture, required this.ruleDescription});
  factory RefundQuote.fromJson(Map<String, dynamic> j) => RefundQuote(
    estimatedRefund: doubleOf(j, 'estimatedRefund'), fee: doubleOf(j, 'fee'),
    refundPercent: doubleOf(j, 'refundPercent'), bookingAmount: doubleOf(j, 'bookingAmount'),
    hoursBeforeDeparture: intOf(j, 'hoursBeforeDeparture'), ruleDescription: str(j, 'ruleDescription'),
  );
}

class CancellationResult {
  final int bookingId;
  final String pnr, status, refundStatus, message;
  final double estimatedRefund;
  CancellationResult({required this.bookingId, required this.pnr, required this.status,
    required this.refundStatus, required this.message, required this.estimatedRefund});
  factory CancellationResult.fromJson(Map<String, dynamic> j) => CancellationResult(
    bookingId: intOf(j, 'bookingId'), pnr: str(j, 'pnr'), status: str(j, 'status'),
    refundStatus: str(j, 'refundStatus'), message: str(j, 'message'),
    estimatedRefund: doubleOf(j, 'estimatedRefund'),
  );
}

class WaitlistStatus {
  final int bookingId, queuePosition;
  final String pnr, bookingStatus, waitlistStatus, message;
  WaitlistStatus({required this.bookingId, required this.queuePosition, required this.pnr,
    required this.bookingStatus, required this.waitlistStatus, required this.message});
  factory WaitlistStatus.fromJson(Map<String, dynamic> j) => WaitlistStatus(
    bookingId: intOf(j, 'bookingId'), queuePosition: intOf(j, 'queuePosition'), pnr: str(j, 'pnr'),
    bookingStatus: str(j, 'bookingStatus'), waitlistStatus: str(j, 'waitlistStatus'),
    message: str(j, 'message'),
  );
}

class JourneyCompanion {
  final Booking booking;
  final String scheduledDeparture;
  final int minutesUntilDeparture;
  final List<String> boardingChecklist;
  final String? coachNumber, seatNumbers, demonstrationNote;
  final bool ticketDownloadable;
  JourneyCompanion({required this.booking, required this.scheduledDeparture,
    required this.minutesUntilDeparture, required this.boardingChecklist, this.coachNumber,
    this.seatNumbers, this.demonstrationNote, required this.ticketDownloadable});
  factory JourneyCompanion.fromJson(Map<String, dynamic> j) => JourneyCompanion(
    booking: Booking.fromJson(mapOf(j, 'booking')), scheduledDeparture: str(j, 'scheduledDeparture'),
    minutesUntilDeparture: intOf(j, 'minutesUntilDeparture'),
    boardingChecklist: (j['boardingChecklist'] as List? ?? []).map((e) => e.toString()).toList(),
    coachNumber: j['coachNumber']?.toString(), seatNumbers: j['seatNumbers']?.toString(),
    demonstrationNote: j['demonstrationNote']?.toString(), ticketDownloadable: boolOf(j, 'ticketDownloadable'),
  );
}

Map<String, dynamic> decodeJson(String source) =>
    Map<String, dynamic>.from(jsonDecode(source) as Map);
