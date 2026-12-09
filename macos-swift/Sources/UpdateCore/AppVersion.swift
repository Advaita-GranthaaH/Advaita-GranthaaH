import Foundation

/// A tolerant semantic version used for update comparisons.
///
/// Accepts `1.0.36`, `v1.0.36`, `1.0.36-temp`, `1.0.36-beta.1`, etc.
/// Only the numeric core is compared numerically; a pre-release suffix makes a
/// version sort *below* the same core without a suffix (semver behaviour).
public struct AppVersion: Comparable, Equatable, CustomStringConvertible, Sendable {
    public let major: Int
    public let minor: Int
    public let patch: Int
    public let prerelease: String?
    public let raw: String

    public init?(_ input: String) {
        var value = input.trimmingCharacters(in: .whitespacesAndNewlines)
        if value.hasPrefix("v") || value.hasPrefix("V") {
            value.removeFirst()
        }
        guard !value.isEmpty else { return nil }

        let pieces = value.split(separator: "-", maxSplits: 1, omittingEmptySubsequences: false)
        let core = String(pieces[0])
        let prerelease = pieces.count > 1 ? String(pieces[1]) : nil

        let numbers = core.split(separator: ".", omittingEmptySubsequences: false)
        guard (1...3).contains(numbers.count) else { return nil }

        var parsed: [Int] = []
        for number in numbers {
            guard let value = Int(number), value >= 0 else { return nil }
            parsed.append(value)
        }
        while parsed.count < 3 {
            parsed.append(0)
        }

        self.major = parsed[0]
        self.minor = parsed[1]
        self.patch = parsed[2]
        self.prerelease = prerelease.flatMap { $0.isEmpty ? nil : $0 }
        self.raw = value
    }

    public static func < (lhs: AppVersion, rhs: AppVersion) -> Bool {
        if lhs.major != rhs.major { return lhs.major < rhs.major }
        if lhs.minor != rhs.minor { return lhs.minor < rhs.minor }
        if lhs.patch != rhs.patch { return lhs.patch < rhs.patch }

        switch (lhs.prerelease, rhs.prerelease) {
        case (nil, nil):
            return false
        case (nil, _):
            return false // 1.0.0 > 1.0.0-alpha
        case (_, nil):
            return true
        case let (left?, right?):
            return left.compare(right, options: .numeric) == .orderedAscending
        }
    }

    public var isPrerelease: Bool { prerelease != nil }

    public var description: String { raw }
}
