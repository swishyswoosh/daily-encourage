import DailyEncouragementCore
import SwiftUI
import UIKit

struct ReaderView: View {
    let date: Date
    let source: String
    let result: ExcerptResult
    let palette: ReaderPalette
    @Binding var textSize: Int
    let speaking: Bool
    let selectDate: (Date) -> Void
    let selectSource: (String) -> Void
    let toggleSpeech: () -> Void

    @Environment(\.layoutDirection) private var layoutDirection
    @ScaledMetric(relativeTo: .body) private var textScale: CGFloat = 1
    @State private var excerptViewport: CGSize = .zero

    private let excerptHorizontalPadding: CGFloat = 4
    private let excerptVerticalPadding: CGFloat = 12

    private var lowerSize: Int { Int(CatalogRules.shared.minimumTextSize) }
    private var upperSize: Int { Int(CatalogRules.shared.maximumTextSize) }

    var body: some View {
        VStack(spacing: 0) {
            sourcePicker
            dateControls
            Divider().overlay(palette.accent.opacity(0.5))
            switch result {
            case let .found(entry):
                let size = effectiveTextSize(for: entry.body)
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        passageText(entry.body, size: size)
                            .textSelection(.enabled)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        citation(entry)
                        if let events = entry.events, !events.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            Text("Events").font(.headline)
                            Text(events)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, excerptHorizontalPadding)
                    .padding(.vertical, excerptVerticalPadding)
                }
                .defaultScrollAnchor(.top)
                .id(entry.id)
                .onGeometryChange(for: CGSize.self, of: { $0.size }) { viewport in
                    excerptViewport = viewport
                }
                passageControls(size: size)
            case .empty:
                emptyState("No excerpt for this date.")
            case .unavailable:
                emptyState("Couldn’t load the excerpt.")
            }
        }
        .padding(.horizontal, 20)
        .foregroundStyle(palette.primary)
        .background(palette.background.ignoresSafeArea())
        .simultaneousGesture(
            DragGesture(minimumDistance: 52).onEnded { swipe in
                let dx = swipe.translation.width
                guard abs(dx) > abs(swipe.translation.height) * 1.5 else { return }
                let forward = layoutDirection == .rightToLeft ? dx > 0 : dx < 0
                stepDate(forward ? 1 : -1)
            }
        )
    }

    private var sourcePicker: some View {
        Menu {
            ForEach(CollectionID.all, id: \.self) { id in
                Button {
                    selectSource(id)
                } label: {
                    if id == source {
                        Label(CollectionID.label(id), systemImage: "checkmark")
                    } else {
                        Text(CollectionID.label(id))
                    }
                }
            }
        } label: {
            HStack {
                Text(CollectionID.label(source))
                    .font(.system(.headline, design: palette.design))
                Spacer()
                Image(systemName: "chevron.down").font(.caption.weight(.semibold))
            }
            .foregroundStyle(palette.primary)
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .background(palette.surface, in: RoundedRectangle(cornerRadius: 10))
        }
        .accessibilityLabel("Choose source")
        .accessibilityValue(CollectionID.label(source))
    }

    private var dateControls: some View {
        HStack(spacing: 0) {
            dayButton("Previous day", icon: "chevron.backward", offset: -1)
            Text(date.readerDate)
                .font(.subheadline.weight(.medium))
                .frame(maxWidth: .infinity)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            dayButton("Next day", icon: "chevron.forward", offset: 1)
        }
        .foregroundStyle(palette.accent)
    }

    private func dayButton(_ label: String, icon: String, offset: Int) -> some View {
        Button {
            stepDate(offset)
        } label: {
            Image(systemName: icon)
                .font(.footnote.weight(.semibold))
                .frame(width: 52, height: 30)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }

    private func stepDate(_ offset: Int) {
        if let day = Calendar.excerptCalendar.date(byAdding: .day, value: offset, to: date) {
            selectDate(day)
        }
    }

    private func emptyState(_ message: String) -> some View {
        Text(message)
            .foregroundStyle(palette.secondary)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    @ViewBuilder
    private func citation(_ entry: CatalogEntry) -> some View {
        if entry.citationLabel != nil || entry.writingTitle != nil {
            VStack(alignment: .leading, spacing: 4) {
                if let title = entry.writingTitle {
                    Text(title).fontWeight(.semibold)
                }
                if let label = entry.citationLabel {
                    if let url = entry.citationUrl.flatMap({ URL(string: $0) }) {
                        Link(label, destination: url).foregroundStyle(palette.accent)
                    } else {
                        Text(label)
                    }
                }
                if let context = entry.writingContext {
                    Text(context)
                }
            }
            .font(.footnote)
            .foregroundStyle(palette.secondary)
        }
    }

    private func passageControls(size: Int) -> some View {
        HStack(spacing: 7) {
            Button { adjustSize(size - 1) } label: {
                Image(systemName: "minus").frame(minWidth: 33, minHeight: 38).contentShape(Rectangle())
            }
            .disabled(size <= lowerSize)
            .buttonRepeatBehavior(.enabled)
            .accessibilityLabel("Decrease text size")

            Text("\(size)").monospacedDigit()
                .accessibilityLabel("Text size \(size)")
                .frame(minWidth: 22)

            Button { adjustSize(size + 1) } label: {
                Image(systemName: "plus").frame(minWidth: 33, minHeight: 38).contentShape(Rectangle())
            }
            .disabled(size >= upperSize)
            .buttonRepeatBehavior(.enabled)
            .accessibilityLabel("Increase text size")

            Button("Auto") { textSize = 0 }
                .padding(.horizontal, 5)
                .accessibilityAddTraits(textSize == 0 ? .isSelected : [])

            Spacer()
            Button(action: toggleSpeech) {
                Image(systemName: speaking ? "stop.fill" : "speaker.wave.2")
                    .frame(minWidth: 36, minHeight: 38)
                    .contentShape(Rectangle())
            }
            .accessibilityLabel(speaking ? "Stop reading" : "Read Aloud")
        }
        .font(.subheadline)
        .buttonStyle(.borderless)
        .padding(.horizontal, 4)
        .padding(.vertical, 3)
        .foregroundStyle(palette.accent)
        .background(palette.background)
    }

    private func adjustSize(_ size: Int) {
        textSize = min(upperSize, max(lowerSize, size))
    }

    private func passageText(_ passage: String, size: Int) -> some View {
        let pointSize = CGFloat(size) * textScale
        return Text(passage)
            .font(.system(size: pointSize, design: palette.design))
            .lineSpacing(pointSize * 0.20)
            .fixedSize(horizontal: false, vertical: true)
    }

    private func effectiveTextSize(for passage: String) -> Int {
        if textSize > 0 { return min(upperSize, max(lowerSize, textSize)) }
        let width = excerptViewport.width - excerptHorizontalPadding * 2
        let height = excerptViewport.height - excerptVerticalPadding * 2
        guard width > 0, height > 0 else { return lowerSize }

        // Measure the same SwiftUI text that the scroll view displays.
        let measurement = UIHostingController(rootView: passageText(passage, size: lowerSize))
        measurement.safeAreaRegions = []
        let proposal = CGSize(width: width, height: .greatestFiniteMagnitude)
        var low = lowerSize
        var high = upperSize
        while low < high {
            let candidate = (low + high + 1) / 2
            measurement.rootView = passageText(passage, size: candidate)
            if measurement.sizeThatFits(in: proposal).height <= height {
                low = candidate
            } else {
                high = candidate - 1
            }
        }
        return low
    }
}
