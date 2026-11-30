import SwiftUI

struct CalendarScreen: View {
    let selectedDate: Date
    let source: String
    let palette: ReaderPalette
    let catalog: LocalCatalog
    let selectSource: (String) -> Void
    let openExcerpt: (Date) -> Void
    @State private var date: Date

    init(
        selectedDate: Date, source: String, palette: ReaderPalette, catalog: LocalCatalog,
        selectSource: @escaping (String) -> Void, openExcerpt: @escaping (Date) -> Void
    ) {
        self.selectedDate = selectedDate
        self.source = source
        self.palette = palette
        self.catalog = catalog
        self.selectSource = selectSource
        self.openExcerpt = openExcerpt
        _date = State(initialValue: selectedDate)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Picker("Source", selection: Binding(get: { source }, set: selectSource)) {
                    ForEach(CollectionID.all, id: \.self) { id in
                        Text(CollectionID.label(id)).tag(id)
                    }
                }
                .pickerStyle(.menu)
                .labelsHidden()

                DatePicker("Excerpt date", selection: $date, displayedComponents: .date)
                    .datePickerStyle(.graphical)
                    .environment(\.calendar, .excerptCalendar)
                    .padding(7)
                    .background(palette.surface, in: RoundedRectangle(cornerRadius: 14))

                switch catalog.entry(source, date: date) {
                case let .found(entry):
                    VStack(alignment: .leading, spacing: 7) {
                        Text(CollectionID.label(source))
                            .font(.caption.weight(.medium))
                            .foregroundStyle(palette.secondary)
                        Text(entry.body)
                            .font(.system(.body, design: palette.design))
                            .lineLimit(4)
                        Button("Open excerpt") { openExcerpt(date) }
                            .buttonStyle(.borderedProminent)
                    }
                case .empty:
                    Text("No excerpt for this date.")
                case .unavailable:
                    Text("Couldn’t load the excerpt.")
                }
            }
            .padding(20)
            .foregroundStyle(palette.primary)
        }
        .background(palette.background.ignoresSafeArea())
        .onChange(of: selectedDate) { _, date in self.date = date }
    }
}
