import DailyEncouragementCore
import SwiftUI

struct SearchScreen: View {
    private struct Request: Equatable {
        let query: String
        let scope: String
    }

    let catalog: LocalCatalog
    let palette: ReaderPalette
    let openExcerpt: (CatalogSearchHit) -> Void
    @State private var scope: String
    @State private var query = ""
    @State private var hits: [CatalogSearchHit] = []
    @State private var pending = false
    @State private var failed = false
    private let allSources = "all"

    init(catalog: LocalCatalog, initialSource: String, palette: ReaderPalette, openExcerpt: @escaping (CatalogSearchHit) -> Void) {
        self.catalog = catalog
        self.palette = palette
        self.openExcerpt = openExcerpt
        _scope = State(initialValue: initialSource)
    }

    var body: some View {
        VStack(spacing: 8) {
            HStack {
                Text("Source").font(.subheadline)
                Spacer()
                Picker("Source", selection: $scope) {
                    Text("All sources").tag(allSources)
                    ForEach(CollectionID.all, id: \.self) { id in
                        Text(CollectionID.label(id)).tag(id)
                    }
                }
                .pickerStyle(.menu)
                .labelsHidden()
            }
            .padding(.horizontal, 20)

            if query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                ContentUnavailableView("Search excerpts", systemImage: "magnifyingglass", description: Text("Enter a keyword."))
            } else if failed {
                ContentUnavailableView("Search unavailable", systemImage: "exclamationmark.circle")
            } else if pending {
                ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
            } else if hits.isEmpty {
                ContentUnavailableView("No excerpts found", systemImage: "magnifyingglass")
            } else {
                List(hits, id: \.id) { hit in
                    Button {
                        openExcerpt(hit)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(resultTitle(hit))
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(palette.secondary)
                            Text(highlightedSnippet(hit.excerpt))
                                .font(.body)
                                .foregroundStyle(palette.primary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.vertical, 5)
                    }
                    .buttonStyle(.plain)
                    .listRowBackground(palette.background)
                }
                .listStyle(.plain)
                .scrollContentBackground(.hidden)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(palette.background.ignoresSafeArea())
        .searchable(text: $query, prompt: "Search excerpts")
        .task(id: Request(query: query, scope: scope)) {
            let request = Request(query: query, scope: scope)
            failed = false
            guard !request.query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
                hits = []
                pending = false
                return
            }
            pending = true
            do {
                try await Task.sleep(for: .milliseconds(180))
                if Task.isCancelled { return }
                hits = try catalog.search(query: request.query, source: request.scope == allSources ? nil : request.scope)
            } catch is CancellationError {
                return
            } catch {
                failed = true
                hits = []
            }
            pending = false
        }
    }

    private func resultTitle(_ hit: CatalogSearchHit) -> String {
        let components = DateComponents(year: 2000, month: Int(hit.month), day: Int(hit.day))
        let date = Calendar.excerptCalendar.date(from: components)?.readerDate ?? ""
        return "\(date) · \(CollectionID.label(hit.source))"
    }

    private func highlightedSnippet(_ snippet: String) -> AttributedString {
        var result = AttributedString()
        for part in CatalogRulesKt.snippetParts(text: snippet) {
            var segment = AttributedString(part.text)
            if part.highlighted {
                segment.inlinePresentationIntent = .stronglyEmphasized
                segment.foregroundColor = palette.accent
            }
            result.append(segment)
        }
        return result
    }
}
