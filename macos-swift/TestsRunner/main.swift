import Foundation
import UpdateCore

// Self-contained test runner (the Command Line Tools ship neither XCTest nor
// the Swift Testing macro plugin, so `swift test` cannot run here).

struct TestFailure: Error, CustomStringConvertible {
    let message: String
    var description: String { message }
}

var passed = 0
var failedNames: [String] = []

func check(_ condition: Bool, _ message: String = "assertion failed", line: UInt = #line) throws {
    if !condition { throw TestFailure(message: "\(message) [line \(line)]") }
}

func checkEqual<T: Equatable>(_ actual: T, _ expected: T, line: UInt = #line) throws {
    try check(actual == expected, "expected \(expected), got \(actual)", line: line)
}

func run(_ name: String, _ body: () throws -> Void) {
    do {
        try body()
        passed += 1
        print("PASS  \(name)")
    } catch {
        failedNames.append(name)
        print("FAIL  \(name): \(error)")
    }
}

func runAsync(_ name: String, _ body: () async throws -> Void) async {
    do {
        try await body()
        passed += 1
        print("PASS  \(name)")
    } catch {
        failedNames.append(name)
        print("FAIL  \(name): \(error)")
    }
}

// MARK: - AppVersion

run("version: parses common forms") {
    try checkEqual(AppVersion("1.0.36")?.major, 1)
    try checkEqual(AppVersion("v1.0.36")?.minor, 0)
    try checkEqual(AppVersion("1.0.36-temp")?.patch, 36)
    try checkEqual(AppVersion("1.0.36-temp")?.prerelease, "temp")
    try checkEqual(AppVersion("v2")?.minor, 0)
}

run("version: ordering") {
    try check(AppVersion("1.0.36")! < AppVersion("1.0.37")!)
    try check(AppVersion("1.0.36-temp")! < AppVersion("1.0.37-temp")!)
    try check(AppVersion("1.0.36-temp")! < AppVersion("1.0.36")!)
    try check(!(AppVersion("1.0.37")! < AppVersion("1.0.37")!))
}

run("version: rejects garbage") {
    try check(AppVersion("") == nil)
    try check(AppVersion("v") == nil)
    try check(AppVersion("one.two.three") == nil)
    try check(AppVersion("1.2.3.4") == nil)
}

// MARK: - Channel

run("channel: temp only accepts -temp assets") {
    try check(UpdateChannel.temp.isCompatible(tagName: "v1.0.37-temp"))
    try check(!UpdateChannel.temp.isCompatible(tagName: "v1.0.37"))
    try check(UpdateChannel.temp.isCompatible(dmgName: "Advaita.GranthaaH_1.0.37-temp_universal.dmg"))
    try check(!UpdateChannel.temp.isCompatible(dmgName: "Advaita.GranthaaH_1.0.37_universal.dmg"))
    try check(!UpdateChannel.temp.isCompatible(dmgName: "Advaita.GranthaaH_1.0.37-temp_win-x64-setup.exe"))
}

run("channel: stable rejects -temp assets") {
    try check(UpdateChannel.stable.isCompatible(tagName: "v1.0.37"))
    try check(!UpdateChannel.stable.isCompatible(tagName: "v1.0.37-temp"))
    try check(UpdateChannel.stable.isCompatible(dmgName: "Advaita.GranthaaH_1.0.37_universal.dmg"))
    try check(!UpdateChannel.stable.isCompatible(dmgName: "Advaita.GranthaaH_1.0.37-temp_universal.dmg"))
}

// MARK: - Checksums

let sampleDigest = String(repeating: "a", count: 64)

run("checksum: parses sha256sum format") {
    let text = """
    \(sampleDigest)  Advaita.GranthaaH_1.0.37-temp_universal.dmg
    \(String(repeating: "b", count: 64)) *file with spaces.apk

    # comment
    nope  ignored
    """
    let parsed = ChecksumFile.parse(text)
    try checkEqual(parsed["Advaita.GranthaaH_1.0.37-temp_universal.dmg"], sampleDigest)
    try checkEqual(parsed["file with spaces.apk"], String(repeating: "b", count: 64))
    try check(parsed["ignored"] == nil)
}

run("checksum: lookup") {
    let text = "\(sampleDigest)  app.dmg\n"
    try checkEqual(ChecksumFile.digest(for: "app.dmg", in: text), sampleDigest)
    try check(ChecksumFile.digest(for: "other.dmg", in: text) == nil)
}

// MARK: - Settings gating

run("settings: default is off") {
    let settings = UpdateSettings()
    try check(!settings.autoCheck)
    try check(!settings.shouldAutoCheck(now: Date()))
}

run("settings: daily gate") {
    let now = Date(timeIntervalSince1970: 1_000_000)
    var settings = UpdateSettings(autoCheck: true, intervalHours: 24, lastCheckAt: now.addingTimeInterval(-23 * 3600))
    try check(!settings.shouldAutoCheck(now: now))
    settings.lastCheckAt = now.addingTimeInterval(-24 * 3600)
    try check(settings.shouldAutoCheck(now: now))
    settings.lastCheckAt = nil
    try check(settings.shouldAutoCheck(now: now))
}

