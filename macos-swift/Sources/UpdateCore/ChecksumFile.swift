import Foundation

/// Parser for `SHA256SUMS.txt` (sha256sum format).
public enum ChecksumFile {
    /// Maps filename -> lowercase hex digest.
    public static func parse(_ text: String) -> [String: String] {
        var result: [String: String] = [:]
        for rawLine in text.split(whereSeparator: \.isNewline) {
            let line = rawLine.trimmingCharacters(in: .whitespaces)
            guard !line.isEmpty, !line.hasPrefix("#") else { continue }

            let parts = line.split(separator: " ", maxSplits: 1, omittingEmptySubsequences: true)
            guard parts.count == 2 else { continue }

            let digest = String(parts[0]).lowercased()
            guard digest.count == 64, digest.allSatisfy(\.isHexDigit) else { continue }

            var name = String(parts[1]).trimmingCharacters(in: .whitespaces)
            if name.hasPrefix("*") { name.removeFirst() } // binary-mode marker
            guard !name.isEmpty else { continue }
            result[name] = digest
        }
        return result
    }

    public static func digest(for filename: String, in text: String) -> String? {
        parse(text)[filename]
    }
}
