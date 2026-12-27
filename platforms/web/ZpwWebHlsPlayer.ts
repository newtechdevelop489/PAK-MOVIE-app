import Hls from "hls.js";

export interface WebQualityLevel {
  levelIndex: number; // -1 for Auto ABR
  label: string;
  heightPx?: number;
  bitrateBps?: number;
}

export interface WebTrackDescriptor {
  id: number;
  languageCode: string;
  label: string;
  selected: boolean;
}

export interface WebPlaybackAuthorization {
  videoAssetId: string;
  hlsManifestUrl: string;
  durationSeconds: number;
  subtitles: Array<{
    id: string;
    language_code: string;
    label: string;
    vtt_url: string;
    is_default: boolean;
  }>;
  resumeSession?: {
    position_seconds: number;
    selected_subtitle_lang?: string | null;
    selected_audio_lang?: string | null;
  } | null;
}

export interface WebHlsCallbacks {
  onQualitiesReady?: (qualities: WebQualityLevel[]) => void;
  onAudioTracksReady?: (tracks: WebTrackDescriptor[]) => void;
  onSubtitleTracksReady?: (tracks: WebTrackDescriptor[]) => void;
  onError?: (message: string, fatal: boolean) => void;
  onProgressSync?: (positionSeconds: number, durationSeconds: number, force: boolean) => void;
}

/**
 * Real HTML5 + HLS.js streaming engine for ZINDAPAKWATCH Web.
 * Inspects real variant levels from the master HLS playlist without inventing synthetic qualities,
 * supports Safari native HLS fallback, ABR network adaptation, recovery, and debounced progress sync.
 */
export class ZpwWebHlsPlayer {
  private hls: Hls | null = null;
  private video: HTMLVideoElement;
  private callbacks: WebHlsCallbacks;
  private lastSyncedAt = 0;
  private lastSyncedPos = -1;
  private retryCount = 0;

  constructor(videoElement: HTMLVideoElement, callbacks: WebHlsCallbacks = {}) {
    this.video = videoElement;
    this.callbacks = callbacks;
    this.attachVideoListeners();
  }

  public load(auth: WebPlaybackAuthorization): void {
    this.destroyHls();
    this.retryCount = 0;

    if (!auth.hlsManifestUrl.startsWith("https://") || !auth.hlsManifestUrl.includes(".m3u8")) {
      this.callbacks.onError?.("Invalid or insecure HLS manifest URL.", true);
      return;
    }

    this.attachExternalVttSubtitles(auth.subtitles);

    if (Hls.isSupported()) {
      const hls = new Hls({
        enableWorker: true,
        lowLatencyMode: false,
        capLevelToPlayerSize: true,
        startLevel: -1,
        maxBufferLength: 30,
        maxMaxBufferLength: 60,
      });

      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        const levels: WebQualityLevel[] = [{ levelIndex: -1, label: "Auto" }];
        const seenHeights = new Set<number>();
        hls.levels
          .map((lvl, index) => ({ lvl, index }))
          .sort((a, b) => (b.lvl.height ?? 0) - (a.lvl.height ?? 0))
          .forEach(({ lvl, index }) => {
            if (lvl.height && !seenHeights.has(lvl.height)) {
              seenHeights.add(lvl.height);
              const mbps = (lvl.bitrate / 1_000_000).toFixed(1);
              levels.push({
                levelIndex: index,
                label: `${lvl.height}p · ${mbps} Mbps`,
                heightPx: lvl.height,
                bitrateBps: lvl.bitrate,
              });
            }
          });
        this.callbacks.onQualitiesReady?.(levels);
        if (auth.resumeSession?.position_seconds && auth.resumeSession.position_seconds > 0) {
          this.video.currentTime = auth.resumeSession.position_seconds;
        }
        void this.video.play().catch(() => {});
      });

      hls.on(Hls.Events.AUDIO_TRACKS_UPDATED, () => {
        const tracks = hls.audioTracks.map((t, idx) => ({
          id: idx,
          languageCode: t.lang ?? "und",
          label: t.name || t.lang || `Audio ${idx + 1}`,
          selected: idx === hls.audioTrack,
        }));
        this.callbacks.onAudioTracksReady?.(tracks);
      });

