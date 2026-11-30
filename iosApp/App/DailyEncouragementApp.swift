import DailyEncouragementCore
import SwiftUI
import WidgetKit

@main
struct DailyEncouragementApp: App {
    var body: some Scene {
        WindowGroup { DailyEncouragementView() }
    }
}

extension UserDefaults {
    static let encouragement = UserDefaults(suiteName: "group.app.dailyencouragement") ?? .standard
}

private enum Section: Hashable {
    case today, calendar, search, settings
}

struct DailyEncouragementView: View {
    @Environment(\.colorScheme) private var systemAppearance
    @AppStorage("source", store: .encouragement) private var defaultSource = CollectionID.initial
    @AppStorage("theme", store: .encouragement) private var theme = "System"
    @AppStorage("light_theme", store: .encouragement) private var lightTheme = "Paper"
    @AppStorage("dark_theme", store: .encouragement) private var darkTheme = "Ink"
    @AppStorage("passage_text_size", store: .encouragement) private var textSize = 0
    @State private var section: Section = .today
    @State private var selectedDate = Date()
    @State private var temporarySource: String?
    @StateObject private var speech = SpeechPlayback()

    private let catalog = LocalCatalog()

    private var source: String { temporarySource ?? defaultSource }
    private var palette: ReaderPalette {
        let id = CatalogRules.shared.preferredPalette(
            active: theme, light: lightTheme, dark: darkTheme, systemDark: systemAppearance == .dark
        )
        return ReaderPalette(id: id)
    }

    private var tabSelection: Binding<Section> {
        Binding(get: { section }, set: { next in
            if next == .today { changeDate(Date()) }
            section = next
        })
    }

    var body: some View {
        TabView(selection: tabSelection) {
            NavigationStack {
                ReaderView(
                    date: selectedDate, source: source, result: catalog.entry(source, date: selectedDate),
                    palette: palette, textSize: $textSize, speaking: speech.isSpeaking,
                    selectDate: changeDate, selectSource: selectTemporarySource, toggleSpeech: readCurrent
                )
                .navigationTitle("Daily Encouragement")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    if !Calendar.excerptCalendar.isDateInToday(selectedDate) {
                        ToolbarItem(placement: .topBarLeading) {
                            Button("Today") { changeDate(Date()) }
                        }
                    }
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            setTheme(palette.dark ? lightTheme : darkTheme)
                        } label: {
                            Image(systemName: palette.dark ? "sun.max" : "moon")
                        }
                        .accessibilityLabel(palette.dark ? "Use light mode" : "Use dark mode")
                    }
                }
            }
            .tag(Section.today)
            .tabItem { Label("Today", systemImage: "book") }

            NavigationStack {
                CalendarScreen(
                    selectedDate: selectedDate, source: source, palette: palette,
                    catalog: catalog, selectSource: selectTemporarySource
                ) {
                    openReader(date: $0, source: temporarySource)
                }
                .navigationTitle("Calendar")
            }
            .tag(Section.calendar)
            .tabItem { Label("Calendar", systemImage: "calendar") }

            NavigationStack {
                SearchScreen(catalog: catalog, initialSource: defaultSource, palette: palette) { hit in
                    let calendar = Calendar.excerptCalendar
                    let year = CatalogRules.shared.excerptYear(
                        month: hit.month, day: hit.day, preferredYear: Int32(calendar.component(.year, from: Date()))
                    )
                    let components = DateComponents(year: Int(year), month: Int(hit.month), day: Int(hit.day))
                    if let date = calendar.date(from: components) {
                        openReader(date: date, source: hit.source)
                    }
                }
                .id(defaultSource)
                .navigationTitle("Search")
            }
            .tag(Section.search)
            .tabItem { Label("Search", systemImage: "magnifyingglass") }

            NavigationStack {
                SettingsScreen(
                    defaultSource: $defaultSource, textSize: $textSize, selectedTheme: theme,
                    lightTheme: lightTheme, darkTheme: darkTheme, palette: palette, setTheme: setTheme
                )
                .navigationTitle("Settings")
            }
            .tag(Section.settings)
            .tabItem { Label("Settings", systemImage: "gearshape") }
        }
        .tint(palette.accent)
        .environment(\.colorScheme, palette.dark ? .dark : .light)
        .onChange(of: defaultSource) { _, _ in
            temporarySource = nil
            speech.stop()
            WidgetCenter.shared.reloadAllTimelines()
        }
        .onOpenURL(perform: followWidgetLink)
    }

    private func changeDate(_ date: Date) {
        speech.stop()
        selectedDate = date
    }

    private func selectTemporarySource(_ source: String) {
        speech.stop()
        temporarySource = source
    }

    private func openReader(date: Date, source: String?) {
        changeDate(date)
        temporarySource = source
        section = .today
    }

    private func setTheme(_ choice: String) {
        theme = choice
        if choice == "Ink" || choice == "Cobalt" { darkTheme = choice }
        if choice == "Paper" || choice == "Sage" { lightTheme = choice }
        WidgetCenter.shared.reloadAllTimelines()
    }

    private func readCurrent() {
        if speech.isSpeaking {
            speech.stop()
        } else if case let .found(entry) = catalog.entry(source, date: selectedDate) {
            speech.speak(entry.body)
        }
    }

    private func followWidgetLink(_ url: URL) {
        guard let destination = WidgetDestination(url: url) else { return }
        openReader(date: destination.date, source: destination.source)
        if destination.readAloud,
           case let .found(entry) = catalog.entry(destination.source ?? defaultSource, date: destination.date) {
            speech.speak(entry.body)
        }
    }
}
