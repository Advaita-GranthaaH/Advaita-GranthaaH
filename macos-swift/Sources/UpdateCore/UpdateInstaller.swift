import Foundation

/// Mounts a DMG, stages the new `.app`, and swaps it into place after the
/// running process exits. Everything here is Foundation + `hdiutil`/`osascript`,
/// no third-party frameworks.
public enum UpdateInstaller {
    public struct PreparedUpdate {
        public let stagedApp: URL
        public let workDir: URL
    }

    // MARK: - Staging

    public static func stage(
        dmgURL: URL,
        expectedAppName: String,
        workDir: URL
    ) throws -> PreparedUpdate {
        let fm = FileManager.default
        try fm.createDirectory(at: workDir, withIntermediateDirectories: true)

        let mountPoint = workDir.appendingPathComponent("mnt-\(UUID().uuidString)", isDirectory: true)
        try fm.createDirectory(at: mountPoint, withIntermediateDirectories: true)

        defer {
            try? run("/usr/bin/hdiutil", ["detach", mountPoint.path, "-quiet"])
            try? fm.removeItem(at: mountPoint)
        }

        try run("/usr/bin/hdiutil", ["attach", dmgURL.path, "-nobrowse", "-quiet", "-mountpoint", mountPoint.path])

        let contents = try fm.contentsOfDirectory(at: mountPoint, includingPropertiesForKeys: nil)
        let appURL = contents.first(where: { $0.lastPathComponent == expectedAppName })
            ?? contents.first(where: { $0.pathExtension == "app" })
        guard let appURL else {
            throw UpdateError.installFailed("The disk image does not contain an app bundle.")
        }

        let stagingDir = workDir.appendingPathComponent("staged", isDirectory: true)
        try? fm.removeItem(at: stagingDir)
        try fm.createDirectory(at: stagingDir, withIntermediateDirectories: true)
        let stagedApp = stagingDir.appendingPathComponent(appURL.lastPathComponent, isDirectory: true)
        try fm.copyItem(at: appURL, to: stagedApp)

        return PreparedUpdate(stagedApp: stagedApp, workDir: workDir)
    }

    // MARK: - Swap script

    /// Generates the detached shell script that waits for `pid` to exit, replaces
    /// `targetApp` with `stagedApp`, clears quarantine, and optionally relaunches.
    public static func swapScript(
        targetApp: URL,
        stagedApp: URL,
        waitForPID: Int32?,
        backupApp: URL?,
        logFile: URL,
        relaunch: Bool,
        cleanupDir: URL? = nil
    ) -> String {
        let target = shellQuote(targetApp.path)
        let staged = shellQuote(stagedApp.path)
        let backup = backupApp.map { shellQuote($0.path) } ?? "''"
        let log = shellQuote(logFile.path)
        let pid = waitForPID.map(String.init) ?? "0"
        let relaunchFlag = relaunch ? "1" : "0"
        let cleanup = cleanupDir.map { shellQuote($0.path) } ?? "''"

        return """
        #!/bin/sh
        set -u
        PID=\(pid)
        TARGET=\(target)
        STAGED=\(staged)
        BACKUP=\(backup)
        LOG=\(log)
        RELAUNCH=\(relaunchFlag)
        CLEANUP=\(cleanup)

        mkdir -p "$(dirname "$LOG")"
        exec >>"$LOG" 2>&1
        echo "[update] $(date) target=$TARGET pid=$PID"

        if [ "$PID" -gt 0 ]; then
          n=0
          while kill -0 "$PID" 2>/dev/null; do
            n=$((n + 1))
            if [ "$n" -gt 240 ]; then
              echo "[update] timeout waiting for pid $PID"
              break
            fi
            sleep 0.25
          done
        fi

        PARENT=$(dirname "$TARGET")

        if [ -w "$PARENT" ]; then
          if [ -d "$TARGET" ] && [ -n "$BACKUP" ]; then
            rm -rf "$BACKUP"
            mkdir -p "$(dirname "$BACKUP")"
            mv "$TARGET" "$BACKUP" || exit 1
          fi
          if cp -R "$STAGED" "$TARGET"; then
            xattr -cr "$TARGET" 2>/dev/null || true
            if [ -d "$BACKUP" ]; then rm -rf "$BACKUP"; fi
            echo "[update] installed $TARGET"
          else
            echo "[update] copy failed; restoring backup"
            rm -rf "$TARGET"
            if [ -d "$BACKUP" ]; then mv "$BACKUP" "$TARGET"; fi
            exit 1
          fi
        else
          INNER=$(printf '/bin/rm -rf %s && /bin/cp -R %s %s && /usr/bin/xattr -cr %s' \\
            "\(shellQuote(targetApp.path))" "\(shellQuote(stagedApp.path))" \\
            "\(shellQuote(targetApp.path))" "\(shellQuote(targetApp.path))")
          ESCAPED=$(printf '%s' "$INNER" | sed 's/\\\\/\\\\\\\\/g; s/"/\\\\"/g')
          /usr/bin/osascript -e "do shell script \\"$ESCAPED\\" with administrator privileges" || exit 1
          echo "[update] installed $TARGET with administrator privileges"
        fi

        if [ "$RELAUNCH" = "1" ]; then
          open "$TARGET"
        fi
        if [ -n "$CLEANUP" ]; then
          rm -rf "$CLEANUP" 2>/dev/null || true
        fi
        echo "[update] done"
        """
    }

