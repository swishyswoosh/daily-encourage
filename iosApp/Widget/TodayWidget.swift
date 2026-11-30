import DailyEncouragementCore
import Foundation
import SwiftUI
import WidgetKit

private struct TodayEntry: TimelineEntry {
    let date: Date
    let sourceID: String
    let sourceTitle: String
    let excerptDay: String
    let dateLabel: String
    let body: String
    let activeTheme: String?
    let lightTheme: String?
    let darkTheme: String?
}

private struct TodayProvider: TimelineProvider {
    private var preferences: UserDefaults? {
        UserDefaults(suiteName: "group.app.dailyencouragement")
    }

    func placeholder(in context: Context) -> TodayEntry {
        let date = Date()
        let rules = CatalogRules.shared
        return TodayEntry(
            date: date, sourceID: rules.defaultSourceId, sourceTitle: rules.sourceLabel(id: rules.defaultSourceId),
            excerptDay: excerptDay(date, calendar: excerptCalendar),
            dateLabel: dateLabel(date, calendar: excerptCalendar),
            body: "Today’s excerpt appears here.", activeTheme: nil, lightTheme: nil, darkTheme: nil
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (TodayEntry) -> Void) {
        completion(context.isPreview ? placeholder(in: context) : entries(count: 1)[0])
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<TodayEntry>) -> Void) {
        let entries = entries(count: 3)
        // Prepare future entries in advance so a delayed refresh can still advance the date.
        completion(Timeline(entries: entries, policy: .atEnd))
    }

    private func entries(count: Int) -> [TodayEntry] {
        let now = Date()
        let calendar = excerptCalendar
        let midnight = calendar.startOfDay(for: now)
        let preferences = preferences
        let rules = CatalogRules.shared
        let preferredSource = preferences?.string(forKey: "source") ?? rules.defaultSourceId
        let source = rules.sourceLabel(id: preferredSource).isEmpty ? rules.defaultSourceId : preferredSource
        let title = rules.sourceLabel(id: source)
        let catalog = Bundle.main.path(forResource: "excerpts", ofType: "db").flatMap {
            try? ExcerptCatalog(path: $0)
        }

        return (0..<count).compactMap { offset in
            guard let date = offset == 0 ? now : calendar.date(byAdding: .day, value: offset, to: midnight) else {
                return nil
            }
            let components = calendar.dateComponents([.month, .day], from: date)
            let excerpt = try? catalog?.entry(
                source: source, month: Int32(components.month ?? 1), day: Int32(components.day ?? 1)
            )
            return TodayEntry(
                date: date, sourceID: source, sourceTitle: title,
                excerptDay: excerptDay(date, calendar: calendar),
                dateLabel: dateLabel(date, calendar: calendar),
                body: excerpt?.body ?? "Open Daily Encouragement to read today’s excerpt.",
                activeTheme: preferences?.string(forKey: "theme"),
                lightTheme: preferences?.string(forKey: "light_theme"),
                darkTheme: preferences?.string(forKey: "dark_theme")
            )
        }
    }

    private var excerptCalendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .autoupdatingCurrent
        return calendar
    }

    private func dateLabel(_ date: Date, calendar: Calendar) -> String {
        let formatter = DateFormatter()
        formatter.calendar = calendar
        formatter.timeZone = calendar.timeZone
        formatter.setLocalizedDateFormatFromTemplate("MMMd")
        return formatter.string(from: date)
    }

    private func excerptDay(_ date: Date, calendar: Calendar) -> String {
        let components = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", components.year ?? 1, components.month ?? 1, components.day ?? 1)
    }
}

private struct TodayExcerptView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.widgetFamily) private var family

    let entry: TodayEntry

    private func readerURL(readAloud: Bool = false) -> URL? {
        var components = URLComponents()
        components.scheme = "dailyencouragement"
        components.host = "today"
        var parameters = [
            URLQueryItem(name: "source", value: entry.sourceID),
            URLQueryItem(name: "date", value: entry.excerptDay),
        ]
        if readAloud {
            parameters.append(URLQueryItem(name: "readAloud", value: "1"))
        }
        components.queryItems = parameters
        return components.url
    }

    var body: some View {
        let theme = CatalogRules.shared.preferredPalette(
            active: entry.activeTheme, light: entry.lightTheme, dark: entry.darkTheme,
            systemDark: colorScheme == .dark
        )
        let palette = ReaderPalette(id: theme)
        VStack(alignment: .leading, spacing: 6) {
            Text(entry.dateLabel)
                .font(.headline)
            Text(entry.sourceTitle)
                .font(.caption)
                .foregroundStyle(palette.secondary)
                .lineLimit(1)
            Text(entry.body)
                .font(.system(.body, design: palette.design))
                .frame(maxHeight: .infinity, alignment: .topLeading)
            if family != .systemSmall, let speechURL = readerURL(readAloud: true) {
                Link(destination: speechURL) {
                    Image(systemName: "speaker.wave.2")
                        .font(.subheadline)
                        .padding(4)
                }
                .accessibilityLabel("Read aloud")
                .frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
        .foregroundStyle(palette.primary)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .widgetURL(readerURL())
        .containerBackground(for: .widget) { palette.background }
    }
}

@main
struct TodayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TodayEncouragement", provider: TodayProvider()) { entry in
            TodayExcerptView(entry: entry)
        }
        .configurationDisplayName("Today’s Encouragement")
        .description("Read today’s excerpt from your default source.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
    }
}
