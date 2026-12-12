import Foundation

/// Where a line may break inside a long compound.
///
/// A Sanskrit compound can be wider than a whole line, and CoreText then moves it
/// down whole — the short word before it is left alone on a nearly empty line,
/// which is the gap seen on a page beginning `… सर्वेषां विद्या न`. A zero-width
/// space between two clusters is a break opportunity CoreText will use, and a soft
/// hyphen prints a hyphen at such a break, as English does at a word break. Both
/// are invisible, and neither reaches the corpus: this is the drawn string only.
///
/// Only words longer than the narrowest line get the marks, so ordinary words are
/// never cut.
enum DevaBreak {
    private static let breakableFrom = 24
    private static let marks = "\u{200B}\u{00AD}"

    static func breakable(_ text: String) -> String {
        let chars = Array(text)
        guard chars.count >= breakableFrom else { return text }

        var out = String()
        out.reserveCapacity(chars.count + chars.count / 10)
        var i = 0
        while i < chars.count {
            let ch = chars[i]
            if ch.isWhitespace {
                out.append(ch)
                i += 1
                continue
            }
            var end = i
            while end < chars.count, !chars[end].isWhitespace { end += 1 }
            out.append(ch)
            if end - i >= breakableFrom {
                for k in (i + 1)..<end {
                    if canBreak(chars, at: k) { out += marks }
                    out.append(chars[k])
                }
            } else {
                out.append(contentsOf: chars[(i + 1)..<end])
            }
            i = end
        }
        return out
    }

    /// A consonant that does not hang off the one before it starts a new cluster.
    private static func canBreak(_ chars: [Character], at index: Int) -> Bool {
        guard let scalar = chars[index].unicodeScalars.first,
              chars[index].unicodeScalars.count == 1 else { return false }
        let value = scalar.value
        guard value >= 0x0915, value <= 0x0939, value != 0x093D else { return false }
        // The previous cluster may be `क्ष`, so its last scalar decides.
        guard let previous = chars[index - 1].unicodeScalars.last else { return true }
        return previous.value != 0x094D && previous.value != 0x200C && previous.value != 0x200D
    }
}

