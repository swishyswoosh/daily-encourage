import DailyEncouragementCore
import Foundation

struct WidgetDestination {
    let source: String?
    let date: Date
    let readAloud: Bool

    init?(url: URL, now: Date = .now) {
        guard url.scheme == "dailyencouragement", url.host == "today" else { return nil }
        let parameters = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        func value(_ name: String) -> String? { parameters.first { $0.name == name }?.value }

        source = value("source").flatMap { CollectionID.all.contains($0) ? $0 : nil }
        readAloud = value("readAloud") == "1"

        let calendar = Calendar.excerptCalendar
        if let rawDate = value("date"),
           let isoDate = Self.parseISODate(rawDate, calendar: calendar) {
            date = isoDate
        } else if let month = value("month").flatMap(Int32.init), let day = value("day").flatMap(Int32.init),
                  (1...12).contains(month), (1...31).contains(day) {
            let year = CatalogRules.shared.excerptYear(
                month: month, day: day, preferredYear: Int32(calendar.component(.year, from: now))
            )
            date = Self.checkedDate(year: Int(year), month: Int(month), day: Int(day), calendar: calendar) ?? now
        } else {
            date = now
        }
    }

    private static func parseISODate(_ raw: String, calendar: Calendar) -> Date? {
        let parts = raw.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 3, parts[0].count == 4, parts[1].count == 2, parts[2].count == 2,
              let year = Int(parts[0]), let month = Int(parts[1]), let day = Int(parts[2]), year > 0 else {
            return nil
        }
        return checkedDate(year: year, month: month, day: day, calendar: calendar)
    }

    private static func checkedDate(year: Int, month: Int, day: Int, calendar: Calendar) -> Date? {
        guard let date = calendar.date(from: DateComponents(year: year, month: month, day: day)) else { return nil }
        let resolved = calendar.dateComponents([.year, .month, .day], from: date)
        return resolved.year == year && resolved.month == month && resolved.day == day ? date : nil
    }
}
