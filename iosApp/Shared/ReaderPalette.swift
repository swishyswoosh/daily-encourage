import SwiftUI

struct ReaderPalette {
    let id: String
    private let values: (background: UInt32, text: UInt32, secondary: UInt32, accent: UInt32, card: UInt32)

    init(id: String) {
        self.id = id
        switch id {
        case "Cobalt":
            values = (0x101C33, 0xE5EEFF, 0xC2D3F2, 0xA7C9FF, 0x192946)
        case "Ink":
            values = (0x1B1918, 0xF5E9D5, 0xDFD0BB, 0xE9C68A, 0x272321)
        case "Sage":
            values = (0xE7EBDC, 0x202F1D, 0x42503C, 0x405A39, 0xDCE4CE)
        default:
            values = (0xFBF3E6, 0x322016, 0x604A37, 0x85501E, 0xF3E7D4)
        }
    }

    var dark: Bool { id == "Ink" || id == "Cobalt" }
    var design: Font.Design { id == "Sage" ? .default : .serif }
    var background: Color { Color(rgb: values.background) }
    var primary: Color { Color(rgb: values.text) }
    var secondary: Color { Color(rgb: values.secondary) }
    var accent: Color { Color(rgb: values.accent) }
    var surface: Color { Color(rgb: values.card) }
}

private extension Color {
    init(rgb: UInt32) {
        self.init(
            red: Double((rgb >> 16) & 255) / 255,
            green: Double((rgb >> 8) & 255) / 255,
            blue: Double(rgb & 255) / 255
        )
    }
}
