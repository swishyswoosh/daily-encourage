import DailyEncouragementCore
import Foundation

enum CollectionID {
    static var all: [String] { CatalogRules.shared.sourceIds }
    static var initial: String { CatalogRules.shared.defaultSourceId }

    static func label(_ source: String) -> String {
        CatalogRules.shared.sourceLabel(id: source)
    }
}

extension Calendar {
    static var excerptCalendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .autoupdatingCurrent
        return calendar
    }
}

extension Date {
    var readerDate: String {
        let format = Date.FormatStyle(
            locale: .autoupdatingCurrent, calendar: .excerptCalendar, timeZone: .autoupdatingCurrent
        )
        return formatted(format.month(.wide).day())
    }
}
