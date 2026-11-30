import DailyEncouragementCore
import SwiftUI

struct SettingsScreen: View {
    @Binding var defaultSource: String
    @Binding var textSize: Int
    let selectedTheme: String
    let lightTheme: String
    let darkTheme: String
    let palette: ReaderPalette
    let setTheme: (String) -> Void

    private let repository = URL(string: "https://github.com/swishyswoosh/daily-encourage")!

    private var lowerSize: Int { Int(CatalogRules.shared.minimumTextSize) }
    private var upperSize: Int { Int(CatalogRules.shared.maximumTextSize) }
    private var shownSize: Int { textSize == 0 ? 23 : min(upperSize, max(lowerSize, textSize)) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                sourceSetting
                textSizeSetting
                themeSection
                aboutSection
            }
            .padding(20)
        }
        .foregroundStyle(palette.primary)
        .background(palette.background.ignoresSafeArea())
    }

    private var sourceSetting: some View {
        HStack {
            Text("Default source").font(.subheadline.weight(.medium))
            Spacer()
            Picker("Default source", selection: $defaultSource) {
                ForEach(CollectionID.all, id: \.self) { id in
                    Text(CollectionID.label(id)).tag(id)
                }
            }
            .labelsHidden()
            .pickerStyle(.menu)
        }
    }

    private var textSizeSetting: some View {
        HStack {
            Text("Text Size").font(.subheadline.weight(.medium))
            Spacer()
            Button {
                textSize = max(lowerSize, shownSize - 1)
            } label: {
                Image(systemName: "minus").frame(minWidth: 35, minHeight: 36)
            }
            .disabled(shownSize <= lowerSize)
            .accessibilityLabel("Decrease text size")

            Text(textSize == 0 ? "Auto" : String(shownSize))
                .monospacedDigit()
                .frame(minWidth: 34)

            Button {
                textSize = min(upperSize, shownSize + 1)
            } label: {
                Image(systemName: "plus").frame(minWidth: 35, minHeight: 36)
            }
            .disabled(shownSize >= upperSize)
            .accessibilityLabel("Increase text size")

            if textSize != 0 {
                Button("Auto") { textSize = 0 }
            }
        }
        .font(.subheadline)
        .buttonStyle(.borderless)
        .buttonRepeatBehavior(.enabled)
    }

    private var themeSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Theme").font(.headline).accessibilityAddTraits(.isHeader)
            themeGroup("Light", choices: ["Paper", "Sage"])
            themeGroup("Dark", choices: ["Ink", "Cobalt"])
            themeButton(title: "Follow system", id: "System", preview: ReaderPalette(id: palette.dark ? darkTheme : lightTheme))
        }
    }

    private func themeGroup(_ name: String, choices: [String]) -> some View {
        VStack(alignment: .leading, spacing: 5) {
            Text(name)
                .font(.caption.weight(.medium))
                .foregroundStyle(palette.secondary)
            HStack(spacing: 8) {
                ForEach(choices, id: \.self) { id in
                    themeButton(title: id, id: id, preview: ReaderPalette(id: id))
                }
            }
        }
    }

    private func themeButton(title: String, id: String, preview: ReaderPalette) -> some View {
        Button { setTheme(id) } label: {
            HStack(spacing: 6) {
                Text(title)
                    .font(.system(.subheadline, design: preview.design))
                Spacer(minLength: 0)
                Circle().fill(preview.accent).frame(width: 8, height: 8)
                if selectedTheme == id {
                    Image(systemName: "checkmark").font(.caption.weight(.semibold))
                }
            }
            .foregroundStyle(preview.primary)
            .padding(10)
            .frame(maxWidth: .infinity, minHeight: 41, alignment: .leading)
            .background(preview.background, in: RoundedRectangle(cornerRadius: 8))
            .overlay {
                RoundedRectangle(cornerRadius: 8)
                    .strokeBorder(selectedTheme == id ? palette.accent : palette.secondary.opacity(0.2), lineWidth: 1)
            }
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selectedTheme == id ? .isSelected : [])
    }

    private var aboutSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Divider()
            HStack {
                Text("About").font(.headline).accessibilityAddTraits(.isHeader)
                Spacer()
                Link("Source code", destination: repository).font(.subheadline)
            }
            if let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String {
                Text("Version \(version)")
                    .font(.subheadline)
                    .foregroundStyle(palette.secondary)
            }

            Text("Print sources")
                .font(.subheadline.weight(.semibold))
                .accessibilityAddTraits(.isHeader)
            ForEach(CatalogRules.shared.printSources, id: \.self) { reference in
                Text(reference)
                    .font(.footnote)
                    .foregroundStyle(palette.secondary)
                    .textSelection(.enabled)
            }
        }
    }
}
