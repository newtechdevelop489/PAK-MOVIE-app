import { registerPlugin, PluginListenerHandle } from "@capacitor/core";

export interface ZpwNativeLoadOptions {
  videoAssetId: string;
  hlsManifestUrl: string;
  resumePositionSeconds?: number;
  playbackSpeed?: number;
  subtitles?: Array<{
    id: string;
    languageCode: string;
    label: string;
    vttUrl: string;
    isDefault: boolean;
  }>;
}

export interface ZpwMedia3Plugin {
  loadStream(options: ZpwNativeLoadOptions): Promise<void>;
  play(): Promise<void>;
  pause(): Promise<void>;
  seekTo(options: { positionMs: number }): Promise<void>;
  setPlaybackSpeed(options: { speed: number }): Promise<void>;
  selectQuality(options: { heightPx: number | null }): Promise<void>;
  selectAudioTrack(options: { groupIndex: number; trackIndex: number }): Promise<void>;
  selectSubtitleTrack(options: { groupIndex: number | null; trackIndex: number | null }): Promise<void>;
  enterPictureInPicture(): Promise<{ entered: boolean }>;
  release(): Promise<void>;
  addListener(
    eventName: "playbackStateChanged" | "tracksChanged" | "playbackError",
    listenerFunc: (payload: Record<string, unknown>) => void,
  ): Promise<PluginListenerHandle>;
}

/**
 * Registers the native Android Media3 ExoPlayer plugin in Capacitor apps.
 * Ensures hybrid mobile builds execute real AndroidX Media3 HLS rather than HTML5 <video>.
 */
export const ZpwMedia3Player = registerPlugin<ZpwMedia3Plugin>("ZpwMedia3Player");
