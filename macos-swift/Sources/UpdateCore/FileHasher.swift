import CryptoKit
import Foundation

public enum FileHasher {
    public static func sha256Hex(of url: URL) throws -> String {
        let handle = try FileHandle(forReadingFrom: url)
        defer { try? handle.close() }

        var hasher = SHA256()
        while true {
            let chunk = try handle.read(upToCount: 1 << 20) ?? Data()
            if chunk.isEmpty { break }
            hasher.update(data: chunk)
        }
        return hasher.finalize().map { String(format: "%02x", $0) }.joined()
    }

    @discardableResult
    public static func verify(file: URL, expectedHex: String) throws -> String {
        let actual = try sha256Hex(of: file)
        guard actual.caseInsensitiveCompare(expectedHex) == .orderedSame else {
            throw UpdateError.checksumMismatch(expected: expectedHex.lowercased(), actual: actual)
        }
        return actual
    }
}