      hls.on(Hls.Events.ERROR, (_event, data) => {
        if (!data.fatal) return;
        if (data.type === Hls.ErrorTypes.NETWORK_ERROR && this.retryCount < 3) {
          this.retryCount++;
          hls.startLoad();
          return;
        }
        if (data.type === Hls.ErrorTypes.MEDIA_ERROR && this.retryCount < 3) {
          this.retryCount++;
          hls.recoverMediaError();
          return;
        }
        this.callbacks.onError?.(`HLS stream error: ${data.details}`, true);
      });

      hls.loadSource(auth.hlsManifestUrl);
      hls.attachMedia(this.video);
      this.hls = hls;
    } else if (this.video.canPlayType("application/vnd.apple.mpegurl")) {
      // Safari / iOS WebKit native HLS playback
      this.video.src = auth.hlsManifestUrl;
      this.callbacks.onQualitiesReady?.([{ levelIndex: -1, label: "Auto (Native HLS)" }]);
      if (auth.resumeSession?.position_seconds && auth.resumeSession.position_seconds > 0) {
        this.video.currentTime = auth.resumeSession.position_seconds;
      }
      void this.video.play().catch(() => {});
    } else {
      this.callbacks.onError?.("HLS playback is unsupported in this browser.", true);
    }
  }

  public setQuality(levelIndex: number): void {
    if (this.hls) {
      this.hls.currentLevel = levelIndex;
    }
  }

  public setAudioTrack(trackIndex: number): void {
    if (this.hls) {
      this.hls.audioTrack = trackIndex;
    }
  }

  public setSubtitleTrack(trackIndex: number | null): void {
    const textTracks = Array.from(this.video.textTracks);
    textTracks.forEach((track, idx) => {
      track.mode = trackIndex !== null && idx === trackIndex ? "showing" : "disabled";
    });
  }

  public setPlaybackSpeed(rate: number): void {
    this.video.playbackRate = Math.min(2.0, Math.max(0.5, rate));
  }

  public async toggleFullscreen(): Promise<void> {
    if (document.fullscreenElement) {
      await document.exitFullscreen();
    } else {
      await this.video.requestFullscreen();
    }
  }

  public destroy(): void {
    this.emitProgress(true);
    this.destroyHls();
    this.video.removeAttribute("src");
    this.video.load();
  }

  private destroyHls(): void {
    if (this.hls) {
      this.hls.destroy();
      this.hls = null;
    }
  }

  private attachExternalVttSubtitles(
    subtitles: WebPlaybackAuthorization["subtitles"],
  ): void {
    this.video.querySelectorAll("track").forEach((node) => node.remove());
    const descriptors: WebTrackDescriptor[] = [];
    subtitles.forEach((sub, idx) => {
      if (!sub.vtt_url.startsWith("https://")) return;
      const trackEl = document.createElement("track");
      trackEl.kind = "subtitles";
      trackEl.label = sub.label;
      trackEl.srclang = sub.language_code;
      trackEl.src = sub.vtt_url;
      trackEl.default = sub.is_default;
      this.video.appendChild(trackEl);
      descriptors.push({
        id: idx,
        languageCode: sub.language_code,
        label: sub.label,
        selected: sub.is_default,
      });
    });
    this.callbacks.onSubtitleTracksReady?.(descriptors);
  }

  private attachVideoListeners(): void {
    this.video.addEventListener("timeupdate", () => this.emitProgress(false));
    this.video.addEventListener("pause", () => this.emitProgress(true));
    this.video.addEventListener("ended", () => this.emitProgress(true));
  }

  private emitProgress(force: boolean): void {
    const pos = this.video.currentTime || 0;
    const dur = Number.isFinite(this.video.duration) ? this.video.duration : 0;
    const now = Date.now();
    const delta = Math.abs(pos - this.lastSyncedPos);
    if (force ? delta >= 1 : now - this.lastSyncedAt >= 12_000 && delta >= 5) {
      this.lastSyncedPos = pos;
      this.lastSyncedAt = now;
      this.callbacks.onProgressSync?.(pos, dur, force);
    }
  }
}
