import AppKit
import Foundation
import SwiftUI
import UpdateCore

@MainActor
final class UpdateManager: ObservableObject {
    enum Phase: Equatable {
        case idle
        case checking
        case upToDate
        case available(AvailableUpdate)
        case downloading(Double)
        case verifying
        case installing
        case failed(String)
    }

    @Published private(set) var phase: Phase = .idle
    @Published private(set) var lastChecked: Date?
    @Published private(set) var channel: UpdateChannel
    @Published private(set) var currentVersion: String
    @Published var settings: UpdateSettings {
        didSet { store.save(settings) }
    }
    @Published var testFeedURL: String

    private let store = UpdateSettingsStore()
    private let cacheRoot: URL

    init() {
        let loaded = store.load()
        let config = UpdateConfig.configured(feedOverride: loaded.feedBaseURL)
        self.settings = loaded
        self.channel = config.channel
        self.currentVersion = config.currentVersion.raw
        self.lastChecked = loaded.lastCheckAt
        self.testFeedURL = loaded.feedBaseURL ?? ""

        let caches = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        self.cacheRoot = caches
            .appendingPathComponent("AdvaitaGranthaaH", isDirectory: true)
            .appendingPathComponent("updates", isDirectory: true)
    }

    var isTempChannel: Bool { channel == .temp }

    var isBusy: Bool {
        switch phase {
        case .checking, .downloading, .verifying, .installing:
            return true
        default:
            return false
        }
    }

    // MARK: - Checks

    func autoCheckIfDue() {
        guard settings.shouldAutoCheck(now: Date()) else { return }
        Task { await check(userInitiated: false) }
    }

    func check(userInitiated: Bool) async {
        guard !isBusy else { return }
        if userInitiated {
            phase = .checking
        }

        do {
            let config = UpdateConfig.configured(feedOverride: settings.feedBaseURL)
            let checker = UpdateChecker(config: config)
            let update = try await checker.check()

            let now = Date()
            lastChecked = now
            settings.lastCheckAt = now

            if let update {
                if !userInitiated && settings.isSkipped(update.version) {
                    phase = .idle
                } else {
                    phase = .available(update)
                }
            } else {
                phase = .upToDate
            }
        } catch {
            if userInitiated {
                phase = .failed(errorText(error))
            } else {
                phase = .idle // background checks fail silently
            }
        }
    }

    // MARK: - Download & install

    func downloadAndInstall(_ update: AvailableUpdate) async {
        guard !isBusy else { return }
        guard let dmgURL = update.dmgAsset.url else {
            phase = .failed(UpdateError.downloadFailed("The release has no download URL.").localizedDescription)
            return
        }

        let workDir = cacheRoot.appendingPathComponent(UUID().uuidString, isDirectory: true)
        phase = .downloading(0)

        do {
            let downloader = UpdateDownloader()
            let dmgFile = workDir.appendingPathComponent(update.dmgAsset.name)

            var lastReported = -1.0
            try await downloader.download(dmgURL, to: dmgFile) { progress in
                let percent = (progress * 100).rounded()
                guard percent != lastReported else { return }
                lastReported = percent
                Task { @MainActor [weak self] in
                    self?.phase = .downloading(progress)
                }
            }

            phase = .verifying
            let config = UpdateConfig.configured(feedOverride: settings.feedBaseURL)
            let checker = UpdateChecker(config: config)
            let sums = try await checker.fetchChecksums(for: update)
            guard let expected = ChecksumFile.digest(for: update.dmgAsset.name, in: sums) else {
                throw UpdateError.checksumMissing(update.dmgAsset.name)
            }
            try FileHasher.verify(file: dmgFile, expectedHex: expected)

            let target = Bundle.main.bundleURL
            guard target.pathExtension == "app", Bundle.main.bundleIdentifier != nil else {
                throw UpdateError.installFailed("Updates can only be installed from the packaged .app.")
            }

            phase = .installing
            let prepared = try UpdateInstaller.stage(
                dmgURL: dmgFile,
                expectedAppName: target.lastPathComponent,
                workDir: workDir
            )

            let log = cacheRoot.appendingPathComponent("install.log")
            let backup = cacheRoot
                .appendingPathComponent("backup", isDirectory: true)
                .appendingPathComponent(target.lastPathComponent, isDirectory: true)
            let script = UpdateInstaller.swapScript(
                targetApp: target,
                stagedApp: prepared.stagedApp,
                waitForPID: getpid(),
                backupApp: backup,
                logFile: log,
                relaunch: true,
                cleanupDir: workDir
            )
            try UpdateInstaller.launchDetached(script: script, logFile: log)

            // Give the detached helper a beat to start before the app exits.
            try? await Task.sleep(nanoseconds: 400_000_000)
            NSApp.terminate(nil)
        } catch {
            // Never leave a partially downloaded or unverified DMG behind.
            try? FileManager.default.removeItem(at: workDir)
            phase = .failed(errorText(error))
        }
    }

    func skip(_ update: AvailableUpdate) {
        settings.skippedVersion = update.version.raw
        phase = .upToDate
    }

    func clearSkippedVersion() {
        settings.skippedVersion = nil
    }

    func applyTestFeed() {
        let trimmed = testFeedURL.trimmingCharacters(in: .whitespacesAndNewlines)
        settings.feedBaseURL = trimmed.isEmpty ? nil : trimmed
        lastChecked = nil
        phase = .idle
    }

    func resetTestFeed() {
        testFeedURL = ""
        settings.feedBaseURL = nil
        lastChecked = nil
        phase = .idle
    }

    // MARK: - Helpers

    private func errorText(_ error: Error) -> String {
        if let updateError = error as? UpdateError {
            return updateError.localizedDescription
        }
        return error.localizedDescription
    }
}
