import Foundation

/// Where a query occurs in a field, compared code unit by code unit.
///
/// `String.range(of:)` and even `NSString.range(of:options:)` compare with
/// canonical equivalence, which treats some Devanagari sequences as different —
/// `ब्रह्मे` was missed three times in one bhāṣya — and answered 17,961 where
/// the corpus holds 21,865. A character in Swift is also a whole cluster, so
/// `ब्रह्म` cannot match inside `ब्रह्मो`. Both are avoided here: the field is
/// read as UTF-16 code units and compared one by one, which is what Android and
/// the database do.
enum DevaSearch {
    static func ranges(in text: String, query: String) -> [NSRange] {
        let needle = Array(query.utf16).map(lowercased)
        if needle.isEmpty { return [] }
        let ns = text as NSString
        if ns.length < needle.count { return [] }

        var hay = [unichar](repeating: 0, count: ns.length)
        ns.getCharacters(&hay, range: NSRange(location: 0, length: ns.length))

        var out: [NSRange] = []
        var i = 0
        while i <= hay.count - needle.count {
            if lowercased(hay[i]) == needle[0] {
                var k = 1
                while k < needle.count, lowercased(hay[i + k]) == needle[k] { k += 1 }
                if k == needle.count {
                    out.append(NSRange(location: i, length: needle.count))
                    i += needle.count
                    continue
                }
            }
            i += 1
        }
        return out
    }

    /// Case folding for the Latin letters only; Devanagari has no case.
    private static func lowercased(_ unit: unichar) -> unichar {
        if unit >= 65, unit <= 90 { return unit + 32 }
        return unit
    }
}
