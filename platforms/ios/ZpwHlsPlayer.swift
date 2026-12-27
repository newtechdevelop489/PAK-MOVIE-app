import AVFoundation
import AVKit
import Combine
import Foundation
import UIKit

public struct ZpwQualityOption: Identifiable, Equatable {
    public let id: String
    public let label: String
    public let peakBitRate: Double // 0 means Auto ABR
    public let heightPx: Int?
}

public struct ZpwMediaTrackOption: Identifiable, Equatable {
    public let id: String
    public let languageCode: String
    public let label: String
    public let isSelected: Bool
}

public struct ZpwSkipSegments: Codable, Equatable {
    public let introStartSeconds: Double?
    public let introEndSeconds: Double?
    public let creditsStartSeconds: Double?
}

public struct ZpwIosPlaybackAuthorization: Codable {
    public let videoAssetId: String
    public let hlsManifestUrl: String
    public let playbackTokenExpiresInSeconds: Int?
    public let durationSeconds: Double
    public let skipSegments: ZpwSkipSegments?
    public let resumePositionSeconds: Double?
}

@MainActor
public final class ZpwHlsPlayer: NSObject, ObservableObject {
    @Published public private(set) var isPlaying = false
    @Published public private(set) var isBuffering = false
    @Published public private(set) var positionSeconds: Double = 0
    @Published public private(set) var durationSeconds: Double = 0
    @Published public private(set) var playbackRate: Float = 1.0
    @Published public private(set) var availableQualities: [ZpwQualityOption] = [
        ZpwQualityOption(id: "auto", label: "Auto", peakBitRate: 0, heightPx: nil)
    ]
    @Published public private(set) var selectedQualityId: String = "auto"
    @Published public private(set) var audioTracks: [ZpwMediaTrackOption] = []
    @Published public private(set) var subtitleTracks: [ZpwMediaTrackOption] = []
    @Published public private(set) var skipSegments: ZpwSkipSegments?
    @Published public private(set) var errorMessage: String?

    public let player = AVPlayer()
    private var timeObserver: Any?
    private var statusObserver: NSKeyValueObservation?
    private var timeControlObserver: NSKeyValueObservation?
    private var backgroundObserver: NSObjectProtocol?
    private var lastSyncedPosition: Double = -1
    private var lastSyncDate: Date = .distantPast
    private var activeAssetId: String?
    private var onProgressSync: ((Double, Double, Bool) -> Void)?

    public override init() {
        super.init()
        configureAudioSession()
        attachObservers()
    }

