import Foundation
import UpdateCore

// Headless end-to-end harness for the update pipeline.
// Usage:
//   AdvaitaUpdateSelfTest --feed http://127.0.0.1:8765 \
//     --target /tmp/Advaita\ GranthaaH.app --current 1.0.36

func die(_ message: String) -> Never {
    FileHandle.standardError.write(Data("ERROR: \(message)\n".utf8))
    exit(1)
}

func note(_ message: String) {
    print("[self-test] \(message)")
}

var feed: String?
var targetPath: String?
var currentVersion = "1.0.36"
var repo = "GranthaSangraha/Advaita-GranthaaH"
var workDir = FileManager.default.temporaryDirectory
    .appendingPathComponent("advaita-update-selftest-\(UUID().uuidString)", isDirectory: true)

var iterator = CommandLine.arguments.dropFirst().makeIterator()
while let argument = iterator.next() {
    switch argument {
    case "--feed": feed = iterator.next()
    case "--target": targetPath = iterator.next()
    case "--current": currentVersion = iterator.next() ?? currentVersion
    case "--repo": repo = iterator.next() ?? repo
    case "--work": workDir = URL(fileURLWithPath: iterator.next() ?? workDir.path)
    default: die("unknown argument: \(argument)")
    }
}

guard let feed, let feedURL = URL(string: feed) else { die("--feed is required") }
guard let targetPath else { die("--target is required") }
guard let version = AppVersion(currentVersion) else { die("invalid --current version") }

let targetApp = URL(fileURLWithPath: targetPath)
guard FileManager.default.fileExists(atPath: targetApp.path) else {
    die("target app does not exist: \(targetPath)")
}

do {
    try FileManager.default.createDirectory(at: workDir, withIntermediateDirectories: true)

    let config = UpdateConfig(
        channel: .temp,
        repo: repo,
        feedBaseURL: feedURL,
        currentVersion: version,
        userAgent: "AdvaitaGranthaaH/\(version.raw)"
    )
    let checker = UpdateChecker(config: config)
    guard let update = try await checker.check() else {
        die("no update offered (current \(version.raw))")
    }
    note("offered \(update.version.raw) from \(update.release.tagName)")

    let downloader = UpdateDownloader()
    let dmgURL = workDir.appendingPathComponent(update.dmgAsset.name)
    note("downloading \(update.dmgAsset.name)")
    try await downloader.download(update.dmgAsset.url!, to: dmgURL) { progress in
        if Int(progress * 100) % 25 == 0 {
            print("[self-test] download \(Int(progress * 100))%")
        }
    }

    let sums = try await checker.fetchChecksums(for: update)
    guard let expected = ChecksumFile.digest(for: update.dmgAsset.name, in: sums) else {
        die("SHA256SUMS.txt has no entry for \(update.dmgAsset.name)")
    }
    note("verifying sha256 \(expected.prefix(12))…")
    try FileHasher.verify(file: dmgURL, expectedHex: expected)

    note("mounting and staging")
    let prepared = try UpdateInstaller.stage(
        dmgURL: dmgURL,
        expectedAppName: targetApp.lastPathComponent,
        workDir: workDir
    )

    let stagedPlist = prepared.stagedApp
        .appendingPathComponent("Contents/Info.plist")
    let stagedData = try Data(contentsOf: stagedPlist)
    let stagedInfo = try PropertyListSerialization.propertyList(from: stagedData, format: nil) as? [String: Any]
    let stagedVersion = stagedInfo?["CFBundleShortVersionString"] as? String ?? "?"
    note("staged version: \(stagedVersion)")
    guard stagedVersion == update.version.raw else {
        die("staged version \(stagedVersion) != offered \(update.version.raw)")
    }

    note("swapping into \(targetApp.lastPathComponent)")
    let log = try UpdateInstaller.swapNow(
        stagedApp: prepared.stagedApp,
        targetApp: targetApp,
        workDir: workDir
    )
    print(log)

    let installedData = try Data(contentsOf: targetApp.appendingPathComponent("Contents/Info.plist"))
    let installedInfo = try PropertyListSerialization.propertyList(from: installedData, format: nil) as? [String: Any]
    let installedVersion = installedInfo?["CFBundleShortVersionString"] as? String ?? "?"
    guard installedVersion == update.version.raw else {
        die("installed version \(installedVersion) != offered \(update.version.raw)")
    }

    note("PASS — installed \(installedVersion) into \(targetApp.path)")
} catch {
    die("\(error.localizedDescription) (\(error))")
}
