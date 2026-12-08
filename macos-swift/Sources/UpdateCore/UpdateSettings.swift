import Foundation

public struct UpdateSettings: Equatable, Sendable {
    public var autoCheck: Bool
    /// 0 means "manual only". Default is 24 hours.
    public var intervalHours: Int
    public var lastCheckAt: Date?
    public var skippedVersion: String?
    /// Only meaningful for the temp channel: point checks at a local test feed.
    public var feedBaseURL: String?

    public init(
        autoCheck: Bool = false,
        intervalHours: Int = 24,
        lastCheckAt: Date? = nil,
        skippedVersion: String? = nil,
        feedBaseURL: String? = nil
    ) {
        self.autoCheck = autoCheck
        self.intervalHours = intervalHours
        self.lastCheckAt = lastCheckAt
        self.skippedVersion = skippedVersion
        self.feedBaseURL = feedBaseURL
    }

    public static let allowedIntervals = [24, 168, 0]

    public func shouldAutoCheck(now: Date) -> Bool {
        guard autoCheck, intervalHours > 0 else { return false }
        guard let last = lastCheckAt else { return true }
        return now.timeIntervalSince(last) >= Double(intervalHours) * 3600
    }

    public func isSkipped(_ version: AppVersion) -> Bool {
        guard let raw = skippedVersion, let skipped = AppVersion(raw) else { return false }
        return skipped.major == version.major
            && skipped.minor == version.minor
            && skipped.patch == version.patch
            && skipped.prerelease == version.prerelease
    }
}

public final class UpdateSettingsStore: @unchecked Sendable {
    private enum Key {
        static let autoCheck = "update.autoCheck"
        static let intervalHours = "update.intervalHours"
        static let lastCheckAt = "update.lastCheckAt"
        static let skippedVersion = "update.skippedVersion"
        static let feedBaseURL = "update.feedBaseURL"
    }

    private let defaults: UserDefaults

    public init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func load() -> UpdateSettings {
        let interval = defaults.object(forKey: Key.intervalHours) as? Int ?? 24
        let last = defaults.object(forKey: Key.lastCheckAt) as? Double
        return UpdateSettings(
            autoCheck: defaults.bool(forKey: Key.autoCheck),
            intervalHours: UpdateSettings.allowedIntervals.contains(interval) ? interval : 24,
            lastCheckAt: last.map(Date.init(timeIntervalSince1970:)),
            skippedVersion: defaults.string(forKey: Key.skippedVersion),
            feedBaseURL: defaults.string(forKey: Key.feedBaseURL)
        )
    }

    public func save(_ settings: UpdateSettings) {
        defaults.set(settings.autoCheck, forKey: Key.autoCheck)
        defaults.set(settings.intervalHours, forKey: Key.intervalHours)
        if let last = settings.lastCheckAt {
            defaults.set(last.timeIntervalSince1970, forKey: Key.lastCheckAt)
        } else {
            defaults.removeObject(forKey: Key.lastCheckAt)
        }
        defaults.set(settings.skippedVersion, forKey: Key.skippedVersion)
        defaults.set(settings.feedBaseURL, forKey: Key.feedBaseURL)
    }
}
