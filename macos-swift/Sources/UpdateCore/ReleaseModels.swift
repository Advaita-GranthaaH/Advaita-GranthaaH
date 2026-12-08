import Foundation

public struct ReleaseAsset: Decodable, Sendable, Equatable {
    public let name: String
    public let browserDownloadURL: String
    public let size: Int64?

    enum CodingKeys: String, CodingKey {
        case name
        case browserDownloadURL = "browser_download_url"
        case size
    }

    public init(name: String, browserDownloadURL: String, size: Int64? = nil) {
        self.name = name
        self.browserDownloadURL = browserDownloadURL
        self.size = size
    }

    public var url: URL? { URL(string: browserDownloadURL) }
}

public struct GitHubRelease: Decodable, Sendable, Equatable {
    public let tagName: String
    public let name: String?
    public let htmlURL: String?
    public let prerelease: Bool
    public let draft: Bool
    public let assets: [ReleaseAsset]

    enum CodingKeys: String, CodingKey {
        case tagName = "tag_name"
        case name
        case htmlURL = "html_url"
        case prerelease
        case draft
        case assets
    }

    public init(
        tagName: String,
        name: String? = nil,
        htmlURL: String? = nil,
        prerelease: Bool = false,
        draft: Bool = false,
        assets: [ReleaseAsset] = []
    ) {
        self.tagName = tagName
        self.name = name
        self.htmlURL = htmlURL
        self.prerelease = prerelease
        self.draft = draft
        self.assets = assets
    }
}
