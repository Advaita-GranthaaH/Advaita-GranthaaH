// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "AdvaitaGranthaaH",
    platforms: [.macOS(.v14)],
    products: [
        .executable(name: "AdvaitaGranthaaH", targets: ["AdvaitaGranthaaH"])
    ],
    targets: [
        .executableTarget(
            name: "AdvaitaGranthaaH",
            path: "Sources",
            linkerSettings: [
                .linkedLibrary("sqlite3")
            ]
        )
    ]
)