    deinit {
        if let observer = timeObserver {
            player.removeTimeObserver(observer)
        }
        if let bg = backgroundObserver {
            NotificationCenter.default.removeObserver(bg)
        }
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .moviePlayback, options: [])
        try? session.setActive(true)
    }

    private func attachObservers() {
        let interval = CMTime(seconds: 0.5, preferredTimescale: CMTimeScale(NSEC_PER_SEC))
        timeObserver = player.addPeriodicTimeObserver(forInterval: interval, queue: .main) { [weak self] time in
            guard let self else { return }
            let sec = CMTimeGetSeconds(time)
            if sec.isFinite {
                self.positionSeconds = max(0, sec)
                if self.isPlaying {
                    self.syncIfNeeded(force: false)
                }
            }
        }

        timeControlObserver = player.observe(\.timeControlStatus, options: [.new]) { [weak self] plr, _ in
            Task { @MainActor in
                guard let self else { return }
                self.isPlaying = plr.timeControlStatus == .playing
                self.isBuffering = plr.timeControlStatus == .waitingToPlayAtSpecifiedRate
                if plr.timeControlStatus == .paused {
                    self.syncIfNeeded(force: true)
                }
            }
        }

        backgroundObserver = NotificationCenter.default.addObserver(
            forName: UIApplication.willResignActiveNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor in
                self?.syncIfNeeded(force: true)
            }
        }
    }

    public func loadStream(
        authorization: ZpwIosPlaybackAuthorization,
        onProgressSync: @escaping (Double, Double, Bool) -> Void
    ) {
        guard let url = URL(string: authorization.hlsManifestUrl), url.scheme == "https" else {
            errorMessage = "Invalid or insecure HLS manifest URL."
            return
        }

        self.activeAssetId = authorization.videoAssetId
        self.skipSegments = authorization.skipSegments
        self.durationSeconds = authorization.durationSeconds
        self.onProgressSync = onProgressSync
        self.errorMessage = nil

        let asset = AVURLAsset(url: url)
        let item = AVPlayerItem(asset: asset)
        item.preferredForwardBufferDuration = 12.0

        statusObserver = item.observe(\.status, options: [.new]) { [weak self] playerItem, _ in
            Task { @MainActor in
                guard let self else { return }
                switch playerItem.status {
                case .readyToPlay:
                    let dur = CMTimeGetSeconds(playerItem.duration)
                    if dur.isFinite && dur > 0 {
                        self.durationSeconds = dur
                    }
                    await self.discoverRealVariantsAndTracks(asset: asset, item: playerItem)
                case .failed:
                    self.errorMessage = playerItem.error?.localizedDescription ?? "AVPlayer failed to load HLS stream."
                default:
                    break
                }
            }
        }

        player.replaceCurrentItem(with: item)
        if let resume = authorization.resumePositionSeconds, resume > 0 {
            let cm = CMTime(seconds: resume, preferredTimescale: 600)
            player.seek(to: cm)
        }
        player.playImmediately(atRate: playbackRate)
    }

    private func discoverRealVariantsAndTracks(asset: AVURLAsset, item: AVPlayerItem) async {
        // Real stream variants only (no fabricated quality presets)
        var qualities = [ZpwQualityOption(id: "auto", label: "Auto", peakBitRate: 0, heightPx: nil)]
        if #available(iOS 15.0, *) {
            if let variants = try? await asset.load(.variants) {
                var seenHeights = Set<Int>()
                let sorted = variants.sorted { $0.peakBitRate > $1.peakBitRate }
                for variant in sorted {
                    let height = Int(variant.videoAttributes?.presentationSize.height ?? 0)
                    let bitrate = variant.peakBitRate
                    guard height > 0, bitrate > 0, !seenHeights.contains(height) else { continue }
                    seenHeights.insert(height)
                    let mbps = String(format: "%.1f Mbps", bitrate / 1_000_000.0)
                    qualities.append(
                        ZpwQualityOption(
                            id: "\(height)p",
                            label: "\(height)p · \(mbps)",
                            peakBitRate: bitrate,
                            heightPx: height
                        )
                    )
                }
            }
        }
        availableQualities = qualities

        if let audioGroup = try? await asset.loadMediaSelectionGroup(for: .audible) {
            let selected = item.currentMediaSelection.selectedMediaOption(in: audioGroup)
            audioTracks = audioGroup.options.enumerated().map { idx, opt in
                ZpwMediaTrackOption(
                    id: "aud_\(idx)",
                    languageCode: opt.locale?.language.languageCode?.identifier ?? "und",
                    label: opt.displayName,
                    isSelected: opt == selected
                )
            }
        }

        if let subGroup = try? await asset.loadMediaSelectionGroup(for: .legible) {
            let selected = item.currentMediaSelection.selectedMediaOption(in: subGroup)
            subtitleTracks = subGroup.options.enumerated().map { idx, opt in
                ZpwMediaTrackOption(
                    id: "sub_\(idx)",
                    languageCode: opt.locale?.language.languageCode?.identifier ?? "und",
                    label: opt.displayName,
                    isSelected: opt == selected
                )
            }
        }
    }

    public func selectQuality(_ option: ZpwQualityOption) {
        selectedQualityId = option.id
        player.currentItem?.preferredPeakBitRate = option.peakBitRate
    }

    public func selectAudioTrack(id: String) async {
        guard let item = player.currentItem,
              let asset = item.asset as? AVURLAsset,
              let group = try? await asset.loadMediaSelectionGroup(for: .audible),
              let idx = Int(id.replacingOccurrences(of: "aud_", with: "")),
              idx < group.options.count else { return }
        item.select(group.options[idx], in: group)
        await discoverRealVariantsAndTracks(asset: asset, item: item)
    }

    public func selectSubtitleTrack(id: String?) async {
        guard let item = player.currentItem,
              let asset = item.asset as? AVURLAsset,
              let group = try? await asset.loadMediaSelectionGroup(for: .legible) else { return }
        if let id, let idx = Int(id.replacingOccurrences(of: "sub_", with: "")), idx < group.options.count {
            item.select(group.options[idx], in: group)
        } else {
            item.select(nil, in: group)
        }
        await discoverRealVariantsAndTracks(asset: asset, item: item)
    }

    public func setRate(_ rate: Float) {
        playbackRate = rate
        if isPlaying {
            player.rate = rate
        }
    }

    public func togglePlayPause() {
        if isPlaying {
            player.pause()
        } else {
            player.playImmediately(atRate: playbackRate)
        }
    }

    public func seek(toSeconds: Double) {
        let cm = CMTime(seconds: max(0, toSeconds), preferredTimescale: 600)
        player.seek(to: cm)
        positionSeconds = max(0, toSeconds)
        syncIfNeeded(force: true)
    }

    public func release() {
        syncIfNeeded(force: true)
        player.pause()
        player.replaceCurrentItem(with: nil)
    }

    private func syncIfNeeded(force: Bool) {
        guard activeAssetId != nil else { return }
        let delta = abs(positionSeconds - lastSyncedPosition)
        let elapsed = Date().timeIntervalSince(lastSyncDate)
        if force ? delta >= 1.0 : (elapsed >= 12.0 && delta >= 5.0) {
            lastSyncedPosition = positionSeconds
            lastSyncDate = Date()
            onProgressSync?(positionSeconds, durationSeconds, force)
        }
    }
}
