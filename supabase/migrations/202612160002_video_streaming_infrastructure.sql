-- ==============================================================================
-- Migration 0002: Video Hosting, Cloudflare Stream Assets, Processing, Subtitles,
-- Audio Tracks, Access Permissions, and Playback Progress Synchronization
-- ==============================================================================

-- 1. video_assets: Core Cloudflare Stream media asset linked to content / episode
create table if not exists public.video_assets (
    id uuid primary key default gen_random_uuid(),
    content_id uuid not null references public.content(id) on delete cascade,
    season_id uuid references public.seasons(id) on delete set null,
    episode_id uuid references public.episodes(id) on delete set null,
    asset_category text not null check (asset_category in ('movie', 'series', 'episode', 'documentary', 'short')),
    provider text not null default 'cloudflare_stream',
    cloudflare_uid text unique not null,
    status text not null default 'pending_upload'
        check (status in ('pending_upload', 'uploading', 'queued', 'encoding', 'ready', 'error', 'archived')),
    hls_manifest_url text,
    dash_manifest_url text,
    thumbnail_url text,
    preview_gif_url text,
    duration_seconds numeric(10, 2) default 0,
    max_resolution text default '1080p',
    aspect_ratio text default '16:9',
    requires_signed_tokens boolean not null default true,

    -- Asset-level rights verification
    ownership_type text not null default 'original_zpw'
        check (ownership_type in ('original_zpw', 'licensed_exclusive', 'licensed_non_exclusive', 'public_domain_cleared')),
    rights_holder text not null default 'ZINDAPAKWATCH',
    rights_verified boolean not null default false,

    created_by uuid references public.profiles(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_video_assets_content_id on public.video_assets(content_id);
create index if not exists idx_video_assets_episode_id on public.video_assets(episode_id);
create index if not exists idx_video_assets_cloudflare_uid on public.video_assets(cloudflare_uid);

-- 2. video_uploads: Server-authorized upload requests & TUS / Direct Creator Upload tracking
create table if not exists public.video_uploads (
    id uuid primary key default gen_random_uuid(),
    video_asset_id uuid not null references public.video_assets(id) on delete cascade,
    uploaded_by uuid not null references public.profiles(id),
    cloudflare_uid text not null,
    upload_method text not null default 'direct_creator_upload',
    expected_filename text,
    max_duration_seconds int not null default 14400,
    rights_attested boolean not null default false,
    upload_expires_at timestamptz,
    state text not null default 'url_issued'
        check (state in ('url_issued', 'uploading', 'uploaded', 'failed', 'expired')),
    error_message text,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint video_uploads_requires_rights_attestation check (rights_attested = true)
);

-- 3. video_processing_status: Transcoding, ABR ladder, and webhook sync status
create table if not exists public.video_processing_status (
    id uuid primary key default gen_random_uuid(),
    video_asset_id uuid unique not null references public.video_assets(id) on delete cascade,
    state text not null default 'queued'
        check (state in ('pending_upload', 'queued', 'inprogress', 'ready', 'error')),
    pct_complete numeric(5, 2) not null default 0,
    ready_to_stream boolean not null default false,
    available_resolutions jsonb not null default '[]'::jsonb,
    error_code text,
    error_reason text,
    last_webhook_at timestamptz,
    updated_at timestamptz not null default now()
);

-- 4. video_metadata: Technical encoding specs from Cloudflare Stream
create table if not exists public.video_metadata (
    id uuid primary key default gen_random_uuid(),
    video_asset_id uuid unique not null references public.video_assets(id) on delete cascade,
    input_width int,
    input_height int,
    video_codec text,
    audio_codec text,
    frame_rate numeric(6, 2),
    size_bytes bigint,
    bitrate_profiles jsonb not null default '[]'::jsonb,
    raw_provider_payload jsonb not null default '{}'::jsonb,
    updated_at timestamptz not null default now()
);

-- 5. subtitles: Multi-language WebVTT subtitle tracks
create table if not exists public.subtitles (
    id uuid primary key default gen_random_uuid(),
    video_asset_id uuid not null references public.video_assets(id) on delete cascade,
    language_code text not null,
    label text not null,
    vtt_url text not null,
    is_default boolean not null default false,
    is_auto_generated boolean not null default false,
    created_at timestamptz not null default now(),
    unique (video_asset_id, language_code)
);

-- 6. audio_tracks: Multi-language audio track descriptors
create table if not exists public.audio_tracks (
    id uuid primary key default gen_random_uuid(),
    video_asset_id uuid not null references public.video_assets(id) on delete cascade,
    language_code text not null,
    label text not null,
    codec text default 'aac',
    channels int default 2,
    is_default boolean not null default false,
    created_at timestamptz not null default now(),
    unique (video_asset_id, language_code)
);

-- 7. video_access_permissions: Private playback & role/geo enforcement
create table if not exists public.video_access_permissions (
    id uuid primary key default gen_random_uuid(),
    video_asset_id uuid unique not null references public.video_assets(id) on delete cascade,
    visibility text not null default 'authenticated'
        check (visibility in ('public_free', 'authenticated', 'admin_only', 'restricted')),
    allowed_roles text[] not null default array['viewer', 'admin'],
    geo_allowlist text[] not null default '{}',
    requires_signed_playback boolean not null default true,
    updated_at timestamptz not null default now()
);

-- 8. playback_sessions: Viewer progress synchronization across mobile & web
create table if not exists public.playback_sessions (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    video_asset_id uuid not null references public.video_assets(id) on delete cascade,
    content_id uuid not null references public.content(id) on delete cascade,
    episode_id uuid references public.episodes(id) on delete set null,
    position_seconds numeric(10, 2) not null default 0 check (position_seconds >= 0),
    duration_seconds numeric(10, 2) not null default 0 check (duration_seconds >= 0),
    progress_ratio numeric(5, 4) not null default 0 check (progress_ratio >= 0 and progress_ratio <= 1),
    completed boolean not null default false,
    selected_subtitle_lang text,
    selected_audio_lang text,
    device_platform text not null default 'android',
    last_synced_at timestamptz not null default now(),
    unique (user_id, video_asset_id)
);

create index if not exists idx_playback_sessions_user on public.playback_sessions(user_id, last_synced_at desc);

-- Enable RLS on all video tables
alter table public.video_assets enable row level security;
alter table public.video_uploads enable row level security;
alter table public.video_processing_status enable row level security;
alter table public.video_metadata enable row level security;
alter table public.subtitles enable row level security;
alter table public.audio_tracks enable row level security;
alter table public.video_access_permissions enable row level security;
alter table public.playback_sessions enable row level security;

-- RLS Policies
drop policy if exists "video_assets_select_authorized" on public.video_assets;
create policy "video_assets_select_authorized"
    on public.video_assets for select
    using (
        public.is_admin()
        or (
            status = 'ready'
            and rights_verified = true
            and exists (
                select 1 from public.video_access_permissions p
                where p.video_asset_id = video_assets.id
                  and (
                      p.visibility = 'public_free'
                      or (p.visibility = 'authenticated' and auth.uid() is not null)
                  )
            )
        )
    );

drop policy if exists "video_assets_admin_all" on public.video_assets;
create policy "video_assets_admin_all"
    on public.video_assets for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "video_uploads_admin_only" on public.video_uploads;
create policy "video_uploads_admin_only"
    on public.video_uploads for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "video_processing_admin_only" on public.video_processing_status;
create policy "video_processing_admin_only"
    on public.video_processing_status for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "video_metadata_select_ready_or_admin" on public.video_metadata;
create policy "video_metadata_select_ready_or_admin"
    on public.video_metadata for select
    using (
        public.is_admin()
        or exists (
            select 1 from public.video_assets va
            where va.id = video_metadata.video_asset_id
              and va.status = 'ready'
              and va.rights_verified = true
        )
    );

drop policy if exists "video_metadata_admin_write" on public.video_metadata;
create policy "video_metadata_admin_write"
    on public.video_metadata for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "subtitles_select_or_admin" on public.subtitles;
create policy "subtitles_select_or_admin"
    on public.subtitles for select
    using (
        public.is_admin()
        or exists (
            select 1 from public.video_assets va
            where va.id = subtitles.video_asset_id
              and va.status = 'ready'
              and va.rights_verified = true
        )
    );

drop policy if exists "subtitles_admin_all" on public.subtitles;
create policy "subtitles_admin_all"
    on public.subtitles for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "audio_tracks_select_or_admin" on public.audio_tracks;
create policy "audio_tracks_select_or_admin"
    on public.audio_tracks for select
    using (
        public.is_admin()
        or exists (
            select 1 from public.video_assets va
            where va.id = audio_tracks.video_asset_id
              and va.status = 'ready'
              and va.rights_verified = true
        )
    );

drop policy if exists "audio_tracks_admin_all" on public.audio_tracks;
create policy "audio_tracks_admin_all"
    on public.audio_tracks for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "video_access_permissions_admin_only" on public.video_access_permissions;
create policy "video_access_permissions_admin_only"
    on public.video_access_permissions for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "playback_sessions_own_read" on public.playback_sessions;
create policy "playback_sessions_own_read"
    on public.playback_sessions for select
    using (auth.uid() = user_id or public.is_admin());

drop policy if exists "playback_sessions_own_insert" on public.playback_sessions;
create policy "playback_sessions_own_insert"
    on public.playback_sessions for insert
    with check (auth.uid() = user_id);

drop policy if exists "playback_sessions_own_update" on public.playback_sessions;
create policy "playback_sessions_own_update"
    on public.playback_sessions for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);
