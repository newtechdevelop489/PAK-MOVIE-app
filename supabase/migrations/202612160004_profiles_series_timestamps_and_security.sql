-- ==============================================================================
-- Migration 0004: Multi-Profile Viewing Governance, Series Intro/Credits Timestamps,
-- and Profile-Separated Playback Progress Synchronization
-- ==============================================================================

-- 1. Viewing profiles per authenticated user (Kids / Age Rating isolation)
create table if not exists public.viewing_profiles (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    profile_name text not null,
    is_kids boolean not null default false,
    max_age_rating text not null default 'TV-MA'
        check (max_age_rating in ('G', 'PG', 'TV-PG', 'PG-13', 'TV-14', '16+', '18+', 'TV-MA')),
    preferred_audio_lang text,
    preferred_subtitle_lang text,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (user_id, profile_name)
);

create index if not exists idx_viewing_profiles_user_id on public.viewing_profiles(user_id);

alter table public.viewing_profiles enable row level security;

drop policy if exists "viewing_profiles_own_read" on public.viewing_profiles;
create policy "viewing_profiles_own_read"
    on public.viewing_profiles for select
    using (auth.uid() = user_id or public.is_admin());

drop policy if exists "viewing_profiles_own_write" on public.viewing_profiles;
create policy "viewing_profiles_own_write"
    on public.viewing_profiles for all
    using (auth.uid() = user_id or public.is_admin())
    with check (auth.uid() = user_id or public.is_admin());

-- 2. Admin-configured Skip Intro & Skip Credits timestamps on episodes and video_assets
alter table public.episodes
    add column if not exists intro_start_seconds numeric(10, 2) check (intro_start_seconds is null or intro_start_seconds >= 0),
    add column if not exists intro_end_seconds numeric(10, 2) check (intro_end_seconds is null or intro_end_seconds >= 0),
    add column if not exists credits_start_seconds numeric(10, 2) check (credits_start_seconds is null or credits_start_seconds >= 0),
    add column if not exists credits_end_seconds numeric(10, 2) check (credits_end_seconds is null or credits_end_seconds >= 0);

alter table public.video_assets
    add column if not exists intro_start_seconds numeric(10, 2) check (intro_start_seconds is null or intro_start_seconds >= 0),
    add column if not exists intro_end_seconds numeric(10, 2) check (intro_end_seconds is null or intro_end_seconds >= 0),
    add column if not exists credits_start_seconds numeric(10, 2) check (credits_start_seconds is null or credits_start_seconds >= 0),
    add column if not exists age_rating text not null default 'PG-13',
    add column if not exists is_kids_safe boolean not null default false;

-- 3. Separate playback progress per viewing_profile_id while preserving legacy user-level fallback
alter table public.playback_sessions
    add column if not exists viewing_profile_id uuid references public.viewing_profiles(id) on delete cascade;

alter table public.playback_sessions
    drop constraint if exists playback_sessions_user_id_video_asset_id_key;

create unique index if not exists idx_playback_sessions_profile_unique
    on public.playback_sessions(user_id, viewing_profile_id, video_asset_id)
    where viewing_profile_id is not null;

create unique index if not exists idx_playback_sessions_default_unique
    on public.playback_sessions(user_id, video_asset_id)
    where viewing_profile_id is null;

create index if not exists idx_playback_sessions_profile_lookup
    on public.playback_sessions(user_id, viewing_profile_id, last_synced_at desc);
