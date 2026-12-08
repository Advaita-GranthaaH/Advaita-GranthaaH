import SwiftUI
import UpdateCore

/// Settings-scene wrapper that resolves the app palette from the user's theme.
struct UpdateSettingsPane: View {
    @ObservedObject var updates: UpdateManager
    let mode: String
    let warmth: Double
    @Environment(\.colorScheme) private var systemScheme

    var body: some View {
        UpdateSettingsView(
            updates: updates,
            pal: AppPalette.resolve(mode: mode, warmth: warmth, systemScheme: systemScheme)
        )
    }
}

struct UpdateSettingsView: View {
    @ObservedObject var updates: UpdateManager
    let pal: AppPalette
    var embedded: Bool = false
    @EnvironmentObject private var model: AppModel

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            header
            Divider()
            autoCheckSection
            Divider()
            statusSection
            if updates.isTempChannel {
                Divider()
                testFeedSection
            }
        }
        .padding(22)
        .frame(width: embedded ? nil : 560, alignment: .leading)
        .background(pal.bg)
        .foregroundColor(pal.text)
        .id(model.prefs.uiLanguage)
    }

    // MARK: - Header

    private var header: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(t("अद्यतनानि", "Updates"))
                .font(uiFont(22, weight: .bold))
            Text(t("वर्तमानसंस्करणम्: \(updates.currentVersion)", "Current version: \(updates.currentVersion)"))
                .font(uiFont(12))
                .foregroundColor(pal.muted)
                .padding(.top, 2)
            if updates.isTempChannel {
                Text(t("परीक्षणमार्गः", "Test channel"))
                    .font(uiFont(11, weight: .semibold))
                    .foregroundColor(pal.accent)
            }
        }
    }

    // MARK: - Automatic checks

    private var autoCheckSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Toggle(isOn: Binding(
                get: { updates.settings.autoCheck },
                set: { updates.settings.autoCheck = $0 }
            )) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(t("स्वतः अद्यतनान्वेषणम्", "Check for updates automatically"))
                        .font(uiFont(14, weight: .semibold))
                    Text(t("पूर्णतया अन्तर्जालरहितत्वाभिवचनस्य रक्षणाय इदं पूर्वनिर्धारितरूपेण निष्क्रियम् । सक्रिये सति अनुप्रयोगः केवलं GitHub संपर्कं करोति — न किञ्चित् दूरमापनम्, न अन्ये जालनिर्देशाः ।",
                           "Off by default to keep the 100% offline promise. When enabled, the app only contacts GitHub to check for and download releases — no telemetry or other network calls."))
                        .font(uiFont(11))
                        .foregroundColor(pal.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .toggleStyle(.switch)

            Picker(selection: Binding(
                get: { updates.settings.intervalHours },
                set: { updates.settings.intervalHours = $0 }
            )) {
                Text(t("प्रतिदिनम्", "Daily")).tag(24)
                Text(t("साप्ताहिकम्", "Weekly")).tag(168)
                Text(t("केवलं हस्तेन", "Manual only")).tag(0)
            } label: {
                Text(t("आवृत्तिः", "Frequency"))
                    .font(uiFont(13))
            }
            .pickerStyle(.menu)
            .disabled(!updates.settings.autoCheck)
            .opacity(updates.settings.autoCheck ? 1 : 0.5)
        }
    }

    // MARK: - Status + actions

    private var statusSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            statusLine

            HStack(spacing: 10) {
                Button {
                    Task { await updates.check(userInitiated: true) }
                } label: {
                    Text(t("अद्यतनं पश्य", "Check now"))
                }
                .disabled(updates.isBusy)

                if case let .available(update) = updates.phase {
                    Button {
                        Task { await updates.downloadAndInstall(update) }
                    } label: {
                        Text(t("अवतारय, संस्थापय", "Download & Install"))
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(updates.isBusy)

                    Button {
                        updates.skip(update)
                    } label: {
                        Text(t("अग्रेसरय", "Skip"))
                    }
                    .disabled(updates.isBusy)
                }

                if updates.isBusy {
                    ProgressView().controlSize(.small)
                }
            }

            if let skipped = updates.settings.skippedVersion, !skipped.isEmpty {
                Button {
                    updates.clearSkippedVersion()
                } label: {
                    Text(t("अग्रेसृतं संस्करणं पुनः सक्रियं करोतु (\(skipped))",
                           "Un-skip version \(skipped)"))
                        .font(.system(size: 11))
                }
                .buttonStyle(.link)
            }
        }
    }

    @ViewBuilder
    private var statusLine: some View {
        switch updates.phase {
        case .idle:
            Text(t("स्थितिः: सिद्धम्", "Status: Ready"))
                .font(uiFont(13, weight: .medium))
        case .checking:
            Text(t("अन्वेषणं प्रचलति…", "Checking…"))
                .font(uiFont(13, weight: .medium))
        case .upToDate:
            VStack(alignment: .leading, spacing: 2) {
                Text(t("अद्यतनं नास्ति ।", "You’re up to date."))
                    .font(uiFont(13, weight: .semibold))
                if let last = updates.lastChecked {
                    Text(t("अन्तिमं जाँचः \(last.formatted(date: .abbreviated, time: .shortened))",
                           "Last checked \(last.formatted(date: .abbreviated, time: .shortened))"))
                        .font(.system(size: 11))
                        .foregroundColor(pal.muted)
                }
            }
        case let .available(update):
            VStack(alignment: .leading, spacing: 3) {
                Text(t("नूतनं संस्करणम् उपलब्धम्: \(update.version.raw)",
                       "Update available: \(update.version.raw)"))
                    .font(uiFont(13, weight: .semibold))
                    .foregroundColor(pal.accent)
                Text("\(update.dmgAsset.name) · \(sizeText(update.dmgAsset.size))")
                    .font(.system(size: 11))
                    .foregroundColor(pal.muted)
            }
        case let .downloading(progress):
            VStack(alignment: .leading, spacing: 4) {
                Text(t("अवतरणं प्रचलति… \(Int(progress * 100))%",
                       "Downloading… \(Int(progress * 100))%"))
                    .font(uiFont(13, weight: .medium))
                ProgressView(value: progress)
                    .frame(maxWidth: 320)
            }
        case .verifying:
            Text(t("सत्यापनम् (SHA-256)…", "Verifying (SHA-256)…"))
                .font(uiFont(13, weight: .medium))
        case .installing:
            Text(t("संस्थापनम् — पुनः आरम्भः भविष्यति…", "Installing — the app will relaunch…"))
                .font(uiFont(13, weight: .medium))
        case let .failed(message):
            VStack(alignment: .leading, spacing: 2) {
                Text(t("त्रुटिः", "Error"))
                    .font(uiFont(13, weight: .semibold))
                    .foregroundColor(.red)
                Text(message)
                    .font(.system(size: 11))
                    .foregroundColor(pal.muted)
                    .textSelection(.enabled)
            }
        }
    }

    private func sizeText(_ size: Int64?) -> String {
        guard let size else { return "—" }
        let formatter = ByteCountFormatter()
        formatter.countStyle = .file
        return formatter.string(fromByteCount: size)
    }

    // MARK: - Test feed (temp channel only)

    private var testFeedSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(t("परीक्षणस्रोतः", "Test feed"))
                .font(uiFont(14, weight: .semibold))
            Text(t("-temp अनुप्रयोगः स्थानीयस्रोतं प्रति अन्वेषणं निर्दिशितुं शक्नोति । 127.0.0.1 उपयुज्यताम् — स्थिरः अनुप्रयोगः एतत् न पठति ।",
                   "The -temp app can point checks at a local feed. Use 127.0.0.1 — the stable app never reads this."))
                .font(uiFont(11))
                .foregroundColor(pal.muted)

            HStack(spacing: 8) {
                TextField("http://127.0.0.1:8765", text: Binding(
                    get: { updates.testFeedURL },
                    set: { updates.testFeedURL = $0 }
                ))
                .textFieldStyle(.roundedBorder)
                .font(.system(size: 12, design: .monospaced))

                Button(t("योजयतु", "Apply")) { updates.applyTestFeed() }
                Button(t("स्वच्छम्", "Reset")) { updates.resetTestFeed() }
            }
        }
    }
}
