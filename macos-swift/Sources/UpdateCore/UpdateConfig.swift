import Foundation

/// Which release stream this build belongs to.
///
/// The `-temp` builds must never offer a stable release (and vice versa), so the
/// channel is checked against both the release tag and the asset filename.
public enum UpdateChannel: String, Sendable {
    case stable
    case temp

    public var isTemp: Bool { self == .temp }

    public func isCompatible(tagName: String) -> Bool {
        let tag = tagName.lowercased()
        return tag.contains("-temp") == isTemp
    }

    /// True when `name` looks like the universal macOS disk image for this channel.
    public func isCompatible(dmgName name: String) -> Bool {
        let lower = name.lowercased()
        guard lower.hasSuffix("_universal.dmg") else { return false }
        return lower.contains("-temp") == isTemp
    }
}

public struct UpdateConfig: Sendable {
    public let channel: UpdateChannel
    /// `owner/name` of the GitHub repository that publishes releases.
    public let repo: String
    public let apiBaseURL: URL
    /// Optional override used by the local end-to-end test feed. When set, the
    /// GitHub API path is appended to this base instead of api.github.com.
    public let feedBaseURL: URL?
    public let currentVersion: AppVersion
    public let userAgent: String

    public init(
        channel: UpdateChannel,
        repo: String,
        apiBaseURL: URL = URL(string: "https://api.github.com")!,
        feedBaseURL: URL? = nil,
        currentVersion: AppVersion,
        userAgent: String
    ) {
        self.channel = channel
        self.repo = repo
        self.apiBaseURL = apiBaseURL
        self.feedBaseURL = feedBaseURL
        self.currentVersion = currentVersion
        self.userAgent = userAgent
    }

    public var releasesLatestURL: URL {
        let base = feedBaseURL ?? apiBaseURL
        let ownerAndName = repo.split(separator: "/", maxSplits: 1).map(String.init)
        var url = base
        url.appendPathComponent("repos")
        if ownerAndName.count == 2 {
            url.appendPathComponent(ownerAndName[0])
            url.appendPathComponent(ownerAndName[1])
        } else {
            url.appendPathComponent(repo)
        }
        url.appendPathComponent("releases")
        url.appendPathComponent("latest")
        return url
    }

    public static func configured(
        bundle: Bundle = .main,
        currentVersion: AppVersion? = nil,
        feedOverride: String? = nil
    ) -> UpdateConfig {
        let info = bundle.infoDictionary ?? [:]
        let channel = UpdateChannel(rawValue: (info["UpdateChannel"] as? String) ?? "stable") ?? .stable
        let repo = (info["UpdateRepo"] as? String) ?? "GranthaSangraha/Advaita-GranthaaH"
        let versionString = (info["CFBundleShortVersionString"] as? String) ?? "0.0.0"
        let version = currentVersion ?? AppVersion(versionString) ?? AppVersion("0.0.0")!
        let override = feedOverride?.trimmingCharacters(in: .whitespacesAndNewlines)

        return UpdateConfig(
            channel: channel,
            repo: repo,
            feedBaseURL: (override?.isEmpty == false) ? URL(string: override!) : nil,
            currentVersion: version,
            userAgent: "AdvaitaGranthaaH/\(version.raw)"
        )
    }
}