run("settings: manual-only never auto-checks") {
    var settings = UpdateSettings(autoCheck: true, intervalHours: 0, lastCheckAt: nil)
    try check(!settings.shouldAutoCheck(now: Date()))
    settings.autoCheck = false
    try check(!settings.shouldAutoCheck(now: Date()))
}

run("settings: skip version") {
    let settings = UpdateSettings(skippedVersion: "1.0.37-temp")
    try check(settings.isSkipped(AppVersion("v1.0.37-temp")!))
    try check(!settings.isSkipped(AppVersion("1.0.38-temp")!))
}

// MARK: - Hashing

run("hash: known digest") {
    let url = FileManager.default.temporaryDirectory.appendingPathComponent("hash-\(UUID().uuidString).txt")
    try Data("abc".utf8).write(to: url)
    defer { try? FileManager.default.removeItem(at: url) }
    try checkEqual(
        try FileHasher.sha256Hex(of: url),
        "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    )
}

run("hash: mismatch throws") {
    let url = FileManager.default.temporaryDirectory.appendingPathComponent("hash-\(UUID().uuidString).txt")
    try Data("abc".utf8).write(to: url)
    defer { try? FileManager.default.removeItem(at: url) }
    do {
        _ = try FileHasher.verify(file: url, expectedHex: String(repeating: "0", count: 64))
        throw TestFailure(message: "expected checksumMismatch")
    } catch let error as UpdateError {
        guard case .checksumMismatch = error else { throw TestFailure(message: "wrong error \(error)") }
    }
}

// MARK: - Config

run("config: feed override URL") {
    let config = UpdateConfig(
        channel: .temp,
        repo: "owner/name",
        feedBaseURL: URL(string: "http://127.0.0.1:8765")!,
        currentVersion: AppVersion("1.0.36-temp")!,
        userAgent: "test"
    )
    try checkEqual(config.releasesLatestURL.absoluteString, "http://127.0.0.1:8765/repos/owner/name/releases/latest")
}

// MARK: - Checker (stubbed HTTP)

final class StubURLProtocol: URLProtocol {
    nonisolated(unsafe) static var handler: ((URLRequest) throws -> (HTTPURLResponse, Data))?

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let handler = StubURLProtocol.handler else {
            client?.urlProtocol(self, didFailWithError: URLError(.badServerResponse))
            return
        }
        do {
            let (response, data) = try handler(request)
            client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
            client?.urlProtocol(self, didLoad: data)
            client?.urlProtocolDidFinishLoading(self)
        } catch {
            client?.urlProtocol(self, didFailWithError: error)
        }
    }

    override func stopLoading() {}
}

let dmgName = "Advaita.GranthaaH_1.0.37-temp_universal.dmg"

func stubSession() -> URLSession {
    let configuration = URLSessionConfiguration.ephemeral
    configuration.protocolClasses = [StubURLProtocol.self]
    return URLSession(configuration: configuration)
}

func tempConfig() -> UpdateConfig {
    UpdateConfig(
        channel: .temp,
        repo: "GranthaSangraha/Advaita-GranthaaH",
        feedBaseURL: URL(string: "http://127.0.0.1:8765")!,
        currentVersion: AppVersion("1.0.36-temp")!,
        userAgent: "AdvaitaGranthaaH/1.0.36-temp"
    )
}

func releaseJSON(tag: String = "v1.0.37-temp", dmg: String? = nil, includeSums: Bool = true) -> Data {
    let resolvedDMG = dmg ?? dmgName
    var assets = [
        "{\"name\":\"\(resolvedDMG)\",\"browser_download_url\":\"http://127.0.0.1:8765/assets/\(resolvedDMG)\",\"size\":1234}"
    ]
    if includeSums {
        assets.append("{\"name\":\"SHA256SUMS.txt\",\"browser_download_url\":\"http://127.0.0.1:8765/assets/SHA256SUMS.txt\"}")
    }
    let json = """
    {"tag_name":"\(tag)","name":"Temp build","draft":false,"prerelease":true,"assets":[\(assets.joined(separator: ","))]}
    """
    return Data(json.utf8)
}

func stubResponse(_ status: Int, _ data: Data = Data()) -> (HTTPURLResponse, Data) {
    let response = HTTPURLResponse(
        url: URL(string: "http://127.0.0.1:8765")!,
        statusCode: status,
        httpVersion: nil,
        headerFields: ["Content-Type": "application/json"]
    )!
    return (response, data)
}

await runAsync("checker: offers newer temp release") {
    StubURLProtocol.handler = { _ in stubResponse(200, releaseJSON()) }
    let update = try await UpdateChecker(config: tempConfig(), session: stubSession()).check()
    try checkEqual(update?.version.raw, "1.0.37-temp")
    try checkEqual(update?.dmgAsset.name, dmgName)
    try check(update?.checksumsAsset != nil, "checksums asset missing")
}

