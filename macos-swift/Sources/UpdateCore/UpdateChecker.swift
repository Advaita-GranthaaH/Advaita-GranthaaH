import Foundation

public struct AvailableUpdate: Sendable, Equatable {
    public let release: GitHubRelease
    public let version: AppVersion
    public let dmgAsset: ReleaseAsset
    public let checksumsAsset: ReleaseAsset

    public init(
        release: GitHubRelease,
        version: AppVersion,
        dmgAsset: ReleaseAsset,
        checksumsAsset: ReleaseAsset
    ) {
        self.release = release
        self.version = version
        self.dmgAsset = dmgAsset
        self.checksumsAsset = checksumsAsset
    }
}

public enum UpdateError: LocalizedError, Equatable {
    case offline
    case http(Int)
    case unauthorized
    case notFound
    case noReleases
    case malformedRelease
    case missingAsset(String)
    case checksumListMissing
    case checksumMissing(String)
    case checksumMismatch(expected: String, actual: String)
    case downloadFailed(String)
    case installFailed(String)
    case invalidVersion(String)

    public var errorDescription: String? {
        switch self {
        case .offline:
            return "The update server could not be reached."
        case let .http(code):
            return "The update server returned HTTP \(code)."
        case .unauthorized:
            return "This update channel is private. A test feed must be configured."
        case .notFound:
            return "No releases were found for this update channel."
        case .noReleases:
            return "No newer release is available."
        case .malformedRelease:
            return "The release information could not be read."
        case let .missingAsset(name):
            return "The release does not contain \(name)."
        case .checksumListMissing:
            return "The release does not contain SHA256SUMS.txt."
        case let .checksumMissing(name):
            return "SHA256SUMS.txt has no entry for \(name)."
        case let .checksumMismatch(expected, actual):
            return "Checksum mismatch: expected \(expected), got \(actual)."
        case let .downloadFailed(detail):
            return "Download failed: \(detail)"
        case let .installFailed(detail):
            return "Install failed: \(detail)"
        case let .invalidVersion(value):
            return "Invalid version: \(value)"
        }
    }
}

public final class UpdateChecker: @unchecked Sendable {
    private let config: UpdateConfig
    private let session: URLSession

    public init(config: UpdateConfig, session: URLSession = .shared) {
        self.config = config
        self.session = session
    }

    /// Returns a newer compatible release, or `nil` when the running build is current
    /// (or when the release belongs to the other channel).
    public func check() async throws -> AvailableUpdate? {
        var request = URLRequest(url: config.releasesLatestURL)
        request.timeoutInterval = 8
        request.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        request.setValue(config.userAgent, forHTTPHeaderField: "User-Agent")

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: request)
        } catch let error as URLError where error.code == .notConnectedToInternet || error.code == .cannotConnectToHost || error.code == .timedOut {
            throw UpdateError.offline
        } catch {
            throw UpdateError.downloadFailed(error.localizedDescription)
        }

        guard let http = response as? HTTPURLResponse else {
            throw UpdateError.malformedRelease
        }
        switch http.statusCode {
        case 200:
            break
        case 401, 403:
            throw UpdateError.unauthorized
        case 404:
            throw UpdateError.notFound
        default:
            throw UpdateError.http(http.statusCode)
        }

        let release: GitHubRelease
        do {
            release = try JSONDecoder().decode(GitHubRelease.self, from: data)
        } catch {
            throw UpdateError.malformedRelease
        }

        guard !release.draft else { return nil }
        guard config.channel.isCompatible(tagName: release.tagName) else { return nil }
        guard let version = AppVersion(release.tagName) else {
            throw UpdateError.invalidVersion(release.tagName)
        }
        guard version > config.currentVersion else { return nil }

        guard let dmg = release.assets.first(where: { config.channel.isCompatible(dmgName: $0.name) }) else {
            // A newer release exists, but it has no asset for this channel.
            return nil
        }
        guard let sums = release.assets.first(where: { $0.name == "SHA256SUMS.txt" }) else {
            throw UpdateError.checksumListMissing
        }

        return AvailableUpdate(release: release, version: version, dmgAsset: dmg, checksumsAsset: sums)
    }

    public func fetchChecksums(for update: AvailableUpdate) async throws -> String {
        guard let url = update.checksumsAsset.url else {
            throw UpdateError.checksumListMissing
        }
        var request = URLRequest(url: url)
        request.timeoutInterval = 12
        request.setValue(config.userAgent, forHTTPHeaderField: "User-Agent")
        let (data, _) = try await session.data(for: request)
        guard let text = String(data: data, encoding: .utf8) else {
            throw UpdateError.checksumListMissing
        }
        return text
    }
}
