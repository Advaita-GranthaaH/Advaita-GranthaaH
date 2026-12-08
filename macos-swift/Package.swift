// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "AdvaitaGranthaaH",
    platforms: [.macOS(.v14)],
    products: [
        .executable(name: "AdvaitaGranthaaH", targets: ["AdvaitaGranthaaH"]),
        .executable(name: "AdvaitaUpdateSelfTest", targets: ["AdvaitaUpdateSelfTest"]),
        .executable(name: "AdvaitaUpdateTests", targets: ["AdvaitaUpdateTests"]),
        .library(name: "UpdateCore", targets: ["UpdateCore"]),
    ],
    targets: [
        .target(
            name: "UpdateCore",
            path: "Sources/UpdateCore"
        ),
        .executableTarget(
            name: "AdvaitaGranthaaH",
            dependencies: ["UpdateCore"],
            path: "Sources",
            exclude: ["UpdateCore"],
            linkerSettings: [
                .linkedLibrary("sqlite3")
            ]
        ),
        .executableTarget(
            name: "AdvaitaUpdateSelfTest",
            dependencies: ["UpdateCore"],
            path: "SelfTest"
        ),
        .executableTarget(
            name: "AdvaitaUpdateTests",
            dependencies: ["UpdateCore"],
            path: "TestsRunner"
        ),
    ]
)