await runAsync("checker: ignores older release") {
    StubURLProtocol.handler = { _ in stubResponse(200, releaseJSON(tag: "v1.0.36-temp")) }
    let update = try await UpdateChecker(config: tempConfig(), session: stubSession()).check()
    try check(update == nil, "older release was offered")
}

await runAsync("checker: ignores stable release on temp channel") {
    StubURLProtocol.handler = { _ in
        stubResponse(200, releaseJSON(tag: "v1.0.37", dmg: "Advaita.GranthaaH_1.0.37_universal.dmg"))
    }
    let update = try await UpdateChecker(config: tempConfig(), session: stubSession()).check()
    try check(update == nil, "stable release was offered to temp build")
}

await runAsync("checker: missing checksums throws") {
    StubURLProtocol.handler = { _ in stubResponse(200, releaseJSON(includeSums: false)) }
    do {
        _ = try await UpdateChecker(config: tempConfig(), session: stubSession()).check()
        throw TestFailure(message: "expected checksumListMissing")
    } catch let error as UpdateError {
        try checkEqual(error, .checksumListMissing)
    }
}

await runAsync("checker: 404 is notFound") {
    StubURLProtocol.handler = { _ in stubResponse(404) }
    do {
        _ = try await UpdateChecker(config: tempConfig(), session: stubSession()).check()
        throw TestFailure(message: "expected notFound")
    } catch let error as UpdateError {
        try checkEqual(error, .notFound)
    }
}

await runAsync("checker: 401 is unauthorized") {
    StubURLProtocol.handler = { _ in stubResponse(401) }
    do {
        _ = try await UpdateChecker(config: tempConfig(), session: stubSession()).check()
        throw TestFailure(message: "expected unauthorized")
    } catch let error as UpdateError {
        try checkEqual(error, .unauthorized)
    }
}

// MARK: - Installer script

run("installer: shell quote handles apostrophes") {
    try checkEqual(UpdateInstaller.shellQuote("a'b"), "'a'\\''b'")
}

run("installer: swap replaces target and removes backup") {
    let fm = FileManager.default
    let work = fm.temporaryDirectory.appendingPathComponent("installer-\(UUID().uuidString)", isDirectory: true)
    try fm.createDirectory(at: work, withIntermediateDirectories: true)
    defer { try? fm.removeItem(at: work) }

    let target = work.appendingPathComponent("Target.app", isDirectory: true)
    let staged = work.appendingPathComponent("Staged.app", isDirectory: true)
    for (app, marker) in [(target, "old"), (staged, "new")] {
        try fm.createDirectory(at: app.appendingPathComponent("Contents"), withIntermediateDirectories: true)
        try Data(marker.utf8).write(to: app.appendingPathComponent("Contents/marker.txt"))
    }

    let log = work.appendingPathComponent("swap.log")
    let script = UpdateInstaller.swapScript(
        targetApp: target,
        stagedApp: staged,
        waitForPID: nil,
        backupApp: work.appendingPathComponent("backup.app"),
        logFile: log,
        relaunch: false
    )
    try UpdateInstaller.run("/bin/sh", ["-c", script])

    let marker = try String(contentsOf: target.appendingPathComponent("Contents/marker.txt"), encoding: .utf8)
    try checkEqual(marker, "new")
    try check(!fm.fileExists(atPath: work.appendingPathComponent("backup.app").path), "backup was not removed")
}

run("installer: cleanup dir is removed after swap") {
    let fm = FileManager.default
    let root = fm.temporaryDirectory.appendingPathComponent("installer-clean-\(UUID().uuidString)", isDirectory: true)
    try fm.createDirectory(at: root, withIntermediateDirectories: true)
    defer { try? fm.removeItem(at: root) }

    let target = root.appendingPathComponent("Target.app", isDirectory: true)
    let scratch = root.appendingPathComponent("scratch", isDirectory: true)
    let staged = scratch.appendingPathComponent("staging/Staged.app", isDirectory: true)
    for (app, marker) in [(target, "old"), (staged, "new")] {
        try fm.createDirectory(at: app.appendingPathComponent("Contents"), withIntermediateDirectories: true)
        try Data(marker.utf8).write(to: app.appendingPathComponent("Contents/marker.txt"))
    }

    let log = root.appendingPathComponent("swap.log")
    let script = UpdateInstaller.swapScript(
        targetApp: target,
        stagedApp: staged,
        waitForPID: nil,
        backupApp: root.appendingPathComponent("backup.app"),
        logFile: log,
        relaunch: false,
        cleanupDir: scratch
    )
    try UpdateInstaller.run("/bin/sh", ["-c", script])

    try check(!fm.fileExists(atPath: scratch.path), "cleanup dir still exists")
    let marker = try String(contentsOf: target.appendingPathComponent("Contents/marker.txt"), encoding: .utf8)
    try checkEqual(marker, "new")
}

// MARK: - Summary

print("")
if failedNames.isEmpty {
    print("ALL \(passed) TESTS PASSED")
    exit(0)
} else {
    print("\(failedNames.count) FAILED, \(passed) passed")
    for name in failedNames { print("  - \(name)") }
    exit(1)
}
