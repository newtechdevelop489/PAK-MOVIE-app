-- ==============================================================================
-- Migration 0001: Foundational Auth Profiles, Catalog (Content, Seasons, Episodes),
-- and Content Ownership / Distribution Rights
-- ==============================================================================

create extension if not exists "pgcrypto";

-- 1. User profiles & role governance
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    email text,
    display_name text,
    role text not null default 'viewer' check (role in ('viewer', 'admin')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1
        from public.profiles
        where id = auth.uid()
          and role = 'admin'
    );
$$;

-- Automatically create a non-privileged viewer profile on signup
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    insert into public.profiles (id, email, display_name, role)
    values (
        new.id,
        new.email,
        coalesce(new.raw_user_meta_data ->> 'display_name', split_part(new.email, '@', 1)),
        'viewer'
    )
    on conflict (id) do nothing;
    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute procedure public.handle_new_user();

-- 2. Catalog content (Movies, Series, Documentaries, Shorts) + Rights Metadata
create table if not exists public.content (
    id uuid primary key default gen_random_uuid(),
    slug text unique not null,
    title text not null,
    description text not null default '',
    category text not null check (category in ('movie', 'series', 'documentary', 'short')),
    release_year int,
    genre text not null default 'Drama',
    age_rating text not null default 'PG-13',
    region_label text not null default 'Global',
    poster_url text,
    backdrop_url text,
    is_featured boolean not null default false,
    is_published boolean not null default false,

    -- Part 6: Content Ownership & Distribution Rights
    ownership_type text not null default 'original_zpw'
        check (ownership_type in ('original_zpw', 'licensed_exclusive', 'licensed_non_exclusive', 'public_domain_cleared')),
    rights_holder text not null default 'ZINDAPAKWATCH / Mian Ozaif GUJJAR',
    license_reference text,
    distribution_territory text not null default 'WORLDWIDE',
    rights_expires_at timestamptz,
    rights_verified boolean not null default false,
    rights_verified_by uuid references public.profiles(id),
    rights_verified_at timestamptz,

    created_by uuid references public.profiles(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),

    -- Prevent publishing content without verified ownership/streaming permission
    constraint content_publish_requires_verified_rights
        check (not is_published or rights_verified = true)
);

-- 3. Series seasons
create table if not exists public.seasons (
    id uuid primary key default gen_random_uuid(),
    content_id uuid not null references public.content(id) on delete cascade,
    season_number int not null check (season_number > 0),
    title text not null,
    synopsis text default '',
    poster_url text,
    created_at timestamptz not null default now(),
    unique (content_id, season_number)
);

-- 4. Series episodes
create table if not exists public.episodes (
    id uuid primary key default gen_random_uuid(),
    content_id uuid not null references public.content(id) on delete cascade,
    season_id uuid not null references public.seasons(id) on delete cascade,
    episode_number int not null check (episode_number > 0),
    title text not null,
    synopsis text default '',
    duration_seconds int not null default 0,
    still_url text,
    is_published boolean not null default false,
    created_at timestamptz not null default now(),
    unique (season_id, episode_number)
);

-- Enable RLS
alter table public.profiles enable row level security;
alter table public.content enable row level security;
alter table public.seasons enable row level security;
alter table public.episodes enable row level security;

-- Profiles policies
drop policy if exists "profiles_select_own_or_admin" on public.profiles;
create policy "profiles_select_own_or_admin"
    on public.profiles for select
    using (auth.uid() = id or public.is_admin());

drop policy if exists "profiles_update_own_safe" on public.profiles;
create policy "profiles_update_own_safe"
    on public.profiles for update
    using (auth.uid() = id)
    with check (
        auth.uid() = id
        and role = (select p.role from public.profiles p where p.id = auth.uid())
    );

-- Content, Seasons, Episodes policies (Public reads published + rights-verified; Admins manage all)
drop policy if exists "content_select_published_or_admin" on public.content;
create policy "content_select_published_or_admin"
    on public.content for select
    using ((is_published = true and rights_verified = true) or public.is_admin());

drop policy if exists "content_admin_insert" on public.content;
create policy "content_admin_insert"
    on public.content for insert
    with check (public.is_admin());

drop policy if exists "content_admin_update" on public.content;
create policy "content_admin_update"
    on public.content for update
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "content_admin_delete" on public.content;
create policy "content_admin_delete"
    on public.content for delete
    using (public.is_admin());

drop policy if exists "seasons_select_published_or_admin" on public.seasons;
create policy "seasons_select_published_or_admin"
    on public.seasons for select
    using (
        exists (
            select 1 from public.content c
            where c.id = seasons.content_id
              and ((c.is_published = true and c.rights_verified = true) or public.is_admin())
        )
    );

drop policy if exists "seasons_admin_all" on public.seasons;
create policy "seasons_admin_all"
    on public.seasons for all
    using (public.is_admin())
    with check (public.is_admin());

drop policy if exists "episodes_select_published_or_admin" on public.episodes;
create policy "episodes_select_published_or_admin"
    on public.episodes for select
    using (
        (
            is_published = true
            and exists (
                select 1 from public.content c
                where c.id = episodes.content_id
                  and c.is_published = true
                  and c.rights_verified = true
            )
        )
        or public.is_admin()
    );

drop policy if exists "episodes_admin_all" on public.episodes;
create policy "episodes_admin_all"
    on public.episodes for all
    using (public.is_admin())
    with check (public.is_admin());