    /// Runs the generated script fully detached from the current process.
    public static func launchDetached(script: String, logFile: URL) throws {
        let fm = FileManager.default
        try fm.createDirectory(at: logFile.deletingLastPathComponent(), withIntermediateDirectories: true)
        let scriptURL = logFile.deletingLastPathComponent().appendingPathComponent("swap-\(UUID().uuidString).sh")
        try script.write(to: scriptURL, atomically: true, encoding: .utf8)
        try fm.setAttributes([.posixPermissions: 0o700], ofItemAtPath: scriptURL.path)

        let process = Process()
        process.executableURL = URL(fileURLWithPath: "/bin/sh")
        process.arguments = ["-c", "nohup /bin/sh \(shellQuote(scriptURL.path)) >/dev/null 2>&1 &"]
        try process.run()
        process.waitUntilExit()
    }

    // MARK: - Synchronous helper (used by the self-test)

    @discardableResult
    public static func swapNow(stagedApp: URL, targetApp: URL, workDir: URL) throws -> String {
        let log = workDir.appendingPathComponent("swap-now.log")
        let script = swapScript(
            targetApp: targetApp,
            stagedApp: stagedApp,
            waitForPID: nil,
            backupApp: workDir.appendingPathComponent("backup.app"),
            logFile: log,
            relaunch: false
        )
        try run("/bin/sh", ["-c", script])
        return (try? String(contentsOf: log, encoding: .utf8)) ?? ""
    }

    // MARK: - Helpers

    @discardableResult
    public static func run(_ executable: String, _ arguments: [String]) throws -> Int32 {
        let process = Process()
        process.executableURL = URL(fileURLWithPath: executable)
        process.arguments = arguments
        let pipe = Pipe()
        process.standardOutput = pipe
        process.standardError = pipe
        try process.run()
        process.waitUntilExit()
        guard process.terminationStatus == 0 else {
            let data = pipe.fileHandleForReading.readDataToEndOfFile()
            let output = String(data: data, encoding: .utf8) ?? ""
            throw UpdateError.installFailed("\(executable) exited \(process.terminationStatus): \(output)")
        }
        return process.terminationStatus
    }

    public static func shellQuote(_ value: String) -> String {
        "'" + value.replacingOccurrences(of: "'", with: "'\\''") + "'"
    }
}
