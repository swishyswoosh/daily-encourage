import DailyEncouragementCore
import Foundation

enum ExcerptResult {
    case found(CatalogEntry)
    case empty
    case unavailable
}

struct LocalCatalog {
    private let catalog: ExcerptCatalog?

    init() {
        if let path = Bundle.main.path(forResource: "excerpts", ofType: "db") {
            catalog = try? ExcerptCatalog(path: path)
        } else {
            catalog = nil
        }
    }

    func entry(_ source: String, date: Date) -> ExcerptResult {
        guard let catalog else { return .unavailable }
        let day = Calendar.excerptCalendar.dateComponents([.month, .day], from: date)
        guard let month = day.month, let day = day.day else { return .empty }
        do {
            if let entry = try catalog.entry(source: source, month: Int32(month), day: Int32(day)) {
                return .found(entry)
            }
            return .empty
        } catch {
            return .unavailable
        }
    }

    func search(query: String, source: String?) throws -> [CatalogSearchHit] {
        guard let catalog else { throw CatalogError.unavailable }
        return try catalog.search(query: query, source: source)
    }

    private enum CatalogError: Error { case unavailable }
}
